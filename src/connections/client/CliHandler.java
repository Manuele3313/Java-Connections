package connections.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import connections.protocol.Request;
import connections.protocol.Response;

/**
 * Si occupa della formattazione e la stampa dei dati ricevuti dal server
 * e di inoltrare le operazioni richieste dal Client al server, tramite
 * sendRequest di NioClient
 */
public class CliHandler {
    private final NioClient nioClient;
    private final int udpPort;
    private String activeUsername = null;
    private final BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));

    public CliHandler(NioClient nioClient, int udpPort) {
        this.nioClient = nioClient;
        this.udpPort = udpPort;
    }

    public void startLoop() {
        printHeader();
        // Loop che si occupa di mostrare continuamente il menu di opzioni ed effettuare
        // le operazioni specificate dall'utente
        while (true) {
            try {
                if (activeUsername == null) {
                    showUnauthenticatedMenu();
                } else {
                    showAuthenticatedMenu();
                }
            } catch (IOException e) {
                System.err.println("\n❌ Connessione con il server interrotta: " + e.getMessage());
                System.err.println(
                        "Il server è stato terminato o non è più raggiungibile. Disconnessione del client in corso...");
                nioClient.disconnect();
                System.exit(1);
            } catch (Exception e) {
                System.err.println("Errore durante l'esecuzione del comando: " + e.getMessage());
            }
        }
    }

    private void printHeader() {
        System.out.println("===========================================================================");
        System.out.println("                  CONNECTIONS: COLLEGA LE PAROLE E VINCI!                  ");
        System.out.println("===========================================================================");
    }

    private void showUnauthenticatedMenu() throws IOException {
        System.out.println("\n--- MENU PRINCIPALE ---");
        System.out.println("1. Registrazione");
        System.out.println("2. Login");
        System.out.println("3. Aggiorna credenziali");
        System.out.println("4. Esci");
        System.out.print("connections> ");

        String choice = reader.readLine();
        if (choice == null)
            System.exit(0);
        choice = choice.trim();

        switch (choice) {
            case "1":
                doRegister();
                break;
            case "2":
                doLogin();
                break;
            case "3":
                doUpdateCredentials();
                break;
            case "4":
                System.out.println("Chiusura del client...");
                System.exit(0);
                break;
            default:
                System.out.println("Opzione non valida. Inserire 1, 2, 3 o 4.");
        }
    }

    private void showAuthenticatedMenu() throws IOException {
        System.out.println("\n--- MENU DI GIOCO (Utente: " + activeUsername + ") ---");
        System.out.println("1. Invia proposta");
        System.out.println("2. Visualizza stato/esito partita");
        System.out.println("3. Visualizza statistiche partita");
        System.out.println("4. Classifica");
        System.out.println("5. Visualizza statistiche personali");
        System.out.println("6. Aggiorna credenziali");
        System.out.println("7. Logout");
        System.out.println("8. Esci");
        System.out.print("connections> ");

        String choice = reader.readLine();
        if (choice == null)
            return;
        choice = choice.trim();

        switch (choice) {
            case "1":
                doSubmitProposal();
                break;
            case "2":
                doRequestGameInfo();
                break;
            case "3":
                doRequestGameStats();
                break;
            case "4":
                doRequestLeaderboard();
                break;
            case "5":
                doRequestPlayerStats();
                break;
            case "6":
                doUpdateCredentials();
                break;
            case "7":
                doLogout();
                break;
            case "8":
                doLogout();
                System.out.println("Chiusura del client...");
                System.exit(0);
                break;
            default:
                System.out.println("Opzione non valida. Selezionare un numero da 1 a 8.");
        }
    }

    private void doRegister() throws IOException {
        System.out.print("Inserisci username: \n");
        String username = reader.readLine().trim();
        System.out.print("Inserisci password: \n");
        String psw = reader.readLine().trim();
        
        if (username.isEmpty() || psw.isEmpty()) {
            System.out.println("Username o password non validi.");
            return;
        }

        Request req = new Request();
        req.setOperation("register");
        req.setUsername(username);
        req.setPsw(psw);

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);
    }

    private void doUpdateCredentials() throws IOException {
        String usernameToUpdate = activeUsername;
        if (usernameToUpdate == null) {
            System.out.print("Inserisci username attuale: \n");
            usernameToUpdate = reader.readLine().trim();
            if (usernameToUpdate == null || usernameToUpdate.isEmpty()) {
                System.out.println("Username non valido.");
                return;
            }
        }

        System.out.print("Inserisci la password attuale: \n");
        String oldPsw = reader.readLine();
        if (oldPsw == null)
            return;
        oldPsw = oldPsw.trim();

        System.out.print("Inserisci il nuovo username (premi Invio per lasciarlo invariato): \n");
        String newUsername = reader.readLine();
        newUsername = (newUsername != null) ? newUsername.trim() : "";

        System.out.print("Inserisci la nuova password (premi Invio per lasciarla invariata): \n");
        String newPsw = reader.readLine();
        newPsw = (newPsw != null) ? newPsw.trim() : "";

        Request req = new Request();
        req.setOperation("updateCredentials");
        req.setOldUsername(usernameToUpdate);
        req.setOldPsw(oldPsw);

        if (!newUsername.isEmpty())
            req.setNewUsername(newUsername);
        if (!newPsw.isEmpty())
            req.setNewPsw(newPsw);

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);

        if (resp != null && (resp.isSuccess() || "OK_UPDATED".equalsIgnoreCase(resp.getCode()))
                && !newUsername.isEmpty() && activeUsername != null) {
            this.activeUsername = newUsername;
        }
    }

    private void doLogin() throws IOException {
        System.out.print("Inserisci username: \n");
        String username = reader.readLine().trim();
        System.out.print("Inserisci password: \n");
        String psw = reader.readLine().trim();

        if (username.isEmpty() || psw.isEmpty()) {
            System.out.println("Username o password non validi.");
            return;
        }

        Request req = new Request();
        req.setOperation("login");
        req.setUsername(username);
        req.setPsw(psw);
        req.setUdpPort(udpPort);

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);

        if (resp != null && (resp.isSuccess() || "OK".equalsIgnoreCase(resp.getCode()))) {
            this.activeUsername = username;
            printGameState(resp);
        }
    }

    private void doLogout() throws IOException {
        if (this.activeUsername == null) {
            return;
        }
        Request req = new Request();
        req.setOperation("logout");
        Response resp = nioClient.sendRequest(req);
        printResponse(resp);
        if (resp != null && (resp.isSuccess() || "OK".equalsIgnoreCase(resp.getCode()))) {
            this.activeUsername = null;
        }
    }

    private void doSubmitProposal() throws IOException {
        System.out.println("Inserisci 4 parole separate da virgole:");
        String line = reader.readLine();
        if (line == null || line.trim().isEmpty()) {
            System.out.println("\nErrore: Non sono state inserite parole.");
            return;
        }

        String[] parts = line.split("[,]+");
        List<String> words = Arrays.stream(parts).filter(s -> !s.isEmpty()).toList();

        if (words.size() != 4) {
            System.out.println("\n⚠️ Errore: È necessario inserire esattamente 4 parole.");
            return;
        }

        Request req = new Request();
        req.setOperation("submitProposal");
        req.setWords(words);

        Response resp = nioClient.sendRequest(req);

        if (resp == null) {
            System.out.println("Errore: Nessuna risposta dal server.");
            return;
        }

        String code = resp.getCode();

        if ("OK".equalsIgnoreCase(code)) {
            // Se la proposta è andata "a buon fine", posso aver indovinato o posso aver sbagliato
            if (resp.isCorrect()) {
                System.out.println("\n🎉 Hai trovato il gruppo "
                        + (resp.getMatchedGroup() != null ? resp.getMatchedGroup().getTheme() : "") + "!");
                if (resp.isWon()) {
                    System.out.println("\n🏆 Congratulazioni! Hai collegato tutte le parole e hai VINTO la partita!");
                }
            } else if (!resp.isCorrect()) {
                System.out.println("\n❌ Proposta NON CORRETTA!");
                if (resp.getMistakes() != null && resp.getMistakes() >= 4) {
                    System.out.println("\n💀 Hai perso! Attendi l'inizio della prossima partita.");
                }
            }
        } else if ("INVALID_VALUE".equalsIgnoreCase(code)) {
            System.out.println("\n⚠️ Proposta NON VALIDA: " + resp.getMessage());
            System.out.println("Nessuna penalità applicata.");

        } else {
            // Se una proposta è invalida, o la partita è conclusa per il giocatore,
            // stampa il messaggio ricevuto dal server.
            printResponse(resp);
        }

    }

    private void doRequestGameInfo() throws IOException {
        System.out.print("Inserisci ID partita (-1 o premi Invio per la partita in corso): \n");
        String input = reader.readLine().trim();
        int gameId = -1;
        if (!input.isEmpty()) {
            try {
                gameId = Integer.parseInt(input);
                if (gameId < -1){
                    System.out.print("\nErrore: Un ID deve essere un numero intero positivo\n");
                    return;
                }
            } catch (NumberFormatException e) {
                System.out.print("\nErrore: Un ID deve essere un numero intero positivo\n");
                return;
            }
        }

        Request req = new Request();
        req.setOperation("requestGameInfo");
        req.setGameId(gameId);

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);
        if (resp != null && (resp.isSuccess() || "OK".equalsIgnoreCase(resp.getCode()))) {
            printGameState(resp);
        }
    }

    private void doRequestGameStats() throws IOException {
        System.out.print("Inserisci ID partita (-1 o premi Invio per la partita in corso): \n");
        String input = reader.readLine().trim();
        int gameId = -1;
        if (!input.isEmpty()) {
            try {
                gameId = Integer.parseInt(input);
                if (gameId < -1){
                    System.out.print("\nErrore: Un ID deve essere un numero intero positivo\n");
                    return;
                }
            } catch (NumberFormatException e) {
                System.out.print("\nErrore: Un ID deve essere un numero intero positivo\n");
                return;
            }
        }

        Request req = new Request();
        req.setOperation("requestGameStats");
        req.setGameId(gameId);

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);

        if (resp != null && (resp.isSuccess() || "OK".equalsIgnoreCase(resp.getCode())) && resp.getGameStatistics() != null) {
            printGameStats(resp);
        }
    }

    // Utilizzato anche da UdpNotificationListener
    public void printGameStats(Response resp) {
        Map<String, Object> d = resp.getGameStatistics();
        if (d == null) {
            System.out.println("\nErrore: Nessun dato trovato per questa partita.");
            return;
        }

        System.out.println(
                "\n--- Statistiche Partita" + (resp.getGameId() != null ? " #" + resp.getGameId() : "") + " ---");

        if (resp.getEnded() == true || d.containsKey("averageScore")) {
            // La partita è finita
            System.out.println("Giocatori che hanno partecipato alla partita: " + getIntStat(d, "totalParticipants"));
            System.out.println("Giocatori che hanno concluso la partita: " + getIntStat(d, "finishedPlayers"));
            System.out.println("Giocatori che hanno vinto la partita: " + getIntStat(d, "winningPlayers"));
            System.out.println(
                    "Punteggio medio dei partecipanti: " + String.format("%.2f", getDoubleStat(d, "averageScore")));
        } else {
            // La partita è in corso
            int remainingSeconds = 0;
            if (d.containsKey("remainingTime")) {
                remainingSeconds = getIntStat(d, "remainingTime");
            } else if (resp.getRemainingTime() != null) {
                remainingSeconds = resp.getRemainingTime();
            }

            System.out.println("Tempo rimanente: " + remainingSeconds + " secondi");
            System.out.println("Giocatori con partita in corso: " + getIntStat(d, "inProgressPlayers"));
            System.out.println("Giocatori che hanno concluso la partita: " + getIntStat(d, "finishedPlayers"));
            System.out.println("Giocatori che hanno vinto la partita: " + getIntStat(d, "winningPlayers"));

        }
    }

    private int getIntStat(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key))
            return 0;
        Object val = map.get(key);
        if (val instanceof Number number) {
            return number.intValue();
        }
        try {
            return (int) Double.parseDouble(String.valueOf(val));
        } catch (Exception e) {
            return 0;
        }
    }

    private double getDoubleStat(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key))
            return 0.0;
        Object val = map.get(key);
        if (val instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(val));
        } catch (Exception e) {
            return 0.0;
        }
    }

    private void doRequestLeaderboard() throws IOException {
        System.out.println("\nScegli che tipo di classifica visualizzare: ");
        System.out.println("1. Classifica Globale");
        System.out.println("2. Top K giocatori");
        System.out.println("3. Posizione in classifica di un giocatore");
        System.out.print("connections> ");

        String choice = reader.readLine();
        if (choice == null)
            return;
        choice = choice.trim();

        switch (choice) {
            case "1":
                doGlobalLeaderboard();
                break;
            case "2":
                doTopKLeaderboard();
                break;
            case "3":
                doPlayerPositionLeaderboard();
                break;
            default:
                System.out.println("Opzione non valida. Inserire 1, 2 o 3.");
        }
    }

    private void doGlobalLeaderboard() throws IOException {
        Request req = new Request();
        req.setOperation("requestLeaderboard");

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);

        if (resp != null && (resp.isSuccess() || "OK".equalsIgnoreCase(resp.getCode()))
                && resp.getLeaderboard() != null) {
            System.out.println("\n--- Classifica Globale ---");
            System.out.printf("%-10s %-15s %-11s %-8s %-12s%n", "Posizione", "Username", "Punteggio", "Vinte",
                    "Giocate");
            System.out.println("------------------------------------------------------------");
            for (Response.LeaderboardEntry e : resp.getLeaderboard()) {
                System.out.printf("#%-9d %-15s %-11d %-8d %-12d%n", e.getRank(), e.getUsername(), e.getTotalScore(),
                        e.getGamesWon(), e.getGamesCompleted());
            }
        }
    }

    private void doTopKLeaderboard() throws IOException {
        int k = -1;
        while (k <= 0) {
            System.out.print("Inserisci il numero di giocatori: ");
            String kStr = reader.readLine();
            if (kStr == null)
                return;
            kStr = kStr.trim();
            try {
                int parsed = Integer.parseInt(kStr);
                if (parsed > 0) {
                    k = parsed;
                } else {
                    System.out.println("Numero non valido. Inserire un numero positivo.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Valore non numerico. Inserire un numero.");
            }
        }

        Request req = new Request();
        req.setOperation("requestLeaderboard");
        req.setTopPlayers(k);

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);

        if (resp != null && (resp.isSuccess() || "OK".equalsIgnoreCase(resp.getCode()))
                && resp.getLeaderboard() != null) {
            System.out.println("\n--- Top " + k + " Giocatori ---");
            System.out.printf("%-10s %-15s %-11s %-8s %-12s%n", "Posizione", "Username", "Punteggio", "Vinte",
                    "Giocate");
            System.out.println("------------------------------------------------------------");
            for (Response.LeaderboardEntry e : resp.getLeaderboard()) {
                System.out.printf("#%-9d %-15s %-11d %-8d %-12d%n", e.getRank(), e.getUsername(), e.getTotalScore(),
                        e.getGamesWon(), e.getGamesCompleted());
            }
        }
    }

    private void doPlayerPositionLeaderboard() throws IOException {
        System.out.println("Inserisci il nome utente: ");
        String username = reader.readLine();
        if (username == null || username.trim().isEmpty()) {
            System.out.println("Nome utente non valido.");
            return;
        }
        username = username.trim();

        Request req = new Request();
        req.setOperation("requestLeaderboard");
        req.setPlayerName(username);

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);
        if (resp == null || (!resp.isSuccess() && !"OK".equalsIgnoreCase(resp.getCode()))) {
            return;
        }
        
        if (resp.getLeaderboard() != null && !resp.getLeaderboard().isEmpty()) {
            // Viene restituito solo un elemento, che rappresenta il giocatore cercato
            Response.LeaderboardEntry playerLeaderboardEntry = resp.getLeaderboard().get(0);

            System.out.printf("\n%-10s %-15s %-11s %-8s %-12s%n", "Posizione", "Username", "Punteggio", "Vinte",
                    "Giocate");
            System.out.println("------------------------------------------------------------");
            System.out.printf("#%-9d %-15s %-11d %-8d %-12d%n", playerLeaderboardEntry.getRank(), playerLeaderboardEntry.getUsername(), 
                playerLeaderboardEntry.getTotalScore(), playerLeaderboardEntry.getGamesWon(), playerLeaderboardEntry.getGamesCompleted());

        }
    }

    private void doRequestPlayerStats() throws IOException {
        Request req = new Request();
        req.setOperation("requestPlayerStats");

        Response resp = nioClient.sendRequest(req);
        printResponse(resp);

        if (resp != null && (resp.isSuccess() || "OK".equalsIgnoreCase(resp.getCode())) && resp.getPlayerStatistics() != null) {
            Map<String, Object> d = resp.getPlayerStatistics();
            System.out.println("\n--- Statistiche del giocatore \"" + d.get("username") + "\" ---");
            System.out.println("Partite giocate:           " + getIntStat(d, "gamesCompleted"));
            System.out.println("Percentuale di vittoria:   " + String.format("%.1f%%", d.get("winRatePercent")));
            System.out.println("Percentuale di sconfitta:  " + String.format("%.1f%%", d.get("lossRatePercent")));
            System.out.println("Streak attuale:            " + getIntStat(d, "currentStreak"));
            System.out.println("Streak massima:            " + getIntStat(d, "maxStreak"));
            System.out.println("Partite perfette:          " + getIntStat(d, "perfectGames"));
            System.out.println("Punteggio totale:          " + getIntStat(d, "totalScore"));
            printMistakeHistogram(d.get("mistakeHistogram"));
        }
    }

    private void printMistakeHistogram(Object histObj) {
        Map<?, ?> hist = histObj instanceof Map<?, ?> ? (Map<?, ?>) histObj : Collections.emptyMap();

        String[] keys = { "0", "1", "2", "3", "4", "t.o" };
        int[] counts = new int[keys.length];
        List<String> bars = new ArrayList<>();
        int maxBarWidth = 0;

        for (int i = 0; i < keys.length; i++) {
            counts[i] = getHistogramCount(hist, keys[i]);
            String bar = buildHistogramBar(counts[i]);
            bars.add(bar);
            maxBarWidth = Math.max(maxBarWidth, displayWidth(bar));
        }

        // StringBuilder per mostrare 🟥 solo quando necessario
        StringBuilder header = new StringBuilder();
        header.append("Istogramma degli errori: ⬜ = 1 partita");
        StringBuilder histogram = new StringBuilder();
        // Questo bool dice se è già stato inserito 🟥
        boolean squareFlag = false;

        for (int i = 0; i < keys.length; i++) {
            int count = counts[i];
            if (count > 10 && !squareFlag) {
                header.append(", 🟥 = 10 partite");
                squareFlag = true;
            }

            // Padding affinché il numero tra parentesi sia sempre nella stessa posizione
            String bar = padToWidth(bars.get(i), maxBarWidth);

            histogram.append(String.format("%-5s %s (%4d)%n", keys[i], bar, count));
        }

        System.out.println(header);
        System.out.print(histogram); 
    }

    // Restituisce la lunghezza di una barra dell'istogramma
    private static int displayWidth(String s) {
        int width = 0;
        for (int i = 0; i < s.length();) {
            int cp = s.codePointAt(i);
            // Se è 🟥 o ⬜ occupa 2 spazi
            width += (cp == 0x2B1C || cp == 0x1F7E5) ? 2 : 1;
            i += Character.charCount(cp);
        }
        return width;
    }

    // Padding
    private static String padToWidth(String s, int targetWidth) {
        return s + " ".repeat(Math.max(0, targetWidth - displayWidth(s)));
    }

    private int getHistogramCount(Map<?, ?> hist, String key) {
        // Nell'oggetto di risposta è salvato come "timeout", ma sul client
        // voglio stamparlo come "t.o" per occupare meno spazio.
        if ("t.o".equals(key)) {
            key = "timeout";
        }
        if (hist == null || !hist.containsKey(key))
            return 0;
        Object val = hist.get(key);
        if (val instanceof Number number) {
            return number.intValue();
        }
        try {
            return (int) Double.parseDouble(String.valueOf(val));
        } catch (Exception e) {
            return 0;
        }
    }

    private String buildHistogramBar(int count) {
        if (count <= 0)
            return "";
        StringBuilder sb = new StringBuilder();
        if (count > 10) {
            // I rossi valgono 10 partite, i bianchi 1
            int reds = count / 10;
            int whites = count % 10;
            for (int i = 0; i < reds; i++)
                sb.append("🟥");
            for (int i = 0; i < whites; i++)
                sb.append("⬜");
        } else {
            for (int i = 0; i < count; i++)
                sb.append("⬜");
        }
        return sb.toString();
    }

    private void printResponse(Response resp) {
        if (resp == null) {
            System.out.println("\nRicevuta risposta vuota dal server.");
            return;
        }
        boolean isSuccess = resp.isSuccess()
                || (resp.getCode() != null && "OK".equalsIgnoreCase(resp.getCode()));
        String tag = isSuccess ? "✅ " : "❌ ";
        String message = resp.getMessage();
        if (message == null || message.trim().isEmpty()) {
            // Messaggio fallback
            message = isSuccess ? "Operazione avvenuta con successo" : "Errore. Prova di nuovo";
        }
        // Mostra il codice solamente se c'è un errore
        String errorCode = !isSuccess ? "[" + resp.getCode() + "] " : "";
        System.out.println("\n" + tag + errorCode + message);
    }

    private void printGameState(Response resp) {
        if (resp.getGameId() != null) {
            System.out.println("\n===========================================================================");
            System.out.println("                              CONNECTIONS #" + resp.getGameId());
            System.out.println("===========================================================================");
        }

        if (resp.getRemainingTime() != null || resp.getRemainingTime() > 0) {
            System.out.println("⏱️  Tempo rimanente: " + resp.getRemainingTime() + " secondi");
        }

        System.out.println("\n--- 🟢 GRUPPI TROVATI ---");
        if (resp.getGuessedGroups() != null && !resp.getGuessedGroups().isEmpty()) {
            SolutionPrinter.print(resp.getGuessedGroups());
        } else {
            System.out.println("  (Nessun gruppo trovato)");
        }

        System.out.println("\n--- 🧩 PAROLE DA COLLEGARE ---");
        if (resp.getWords() != null && !resp.getWords().isEmpty()) {
            List<String> words = resp.getWords();
            for (int i = 0; i < words.size(); i++) {
                System.out.printf("[ %-14s ] ", words.get(i));
                if ((i + 1) % 4 == 0)
                    System.out.println();
            }
            if (words.size() % 4 != 0)
                System.out.println();
        } else {
            System.out.println("  ✨ Tutti i gruppi sono stati trovati!");
        }

        // Soluzione completa se la partita è terminata
        if (resp.getAllGroups() != null && !resp.getAllGroups().isEmpty()) {
            System.out.println("\n--- ⭐ SOLUZIONE DELLA PARTITA ---");
            SolutionPrinter.print(resp.getAllGroups());
        }

        // Errori e punteggio
        if (resp.getMistakes() != null && resp.getScore() != null) {
            printMistakesAndScore(resp.getMistakes(), resp.getScore());
        }
        System.out.println("===========================================================================\n");
    }

    private void printMistakesAndScore(int mistakes, int score) {
        int remaining = Math.max(0, 4 - mistakes);
        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (i < mistakes)
                dots.append("🔴 ");
            else
                dots.append("⚪ ");
        }
        System.out.println("\nErrori Rimanenti: " + dots.toString() + "(" + remaining + "/4) | Punteggio: " + score);
    }
}
