package connections.protocol;

import java.util.List;
import java.util.Map;

import connections.model.Group;

/**
 * Modello di risposta JSON che il Server invia al Client.
 * Ogni risposta ha "success","code" e "message".
 * Campi ulteriori si aggiungono con i metodi "setter".
 */
public class Response {
    private boolean success;
    private String code;
    private String message;

    // Informazioni della partita
    private Integer gameId;
    private Integer remainingTime;
    private Boolean ended;

    // Invio di proposta
    private List<String> words;
    private List<Group> guessedGroups;
    private List<Group> allGroups; 
    private Group matchedGroup;
    private Boolean correct;
    private Boolean won;

    // Punteggio e errori
    private Integer mistakes;
    private Integer score;

    // Statistiche e classifica
    private Map<String, Object> playerStatistics;
    private Map<String, Object> gameStatistics;
    private List<LeaderboardEntry> leaderboard;

    public Response(boolean success, String code, String message) {
        this.success = success;
        this.code = code;
        this.message = message;
    }

    public static Response ok(String code, String message) {
        return new Response(true, code, message);
    }

    public static Response error(String code, String message) {
        return new Response(false, code, message);
    }

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Integer getGameId() { return gameId; }
    public void setGameId(Integer gameId) { this.gameId = gameId; }

    public Integer getRemainingTime() { return remainingTime; }
    public void setRemainingTime(Integer remainingTime) { this.remainingTime = remainingTime; }

    public Boolean getEnded() { return ended; }
    public void setEnded(Boolean ended) { this.ended = ended; }

    public List<String> getWords() { return words; }
    public void setWords(List<String> words) { this.words = words; }

    public List<Group> getGuessedGroups() { return guessedGroups; }
    public void setGuessedGroups(List<Group> guessedGroups) { this.guessedGroups = guessedGroups; }

    public List<Group> getAllGroups() { return allGroups; }
    public void setAllGroups(List<Group> allGroups) { this.allGroups = allGroups; }

    public Group getMatchedGroup() { return matchedGroup; }
    public void setMatchedGroup(Group matchedGroup) { this.matchedGroup = matchedGroup; }

    public Boolean isCorrect() { return correct; }
    public void setCorrect(Boolean correct) { this.correct = correct; }

    public Boolean isWon() { return won; }
    public void setWon(Boolean won) { this.won = won; }

    public Integer getMistakes() { return mistakes; }
    public void setMistakes(Integer mistakes) { this.mistakes = mistakes; }

    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }

    public Map<String, Object> getPlayerStatistics() { return playerStatistics; }
    public void setPlayerStatistics(Map<String, Object> playerStatistics) { this.playerStatistics = playerStatistics; }

    public Map<String, Object> getGameStatistics() { return gameStatistics; }
    public void setGameStatistics(Map<String, Object> gameStatistics) { this.gameStatistics = gameStatistics; }

    public List<LeaderboardEntry> getLeaderboard() { return leaderboard; }
    public void setLeaderboard(List<LeaderboardEntry> leaderboard) { this.leaderboard = leaderboard; }

    // Rappresenta un utente e le sue statistiche
    public static class LeaderboardEntry {
        private String username;
        private int rank;
        private int totalScore;
        private int gamesWon;
        private int gamesCompleted;

        public LeaderboardEntry(String username, int rank, int totalScore, int gamesWon, int gamesCompleted) {
            this.username = username;
            this.rank = rank;
            this.totalScore = totalScore;
            this.gamesWon = gamesWon;
            this.gamesCompleted = gamesCompleted;
        }

        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }

        public int getRank() { return rank; }
        public void setRank(int rank) { this.rank = rank; }

        public int getTotalScore() { return totalScore; }
        public void setTotalScore(int totalScore) { this.totalScore = totalScore; }

        public int getGamesWon() { return gamesWon; }
        public void setGamesWon(int gamesWon) { this.gamesWon = gamesWon; }

        public int getGamesCompleted() { return gamesCompleted; }
        public void setGamesCompleted(int gamesCompleted) { this.gamesCompleted = gamesCompleted; }
    }
}
