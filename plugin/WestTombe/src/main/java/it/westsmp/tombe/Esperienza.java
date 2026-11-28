package it.westsmp.tombe;

/** Formule vanilla dell'esperienza. */
final class Esperienza {

    private Esperienza() {
    }

    static int totale(int livello, float progresso) {
        double base;
        int prossimo;
        if (livello <= 16) {
            base = livello * livello + 6.0 * livello;
        } else if (livello <= 31) {
            base = 2.5 * livello * livello - 40.5 * livello + 360;
        } else {
            base = 4.5 * livello * livello - 162.5 * livello + 2220;
        }
        if (livello <= 15) {
            prossimo = 2 * livello + 7;
        } else if (livello <= 30) {
            prossimo = 5 * livello - 38;
        } else {
            prossimo = 9 * livello - 158;
        }
        long somma = Math.round(base) + Math.round((double) progresso * prossimo);
        return (int) Math.min(Integer.MAX_VALUE, somma);
    }
}
