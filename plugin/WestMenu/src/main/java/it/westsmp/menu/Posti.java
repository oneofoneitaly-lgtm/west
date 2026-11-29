package it.westsmp.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Quante case spettano a un giocatore, con le stesse regole di Essentials. */
final class Posti {

    static final int ILLIMITATE = Integer.MAX_VALUE;
    private static final String PERMESSO = "essentials.sethome.multiple";

    /** Una voce di "sethome-multiple": il gruppo e quante case dà. */
    record Gradino(String gruppo, int quante) {
    }

    private Posti() {
    }

    /** I gradini dal più basso al più alto. */
    static List<Gradino> gradini(Map<String, Integer> multiple) {
        List<Gradino> lista = new ArrayList<>();
        multiple.forEach((gruppo, quante) -> {
            if (quante > 0) {
                lista.add(new Gradino(gruppo, quante));
            }
        });
        lista.sort(Comparator.comparingInt(Gradino::quante).thenComparing(Gradino::gruppo));
        return lista;
    }

    static int limite(List<Gradino> gradini, Predicate<String> permesso) {
        if (permesso.test(PERMESSO + ".unlimited")) {
            return ILLIMITATE;
        }
        int limite = 1;
        if (permesso.test(PERMESSO)) {
            limite = 3;
            for (Gradino g : gradini) {
                if (g.gruppo().equals("default")) {
                    limite = g.quante();
                }
            }
        }
        for (Gradino g : gradini) {
            if (g.quante() > limite && permesso.test(PERMESSO + "." + g.gruppo())) {
                limite = g.quante();
            }
        }
        return limite;
    }

    /** Il primo gradino che comprende la casa numero n (da 1), oppure null se nessuno ci arriva. */
    static Gradino per(List<Gradino> gradini, int numero) {
        for (Gradino g : gradini) {
            if (g.quante() >= numero) {
                return g;
            }
        }
        return null;
    }

    /** Quante caselle mostrare nel menu: tutte quelle dei gradini e tutte le case salvate. */
    static int caselle(List<Gradino> gradini, int limite, int salvate) {
        int n = gradini.isEmpty() ? 1 : gradini.get(gradini.size() - 1).quante();
        n = Math.max(n, salvate);
        // chi non ha limiti ha sempre almeno una casella libera
        return Math.max(n, limite == ILLIMITATE ? salvate + 1 : limite);
    }

    /** Il primo nome libero fra "casa", "casa2", "casa3"... */
    static String nomeNuovo(List<String> salvate) {
        for (int i = 1; ; i++) {
            String nome = i == 1 ? "casa" : "casa" + i;
            if (salvate.stream().noneMatch(nome::equalsIgnoreCase)) {
                return nome;
            }
        }
    }
}
