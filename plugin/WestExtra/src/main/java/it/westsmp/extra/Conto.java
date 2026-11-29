package it.westsmp.extra;

/** Quando annunciare il conto alla rovescia del riavvio. */
final class Conto {

    private static final int[] SOGLIE = {1, 2, 3, 4, 5, 10, 15, 30, 60, 120, 180, 300, 600, 900, 1800, 3600};

    private Conto() {
    }

    /**
     * La soglia appena raggiunta passando da "prima" a "ora" secondi, oppure -1.
     * Se ne sono passate diverse in un colpo vale la più vicina allo zero.
     */
    static int soglia(long prima, long ora) {
        for (int s : SOGLIE) {
            if (ora <= s && prima > s) {
                return s;
            }
        }
        return -1;
    }
}
