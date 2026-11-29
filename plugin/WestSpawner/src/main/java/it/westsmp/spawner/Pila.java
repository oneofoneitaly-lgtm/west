package it.westsmp.spawner;

/** I numeri di una pila di spawner, senza Minecraft per poterli provare. */
final class Pila {

    private Pila() {
    }

    /** Uno spawner normale prova a far nascere 4 mostri per giro. */
    static int mostriPerGiro(int pila) {
        return Math.min(40, 4 * Math.max(1, pila));
    }

    /** Il limite di mostri vicini cresce, ma senza riempire il server. */
    static int massimiVicini(int pila) {
        return Math.min(48, 6 + 3 * (Math.max(1, pila) - 1));
    }

    /** Rompendo se ne prende uno; da accovacciati tutta la pila (fino a 64). */
    static int daTogliere(int pila, boolean accovacciato) {
        return accovacciato ? Math.min(64, Math.max(1, pila)) : 1;
    }
}
