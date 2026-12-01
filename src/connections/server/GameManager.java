package connections.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import connections.model.GameData;
import connections.model.GameState;
import connections.model.GameState.PlayerProgress;
import connections.model.Group;
import connections.protocol.Response;
import connections.protocol.Response.LeaderboardEntry;

/**
 * Classe che si occupa della gestione delle partite, il loro scheduling e l'input dei giocatori
 */
public class GameManager {
    private final String gamesFilePath;
    private final int gamesBatchSize;
    private final int gameDurationSeconds;
    private final UserManager userManager;
    private final PersistenceManager persistenceManager;
    private final UdpNotifier udpNotifier;
    private final SessionRegistry sessionRegistry;

    // Per leggere e caricare partite in batch
    private final List<GameData> currentBatch = new ArrayList<>();
    private final Random random = new Random();
    private int currentDatasetIndex = 0;
    private boolean eofReached = false;

    private GameState currentGame;
    // ID Partita -> GameState
    private final Map<Integer, GameState> pastGames = new ConcurrentHashMap<>();
    // username -> lista di parole mischiate
    private final Map<String, List<String>> userShuffledWords = new ConcurrentHashMap<>();

    private ScheduledExecutorService timerExecutor;
    private ScheduledFuture<?> currentTimerTask;

    public GameManager(String gamesFilePath, int gamesBatchSize, int gameDurationSeconds, UserManager userManager,
                       PersistenceManager persistenceManager, UdpNotifier udpNotifier, SessionRegistry sessionRegistry) {
        this.gamesFilePath = gamesFilePath;
        this.gamesBatchSize = gamesBatchSize;
        this.gameDurationSeconds = gameDurationSeconds;
        this.userManager = userManager;
        this.persistenceManager = persistenceManager;
        this.udpNotifier = udpNotifier;
        this.sessionRegistry = sessionRegistry;
        this.timerExecutor = Executors.newSingleThreadScheduledExecutor();
    }

    // Il metodo esposto può solo iniziare la "catena" di giochi, ma viene gestita internamente.
    public synchronized void startFirstGame() {
        startNextGame();
    }

    private synchronized void startNextGame() {
        // Termina il gioco in corso, se presente
        if (currentTimerTask != null && !currentTimerTask.isDone()) {
            currentTimerTask.cancel(false);
        }

        // Se il batch è esaurito, carica i successivi
        if (currentBatch.isEmpty()) {
            if (eofReached) {
                System.out.println("Dataset completato. Il server riprende la lettura da capo.");
                currentDatasetIndex = 0;
                eofReached = false;
            }

            List<GameData> batch = persistenceManager.loadGameBatch(gamesFilePath, currentDatasetIndex, gamesBatchSize);
            if (batch.isEmpty() && currentDatasetIndex > 0) {
                System.out.println("Warning: Raggiunta la fine del file delle partite. Riavvio lettura da capo.");
                currentDatasetIndex = 0;
                batch = persistenceManager.loadGameBatch(gamesFilePath, currentDatasetIndex, gamesBatchSize);
            }

            if (batch.isEmpty()) {
                System.err.println("Fatal: Impossibile caricare alcun gioco dal dataset: " + gamesFilePath);
                return;
            }

            if (batch.size() < gamesBatchSize) {
                System.out.println("Warning: Raggiunta la fine del file. Caricate in memoria " + batch.size() +
                        " partite (meno di " + gamesBatchSize + ").");
                eofReached = true;
                currentDatasetIndex = 0;
            } else {
                currentDatasetIndex += batch.size();
            }

            currentBatch.addAll(batch);
            System.out.println("Caricate in memoria " + batch.size() + " partite.");
        }

        // Scegli un gioco a caso tra quelli all'interno del batch
        int chosenIdx = random.nextInt(currentBatch.size());
        GameData gameData = currentBatch.remove(chosenIdx);

        int gameId = gameData.getGameId();
        currentGame = new GameState(gameId, gameData, gameDurationSeconds);

        // Ogni utente logged-in è considerato partecipante
        for (String username : sessionRegistry.getLoggedInUsers()) {
            currentGame.getOrCreatePlayerProgress(username);
        }
        userShuffledWords.clear();

        // Schedula la conclusione del gioco
        currentTimerTask = timerExecutor.schedule(this::onGameTimerExpired, gameDurationSeconds, TimeUnit.SECONDS);
        System.out.println("Iniziata Partita ID #" + gameId + " (Durata: " + gameDurationSeconds + "s, Partite rimanenti nel batch: " + currentBatch.size() + ")");
    }

