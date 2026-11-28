package it.westsmp.claim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Indice dei claim per chunk, per trovare in fretta chi possiede un blocco. */
final class Mappa {

    private final Map<String, Claim> tutti = new java.util.LinkedHashMap<>();
    private final Map<String, Map<Long, List<Claim>>> indice = new HashMap<>();

    private static long chiave(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
    }

    void aggiungi(Claim c) {
        tutti.put(c.id, c);
        Map<Long, List<Claim>> mondo = indice.computeIfAbsent(c.mondo, m -> new HashMap<>());
        for (int cx = c.x1 >> 4; cx <= c.x2 >> 4; cx++) {
            for (int cz = c.z1 >> 4; cz <= c.z2 >> 4; cz++) {
                mondo.computeIfAbsent(chiave(cx, cz), k -> new ArrayList<>()).add(c);
            }
        }
    }

    void rimuovi(Claim c) {
        tutti.remove(c.id);
        Map<Long, List<Claim>> mondo = indice.get(c.mondo);
        if (mondo != null) {
            mondo.values().forEach(lista -> lista.remove(c));
        }
    }

    Claim in(String mondo, int x, int z) {
        Map<Long, List<Claim>> m = indice.get(mondo);
        if (m == null) {
            return null;
        }
        List<Claim> lista = m.get(chiave(x >> 4, z >> 4));
        if (lista == null) {
            return null;
        }
        for (Claim c : lista) {
            if (c.contiene(mondo, x, z)) {
                return c;
            }
        }
        return null;
    }

    java.util.Collection<Claim> tutti() {
        return tutti.values();
    }
}
