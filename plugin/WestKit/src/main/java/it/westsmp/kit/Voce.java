package it.westsmp.kit;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Una riga di un kit: "MATERIALE[:quantità] [incantesimo:livello ...]". */
record Voce(String materiale, int quantita, Map<String, Integer> incantesimi) {

    /** null se la riga è scritta male. */
    static Voce leggi(String riga) {
        if (riga == null || riga.isBlank()) {
            return null;
        }
        String[] parti = riga.trim().split("\\s+");
        String[] primo = parti[0].split(":");
        if (primo.length > 2 || !primo[0].matches("[A-Za-z0-9_]+")) {
            return null;
        }
        int quantita = primo.length == 2 ? numero(primo[1]) : 1;
        if (quantita < 1 || quantita > 2304) {
            return null;
        }
        Map<String, Integer> incantesimi = new LinkedHashMap<>();
        for (int i = 1; i < parti.length; i++) {
            String[] v = parti[i].split(":");
            int livello = v.length == 2 ? numero(v[1]) : -1;
            if (livello < 1 || livello > 255 || !v[0].matches("[a-z_]+")) {
                return null;
            }
            incantesimi.put(v[0], livello);
        }
        return new Voce(primo[0].toUpperCase(Locale.ROOT), quantita, incantesimi);
    }

    private static int numero(String testo) {
        try {
            return Integer.parseInt(testo);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Quanti posti dell'inventario occupa. */
    int posti(int massimoPerPila) {
        return (quantita + massimoPerPila - 1) / massimoPerPila;
    }

    /** Millisecondi che mancano prima di poter riprendere un kit (0 = si può). */
    static long attesa(long ultimoRitiro, int ogniOre, long adesso) {
        return Math.max(0, ultimoRitiro + ogniOre * 3_600_000L - adesso);
    }
}
