package it.westsmp.clan;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Il punteggio di un territorio durante la guerra. */
final class Contesa {

    private final Map<String, Integer> secondi = new HashMap<>();

    /**
     * Un secondo di guerra: conta solo se nella zona c'è un clan solo.
     *
     * @return il clan che ha guadagnato il secondo, oppure null
     */
    String tic(Set<String> presenti) {
        if (presenti.size() != 1) {
            return null;
        }
        String clan = presenti.iterator().next();
        secondi.merge(clan, 1, Integer::sum);
        return clan;
    }

    int secondi(String clan) {
        return secondi.getOrDefault(clan, 0);
    }

    void togli(String clan) {
        secondi.remove(clan);
    }

    /** Il clan in testa, anche con pochi secondi; null se non c'è ancora o sono pari. */
    String primo() {
        return vincitore(1, null);
    }

    /**
     * Chi vince la zona: più secondi di tutti e almeno il minimo. A parità resta
     * al proprietario se è fra i primi, altrimenti non vince nessuno.
     */
    String vincitore(int minimo, String proprietario) {
        int migliore = 0;
        for (int n : secondi.values()) {
            migliore = Math.max(migliore, n);
        }
        if (migliore < Math.max(1, minimo)) {
            return null;
        }
        String primo = null;
        int quanti = 0;
        for (Map.Entry<String, Integer> e : secondi.entrySet()) {
            if (e.getValue() == migliore) {
                if (e.getKey().equals(proprietario)) {
                    return proprietario;
                }
                primo = e.getKey();
                quanti++;
            }
        }
        return quanti == 1 ? primo : null;
    }
}
