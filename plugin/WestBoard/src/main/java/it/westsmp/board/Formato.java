package it.westsmp.board;

import java.util.Locale;

final class Formato {

    private Formato() {
    }

    static String soldi(double valore) {
        double assoluto = Math.abs(valore);
        if (assoluto >= 1_000_000_000) {
            return String.format(Locale.ITALY, "%.1fmld$", valore / 1_000_000_000);
        }
        if (assoluto >= 1_000_000) {
            return String.format(Locale.ITALY, "%.1fmln$", valore / 1_000_000);
        }
        if (assoluto >= 10_000) {
            return String.format(Locale.ITALY, "%.1fk$", valore / 1_000);
        }
        return String.format(Locale.ITALY, "%.0f$", Math.floor(valore));
    }

    /** Nome squadra: peso alto = viene prima in ordine alfabetico. */
    static String squadra(int peso, String giocatore) {
        return String.format(Locale.ROOT, "%04d_%s", 9999 - Math.max(0, Math.min(9999, peso)), giocatore);
    }

    /** I tick giocati diventano "3g 4h", "4h 12m" oppure "12m". */
    static String tempo(long tick) {
        long minuti = tick / 20 / 60;
        long ore = minuti / 60;
        long giorni = ore / 24;
        if (giorni > 0) {
            return giorni + "g " + (ore % 24) + "h";
        }
        if (ore > 0) {
            return ore + "h " + (minuti % 60) + "m";
        }
        return minuti + "m";
    }
}
