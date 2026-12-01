package connections.server;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import connections.model.PlayerStats;
import connections.model.User;
import connections.protocol.Response.LeaderboardEntry;

/**
 * Registro degli utenti in memoria principale.
 * Si occupa dell'autenticazione e aggiornamento degli utenti.
 * La concorrenza è gestita con ConcurrentHashMap, per operazioni composte
 * i metodi sono syncronized.
 */
public class UserManager {
    // username -> User (classe)
    private final Map<String, User> users = new ConcurrentHashMap<>();
    private final PersistenceManager persistenceManager;
    private final String usersFilePath;

    // Codici di stato restituiti dalle operazioni, poi inseriti nella risposta al Client
    public enum StatusCode {
        OK,
        OK_CREATED,
        OK_UPDATED,
        WRONG_PASSWORD,
        USERNAME_NOT_FOUND,
        USERNAME_ALREADY_EXISTS,
        INVALID_VALUE
    }

    public UserManager(PersistenceManager persistenceManager, String usersFilePath ) {
        this.persistenceManager = persistenceManager;
        this.usersFilePath = usersFilePath;
    }

    private void autoSave() {
        persistenceManager.saveUsers(usersFilePath, this);
    }

    // Registra un nuovo utente
    public StatusCode register(String username, String password) {
        if (username == null || username.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            return StatusCode.INVALID_VALUE;
        }
        username = username.trim();
        // Non memorizzare la password in chiaro
        String hash = hashPassword(password);
        User user = new User(username, hash);

        // Operazione atomica. Restituisce null se "username" è già inserito
        if (users.putIfAbsent(username, user) != null) {
            // username già registrato
            return StatusCode.USERNAME_ALREADY_EXISTS;
        }

        autoSave();
        return StatusCode.OK_CREATED;
    }

    // Operazioni atomiche
    public StatusCode authenticate(String username, String password) {
        username = username.trim();
        User user = users.get(username);
        if (user == null) {
            return StatusCode.USERNAME_NOT_FOUND;
        }
        // Se siamo qui, user != null
        if (user.getPasswordHash().equals(hashPassword(password))) {
            return StatusCode.OK;
        } else{
            return StatusCode.WRONG_PASSWORD;
        }
    }

    // Il blocco di scrittura/lettura è sincronizzato
    public StatusCode updateCredentials(String oldUsername, String oldPsw, String newUsername, String newPsw) {
        if (oldUsername == null || oldPsw == null || oldPsw.trim().isEmpty()) {
            return StatusCode.INVALID_VALUE;
        }

        synchronized (this) {
            oldUsername = oldUsername.trim();
            User user = users.get(oldUsername);
            if (user == null) {
                return StatusCode.USERNAME_NOT_FOUND;
            }
            if (!user.getPasswordHash().equals(hashPassword(oldPsw))) {
                return StatusCode.WRONG_PASSWORD;
            }

            if (newUsername != null) {
                String cleanNewUser = newUsername.trim();
                if (!cleanNewUser.isEmpty() && !cleanNewUser.equals(oldUsername)) {
                    // Se è null, allora esiste già un'altro utente con lo stesso username
                    if (users.putIfAbsent(cleanNewUser, user) != null) {
                        return StatusCode.USERNAME_ALREADY_EXISTS;
                    }
                    user.setUsername(cleanNewUser);
                    users.remove(oldUsername);
                }
            }

            if (newPsw != null && !newPsw.trim().isEmpty()) {
                user.setPasswordHash(hashPassword(newPsw.trim()));
            }
        }

        autoSave();
        return StatusCode.OK_UPDATED;
    }

    // Restituisce una copia delle statistiche di un utente
    public Map<String, Object> getUserStatsSnapshot(String username) {
        if (username == null){
            return null;
        }
        User user = users.get(username.trim());
        if (user == null){
            return null;
        } 
        PlayerStats stats = user.getStats();
        Map<String, Object> playerStats = new HashMap<>();
        playerStats.put("username", user.getUsername());
        playerStats.put("gamesCompleted", stats.getGamesCompleted());
        playerStats.put("winRatePercent", stats.getWinRatePercentage());
        playerStats.put("lossRatePercent", stats.getLossRatePercentage());
        playerStats.put("currentStreak", stats.getCurrentStreak());
        playerStats.put("maxStreak", stats.getMaxStreak());
        playerStats.put("perfectGames", stats.getPerfectGames());
        playerStats.put("mistakeHistogram", stats.getMistakeHistogram());
        playerStats.put("totalScore", stats.getTotalScore());
        return playerStats;
    }

    // Restituisce una copia degli utenti. Non è una copia "live"
    public Map<String, User> getAllUsers() {
        return new HashMap<>(users);
    }

