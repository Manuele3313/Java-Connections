package connections.server;

import com.google.gson.Gson;
import connections.model.GameState;
import connections.model.GameState.PlayerProgress;
import connections.model.Group;
import connections.protocol.Request;
import connections.protocol.Response;

import java.net.InetAddress;
import java.nio.channels.SocketChannel;
import java.util.*;

/**
 * Esegue una singola richiesta JSON del Client.
 * Viene inserito nella thread pool del Server.
 * Si crea un ClientHandlerTask per ogni richiesta.
 */
public class ClientHandlerTask implements Runnable {
    private final String requestJson;
    private final SocketChannel channel;
    private final InetAddress clientAddress;
    private final UserManager userManager;
    private final GameManager gameManager;
    private final UdpNotifier udpNotifier;
    private final SessionRegistry sessionRegistry;
    private final Gson gson = new Gson();

    public ClientHandlerTask(String requestJson, SocketChannel channel, InetAddress clientAddress,
                             UserManager userManager, GameManager gameManager, UdpNotifier udpNotifier,
                             SessionRegistry sessionRegistry) {
        this.requestJson = requestJson;
        this.channel = channel;
        this.clientAddress = clientAddress;
        this.userManager = userManager;
        this.gameManager = gameManager;
        this.udpNotifier = udpNotifier;
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public void run() {
        Response response;
        try {
            // Deserializza la richiesta
            Request request = gson.fromJson(requestJson, Request.class);
            if (request == null || request.getOperation() == null) {
                response = Response.error("INVALID_REQUEST", "Payload JSON non valido o campo 'operation' mancante.");
            } else {
                response = processRequest(request);
            }
        } catch (Exception e) {
            response = Response.error("ERROR", "Errore interno del server: " + e.getMessage());
        }

        sendResponse(response);
    }

    // Sceglie l'operazione corretta in base al campo "operation" di Request
    private Response processRequest(Request req) {
        String op = req.getOperation();
        String activeUser = sessionRegistry.getUser(channel);

        switch (op) {
            case "register":
                return handleRegister(req);
            case "updateCredentials":
                return handleUpdateCredentials(req);
            case "login":
                return handleLogin(req);
            case "logout":
                return handleLogout(activeUser);
            case "submitProposal":
                if (activeUser == null) return Response.error("AUTH_REQUIRED", "Non autorizzato. Effettuare prima il login.");
                // Viene gestita da gameManager perché si occupa della partita in corso
                return gameManager.submitProposal(activeUser, req.getWords());
            case "requestGameInfo":
                if (activeUser == null) return Response.error("AUTH_REQUIRED", "Non autorizzato. Effettuare prima il login.");
                return handleRequestGameInfo(activeUser, req.getGameId());
            case "requestGameStats":
                if (activeUser == null) return Response.error("AUTH_REQUIRED", "Non autorizzato. Effettuare prima il login.");
                return handleRequestGameStats(req.getGameId());
            case "requestLeaderboard":
                if (activeUser == null) return Response.error("AUTH_REQUIRED", "Non autorizzato. Effettuare prima il login.");
                return handleRequestLeaderboard(req);
            case "requestPlayerStats":
                if (activeUser == null) return Response.error("AUTH_REQUIRED", "Non autorizzato. Effettuare prima il login.");
                return handleRequestPlayerStats(activeUser);
            default:
                return Response.error("INVALID_REQUEST", "Operazione sconosciuta: " + op);
        }
    }

    private Response handleRegister(Request req) {
        UserManager.StatusCode code = userManager.register(req.getUsername(), req.getPsw());
        switch (code) {
            case OK_CREATED:
                return Response.ok("OK_CREATED","Registrazione completata con successo per l'utente: " + req.getUsername());
            case USERNAME_ALREADY_EXISTS:
                return Response.error("USER_ALREADY_EXISTS", "Registrazione fallita. Username già esistente.");
            case INVALID_VALUE:
                return Response.error("INVALID_VALUE", "Registrazione fallita. Username o password non validi.");
            default:
                // Errore generico
                return Response.error("ERROR", "Registrazione fallita.");
        }
    }

    private Response handleUpdateCredentials(Request req) {
        UserManager.StatusCode result = userManager.updateCredentials(
                req.getOldUsername(), req.getOldPsw(), req.getNewUsername(), req.getNewPsw()
        );
        switch (result) {
            case OK_UPDATED:
                if (req.getNewUsername() != null && !req.getNewUsername().trim().isEmpty()) {
                    sessionRegistry.login(channel, req.getNewUsername().trim());
                }
                return Response.ok("OK_UPDATED","Credenziali aggiornate con successo.");
            case USERNAME_NOT_FOUND:
                return Response.error("USERNAME_NOT_FOUND", "L'username " + req.getNewUsername() + " non è registrato.");
            case WRONG_PASSWORD:
                return Response.error("WRONG_PASSWORD", "Password attuale errata.");
            case USERNAME_ALREADY_EXISTS:
                return Response.error("USERNAME_ALREADY_EXISTS", "Il nuovo username è già registrato.");
            case INVALID_VALUE:
            default:
                return Response.error("INVALID_VALUE", "Richiesta non valida. Verificare i parametri inseriti.");
        }
    }

    private Response handleLogin(Request req) {
        String username = req.getUsername();
        if(username == null ||  req.getPsw() == null){
            return Response.error("INVALID_VALUE", "Login fallito. Username o password non validi");
        }

        UserManager.StatusCode code = userManager.authenticate(username, req.getPsw());
        switch (code) {
            // Se code==OK prosegui, altrimenti restituisci codice di errore
            case OK:
                break; 
            case USERNAME_NOT_FOUND:
                return Response.error("USERNAME_NOT_FOUND", "Login fallito. Username non trovato.");
            case WRONG_PASSWORD:
                return Response.error("WRONG_PASSWORD", "Login fallito. Password errata.");
            case INVALID_VALUE:
            default:
                return Response.error("INVALID_VALUE", "Login fallito. Username o password non validi.");
        }

        if (sessionRegistry.isUserLoggedIn(username)) {
            return Response.error("ALREADY_LOGGED_IN", "Login fallito. Utente già autenticato su un altro client.");
        }

        if (sessionRegistry.hasSession(channel)) {
            return Response.error("ALREADY_LOGGED_IN", "Un altro account è già autenticato su questo client. Effettua prima il logout.");
        }

        // Registra l'endpoint UDP del client
        if (req.getUdpPort() != null && req.getUdpPort() > 0) {
            udpNotifier.registerClientEndpoint(username, clientAddress, req.getUdpPort());
        }
        
        sessionRegistry.login(channel, username);
        GameState currentGame = gameManager.getCurrentGame();
        Response resp = Response.ok("OK","Login effettuato con successo. Benvenuto " + username + "!");
        
        // Invia informazioni sulla partita corrente se il login è andato a buon fine
        if (currentGame != null) {
            resp.setGameId(currentGame.getGameId());
            resp.setRemainingTime(currentGame.getRemainingSeconds());

            // Se l'utente ha effettuato il login, diventa partecipante della partita
            PlayerProgress progress = currentGame.getOrCreatePlayerProgress(username);
            List<String> words = gameManager.getShuffledWordsForUser(username);
            List<String> remainingWords = new ArrayList<>(words);
            // Non dovrebbe mai essere null, dato che si crea se non c'è
            if (progress != null) {
                resp.setGuessedGroups(progress.getGuessedGroups());
                resp.setMistakes(progress.getMistakes());
                resp.setScore(progress.getScore());
                for (Group g : progress.getGuessedGroups()) {
                    for (String gw : g.getWords()) {
                        remainingWords.removeIf(w -> w.equalsIgnoreCase(gw));
                    }
                }
            } else {
                resp.setGuessedGroups(Collections.emptyList());
                resp.setMistakes(0);
                resp.setScore(0);
            }
            resp.setWords(remainingWords);
        }
        return resp;
    }

    private Response handleLogout(String activeUser) {
        if (activeUser == null) {
            return Response.error("AUTH_REQUIRED", "Utente non autenticato.");
        }

        // Rimuovi endpoint UPD la sessione dell'utente
        sessionRegistry.logout(channel);
        udpNotifier.unregisterClientEndpoint(activeUser);
        return Response.ok("OK","Logout effettuato con successo per l'utente: " + activeUser);
    }

    private Response handleRequestGameInfo(String activeUser, Integer targetGameId) {
        GameState game;
        if (targetGameId == null || targetGameId == -1) {
            // Si restituisce la partita attuale
            game = gameManager.getCurrentGame();
        } else {
            game = gameManager.getGameById(targetGameId);
        }

        if (game == null) {
            return Response.error("NOT_FOUND", "La partita " + targetGameId + " non è ancora stata giocata.");
        }

        Response resp = Response.ok("OK","Informazioni sulla partita #" + game.getGameId() + " recuperate con successo");
        resp.setGameId(game.getGameId());
        resp.setRemainingTime(game.getRemainingSeconds());
        resp.setEnded(game.isEnded());

        // Inserisci la soluzione se la partita è finita
        if (game.isEnded()) {
            resp.setAllGroups(game.getGameData().getGroups());
        }

        PlayerProgress progress = game.getPlayerProgress(activeUser);
        if (progress != null) {
            resp.setGuessedGroups(progress.getGuessedGroups());
            resp.setMistakes(progress.getMistakes());
            resp.setScore(progress.getScore());
        } else {
            resp.setGuessedGroups(Collections.emptyList());
            resp.setMistakes(0);
            resp.setScore(0);
        }

        List<String> words;
        if (game == gameManager.getCurrentGame()) {
            words = gameManager.getShuffledWordsForUser(activeUser);
        } else {
            words = game.getGameData().getAllWords();
        }

        List<String> remainingWords = new ArrayList<>(words);
        if (progress != null) {
            for (Group g : progress.getGuessedGroups()) {
                for (String gw : g.getWords()) {
                    remainingWords.removeIf(w -> w.equalsIgnoreCase(gw));
                }
            }
        }
        resp.setWords(remainingWords);

        return resp;
    }

    private Response handleRequestGameStats(Integer targetGameId) {
        GameState game;
        if (targetGameId == null || targetGameId == -1) {
            game = gameManager.getCurrentGame();
        } else {
            game = gameManager.getGameById(targetGameId);
        }

        if (game == null) {
            return Response.error("NOT_FOUND", "La partita #" + targetGameId + " non è ancora stata giocata.");
        }

        Response resp = Response.ok("OK","Statistiche partita recuperate con successo");
        resp.setGameId(game.getGameId());
        resp.setEnded(game.isEnded());

        Map<String, Object> stats = new HashMap<>();
        Map<String, PlayerProgress> map = game.getPlayerProgressMap();
        int totalParticipants = map.size();
        int finishedCount = 0;
        int winCount = 0;
        int totalScoreSum = 0;

        for (PlayerProgress p : map.values()) {
            // Le partite completate sono solo quelle vinte o perse
            // Le partite non terminate non si considerano completate
            if (p.isLost()){
                finishedCount++;
            }
            if (p.isWon()){
                winCount++;  
                finishedCount++;
            } 
            
            totalScoreSum += p.getScore();
        }

        // Si inseriscono dati diversi se la partita è conclusa o no
        if (!game.isEnded()) {
            int remaining = game.getRemainingSeconds();
            resp.setRemainingTime(remaining);
            stats.put("remainingTime", remaining);
            stats.put("inProgressPlayers", totalParticipants - finishedCount);
            stats.put("finishedPlayers", finishedCount);
            stats.put("winningPlayers", winCount);
        } else {
            stats.put("totalParticipants", totalParticipants);
            stats.put("finishedPlayers", finishedCount);
            stats.put("winningPlayers", winCount);
            double avgScore = totalParticipants > 0 ? (double) totalScoreSum / totalParticipants : 0.0;
            stats.put("averageScore", avgScore);
        }

        resp.setGameStatistics(stats);
        return resp;
    }

    private Response handleRequestLeaderboard(Request req) {
        if (req.getPlayerName() != null && !req.getPlayerName().trim().isEmpty()) {
            // Richiesta di un utente specifico in classifica
            Response.LeaderboardEntry entry = userManager.getPlayerLeaderboardPosition(req.getPlayerName());
            if (entry == null) {
                return Response.error("NOT_FOUND", "Non esiste utente con il nome: " + req.getPlayerName());
            }
            Response resp = Response.ok("OK","Posizione in classifica recuperata con successo");
            resp.setLeaderboard(Collections.singletonList(entry));
            return resp;
        }
        List<Response.LeaderboardEntry> entries;
        if (req.getTopPlayers() != null && req.getTopPlayers() > 0){
            // È una richiesta topK
            entries = userManager.getTopKplayers(req.getTopPlayers());
            Response resp = Response.ok("OK","Classifica recuperata con successo");
            resp.setLeaderboard(entries);
            return resp;
        } else{
            // topPlayers non è specificato, restituisci la classifica globale
            entries = userManager.getGlobalLeaderboardEntries();
            Response resp = Response.ok("OK","Classifica recuperata con successo");
            resp.setLeaderboard(entries);
            return resp;
        }
    }

    private Response handleRequestPlayerStats(String activeUser) {
        Map<String, Object> playerStats = userManager.getUserStatsSnapshot(activeUser);
        if (playerStats == null) {
            // Questo non dovrebbe mai succedere
            return Response.error("NOT_FOUND", "Profilo utente non trovato.");
        }

        Response resp = Response.ok("OK","Statistiche giocatore recuperate con successo");
        resp.setPlayerStatistics(playerStats);
        return resp;
    }

    private void sendResponse(Response response) {
        try {
            String json = gson.toJson(response) + "\n";
            byte[] bytes = json.getBytes();
            java.nio.ByteBuffer buffer = java.nio.ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
        } catch (Exception e) {
            System.err.println("Errore nella scrittura della risposta sul canale del client: " + e.getMessage());
        }
    }
}
