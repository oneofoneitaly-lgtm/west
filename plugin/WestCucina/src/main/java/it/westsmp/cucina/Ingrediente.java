package it.westsmp.cucina;

import java.util.List;
import java.util.Locale;

/** Una voce della ricetta, per esempio "COD|SALMON:3": tre pesci, dell'uno o dell'altro tipo. */
record Ingrediente(List<String> materiali, int quanti) {

    static Ingrediente leggi(String testo) {
        if (testo == null || testo.isBlank()) {
            return null;
        }
        String[] parti = testo.trim().split(":");
        int quanti = 1;
        if (parti.length > 1) {
            try {
                quanti = Integer.parseInt(parti[1].trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (quanti < 1 || parti[0].isBlank()) {
            return null;
        }
        return new Ingrediente(List.of(parti[0].trim().toUpperCase(Locale.ROOT).split("\\|")), quanti);
    }

    /**
     * Quanto togliere da ogni slot per avere gli ingredienti, oppure null se non bastano.
     *
     * @param nomi    il materiale di ogni slot (null se vuoto o non usabile)
     * @param quanti  quanti oggetti ci sono in ogni slot
     * @param ricetta le voci richieste
     */
    static int[] prelievo(String[] nomi, int[] quanti, List<Ingrediente> ricetta) {
        int[] tolti = new int[nomi.length];
        for (Ingrediente voce : ricetta) {
            int mancano = voce.quanti();
            for (int i = 0; i < nomi.length && mancano > 0; i++) {
                if (nomi[i] != null && voce.materiali().contains(nomi[i])) {
                    int n = Math.min(mancano, quanti[i] - tolti[i]);
                    tolti[i] += n;
                    mancano -= n;
                }
            }
            if (mancano > 0) {
                return null;
            }
        }
        return tolti;
    }
}