    private synchronized void onGameTimerExpired() {
        if (currentGame == null || currentGame.isEnded()) return;

        currentGame.setEnded(true);
        pastGames.put(currentGame.getGameId(), currentGame);

        // Prepara le variabili per le statistiche della partita
        Map<String, Object> stats = new HashMap<>();
        int totalParticipants = currentGame.getPlayerProgressMap().size();
        int finishedCount = 0;
        int winCount = 0;
        int totalScoreSum = 0;

        // Aggiorna le statistiche dei partecipanti e calcola le statistiche della partita
        for (PlayerProgress progress : currentGame.getPlayerProgressMap().values()) {
            // Calcolo statistiche
            
            // I giocatori che hanno concluso la partita sono 
            // solamente coloro che hanno vinto o perso
            if (progress.isCompleted()){
                finishedCount++;
            }
            if (progress.isWon()){
                 winCount++;
            }
            totalScoreSum += progress.getScore();
            
            // Aggiornamento del giocatore
            if (!progress.isCompleted()) {
                progress.markTimeout();
            }
            userManager.recordGameOutcome(progress.getUsername(),
                    progress.isWon(), progress.isLost(),
                    !progress.isWon() && !progress.isLost(),
                    progress.getMistakes(), progress.getScore());
        }

        // Inserisci le statistiche della partita
        stats.put("totalParticipants", totalParticipants);
        stats.put("finishedPlayers", finishedCount);
        stats.put("winningPlayers", winCount);
        double avgScore = totalParticipants > 0 ? (double) totalScoreSum / totalParticipants : 0.0;
        stats.put("averageScore", avgScore);

        // Invia notifica che la partita è finita con udpNotifier in broadcast
        Response notification = Response.ok("GAME_END", "La partita è terminata!");
        notification.setGameId(currentGame.getGameId());
        notification.setEnded(true);
        notification.setAllGroups(currentGame.getGameData().getGroups());
        notification.setGameStatistics(stats);
        // Ottieni la classifica dei giocatori partecipanti
        notification.setLeaderboard(getCurrentGameLeaderboard());

        udpNotifier.notifyAllActiveClients(notification);

        System.out.println("Partita ID #" + currentGame.getGameId() + " conclusa.");

        // Inzia la partita successiva
        startNextGame();
    }

    // Ottiene la classifica dei giocatori partecipanti alla partita attuale
    private List<LeaderboardEntry> getCurrentGameLeaderboard(){
        return userManager.getSelectedPlayersLeadearboard(sessionRegistry.getLoggedInUsers());
    }

    public synchronized GameState getCurrentGame() {
        return currentGame;
    }

    public GameState getGameById(int gameId) {
        if (currentGame != null && currentGame.getGameId() == gameId) {
            return currentGame;
        }
        return pastGames.get(gameId);
    }

    // Mischia le parole rimanenti nella partita di un giocatore
    public List<String> getShuffledWordsForUser(String username) {
        if (currentGame == null) return Collections.emptyList();
        return userShuffledWords.computeIfAbsent(username, u -> {
            List<String> words = new ArrayList<>(currentGame.getGameData().getAllWords());
            Collections.shuffle(words);
            return words;
        });
    }

