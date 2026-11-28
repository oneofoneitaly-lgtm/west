package it.westsmp.lobby;

import java.util.Set;

/**
 * Come si trasformano i biomi di Minecraft nel mondo a tema West. Il terreno
 * resta quello normale, quindi mari, fiumi e spiagge rimangono dove sono; la
 * terraferma diventa deserto, mesa o savana a grandi zone.
 */
final class Biomi {

    enum Zona {
        DESERTO, MESA, SAVANA
    }

    private static final Set<String> FORESTE = Set.of("forest", "flower_forest", "birch_forest",
            "old_growth_birch_forest", "dark_forest", "pale_garden", "taiga", "snowy_taiga",
            "old_growth_pine_taiga", "old_growth_spruce_taiga", "jungle", "sparse_jungle", "bamboo_jungle");
    private static final Set<String> VETTE = Set.of("jagged_peaks", "frozen_peaks", "stony_peaks",
            "snowy_slopes", "windswept_hills", "windswept_gravelly_hills");
    private static final Set<String> ALTURE = Set.of("grove", "meadow", "cherry_grove", "windswept_forest",
            "windswept_savanna", "savanna_plateau", "wooded_badlands");
    private static final Set<String> PIANURE = Set.of("plains", "sunflower_plains", "snowy_plains",
            "ice_spikes", "savanna", "desert", "badlands", "eroded_badlands");

    /** grandezza media in blocchi di una zona e di una macchia di foresta */
    private static final int LATO_ZONA = 700;
    private static final int LATO_FORESTA = 360;
    /** intorno al centro c'è sempre savana: legna e animali per cominciare */
    private static final int SAVANA_INIZIALE = 450;
    private static final double QUOTA_FORESTE = 0.28;

    private Biomi() {
    }

    static String converti(String originale, long seme, int x, int z) {
        switch (originale) {
            case "frozen_ocean":
                return "cold_ocean";
            case "deep_frozen_ocean":
                return "deep_cold_ocean";
            case "frozen_river":
                return "river";
            case "snowy_beach":
                return "beach";
            default:
        }
        boolean foresta = FORESTE.contains(originale);
        boolean vetta = VETTE.contains(originale);
        boolean altura = ALTURE.contains(originale);
        if (!foresta && !vetta && !altura && !PIANURE.contains(originale)) {
            return originale; // acqua, spiagge, grotte, paludi e funghi restano
        }
        if (foresta && sorte(seme + 7919, x, z, LATO_FORESTA) < QUOTA_FORESTE) {
            return originale.equals("snowy_taiga") ? "taiga" : originale;
        }
        Zona zona = zona(seme, x, z);
        return switch (zona) {
            case DESERTO -> vetta ? "badlands" : "desert";
            case MESA -> vetta ? "eroded_badlands" : foresta || altura ? "wooded_badlands" : "badlands";
            case SAVANA -> vetta ? "windswept_savanna" : altura ? "savanna_plateau" : "savanna";
        };
    }

    static Zona zona(long seme, int x, int z) {
        if ((long) x * x + (long) z * z < (long) SAVANA_INIZIALE * SAVANA_INIZIALE) {
            return Zona.SAVANA;
        }
        double s = sorte(seme, x, z, LATO_ZONA);
        return s < 0.35 ? Zona.DESERTO : s < 0.65 ? Zona.MESA : Zona.SAVANA;
    }

    /**
     * Divide il mondo in zone irregolari (un punto a caso per ogni quadrato, vince
     * il più vicino) e restituisce il numero da 0 a 1 della zona che contiene x, z.
     */
    private static double sorte(long seme, int x, int z, int lato) {
        // i confini vengono ondulati per non sembrare disegnati col righello
        double px = x + (onda(seme + 1, x, z, 160) - 0.5) * lato * 0.35;
        double pz = z + (onda(seme + 2, x, z, 160) - 0.5) * lato * 0.35;
        long cx = (long) Math.floor(px / lato);
        long cz = (long) Math.floor(pz / lato);
        double migliore = Double.MAX_VALUE;
        double risultato = 0;
        for (long i = cx - 1; i <= cx + 1; i++) {
            for (long j = cz - 1; j <= cz + 1; j++) {
                double sx = (i + caso(seme + 3, i, j)) * lato;
                double sz = (j + caso(seme + 4, i, j)) * lato;
                double d = (sx - px) * (sx - px) + (sz - pz) * (sz - pz);
                if (d < migliore) {
                    migliore = d;
                    risultato = caso(seme + 5, i, j);
                }
            }
        }
        return risultato;
    }

    private static double onda(long seme, int x, int z, int lato) {
        long cx = Math.floorDiv(x, lato);
        long cz = Math.floorDiv(z, lato);
        double fx = liscia(Math.floorMod(x, lato) / (double) lato);
        double fz = liscia(Math.floorMod(z, lato) / (double) lato);
        double sopra = caso(seme, cx, cz) * (1 - fx) + caso(seme, cx + 1, cz) * fx;
        double sotto = caso(seme, cx, cz + 1) * (1 - fx) + caso(seme, cx + 1, cz + 1) * fx;
        return sopra * (1 - fz) + sotto * fz;
    }

    private static double liscia(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Numero da 0 a 1, sempre uguale per gli stessi valori. */
    private static double caso(long seme, long x, long z) {
        long h = seme * 0x9E3779B97F4A7C15L ^ x * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }
}
