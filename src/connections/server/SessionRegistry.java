package connections.server;

import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro degli utenti logged-in (o delle sessioni degli utenti).
 * È utilizzato da NioServer,GameManager e ClientHandlerTask per
 * ottenere informazioni sugli utenti logged-in in modo consistente e sicuro.
 */
public class SessionRegistry {
    private final Map<SocketChannel, String> loggedInSessions = new ConcurrentHashMap<>();

    public String getUser(SocketChannel channel) {
        return loggedInSessions.get(channel);
    }

    public void login(SocketChannel channel, String username) {
        loggedInSessions.put(channel, username);
    }

    public String logout(SocketChannel channel) {
        return loggedInSessions.remove(channel);
    }

    public boolean isUserLoggedIn(String username) {
        return loggedInSessions.containsValue(username);
    }

    public boolean hasSession(SocketChannel channel) {
        return loggedInSessions.containsKey(channel);
    }

    public List<String> getLoggedInUsers() {
        return new ArrayList<>(loggedInSessions.values());
    }

    public void clear() {
        loggedInSessions.clear();
    }
}
