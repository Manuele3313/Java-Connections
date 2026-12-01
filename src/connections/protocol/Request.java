package connections.protocol;

import java.util.List;

/**
 * Modello di richiesta JSON standard inviato dal Client al Server.
 */
public class Request {
    private String operation;
    
    // Per register
    private String username;
    private String psw;

    // Per updateCredentials
    private String oldUsername;
    private String newUsername;
    private String oldPsw;
    private String newPsw;

    // Per porta notifica UDP al login
    private Integer udpPort;

    // Per submitProposal
    private List<String> words;

    // Per requestGameInfo / requestGameStats
    // Se è null o -1, viene restituita la partita corrente
    private Integer gameId;

    // Per requestLeaderboard
    private String playerName; 
    private Integer topPlayers; 

    public String getOperation() { return operation; }
    public void setOperation(String operation) { this.operation = operation; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPsw() { return psw; }
    public void setPsw(String psw) { this.psw = psw; }

    public String getOldUsername() { return oldUsername; }
    public void setOldUsername(String oldUsername) { this.oldUsername = oldUsername; }

    public String getNewUsername() { return newUsername; }
    public void setNewUsername(String newUsername) { this.newUsername = newUsername; }

    public String getOldPsw() { return oldPsw; }
    public void setOldPsw(String oldPsw) { this.oldPsw = oldPsw; }

    public String getNewPsw() { return newPsw; }
    public void setNewPsw(String newPsw) { this.newPsw = newPsw; }

    public Integer getUdpPort() { return udpPort; }
    public void setUdpPort(Integer udpPort) { this.udpPort = udpPort; }

    public List<String> getWords() { return words; }
    public void setWords(List<String> words) { this.words = words; }

    public Integer getGameId() { return gameId; }
    public void setGameId(Integer gameId) { this.gameId = gameId; }

    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }

    public Integer getTopPlayers() { return topPlayers; }
    public void setTopPlayers(Integer topPlayers) { this.topPlayers = topPlayers; }
}
