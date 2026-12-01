package connections.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rappresenta i gruppi e le parole di una partita
 */
public class GameData {
    private int gameId;
    private List<Group> groups;

    public GameData() {
        this.groups = new ArrayList<>();
    }

    public GameData(int gameId, List<Group> groups) {
        this.gameId = gameId;
        this.groups = groups != null ? new ArrayList<>(groups) : new ArrayList<>();
    }

    public int getGameId() {
        return gameId;
    }

    public void setGameId(int gameId) {
        this.gameId = gameId;
    }

    // UnmodifiableList perchè deve esssere read-only. I gruppi di una partita non
    // cambiano mai.
    public List<Group> getGroups() {
        return Collections.unmodifiableList(groups);
    }

    public void setGroups(List<Group> groups) {
        this.groups = groups != null ? new ArrayList<>(groups) : new ArrayList<>();
    }

    public List<String> getAllWords() {
        List<String> allWords = new ArrayList<>();
        if (groups != null) {
            for (Group g : groups) {
                if (g.getWords() != null) {
                    allWords.addAll(g.getWords());
                }
            }
        }
        return allWords;
    }

    // Controlla se le 4 parole inserite corrispondo ad un gruppo.
    public Group findMatchingGroup(List<String> proposedWords) {
        if (groups == null || proposedWords == null || proposedWords.size() != 4) {
            return null;
        }
        for (Group group : groups) {
            if (group.matches(proposedWords)) {
                return group;
            }
        }
        return null;
    }
}
