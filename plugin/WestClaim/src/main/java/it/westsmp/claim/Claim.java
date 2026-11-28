package it.westsmp.claim;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Un terreno protetto: un rettangolo che vale per tutta l'altezza del mondo. */
final class Claim {

    final String id;
    final UUID proprietario;
    final String nome;
    final String mondo;
    final int x1;
    final int z1;
    final int x2;
    final int z2;
    /** giocatori fidati: identificativo -> nome */
    final Map<UUID, String> fidati = new LinkedHashMap<>();

    Claim(String id, UUID proprietario, String nome, String mondo, int ax, int az, int bx, int bz) {
        this.id = id;
        this.proprietario = proprietario;
        this.nome = nome;
        this.mondo = mondo;
        this.x1 = Math.min(ax, bx);
        this.z1 = Math.min(az, bz);
        this.x2 = Math.max(ax, bx);
        this.z2 = Math.max(az, bz);
    }

    int larghezza() {
        return x2 - x1 + 1;
    }

    int lunghezza() {
        return z2 - z1 + 1;
    }

    long area() {
        return (long) larghezza() * lunghezza();
    }

    boolean contiene(String m, int x, int z) {
        return mondo.equals(m) && x >= x1 && x <= x2 && z >= z1 && z <= z2;
    }

    boolean siSovrappone(Claim altro) {
        return mondo.equals(altro.mondo) && x1 <= altro.x2 && x2 >= altro.x1 && z1 <= altro.z2 && z2 >= altro.z1;
    }

    boolean permesso(UUID giocatore) {
        return proprietario.equals(giocatore) || fidati.containsKey(giocatore);
    }
}