    // Delega l'aggiornamento delle statistiche di un giocatore a PlayerStats.recordGameOutcome()
    public synchronized void recordGameOutcome(String username, boolean won, boolean lost,
                                   boolean timeout, int mistakes, int gameScore) {
        User user = users.get(username);
        if (user != null) {
            user.getStats().recordGameOutcome(won, lost, timeout, mistakes, gameScore);
        }
    }

    // Inserisci la lista di utenti in "users".
    public synchronized void loadUsers(List<User> userList) {
        if (userList == null){
            return;
        }
        for (User u : userList) {
            if (u.getUsername() != null) {
                users.put(u.getUsername(), u);
            }
        }
    }

    // Genera una lista ordinata per le operazioni sulla classifica.
    private synchronized List<User> generateLeaderboard() {
        List<User> list = new ArrayList<>(users.values());
        // Ordinamento degli utenti: confronto il punteggio totale, altrimenti partite vinte,
        // altrimenti username (che non può essere uguale)
        list.sort((u1, u2) -> {
            int c1 = Integer.compare(u2.getStats().getTotalScore(), u1.getStats().getTotalScore());
            if (c1 != 0)
                return c1;
            int c2 = Integer.compare(u2.getStats().getGamesWon(), u1.getStats().getGamesWon());
            if (c2 != 0)
                return c2;
            return u1.getUsername().compareToIgnoreCase(u2.getUsername());
        });

        return list;
    }

    // Restituisce la classifica con solo gli utenti specificati 
    public List<LeaderboardEntry> getSelectedPlayersLeadearboard(List<String> users){
        List<User> list = generateLeaderboard();
        int leaderboardRank = 1;
        // Genera una LeaderboardEntry per ogni utente
        List<LeaderboardEntry> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            User u = list.get(i);
            // Aggiungilo solo se è tra gli utenti specificati
            if (users.contains(u.getUsername())){
                result.add(new LeaderboardEntry(u.getUsername(), leaderboardRank, u.getStats().getTotalScore(),
                        u.getStats().getGamesWon(), u.getStats().getGamesCompleted()));
                leaderboardRank++;
            }
        }
        return result;
    }

    // Restituisce la classifica globale, con tutti gli utenti
    public List<LeaderboardEntry> getGlobalLeaderboardEntries(){
        List<User> list = generateLeaderboard();

        List<LeaderboardEntry> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            User u = list.get(i);
            result.add(new LeaderboardEntry(u.getUsername(), i + 1, u.getStats().getTotalScore(),
                    u.getStats().getGamesWon(), u.getStats().getGamesCompleted()));
        }
        return result;
    }

    // Restituisce la classifica dei topK utenti
    public List<LeaderboardEntry> getTopKplayers(Integer topK) {
        List<User> list = generateLeaderboard();
        
        // topK non può essere nullo, negativo o maggiore
        // del numero degli utenti in classifica
        if(topK == null || topK < 0 || topK > list.size()){
            topK = list.size();
        }

        // Genera una LeaderboardEntry per ogni utente (fino a K)
        List<LeaderboardEntry> result = new ArrayList<>();
        for (int i = 0; i < topK; i++) {
            User u = list.get(i);
            result.add(new LeaderboardEntry(u.getUsername(), i + 1, u.getStats().getTotalScore(),
                    u.getStats().getGamesWon(), u.getStats().getGamesCompleted()));
        }

        return result;
    }

    // Restituisce la posizione in classifica di un utente specifico
    public LeaderboardEntry getPlayerLeaderboardPosition(String targetPlayer) {
        if (targetPlayer == null || targetPlayer.trim().isEmpty()) {
            return null;
        }
        List<User> list = generateLeaderboard();

        String cleanTarget = targetPlayer.trim();
        // Cerca l'utente nella classifica (Lista)
        for (int i = 0; i < list.size(); i++) {
            User u = list.get(i);
            if (u.getUsername().equalsIgnoreCase(cleanTarget)) {
                return new LeaderboardEntry(u.getUsername(), i + 1, u.getStats().getTotalScore(),
                        u.getStats().getGamesWon(), u.getStats().getGamesCompleted());
            }
        }
        return null;
    }

    private static String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            // Hash di bytes
            byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                // La bitmask "0xff & b" serve per mantenere il byte b unsigned.
                String hex = Integer.toHexString(0xff & b);
                // Siccome un byte corrispondere esattamente a 2 caratteri esadecimali,
                // se hex è lungo 1 aggiungo manualmente uno 0 di padding.
                if (hex.length() == 1)
                    hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("UserManager: Algoritmo SHA-256 non disponibile", e);
        }
    }
}
