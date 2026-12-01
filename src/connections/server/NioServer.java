package connections.server;

import connections.protocol.Response;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;

/**
 * Server NIO utilizzante Selector per la gestione delle connessioni TCP e
 * assegnare alle richieste dei client connessi i thread del pool.
 */
public class NioServer {
    private final int port;
    private final ThreadPoolExecutor threadPool;
    private final UserManager userManager;
    private final GameManager gameManager;
    private final UdpNotifier udpNotifier;
    private final SessionRegistry sessionRegistry;

    private final Map<SocketChannel, StringBuilder> channelBuffers = new ConcurrentHashMap<>();

    private ServerSocketChannel serverSocketChannel;
    private Selector selector;
    private volatile boolean running = false;

    public NioServer(int port, int threadPoolSize, UserManager userManager, GameManager gameManager,
                     UdpNotifier udpNotifier, SessionRegistry sessionRegistry) {
        this.port = port;
        this.threadPool = (ThreadPoolExecutor) Executors.newFixedThreadPool(threadPoolSize);
        this.userManager = userManager;
        this.gameManager = gameManager;
        this.udpNotifier = udpNotifier;
        this.sessionRegistry = sessionRegistry;
    }

    public void start() throws IOException {
        selector = Selector.open();
        serverSocketChannel = ServerSocketChannel.open();
        // Modalità non bloccante
        serverSocketChannel.configureBlocking(false);
        // La porta può essere riutilizzata dall'OS immediatamente dopo la chiusura,
        // oppure un se socket precedente è in TIME_WAIT
        serverSocketChannel.setOption(StandardSocketOptions.SO_REUSEADDR, true);
        serverSocketChannel.bind(new InetSocketAddress(port));
        serverSocketChannel.register(selector, SelectionKey.OP_ACCEPT);

        running = true;
        System.out.println("Server Connections in ascolto sulla porta TCP " + port + "...");

        // Loop principale
        while (running) {
            try {
                if (selector.select() == 0) {
                    continue;
                }
                Set<SelectionKey> selectedKeys = selector.selectedKeys();
                Iterator<SelectionKey> keyIterator = selectedKeys.iterator();

                while (keyIterator.hasNext()) {
                    SelectionKey key = keyIterator.next();
                    keyIterator.remove();

                    if (!key.isValid()) {
                        continue;
                    }

                    if (key.isAcceptable()) {
                        acceptConnection(key);
                    } else if (key.isReadable()) {
                        readClientData(key);
                    }
                }
            } catch (IOException e) {
                if (running) {
                    System.err.println("Eccezione nel ciclo del Selector: " + e.getMessage());
                }
            }
        }
    }

    private void acceptConnection(SelectionKey key) throws IOException {
        ServerSocketChannel serverChannel = (ServerSocketChannel) key.channel();
        SocketChannel clientChannel = serverChannel.accept();
        if (clientChannel != null) {
            clientChannel.configureBlocking(false);
            clientChannel.register(selector, SelectionKey.OP_READ);
            // Assegna uno StringBuilder a questo client
            channelBuffers.put(clientChannel, new StringBuilder());
        }
    }

    // Legge la richiesta di un client
    private void readClientData(SelectionKey key) {
        SocketChannel clientChannel = (SocketChannel) key.channel();
        ByteBuffer buffer = ByteBuffer.allocate(4096);
        StringBuilder sb = channelBuffers.get(clientChannel);
        if (sb == null) {
            sb = new StringBuilder();
            channelBuffers.put(clientChannel, sb);
        }

        try {
            int bytesRead = clientChannel.read(buffer);
            // Il client non è più raggiungibile, quindi viene chiuso e rimosso
            if (bytesRead == -1) {
                closeChannel(clientChannel);
                return;
            }

            buffer.flip();
            String chunk = StandardCharsets.UTF_8.decode(buffer).toString();
            sb.append(chunk);

            int newlineIndex;
            while ((newlineIndex = sb.indexOf("\n")) != -1) {
                String line = sb.substring(0, newlineIndex).trim();
                sb.delete(0, newlineIndex + 1);

                if (!line.isEmpty()) {
                    // Crea un nuovo task per il client e aggiungilo alla threadpool
                    InetSocketAddress remoteAddr = (InetSocketAddress) clientChannel.getRemoteAddress();
                    ClientHandlerTask task = new ClientHandlerTask(
                            line, clientChannel, remoteAddr.getAddress(), userManager, gameManager, udpNotifier, sessionRegistry
                    );
                    threadPool.submit(task);
                }
            }
        } catch (IOException e) {
            closeChannel(clientChannel);
        }
    }

    private void closeChannel(SocketChannel channel) {
        try (channel) {
            String user = sessionRegistry.logout(channel);
            if (user != null) {
                // Non invierà più notifiche UDP a questo client
                udpNotifier.unregisterClientEndpoint(user);
            }
            channelBuffers.remove(channel);
        } catch (IOException ignored) {}
    }

    // Termina il server e invia una notifica di shutdown
    public void stop() {
        running = false;
        Response shutdownNotification = Response.error("SERVER_SHUTDOWN","Il server è stato terminato.");
        if (udpNotifier != null) {
            udpNotifier.notifyAllActiveClients(shutdownNotification);
        }
        for (SocketChannel ch : new ArrayList<>(channelBuffers.keySet())) {
            try {
                String json = new com.google.gson.Gson().toJson(shutdownNotification) + "\n";
                ch.write(ByteBuffer.wrap(json.getBytes(StandardCharsets.UTF_8)));
            } catch (IOException ignored) {}
            try {
                // Chiudi il canale
                ch.close();
            } catch (IOException ignored) {}
        }
        channelBuffers.clear();
        sessionRegistry.clear();

        if (selector != null) {
            selector.wakeup();
            try { selector.close(); } catch (IOException ignored) {}
        }
        if (serverSocketChannel != null) {
            try { serverSocketChannel.close(); } catch (IOException ignored) {}
        }
        if (threadPool != null) {
            // Terminazione graduale
            threadPool.shutdown();
        }
    }
}
