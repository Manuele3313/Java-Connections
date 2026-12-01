package connections.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Rappresenta un gruppo di 4 parole ed il rispettivo tema.
 */
public class Group {
    private String theme;
    private List<String> words;

    public Group() {
        this.words = new ArrayList<>();
    }

    public Group(String theme, List<String> words) {
        this.theme = theme;
        this.words = words != null ? new ArrayList<>(words) : new ArrayList<>();
    }

    public String getTheme() {
        return theme;
    }

    public List<String> getWords() {
        return Collections.unmodifiableList(words);
    }

    // Controlla se le parole inserite corrispondono al gruppo
    public boolean matches(List<String> submittedWords) {
        if (submittedWords == null || submittedWords.size() != 4 || words == null || words.size() != 4) {
            return false;
        }
        // Normalizzazione
        List<String> target = words.stream().map(String::toUpperCase).sorted().toList();
        List<String> candidate = submittedWords.stream().map(String::trim).map(String::toUpperCase).sorted().toList();
        return target.equals(candidate);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Group group)) return false;
        return Objects.equals(theme, group.theme) && Objects.equals(words, group.words);
    }

    @Override
    public int hashCode() {
        return Objects.hash(theme, words);
    }
}
