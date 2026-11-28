package it.westsmp.common;

import java.util.Locale;

/** Lettura e scrittura di cifre, soldi e durate. */
public final class Cifre {

    private Cifre() {
    }

    public static String soldi(double valore) {
        if (valore == Math.rint(valore)) {
            return String.format(Locale.ITALY, "%,.0f$", valore);
        }
        return String.format(Locale.ITALY, "%,.2f$", valore);
    }

    /** "150", "2k", "1,5m". Restituisce -1 se non è una cifra valida e positiva. */
    public static double leggi(String testo) {
        if (testo == null) {
            return -1;
        }
        String s = testo.trim().toLowerCase(Locale.ROOT).replace(',', '.');
        double per = 1;
        if (s.endsWith("k")) {
            per = 1_000;
        } else if (s.endsWith("m")) {
            per = 1_000_000;
        }
        if (per != 1) {
            s = s.substring(0, s.length() - 1);
        }
        // niente notazioni strane come "1e9", "NaN" o "Infinity"
        if (!s.matches("\\d{1,12}(\\.\\d{1,2})?")) {
            return -1;
        }
        double valore = Math.round(Double.parseDouble(s) * per * 100) / 100.0;
        return valore > 0 ? valore : -1;
    }

    public static int intero(String testo, int altrimenti) {
        try {
            return Integer.parseInt(testo.trim());
        } catch (NumberFormatException e) {
            return altrimenti;
        }
    }

    /** Millisecondi diventano "2g 3h", "3h 5m", "5m 10s" oppure "10s". */
    public static String durata(long millisecondi) {
        long s = Math.max(0, (millisecondi + 999) / 1000);
        if (s >= 86400) {
            return s / 86400 + "g " + s % 86400 / 3600 + "h";
        }
        if (s >= 3600) {
            return s / 3600 + "h " + s % 3600 / 60 + "m";
        }
        if (s >= 60) {
            return s / 60 + "m " + s % 60 + "s";
        }
        return s + "s";
    }

    /** "DIAMOND_ORE" diventa "Diamond ore". */
    public static String nome(String costante) {
        String s = costante.toLowerCase(Locale.ROOT).replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
