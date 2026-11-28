package it.westsmp.casse;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Un possibile premio di una cassa, letto dal config. */
record Premio(String nome, int peso, Material icona, int quantita, boolean oggetto, double soldi,
              List<String> comandi, boolean annuncia, String kit) {

    /** null se la voce del config non è valida. */
    static Premio leggi(Map<?, ?> voce) {
        Material materiale = voce.get("materiale") == null ? null
                : Material.matchMaterial(String.valueOf(voce.get("materiale")));
        Material icona = voce.get("icona") == null ? materiale
                : Material.matchMaterial(String.valueOf(voce.get("icona")));
        List<String> comandi = new ArrayList<>();
        if (voce.get("comandi") instanceof List<?> lista) {
            lista.forEach(c -> comandi.add(String.valueOf(c)));
        }
        // un kit lo consegna WestKit, che lo mette da parte se l'inventario è pieno
        String kit = voce.get("kit") == null ? null : String.valueOf(voce.get("kit"));
        if (kit != null) {
            comandi.add("westkit:kit dai {player} " + kit);
        }
        int peso = numero(voce.get("peso"), 0);
        double soldi = numero(voce.get("soldi"), 0);
        if (peso <= 0 || icona == null || (materiale == null && soldi <= 0 && comandi.isEmpty())) {
            return null;
        }
        int quantita = Math.max(1, numero(voce.get("quantita"), 1));
        String nome = voce.get("nome") == null ? null : String.valueOf(voce.get("nome"));
        return new Premio(nome, peso, icona, quantita, materiale != null, soldi, comandi,
                Boolean.TRUE.equals(voce.get("annuncia")), kit);
    }

    private static int numero(Object o, int altrimenti) {
        return o instanceof Number n ? n.intValue() : altrimenti;
    }

    /** Estrazione a peso: "caso" va da 0 (compreso) alla somma dei pesi (esclusa). */
    static Premio estrai(List<Premio> premi, int caso) {
        for (Premio p : premi) {
            caso -= p.peso();
            if (caso < 0) {
                return p;
            }
        }
        return premi.get(premi.size() - 1);
    }

    static int totale(List<Premio> premi) {
        return premi.stream().mapToInt(Premio::peso).sum();
    }
}
