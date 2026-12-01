package connections.server;

import java.io.IOException;

import connections.config.ServerConfig;

/**
 * Funzione main per il server di Connections:
 * Legge dal file di configurazione e inizializza i thread.
 */
public class ServerMain {

    public static void main(String[] args) {
        System.out.println("=== Avvio del Server Connections ===");

        String configPath = "config/server.json";
        if (args.length > 0) {
            // Termina il programma e restituisci un codice d'errore
            System.err.println("Non sono ammessi parametri da linea di comando.");
            System.exit(1);
        }

        // Inizializza i parametri di configurazione
        ServerConfig config = new ServerConfig();
        try {
            config.loadFromFile(configPath);
        } catch (IOException e) {
            System.err.println("Errore nella lettura del file di configurazione: " + e.getMessage());
        }

        System.out.println("Porta: " + config.getServerPort());
        System.out.println("Dimensione ThreadPool: " + config.getThreadPoolSize());
        System.out.println("Durata partita: " + config.getGameDurationSeconds() + "s");
        System.out.println("Dataset partite: " + config.getGamesFile());
        System.out.println("Dimensione Batch: " + config.getGamesBatchSize());

        PersistenceManager persistenceManager = new PersistenceManager();
        UserManager userManager = new UserManager(persistenceManager, config.getUsersFile());

        // Leggi il file json degli utenti e caricalo in memoria
        persistenceManager.loadUsers(config.getUsersFile(), userManager);

        UdpNotifier udpNotifier = new UdpNotifier();
        SessionRegistry sessionRegistry = new SessionRegistry();
        GameManager gameManager = new GameManager(
                config.getGamesFile(),
                config.getGamesBatchSize(),
                config.getGameDurationSeconds(),
                userManager,
                persistenceManager,
                udpNotifier,
                sessionRegistry);

        // Avvia il thread che salverà automaticamente gli utenti in users.json
        persistenceManager.startAutoSaveScheduler(config.getUsersFile(), userManager,
                config.getPersistenceIntervalSeconds());

        // Inizia la catena di partite
        gameManager.startFirstGame();

        NioServer nioServer = new NioServer(
                config.getServerPort(),
                config.getThreadPoolSize(),
                userManager,
                gameManager,
                udpNotifier,
                sessionRegistry);

        // Funzioni da eseguire alla chiusura del Server (quando la JVM termina)
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Arresto del Server Connections in corso...");
            nioServer.stop();
            gameManager.stop();
            udpNotifier.close();
            persistenceManager.saveUsers(config.getUsersFile(), userManager);
            persistenceManager.stopAutoSaveScheduler();
            System.out.println("Arresto del Server completato.");
        }));

        try {
            nioServer.start();
        } catch (IOException e) {
            System.err.println("Errore nell'esecuzione del Server: " + e.getMessage());
            // C'è stato un errore: termina il server
            System.exit(1);
        }
    }
}
