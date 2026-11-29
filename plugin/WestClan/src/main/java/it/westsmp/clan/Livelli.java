package it.westsmp.clan;

import java.util.List;

/** I numeri dei livelli del clan, senza Minecraft per poterli provare. */
final class Livelli {

    private Livelli() {
    }

    /** Il livello più alto è quante voci ha la lista dei costi. */
    static int massimo(List<Double> costi) {
        return Math.max(1, costi.size());
    }

    /** Quanto costa passare dal livello attuale al successivo; -1 se si è già al massimo. */
    static double costoProssimo(List<Double> costi, int livello) {
        return livello < 1 || livello >= massimo(costi) ? -1 : Math.max(0, costi.get(livello));
    }

    /** Il vantaggio cresce dal livello 2 in poi. */
    static int bonus(int livello, int perLivello) {
        return Math.max(0, livello - 1) * Math.max(0, perLivello);
    }

    static int membriMassimi(int base, int livello, int perLivello) {
        return base + bonus(livello, perLivello);
    }

    /**
     * Quanti punti esperienza in più dare: la parte intera sempre, il resto a sorte.
     *
     * @param sorte un numero da 0 (compreso) a 100 (escluso)
     */
    static int esperienzaInPiu(int quanta, int percento, int sorte) {
        long totale = (long) Math.max(0, quanta) * Math.max(0, percento);
        return (int) (totale / 100 + (sorte < totale % 100 ? 1 : 0));
    }
}
