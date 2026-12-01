package connections.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Rappresentazione delle statistiche di un giocatore.
 * I metodi sono sincronizzati per assicurare la thread safety:
 * Altrimenti potrebbero essere lette statistiche parzialmente aggiornate.
 */
public class PlayerStats {
    private int gamesCompleted;
    private int gamesWon;
    private int gamesLost;
    private int gamesUnfinished;
    private int currentStreak;
    private int maxStreak;
    private int perfectGames;
    private int totalScore;

    // Istogramma: ("0", "1", "2", "3", "4", "timeout") -> Numero
    private Map<String, Integer> mistakeHistogram;

    public PlayerStats() {
        this.gamesCompleted = 0;
        this.gamesWon = 0;
        this.gamesLost = 0;
        this.gamesUnfinished = 0;
        this.currentStreak = 0;
        this.maxStreak = 0;
        this.perfectGames = 0;
        this.totalScore = 0;
        this.mistakeHistogram = new HashMap<>();
        this.mistakeHistogram.put("0", 0);
        this.mistakeHistogram.put("1", 0);
        this.mistakeHistogram.put("2", 0);
        this.mistakeHistogram.put("3", 0);
        this.mistakeHistogram.put("4", 0);
        this.mistakeHistogram.put("timeout", 0);
    }

    // Aggiornamento delle statistiche alla fine di una partita.
    public synchronized void recordGameOutcome(boolean won, boolean lost, boolean timeout, int mistakes,
            int gameScore) {
        this.gamesCompleted++;
        this.totalScore += gameScore;

        if (won) {
            this.gamesWon++;
            this.currentStreak++;
            if (this.currentStreak > this.maxStreak) {
                this.maxStreak = this.currentStreak;
            }
            if (mistakes == 0) {
                this.perfectGames++;
            }
            String key = String.valueOf(mistakes);
            this.mistakeHistogram.put(key, this.mistakeHistogram.getOrDefault(key, 0) + 1);
        } else if (lost) {
            this.gamesLost++;
            this.currentStreak = 0;
            this.mistakeHistogram.put("4", this.mistakeHistogram.getOrDefault("4", 0) + 1);
        } else {
            this.gamesUnfinished++;
            this.currentStreak = 0;
            this.mistakeHistogram.put("timeout", this.mistakeHistogram.getOrDefault("timeout", 0) + 1);
        }
    }

    public synchronized int getGamesCompleted() {
        return gamesCompleted;
    }

    public synchronized int getGamesWon() {
        return gamesWon;
    }

    public synchronized int getGamesLost() {
        return gamesLost;
    }

    public synchronized int getGamesUnfinished() {
        return gamesUnfinished;
    }

    public synchronized int getCurrentStreak() {
        return currentStreak;
    }

    public synchronized int getMaxStreak() {
        return maxStreak;
    }

    public synchronized int getPerfectGames() {
        return perfectGames;
    }

    public synchronized int getTotalScore() {
        return totalScore;
    }

    public synchronized Map<String, Integer> getMistakeHistogram() {
        return new HashMap<>(mistakeHistogram);
    }

    public synchronized double getWinRatePercentage() {
        if (gamesCompleted == 0)
            return 0.0;
        return (gamesWon * 100.0) / gamesCompleted;
    }

    public synchronized double getLossRatePercentage() {
        if (gamesCompleted == 0)
            return 0.0;
        return (gamesLost * 100.0) / gamesCompleted;
    }
}
