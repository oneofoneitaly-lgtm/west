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

    /** Numero corto per le scritte sotto il nome: 950, 1.2k, 6M. Non arrotonda mai per eccesso. */
    static String corto(double valore) {
        String[] unita = {"", "k", "M", "B", "T"};
        double v = Math.max(0, valore);
        int i = 0;
        while (v >= 1000 && i < unita.length - 1) {
            v /= 1000;
            i++;
        }
        long decimi = (long) Math.floor(v * 10 + 1e-6);
        if (i == 0 || v >= 100 || decimi % 10 == 0) {
            return (long) Math.floor(v + 1e-6) + unita[i];
        }
        return decimi / 10 + "." + decimi % 10 + unita[i];
    }

    /** La vita in cuori: 18.6 punti diventano "9.3". Chi è vivo non scende mai a "0". */
    static String vita(double punti) {
        long decimi = Math.max(punti > 0 ? 1 : 0, Math.round(punti * 5));
        return decimi % 10 == 0 ? String.valueOf(decimi / 10) : decimi / 10 + "." + decimi % 10;
    }

    /** Tempo di gioco in breve: "25m", "12h", "1.2k". */
    static String ore(long tick) {
        long minuti = tick / 20 / 60;
        if (minuti < 60) {
            return minuti + "m";
        }
        long ore = minuti / 60;
        return ore < 1000 ? ore + "h" : corto(ore);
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
