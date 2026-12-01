package connections.client;

import connections.config.ClientConfig;
import java.io.IOException;

/**
 * Classe Main del Client di Connections. 
 * Gestisce le altre classi del client e avvia il loop principale.
 */
public class ClientMain {

    public static void main(String[] args) {
        System.out.println("=== Avvio del Client Connections ===");

        String configPath = "config/client.json";
        if (args.length > 0) {
            // Termina il programma e restituisci un codice d'errore
            System.err.println("Non sono ammessi parametri da linea di comando.");
            System.exit(1);
        }

        ClientConfig config = new ClientConfig();
        try {
            config.loadFromFile(configPath);
        } catch (IOException e) {
            // In caso di errore, si utilizzano i parametri di default
            System.err.println("Errore nella lettura del file di configurazione del client: " + e.getMessage());
        }

        System.out.println("Host del Server: " + config.getServerHost());
        System.out.println("Porta del Server: " + config.getServerPort());
        System.out.println("Porta UDP locale: " + config.getUdpPort());

        // Avvia il listener per le notifiche UDP
        UdpNotificationListener udpListener = new UdpNotificationListener(config.getUdpPort());
        udpListener.start();

        NioClient nioClient = new NioClient(config.getServerHost(), config.getServerPort(), config.getTimeoutMs());

        try {
            // Avvia la connessione TCP con il Server
            nioClient.connect();
        } catch (IOException e) {
            System.err.println("Impossibile connettersi al Server Connections: " + e.getMessage());
            System.err.println("Verificare che il server sia in esecuzione e raggiungibile.");
            udpListener.stopListener();
            System.exit(1);
        }

        // Funzioni da eseguire alla chiusura del Client (quando la JVM termina)
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nDisconnessione del client in corso...");
            nioClient.disconnect();
            udpListener.stopListener();
        }));

        CliHandler cliHandler = new CliHandler(nioClient, udpListener.getBoundPort());
        cliHandler.startLoop();
    }
}
