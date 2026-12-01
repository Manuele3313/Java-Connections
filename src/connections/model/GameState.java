package connections.model;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rappresenta lo stato di una partita.
 * PlayerProgress è il "progresso" di un giocatore per la partita di GameState
 */
public class GameState {

    // Rappresenta lo stato attuale di un giocatore rispetto ad una partita
    public static class PlayerProgress {
        private String username;
        private List<Group> guessedGroups;
        private int mistakes;
        private boolean completed;
        private boolean won;
        private boolean lost;
        private int score;

        public PlayerProgress(String username) {
            this.username = username;
            this.guessedGroups = new ArrayList<>();
            this.mistakes = 0;
            this.completed = false;
            this.won = false;
            this.lost = false;
            this.score = 0;
        }

        public String getUsername() { return username; }
        // UnmodifiableList perchè deve esssere read-only. Si modifica solamente con
        // addCorrectGroup, internamente a questa classe
        public List<Group> getGuessedGroups() { return Collections.unmodifiableList(guessedGroups); }
        public int getMistakes() { return mistakes; }
        public boolean isCompleted() { return completed; }
        public boolean isWon() { return won; }
        public boolean isLost() { return lost; }
        public int getScore() { return score; }

        public void addCorrectGroup(Group group) {
            this.guessedGroups.add(group);
            recalculateScore();
            // Il quarto gruppo si ha per esclusione
            if (this.guessedGroups.size() >= 3) {
                this.won = true;
                this.completed = true;
            }
        }

        public void addMistake() {
            this.mistakes++;
            recalculateScore();
            if (this.mistakes >= 4) {
                this.lost = true;
                this.completed = true;
            }
        }

        public void recalculateScore() {
            int bonus = 0;
            int count = guessedGroups.size();
            if (count == 1)
                bonus = 6;
            else if (count == 2)
                bonus = 12;
            else if (count >= 3)
                bonus = 18;

            int penalty = mistakes * 4;
            this.score = bonus - penalty;
        }

        public void markTimeout() {
            if (!this.completed) {
                this.completed = true;
                recalculateScore();
            }
        }
    }

    private int gameId;
    private GameData gameData;
    private long startTimeMs;
    private int durationSeconds;
    private boolean ended;
    // Username -> PlayerProgress
    private Map<String, PlayerProgress> playerProgressMap;

    public GameState(int gameId, GameData gameData, int durationSeconds) {
        this.gameId = gameId;
        this.gameData = gameData;
        this.startTimeMs = System.currentTimeMillis();
        this.durationSeconds = durationSeconds;
        this.ended = false;
        this.playerProgressMap = new ConcurrentHashMap<>();
    }

    public int getGameId() {
        return gameId;
    }

    public GameData getGameData() {
        return gameData;
    }

    public long getStartTimeMs() {
        return startTimeMs;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public boolean isEnded() {
        return ended;
    }

    public void setEnded(boolean ended) {
        this.ended = ended;
    }

    public int getRemainingSeconds() {
        if (ended)
            return 0;
        long elapsed = (System.currentTimeMillis() - startTimeMs) / 1000;
        long remaining = durationSeconds - elapsed;
        return (int) Math.max(0, remaining);
    }

    public PlayerProgress getOrCreatePlayerProgress(String username) {
        return playerProgressMap.computeIfAbsent(username, PlayerProgress::new);
    }

    public PlayerProgress getPlayerProgress(String username) {
        return playerProgressMap.get(username);
    }

    public Map<String, PlayerProgress> getPlayerProgressMap() {
        return Collections.unmodifiableMap(playerProgressMap);
    }
}
