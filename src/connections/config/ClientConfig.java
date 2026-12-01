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
 * Carica da un file JSON la configurazione del Client.
 * Se il file non esiste o mancano parametri, vengono utilizzati i valori di default.
 * Viene utilizzata la libreria GSON per il parsing.
 */
public class ClientConfig {
    private String serverHost = "127.0.0.1";
    private int serverPort = 4567;
    private int udpPort = 9876;
    private int timeoutMs = 5000;

    public void loadFromFile(String filePath) throws IOException {
        File file = new File(filePath);
        if (!file.exists()) {
            System.err.println("Attenzione: file di configurazione " + filePath + " non trovato, vengono utilizzati i valori di default.");
            return;
        }

        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
            if (obj == null) {
                return;
            }

            parseServerHost(obj);
            parseServerPort(obj);
            parseUdpPort(obj);
            parseTimeoutMs(obj);
        } catch (Exception e) {
            System.err.println("Attenzione: errore durante la lettura del file di configurazione " + filePath + ": " + e.getMessage() + ". Vengono utilizzati i valori di default.");
        }
    }

    private void parseServerHost(JsonObject obj) {
        String key = obj.has("serverHost") ? "serverHost" : (obj.has("server.host") ? "server.host" : null);
        if (key == null || obj.get(key).isJsonNull()) return;
        try {
            String val = obj.get(key).getAsString().trim();
            if (!val.isEmpty()) {
                this.serverHost = val;
            } else {
                System.err.println("Attenzione: host del server vuoto in '" + key + "'. Viene utilizzato il valore di default: " + this.serverHost);
            }
        } catch (Exception e) {
            System.err.println("Attenzione: host del server non valido (" + obj.get(key) + ") in '" + key + "'. Viene utilizzato il valore di default: " + this.serverHost);
        }
    }

    private void parseServerPort(JsonObject obj) {
        String key = obj.has("serverPort") ? "serverPort" : (obj.has("server.port") ? "server.port" : null);
        if (key == null || obj.get(key).isJsonNull()) return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val >= 1 && val <= 65535) {
                this.serverPort = val;
            } else {
                System.err.println("Attenzione: porta del server non valida (" + val + ") in '" + key + "'. Viene utilizzato il valore di default: " + this.serverPort);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: porta del server non valida (" + obj.get(key) + ") in '" + key + "'. Viene utilizzato il valore di default: " + this.serverPort);
        }
    }

    private void parseUdpPort(JsonObject obj) {
        String key = obj.has("udpPort") ? "udpPort" : (obj.has("client.udpPort") ? "client.udpPort" : null);
        if (key == null || obj.get(key).isJsonNull()) return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val >= 1 && val <= 65535) {
                this.udpPort = val;
            } else {
                System.err.println("Attenzione: porta UDP non valida (" + val + ") in '" + key + "'. Viene utilizzato il valore di default: " + this.udpPort);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: porta UDP non valida (" + obj.get(key) + ") in '" + key + "'. Viene utilizzato il valore di default: " + this.udpPort);
        }
    }

    private void parseTimeoutMs(JsonObject obj) {
        String key = obj.has("timeoutMs") ? "timeoutMs" : (obj.has("client.timeoutMs") ? "client.timeoutMs" : null);
        if (key == null || obj.get(key).isJsonNull()) return;
        try {
            int val = Integer.parseInt(obj.get(key).getAsString().trim());
            if (val > 0) {
                this.timeoutMs = val;
            } else {
                System.err.println("Attenzione: timeout non valido (" + val + ") in '" + key + "'. Viene utilizzato il valore di default: " + this.timeoutMs);
            }
        } catch (NumberFormatException e) {
            System.err.println("Attenzione: timeout non valido (" + obj.get(key) + ") in '" + key + "'. Viene utilizzato il valore di default: " + this.timeoutMs);
        }
    }

    // Metodi getter per ottenere i parametri di configurazione
    public String getServerHost() { return serverHost; }
    public int getServerPort() { return serverPort; }
    public int getUdpPort() { return udpPort; }
    public int getTimeoutMs() { return timeoutMs; }
}
