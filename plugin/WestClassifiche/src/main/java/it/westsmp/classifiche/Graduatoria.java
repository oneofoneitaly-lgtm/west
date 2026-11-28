package it.westsmp.classifiche;

import java.util.Comparator;
import java.util.List;

/** Una riga di classifica e il modo di ordinarla. */
record Graduatoria(String nome, double valore) {

    static List<Graduatoria> migliori(List<Graduatoria> tutte, int quante) {
        return tutte.stream()
                .filter(g -> g.valore() > 0)
                .sorted(Comparator.comparingDouble(Graduatoria::valore).reversed()
                        .thenComparing(Graduatoria::nome, String.CASE_INSENSITIVE_ORDER))
                .limit(quante)
                .toList();
    }
}
