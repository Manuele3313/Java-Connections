package connections.client;

import com.google.gson.Gson;
import connections.protocol.Request;
import connections.protocol.Response;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/**
 * Gestisce la connessione TCP persistente utilizzando Java NIO SocketChannel e Selector.
 */
public class NioClient {
    private final String host;
    private final int port;
    private final int timeoutMs;
    private SocketChannel socketChannel;
    private Selector selector;
    private final Gson gson = new Gson();
    private final StringBuilder inputBuffer = new StringBuilder();
    private final Object bufferLock = new Object();
    private volatile boolean running = false;
    private Thread connectionMonitorThread;

    public NioClient(String host, int port, int timeoutMs) {
        this.host = host;
        this.port = port;
        this.timeoutMs = timeoutMs;
    }

    public void connect() throws IOException {
        selector = Selector.open();
        socketChannel = SocketChannel.open();
        socketChannel.configureBlocking(false);

        // socketChannel.connect restituisce False immediatamente.
        if (!socketChannel.connect(new InetSocketAddress(host, port))) {
            // Registra l'evento di connessione nel selector
            socketChannel.register(selector, SelectionKey.OP_CONNECT);
            
            // Attiende fino a timeoutMs 
            if (selector.select(timeoutMs) == 0) {
                throw new IOException("Timeout di connessione verso " + host + ":" + port);
            }

            selector.selectedKeys().clear();
            if (!socketChannel.finishConnect()) {
                throw new IOException("Non è stato possibile stabilire una connessione TCP verso " + host + ":" + port);
            }
        }
        
        socketChannel.register(selector, SelectionKey.OP_READ);
        running = true;
        System.out.println("Connesso al Server Connections presso " + host + ":" + port + " (Canale TCP persistente NIO)");

        // Avvia il thread per monitorare la connessione
        startConnectionMonitor();
    }

    // Thread in backround per monitorare la connessione
    private void startConnectionMonitor() {
        connectionMonitorThread = new Thread(() -> {
            // Buffer esclusivo a connectionMonitor
            ByteBuffer buffer = ByteBuffer.allocate(4096);
            // Loop per leggere i dati ricevuti
            while (running && socketChannel != null && socketChannel.isOpen()) {
                try {
                    int selected = selector.select(200);
                    if (!running) break;
                    if (selected > 0) {
                        Iterator<SelectionKey> keys = selector.selectedKeys().iterator();
                        while (keys.hasNext()) {
                            SelectionKey key = keys.next();
                            keys.remove();

                            if (key.isValid() && key.isReadable()) {
                                // Ottieni la lock del buffer
                                synchronized (bufferLock) {
                                    // Preparo il buffer per la lettura
                                    buffer.clear();
                                    int bytesRead = socketChannel.read(buffer);
                                    // Se leggo "-1" significa che ho ricevuto EOF
                                    if (bytesRead == -1) {
                                        System.out.println("\n\n❌ Il server è stato terminato. Disconnessione dal server...");
                                        disconnect();
                                        System.exit(0);
                                        return;
                                    } else if (bytesRead > 0) {
                                        // Cambio da "write mode" a "read mode"
                                        buffer.flip();
                                        // Scrivi sul buffer condiviso
                                        inputBuffer.append(StandardCharsets.UTF_8.decode(buffer));
                                        bufferLock.notifyAll(); 
                                    }
                                }
                            }
                        }
                    }
                } catch (IOException e) {
                    if (running) {
                        System.out.println("\n\n❌ Connessione con il server interrotta. Disconnessione dal server...");
                        disconnect();
                        System.exit(0);
                    }
                    return;
                }
            }
        });
        
        connectionMonitorThread.setDaemon(true);
        connectionMonitorThread.start();
    }

    // Invia una richiesta in formato JSON e restituisce la risposta JSON
    public Response sendRequest(Request request) throws IOException {
        if (socketChannel == null || !socketChannel.isConnected()) {
            throw new IOException("Socket non connesso al server");
        }

        // Ogni oggetto JSON è separato da newline
        String json = gson.toJson(request) + "\n";
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer writeBuffer = ByteBuffer.wrap(bytes);
        
        // Invio richiesta
        synchronized (bufferLock) {
            while (writeBuffer.hasRemaining()) {
                socketChannel.write(writeBuffer);
            }
        }

        long deadline = timeoutMs + System.currentTimeMillis();
        // Lettura risposta
        synchronized (bufferLock) {
            while (true) {
                // Leggi fino a \n
                int newlineIdx = inputBuffer.indexOf("\n");
                if (newlineIdx != -1) {
                    String line = inputBuffer.substring(0, newlineIdx).trim();
                    inputBuffer.delete(0, newlineIdx + 1);
                    return gson.fromJson(line, Response.class);
                }
                // Il timeout è scaduto 
                if ((deadline - System.currentTimeMillis())<= 0) {
                    throw new IOException("Timeout nell'attesa della risposta dal server");
                }
                try {
                    // Attendo che il buffer abbia dati da leggere
                    bufferLock.wait(); 
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Ricevuta interruzione durante la lettura della risposta", e);
                }
            }
        }
    }

    public void disconnect() {
        running = false;
        try {
            if (selector != null) selector.close();
            if (socketChannel != null) socketChannel.close();
        } catch (IOException ignored) {}
    }
}
