package it.westsmp.arsenale;

import java.util.ArrayList;
import java.util.List;

/** Gli incantesimi del West: dove si possono mettere e fino a che livello. */
enum Incanto {

    CERCATORE("Cercatore d'oro", 3, "GOLD_INGOT", "Minando minerali puoi trovare soldi", "_PICKAXE"),
    DINAMITE("Dinamite", 2, "TNT", "A volte scava 3x3 (non da accovacciato)", "_PICKAXE"),
    CACCIATORE("Cacciatore di taglie", 3, "BOW", "Più danni ai mostri", "_SWORD", "_AXE"),
    SONAGLI("Serpente a sonagli", 2, "SPIDER_EYE", "A volte avvelena il bersaglio", "_SWORD"),
    AVVOLTOIO("Avvoltoio", 2, "FEATHER", "A volte ti ridà un cuore", "_SWORD"),
    RACCOLTO("Raccolto d'oro", 3, "WHEAT", "A volte raddoppia il raccolto", "_HOE"),
    PESCATORE("Rete piena", 3, "COD", "A volte peschi due pesci", "FISHING_ROD"),
    GALOPPO("Galoppo", 2, "LEATHER_BOOTS", "Corri più veloce", "_BOOTS"),
    CIVETTA("Occhi di civetta", 1, "SPYGLASS", "Vedi al buio", "_HELMET");

    final String nome;
    final int massimo;
    final String icona;
    final String descrizione;
    private final String[] su;

    Incanto(String nome, int massimo, String icona, String descrizione, String... su) {
        this.nome = nome;
        this.massimo = massimo;
        this.icona = icona;
        this.descrizione = descrizione;
        this.su = su;
    }

    String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Si può mettere su un oggetto con questo nome di materiale? */
    boolean adatto(String materiale) {
        for (String fine : su) {
            if (materiale.endsWith(fine)) {
                return true;
            }
        }
        return false;
    }

    static List<Incanto> per(String materiale) {
        List<Incanto> lista = new ArrayList<>();
        for (Incanto i : values()) {
            if (i.adatto(materiale)) {
                lista.add(i);
            }
        }
        return lista;
    }

    static String romano(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> String.valueOf(n);
        };
    }
}
