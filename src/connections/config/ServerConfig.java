package connections.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * Carica da un file JSON la configurazione del Server.
 * Se il file non esiste, mancano parametri o sono forniti
 * parametri implausibili (e.g. ServerPort = "abcd"), vengono 
 * utilizzati i valori di default.
 * Viene utilizzata la libreria GSON per il parsing.
 */
public class ServerConfig {
    private int serverPort = 4567;
    private int threadPoolSize = 10;
    private int gameDurationSeconds = 180;
    private String gamesFile = "data/Connections_Data.json";
    private int gamesBatchSize = 10;
    private String usersFile = "data/users.json";
    private int persistenceIntervalSeconds = 30;

    public void loadFromFile(String filePath) throws IOException {
        File file = new File(filePath);
        if (!file.exists()) {
            System.err.println(
                    "Attenzione: file di configurazione " + filePath + " non trovato, vengono utilizzati i valori di default.");
            return;
        }

        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
            if (obj == null) {
                return;
            }

            parseServerPort(obj);
            parseThreadPoolSize(obj);
            parseGameDurationSeconds(obj);
            parseGamesFile(obj);
            parseGamesBatchSize(obj);
            parseUsersFile(obj);
            parsePersistenceIntervalSeconds(obj);
        } catch (Exception e) {
            System.err.println("Attenzione: errore durante la lettura del file di configurazione " + filePath + ": "
                    + e.getMessage() + ". Vengono utilizzati i valori di default.");
        }
    }

    private void parseServerPort(JsonObject obj) {
        String key = obj.has("serverPort") ? "serverPort" : (obj.has("server.port") ? "server.port" : null);
        if (key == null || obj.get(key).isJsonNull())
            return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val >= 1 && val <= 65535) {
                this.serverPort = val;
            } else {
                System.err.println("Attenzione: porta del server non valida (" + val + ") in '" + key
                        + "'. Viene utilizzato il valore di default: " + this.serverPort);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: porta del server non valida (" + obj.get(key) + ") in '" + key
                    + "'. Viene utilizzato il valore di default: " + this.serverPort);
        }
    }

    private void parseThreadPoolSize(JsonObject obj) {
        String key = obj.has("threadPoolSize") ? "threadPoolSize"
                : (obj.has("server.threadPoolSize") ? "server.threadPoolSize" : null);
        if (key == null || obj.get(key).isJsonNull())
            return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val > 0 && val < 10000) {
                this.threadPoolSize = val;
            } else {
                System.err.println("Attenzione: dimensione del thread pool non valida (" + val + ") in '" + key
                        + "'. Viene utilizzato il valore di default: " + this.threadPoolSize);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: dimensione del thread pool non valida (" + obj.get(key) + ") in '" + key
                    + "'. Viene utilizzato il valore di default: " + this.threadPoolSize);
        }
    }

    private void parseGameDurationSeconds(JsonObject obj) {
        String key = obj.has("gameDurationSeconds") ? "gameDurationSeconds"
                : (obj.has("game.durationSeconds") ? "game.durationSeconds" : null);
        if (key == null || obj.get(key).isJsonNull())
            return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val > 0) {
                this.gameDurationSeconds = val;
            } else {
                System.err.println("Attenzione: durata della partita non valida (" + val + ") in '" + key
                        + "'. Viene utilizzato il valore di default: " + this.gameDurationSeconds);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: durata della partita non valida (" + obj.get(key) + ") in '" + key
                    + "'. Viene utilizzato il valore di default: " + this.gameDurationSeconds);
        }
    }

    private void parseGamesFile(JsonObject obj) {
        String key = obj.has("gamesFile") ? "gamesFile" : (obj.has("data.gamesFile") ? "data.gamesFile" : null);
        if (key == null || obj.get(key).isJsonNull())
            return;
        try {
            String val = obj.get(key).getAsString().trim();
            if (!val.isEmpty()) {
                this.gamesFile = val;
            } else {
                System.err.println("Attenzione: percorso del file partite vuoto in '" + key
                        + "'. Viene utilizzato il valore di default: " + this.gamesFile);
            }
        } catch (Exception e) {
            System.err.println("Attenzione: valore non valido per '" + key + "' (" + obj.get(key)
                    + "). Viene utilizzato il valore di default: " + this.gamesFile);
        }
    }

    private void parseGamesBatchSize(JsonObject obj) {
        String key = obj.has("gamesBatchSize") ? "gamesBatchSize"
                : (obj.has("data.gamesBatchSize") ? "data.gamesBatchSize" : null);
        if (key == null || obj.get(key).isJsonNull())
            return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val > 0 && val < 913) {
                this.gamesBatchSize = val;
            } else {
                System.err.println("Attenzione: dimensione del batch partite non valida (" + val + ") in '" + key
                        + "'. Viene utilizzato il valore di default: " + this.gamesBatchSize);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: dimensione del batch partite non valida (" + obj.get(key) + ") in '" + key
                    + "'. Viene utilizzato il valore di default: " + this.gamesBatchSize);
        }
    }

    private void parseUsersFile(JsonObject obj) {
        String key = obj.has("usersFile") ? "usersFile" : (obj.has("data.usersFile") ? "data.usersFile" : null);
        if (key == null || obj.get(key).isJsonNull())
            return;
        try {
            String val = obj.get(key).getAsString().trim();
            if (!val.isEmpty()) {
                this.usersFile = val;
            } else {
                System.err.println("Attenzione: percorso del file utenti vuoto in '" + key
                        + "'. Viene utilizzato il valore di default: " + this.usersFile);
            }
        } catch (Exception e) {
            System.err.println("Attenzione: valore non valido per '" + key + "' (" + obj.get(key)
                    + "). Viene utilizzato il valore di default: " + this.usersFile);
        }
    }

    private void parsePersistenceIntervalSeconds(JsonObject obj) {
        String key = obj.has("persistenceIntervalSeconds") ? "persistenceIntervalSeconds"
                : (obj.has("persistence.intervalSeconds") ? "persistence.intervalSeconds" : null);
        if (key == null || obj.get(key).isJsonNull())
            return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val > 0) {
                this.persistenceIntervalSeconds = val;
            } else {
                System.err.println("Attenzione: intervallo di persistenza non valido (" + val + ") in '" + key
                        + "'. Viene utilizzato il valore di default: " + this.persistenceIntervalSeconds);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: intervallo di persistenza non valido (" + obj.get(key) + ") in '" + key
                    + "'. Viene utilizzato il valore di default: " + this.persistenceIntervalSeconds);
        }
    }

    // Metodi per ottenere i parametri di configurazione
    public int getServerPort() { return serverPort; }
    public int getThreadPoolSize() { return threadPoolSize; }
    public int getGameDurationSeconds() { return gameDurationSeconds; }
    public String getGamesFile() { return gamesFile; }
    public int getGamesBatchSize() { return gamesBatchSize; }
    public String getUsersFile() { return usersFile; }
    public int getPersistenceIntervalSeconds() { return persistenceIntervalSeconds; }
}
