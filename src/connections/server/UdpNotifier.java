package connections.server;

import com.google.gson.Gson;
import connections.protocol.Response;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Invia notifiche UDP ai client registrati (logged in). 
 * Ogni client è memorizzato come ClientUdpEndpoint
 * Le notifiche sono modellate con la classe Response
 */
public class UdpNotifier {

    public static class ClientUdpEndpoint {
        private final InetAddress address;
        private final int port;

        public ClientUdpEndpoint(InetAddress address, int port) {
            this.address = address;
            this.port = port;
        }

        public InetAddress getAddress() { return address; }
        public int getPort() { return port; }
    }

    // Username -> ClientUdpEndpoint
    private final Map<String, ClientUdpEndpoint> activeClients = new ConcurrentHashMap<>();
    private final Gson gson = new Gson();
    private DatagramSocket socket;

    public UdpNotifier() {
        try {
            this.socket = new DatagramSocket();
        } catch (IOException e) {
            System.err.println("Errore durante l'inizializzazione del socket UDP Notifier: " + e.getMessage());
        }
    }

    public void registerClientEndpoint(String username, InetAddress address, int udpPort) {
        if (username != null && address != null && udpPort > 0) {
            activeClients.put(username, new ClientUdpEndpoint(address, udpPort));
        }
    }

    public void unregisterClientEndpoint(String username) {
        if (username != null) {
            activeClients.remove(username);
        }
    }

    public void notifyAllActiveClients(Response notificationResponse) {
        if (socket == null || socket.isClosed() || activeClients.isEmpty()) return;

        String jsonPayload = gson.toJson(notificationResponse);
        byte[] buffer = jsonPayload.getBytes(StandardCharsets.UTF_8);

        // Invia la notifica a tutti i client in activeClients
        for (Map.Entry<String, ClientUdpEndpoint> entry : activeClients.entrySet()) {
            ClientUdpEndpoint endpoint = entry.getValue();
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length, endpoint.getAddress(), endpoint.getPort());
                socket.send(packet);
            } catch (IOException e) {
                System.err.println("Invio notifica UDP fallito a " + entry.getKey() + " presso " + endpoint.getAddress() + ":" + endpoint.getPort() + " - " + e.getMessage());
            }
        }
    }

    public void close() {
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }
}
