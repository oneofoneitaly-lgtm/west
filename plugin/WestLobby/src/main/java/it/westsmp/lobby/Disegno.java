package it.westsmp.lobby;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Il progetto di uno spawn: solo coordinate e nomi dei blocchi, relativi al centro
 * (y = 0 è il terreno, la z negativa è il nord).
 */
abstract class Disegno {

    record Punto(int x, int y, int z) {
    }

    /**
     * Una scritta fluttuante: "chiave" indica il testo nel config, "verso" da che parte
     * guarda (0 = sud, 90 = ovest, 180 = nord, -90 = est).
     */
    record Scritta(String chiave, double x, double y, double z, float verso, float grandezza) {
    }

    final Map<Punto, String> blocchi = new LinkedHashMap<>();
    final Random caso = new Random(1887);

    final Map<String, Punto> casse = new LinkedHashMap<>();
    /** da che parte guardano le scritte delle casse */
    float versoCasse;
    /** tipo -> x, y, z, direzione */
    final Map<String, double[]> classifiche = new LinkedHashMap<>();
    /** personaggio di WestNPC -> x, y, z, direzione dello sguardo */
    final Map<String, double[]> npc = new LinkedHashMap<>();
    final List<Scritta> scritte = new ArrayList<>();
    /** cartellone VIP di WestRanghi: x, y, z, direzione; null se non c'è */
    double[] vip;
    /** centro del parkour di WestArene; null per lasciarlo dov'è */
    int[] parkour;

    Map<Punto, String> blocchi() {
        return blocchi;
    }

    abstract double[] arrivo();

    abstract float arrivoGuarda();

    /** area del portale: da (x1, y1, z1) compreso a (x2, y2, z2) escluso */
    abstract double[] portale();

    abstract int[] afk();

    abstract int afkRaggio();

    /** sotto questa quota chi cade viene riportato all'arrivo */
    int caduta() {
        return -45;
    }

    // ---------------- strumenti ----------------

    void metti(int x, int y, int z, String blocco) {
        blocchi.put(new Punto(x, y, z), blocco);
    }

    void togli(int x, int y, int z) {
        blocchi.remove(new Punto(x, y, z));
    }

    String in(int x, int y, int z) {
        return blocchi.get(new Punto(x, y, z));
    }

    void riempi(int x1, int y1, int z1, int x2, int y2, int z2, String blocco) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    metti(x, y, z, blocco);
                }
            }
        }
    }

    void svuota(int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    togli(x, y, z);
                }
            }
        }
    }

    /** Solo i muri di un rettangolo. */
    void muri(int x1, int y1, int z1, int x2, int y2, int z2, String blocco) {
        riempi(x1, y1, z1, x2, y2, z1, blocco);
        riempi(x1, y1, z2, x2, y2, z2, blocco);
        riempi(x1, y1, z1, x1, y2, z2, blocco);
        riempi(x2, y1, z1, x2, y2, z2, blocco);
    }

    void angoli(int x1, int y1, int z1, int x2, int y2, int z2, String blocco) {
        for (int x : new int[]{x1, x2}) {
            for (int z : new int[]{z1, z2}) {
                riempi(x, y1, z, x, y2, z, blocco);
            }
        }
    }

    static String strato(int y) {
        String[] strati = {"terracotta", "orange_terracotta", "orange_terracotta", "red_terracotta",
                "terracotta", "white_terracotta", "brown_terracotta", "terracotta", "yellow_terracotta",
                "red_terracotta", "light_gray_terracotta", "orange_terracotta", "brown_terracotta"};
        return strati[Math.floorMod(-y, strati.length)];
    }

    private static String base(String blocco) {
        int quadra = blocco.indexOf('[');
        return quadra < 0 ? blocco : blocco.substring(0, quadra);
    }

    private static boolean sbarra(String b) {
        return b.equals("iron_bars") || b.endsWith("glass_pane");
    }

    private static boolean pieno(String b) {
        return !(b.endsWith("_fence") || sbarra(b) || muretto(b) || b.endsWith("_slab") || b.endsWith("_door")
                || b.endsWith("_stairs") || b.endsWith("_plate") || b.endsWith("lantern") || b.endsWith("campfire")
                || SOTTILI.contains(b) || b.startsWith("water") || b.startsWith("potted_"));
    }

    private static final java.util.Set<String> SOTTILI = java.util.Set.of("chest", "rail", "wheat", "carrots",
            "potatoes", "cactus", "dead_bush", "poppy", "dandelion", "orange_tulip", "oxeye_daisy", "cornflower",
            "allium", "azure_bluet", "short_grass", "fern", "end_rod", "anvil", "grindstone", "cauldron",
            "spruce_trapdoor", "red_carpet");

    private static boolean muretto(String b) {
        return b.endsWith("_wall");
    }

    /** I blocchi vengono posati senza fisica: le unioni vanno calcolate qui. */
    void collega() {
        Map<Punto, String> nuovi = new LinkedHashMap<>();
        String[] nomi = {"north", "south", "west", "east"};
        int[][] versi = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        blocchi.forEach((p, blocco) -> {
            boolean staccionata = blocco.endsWith("_fence");
            boolean muro = muretto(blocco);
            if (!staccionata && !muro && !sbarra(blocco)) {
                return;
            }
            boolean[] uniti = new boolean[4];
            for (int i = 0; i < 4; i++) {
                String vicino = in(p.x() + versi[i][0], p.y(), p.z() + versi[i][1]);
                if (vicino != null) {
                    String v = base(vicino);
                    uniti[i] = pieno(v) || (staccionata ? v.endsWith("_fence")
                            : muro ? muretto(v) || sbarra(v) : sbarra(v) || muretto(v));
                }
            }
            StringBuilder stato = new StringBuilder(blocco).append('[');
            for (int i = 0; i < 4; i++) {
                stato.append(i == 0 ? "" : ",").append(nomi[i]).append('=')
                        .append(muro ? uniti[i] ? "low" : "none" : String.valueOf(uniti[i]));
            }
            if (muro) {
                // il pilastrino si toglie solo nei tratti dritti
                boolean dritto = uniti[0] == uniti[1] && uniti[2] == uniti[3] && uniti[0] != uniti[2];
                stato.append(",up=").append(!dritto);
            }
            nuovi.put(p, stato.append(']').toString());
        });
        blocchi.putAll(nuovi);
    }
}