    // Gestisce la proposta di un giocatore
    public synchronized Response submitProposal(String username, List<String> proposedWords) {
        if (currentGame == null || currentGame.isEnded()) {
            return Response.error("NOT_FOUND", "Nessuna partita in corso");
        }

        
        if (proposedWords == null || proposedWords.size() != 4) {
            Response resp = Response.error("INVALID_VALUE", "La proposta deve contenere esattamente 4 parole");
            return resp;
        }
        
        // Ottieni lo stato della partita del giocatore
        PlayerProgress progress = currentGame.getOrCreatePlayerProgress(username);
        
        if (progress.isCompleted()) {
            if (progress.isWon()) {
                return Response.error("GAME_OVER", "Hai già vinto questa partita! Attendi l'inizio della prossima.");
            } else if (progress.isLost()) {
                return Response.error("GAME_OVER", "Hai già perso questa partita (4 errori commessi)! Attendi l'inizio della prossima.");
            }
        }
        
        // Normalizzazione
        proposedWords = proposedWords.stream().map(String::trim).map(String::toUpperCase).toList();
        List<String> allGameWords = currentGame.getGameData().getAllWords().stream().map(String::toUpperCase).toList();
        // Debug
        System.out.println("Ricevuta proposta da " + username + ": " + proposedWords);
        
        // Controlla se le parole sono già in un gruppo "trovato" e se le parole sono nella partita
        for (String w : proposedWords) {
            if (!allGameWords.contains(w.toUpperCase())) {
                Response resp = Response.error("INVALID_VALUE", "La proposta contiene parole non presenti nella partita corrente: " + w);
                return resp;
            }
        }

        // Controlla se ci sono ripetizioni
        if (proposedWords.size() != proposedWords.stream().distinct().count()) {
            Response resp = Response.error("INVALID_VALUE", "La proposta contiene parole ripetute");
            return resp;
        }
        

        // Controlla se le parole appartengono a un gruppo già trovato
        for (Group guessed : progress.getGuessedGroups()) {
            for (String w : proposedWords) {
                if (guessed.getWords().stream().anyMatch(gw -> gw.equalsIgnoreCase(w))) {
                    Response resp = Response.error("INVALID_VALUE", "La proposta contiene parole appartenenti a un gruppo già risolto: " + w);
                    return resp;
                }
            }
        }

        // Calcola le parole rimanenti per questo giocatore
        List<String> userWords = getShuffledWordsForUser(username);
        List<String> remainingWords = new ArrayList<>(userWords);
        for (Group g : progress.getGuessedGroups()) {
            for (String gw : g.getWords()) {
                remainingWords.removeIf(w -> w.equalsIgnoreCase(gw));
            }
        }

        // Controlla se c'è un "match" con i gruppi della partita
        Group matched = currentGame.getGameData().findMatchingGroup(proposedWords);
        Response resp;
        if (matched != null) {
            progress.addCorrectGroup(matched);
            resp = Response.ok("OK","Gruppo corretto trovato!");
            resp.setCorrect(true);
            resp.setMatchedGroup(matched);

            // Ricalcola le parole rimanenti dopo aver aggiunto il nuovo gruppo trovato
            for (String gw : matched.getWords()) {
                remainingWords.removeIf(w -> w.equalsIgnoreCase(gw));
                // Se sono rimaste 4 parole, l'ultimo gruppo si ha per esclusione
                // Quindi la partita è vinta
                if (remainingWords.size() == 4) {
                    // Aggiungi manualmente l'ultimo gruppo
                    progress.addCorrectGroup(currentGame.getGameData().findMatchingGroup(remainingWords));
                    resp.setMessage("Congratulazioni! Hai completato tutti i gruppi e vinto la partita!");
                    resp.setWon(true);
                }
            }



        } else {
            progress.addMistake();
            resp = Response.ok("OK","Proposta non corretta");
            resp.setCorrect(false);

            if (progress.isLost()) {
                userManager.recordGameOutcome(username, false, true, false,
                        progress.getMistakes(), progress.getScore());
                resp.setMessage("Hai raggiunto 4 errori: partita persa!");
            }
        }

        // Utilizzati dal client per capire se la partita è vinta o persa
        resp.setMistakes(progress.getMistakes());
        resp.setWon(progress.isWon());
        return resp;
    }

    public void stop() {
        if (timerExecutor != null) {
            timerExecutor.shutdownNow();
        }
    }
}
