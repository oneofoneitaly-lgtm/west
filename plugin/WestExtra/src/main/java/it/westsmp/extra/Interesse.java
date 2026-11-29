package it.westsmp.extra;

/** I conti della banca, senza Bukkit per poterli provare. */
final class Interesse {

    private Interesse() {
    }

    /**
     * Il saldo dopo "giorni" giorni di interessi. Ogni giorno rende "percento" per cento
     * della parte di saldo fino a "tetto"; contano al massimo "massimoGiorni" giorni.
     */
    static double maturato(double saldo, long giorni, double percento, double tetto, int massimoGiorni) {
        double risultato = saldo;
        long contati = Math.max(0, Math.min(giorni, massimoGiorni));
        for (long i = 0; i < contati; i++) {
            double base = Math.max(0, Math.min(risultato, tetto));
            // al centesimo, per difetto
            risultato += Math.floor(base * Math.max(0, percento)) / 100.0;
        }
        return Math.round(risultato * 100) / 100.0;
    }

    /** I punti esperienza che servono per arrivare dal nulla al livello dato. */
    static long punti(int livello) {
        long l = Math.max(0, livello);
        if (l <= 16) {
            return l * l + 6 * l;
        }
        if (l <= 31) {
            return (5 * l * l - 81 * l + 720) / 2;
        }
        return (9 * l * l - 325 * l + 4440) / 2;
    }
}
