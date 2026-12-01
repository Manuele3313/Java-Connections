package connections.client;

import com.google.gson.Gson;
import connections.protocol.Response;

import java.io.IOException;
import java.net.BindException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Thread in background per l'ascolto delle notifiche UDP asincrone dal server.
 */
public class UdpNotificationListener extends Thread {
    private final int port;
    private DatagramSocket socket;
    private volatile boolean running = true;
    private final Gson gson = new Gson();

    public UdpNotificationListener(int port) {
        this.port = port;
        // Vai in background
        setDaemon(true);
    }

    public int getBoundPort() {
        return (socket != null && !socket.isClosed()) ? socket.getLocalPort() : port;
    }

    @Override
    public void run() {
        boolean bound = false;

        int minPort = 1024;
        int maxPort = 65535;
        int currentPort = port;

        while (!bound && running) {
            try {
                socket = new DatagramSocket(currentPort);
                bound = true;
                // La "prima" porta era occupata
                if (currentPort != port) {
                    System.out.println("Porta UDP " + port + " già in uso. Listener associato alla porta: " + currentPort);
                }
            } catch (BindException e) {
                // Porta già in uso, prova la porta successiva
                currentPort++;
                // Quando si raggiunge l'estremo superiore, si riparte dall'estremo inferiore
                if (currentPort > maxPort) {
                    currentPort = minPort;
                }
                // Se si è esplorato anche l'intervallo [minPort,port], allora
                // non esiste porta libera. Virtualmente impossibile 
                if (currentPort == port) {
                    System.err.println("Errore: Tutte le porte UDP nell'intervallo [" + minPort + ", " + maxPort + "] sono occupate o non disponibili.");
                    System.exit(1);
                    return;
                }
            } catch (SocketException e) {
                // Altri possibili errori del Socket.
                // Si riprova con altre porte.
                currentPort++;
                if (currentPort > maxPort) {
                    currentPort = minPort;
                }
                if (currentPort == port) {
                    System.err.println("Errore: Impossibile connettersi su alcuna porta UDP: " + e.getMessage());
                    System.exit(1);
                    return;
                }
            }
        }

        if (!bound || !running || socket == null) {
            return;
        }

        // Stampa le notifiche all'interno dei pacchetti UDP ricevuti
        try {
            // 8192 è la massima dimensione di un datagramma UDP
            byte[] buffer = new byte[8192];

            while (running) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);

                String json = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);
                try {
                    Response notification = gson.fromJson(json, Response.class);
                    displayNotification(notification);
                } catch (Exception e) {
                    System.out.println("\n[Notifica UDP ricevuta]: " + json);
                }
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("Eccezione nel listener UDP: " + e.getMessage());
            }
        }
    }

    private void displayNotification(Response resp) {
        if (resp == null) {
            return;
        }

        if ("SERVER_SHUTDOWN".equalsIgnoreCase(resp.getCode())) {
            System.out.println("\n\n===========================================================================");
            System.out.println("❌ " + (resp.getMessage() != null ? resp.getMessage() : "Il server è stato terminato."));
            System.out.println("Disconnessione del client in corso...");
            System.out.println("===========================================================================\n");
            System.exit(0);
            return;
        }

        if ("GAME_END".equalsIgnoreCase(resp.getCode())) {
            System.out.println("\n\nLa Partita ID #" + resp.getGameId() + " SI È CONCLUSA!");
        
            System.out.println("===========================================================================");
            System.out.println("                      ⭐ SOLUZIONE PARTITA #" + resp.getGameId());
            System.out.println("===========================================================================");

            SolutionPrinter.print(resp.getAllGroups());

            Map<String, Object> gameStatistics = resp.getGameStatistics();
            if (gameStatistics != null && !gameStatistics.isEmpty()) {
                System.out.println("\n--- Statistiche Partita ---");

                // Cast da Object -> Number, poi Number -> float/int
                System.out.println("Giocatori che hanno partecipato alla partita: " + ((Number) gameStatistics.get("totalParticipants")).intValue());
                System.out.println("Giocatori che hanno concluso la partita:      " + ((Number) gameStatistics.get("finishedPlayers")).intValue());
                System.out.println("Giocatori che hanno vinto la partita:         " +((Number) gameStatistics.get("winningPlayers")).intValue());
                System.out.println("Punteggio medio dei partecipanti:             " + String.format("%.2f",((Number) gameStatistics.get("averageScore")).floatValue()));
            }


            if (resp.getLeaderboard() != null && !resp.getLeaderboard().isEmpty()) {
                System.out.println("\n--- Classifica Giocatori ---");
                System.out.printf("%-10s %-15s %-10s %-8s%n", "Posizione", "Username", "Punteggio", "Vinte");
                System.out.println("--------------------------------------------------");
                for (Response.LeaderboardEntry entry : resp.getLeaderboard()) {
                    System.out.printf("#%-9d %-15s %-10d %-8d%n", entry.getRank(), entry.getUsername(),
                            entry.getTotalScore(), entry.getGamesWon());
                }
            }
        }

        else{
            // Fallback. Messaggio generico
            if (resp.getMessage() != null) {
                System.out.println("\n\nEvento: " + resp.getMessage());
            }
        }
        
        System.out.println("===========================================================================\n");
        System.out.print("connections> ");
        System.out.flush();
    }

    public void stopListener() {
        running = false;
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }
}
