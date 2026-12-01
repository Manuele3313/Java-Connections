package connections.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import connections.model.GameData;
import connections.model.User;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Si occupa di leggere e scrivere sui file JSON per caricare i giochi e salvare le informazioni degli utenti.
 */
public class PersistenceManager {
    private final Gson gson;
    private ScheduledExecutorService autoSaveExecutor;

    public PersistenceManager() {
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    // Legge in batch giochi dal file .json, a partire da un indice, e li converte in "GameData" utilizzabili dal programma.    
    public List<GameData> loadGameBatch(String gamesFilePath, int startIndex, int batchSize) {
        List<GameData> batch = new ArrayList<>();
        File file = new File(gamesFilePath);
        if (!file.exists()) {
            System.err.println("File del dataset non trovato: " + gamesFilePath);
            return batch;
        }

        try (FileInputStream fis = new FileInputStream(file);
             InputStreamReader isr = new InputStreamReader(fis, StandardCharsets.UTF_8);
             JsonReader reader = new JsonReader(isr)) {

            reader.beginArray();
            int curr = 0;
            while (reader.hasNext()) {
                if (curr >= startIndex && batch.size() < batchSize) {
                    GameData gameData = gson.fromJson(reader, GameData.class);
                    if (gameData != null) {
                        batch.add(gameData);
                    }
                } else if (batch.size() >= batchSize) {
                    break;
                } else {
                    // Le partite già caricate in precedenti batch vengono saltate
                    reader.skipValue();
                }
                curr++;
            }
        } catch (IOException e) {
            System.err.println("Errore durante la lettura del batch di giochi dal JSON: " + e.getMessage());
        }
        return batch;
    }

    // Salva in "usersFilePath".json i dati degli utenti, leggendo i dati dalla classe UserManager
    // Metodo sincronizzato.
    public synchronized void saveUsers(String usersFilePath, UserManager userManager) {
        File file = new File(usersFilePath);
        File parent = file.getParentFile();
        
        // Se non esistono cartelle specificate nel path, creale
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        // Leggi tutti gli utenti, serializzali e scrivili sul file
        List<User> userList = new ArrayList<>(userManager.getAllUsers().values());
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            gson.toJson(userList, writer);
        } catch (IOException e) {
            System.err.println("Errore durante il salvataggio degli utenti su " + usersFilePath + ": " + e.getMessage());
        }
    }

    // Deserializza tutti gli utenti in json dal file e caricali su UserManager
    public void loadUsers(String usersFilePath, UserManager userManager) {
        File file = new File(usersFilePath);
        if (!file.exists()) {
            System.err.println("File degli utenti " + usersFilePath + " non trovato.");
            return;
        }

        // Leggi dal file degli utenti
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            Type listType = new TypeToken<List<User>>() {}.getType();
            List<User> userList = gson.fromJson(reader, listType);
            if (userList != null) {
                // Carica tutti gli utenti su UserManager
                userManager.loadUsers(userList);
            }
        } catch (IOException e) {
            System.err.println("Errore durante il caricamento degli utenti da " + usersFilePath + ": " + e.getMessage());
        }
    }

    // Crea un thread che salva periodicamente (intervalSeconds) i dati degli utenti
    public void startAutoSaveScheduler(String usersFilePath, UserManager userManager, int intervalSeconds) {
        this.autoSaveExecutor = Executors.newSingleThreadScheduledExecutor();
        // .sheduleAtFixedRate() per avere salvataggi a intervalli di tempo costanti.
        this.autoSaveExecutor.scheduleAtFixedRate(() -> {
            saveUsers(usersFilePath, userManager);
        }, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
    }

    public void stopAutoSaveScheduler() {
        if (autoSaveExecutor != null) {
            autoSaveExecutor.shutdown();
        }
    }
}
