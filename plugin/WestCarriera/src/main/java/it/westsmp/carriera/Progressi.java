package it.westsmp.carriera;

/** I conti di livelli e stagioni: senza niente di Minecraft. */
final class Progressi {

    private Progressi() {
    }

    /** Esperienza totale che serve per il livello n di un'abilità. */
    static long soglia(int n) {
        return 50L * n * (n + 1) / 2;
    }

    static int livello(long esperienza, int massimo) {
        int n = 0;
        while (n < massimo && esperienza >= soglia(n + 1)) {
            n++;
        }
        return n;
    }

    /** Livello del pass: ogni livello vale la stessa esperienza. */
    static int livelloPass(long esperienza, int perLivello, int massimo) {
        return (int) Math.min(massimo, Math.max(0, esperienza) / Math.max(1, perLivello));
    }

    /** Quanta esperienza si può ancora dare senza superare il massimo del giorno. */
    static long concedibile(long richiesta, long giaOggi, long massimo) {
        if (massimo <= 0) {
            return Math.max(0, richiesta);
        }
        return Math.max(0, Math.min(richiesta, massimo - giaOggi));
    }

    /** Quante stagioni intere sono passate dall'inizio salvato. */
    static long stagioniPassate(long adesso, long inizio, long durata) {
        return durata <= 0 ? 0 : Math.max(0, (adesso - inizio) / durata);
    }

    /** Probabilità di un vantaggio: tanto per livello, fino a un massimo (da 0 a 1). */
    static double vantaggio(int livello, double percentoPerLivello, double massimoPercento) {
        return Math.max(0, Math.min(livello * percentoPerLivello, massimoPercento)) / 100.0;
    }
}
