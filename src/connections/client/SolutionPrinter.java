package connections.client;

import java.util.List;

import connections.model.Group;

/**
 * Metodo unico per stampare la soluzione o i gruppi di parole passati come argomento.
 * Si basa sullo stampare le parole tra parentesi quadre in linee di 75 caratteri, ed il gruppo sopra di esse
 */
class SolutionPrinter {
    private SolutionPrinter() {}

    private static final int LINE_WIDTH = 75;

    static void print(List<Group> groups) {
        for (Group group : groups) {
            List<String> words = group.getWords();
            String theme = group.getTheme();
            int n = words.size();

            StringBuilder sb = new StringBuilder();

            int overhead = (n > 0) ? (n * 4 + (n - 1)) : 0;
            int contentWidth = (n > 0) ? (LINE_WIDTH - overhead) / n : 0;

            for (int i = 0; i < n; i++) {
                if (i > 0){
                    // Spazio per separare le parole tra loro 
                    sb.append(' ');
                } 
                
                sb.append("[ ");
                String word = words.get(i);
                sb.append(word);
                
                // Aggiungi padding dentro le parentesi quadre per renderle tutte di lunghezza uguale
                int padding = Math.max(0, contentWidth - word.length());
                for (int j = 0; j < padding; j++) {
                    sb.append(' ');
                }
                
                sb.append(" ]");
            }

            System.out.println(center(theme, LINE_WIDTH));
            System.out.println(sb.toString());
        }
    }

    // Trova il punto affinchè il testo sia centrato nella linea 
    private static String center(String text, int width) {
        // La divisione tra interi approssima per difetto
        int padding = Math.max(0, (width - text.length()) / 2);
        return " ".repeat(padding) + text;
    }
}