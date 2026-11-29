package it.westsmp.hub;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Il progetto della lobby d'ingresso: un'isola volante con la piazza a stella, il grande
 * portale tra due torri a nord, due padiglioni, quattro giardini e qualche isolotto
 * intorno. Solo coordinate e nomi dei blocchi (y = 0 è il terreno, la z negativa è il nord).
 */
final class Piazza {

    record Punto(int x, int y, int z) {
    }

    static final double[] ARRIVO = {0.5, 1, 23.5};
    static final float ARRIVO_GUARDA = 180f;
    /** chi cammina qui dentro va nell'SMP: da (x1, y1, z1) compreso a (x2, y2, z2) escluso */
    static final double[] PORTALE = {-3, 1, -23, 4, 11, -21};
    static final int RAGGIO = 36;
    /** sotto questa quota chi cade viene riportato all'arrivo */
    static final int CADUTA = -14;

    final Map<Punto, String> blocchi = new LinkedHashMap<>();
    private final Random caso = new Random(1849);

    static Piazza progetta() {
        Piazza p = new Piazza();
        p.isola();
        p.piazzale();
        p.viali();
        p.bordo();
        p.portale();
        p.insegna();
        p.torretta(-26, -17);
        p.torretta(26, -17);
        p.padiglione(-25, 0, 1);
        p.padiglione(25, 0, -1);
        p.arrivo();
        p.fontana(-16, 16);
        p.fontana(16, 16);
        p.giardini();
        p.lampioni();
        p.panchine();
        p.fiori();
        p.isolotti();
        p.mongolfiera(-50, 14, -8);
        p.mongolfiera(48, 20, -30);
        p.collega();
        return p;
    }

    // ------------------------------------------------------------ attrezzi

    private void metti(int x, int y, int z, String blocco) {
        blocchi.put(new Punto(x, y, z), blocco);
    }

    private void seVuoto(int x, int y, int z, String blocco) {
        blocchi.putIfAbsent(new Punto(x, y, z), blocco);
    }

    private void riempi(int x1, int y1, int z1, int x2, int y2, int z2, String blocco) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    metti(x, y, z, blocco);
                }
            }
        }
    }

    private String uno(String... scelte) {
        return scelte[caso.nextInt(scelte.length)];
    }

    private String muratura() {
        return uno("stone_bricks", "stone_bricks", "stone_bricks", "stone_bricks", "stone_bricks",
                "cracked_stone_bricks", "andesite", "mossy_stone_bricks");
    }

    private String foglie(String tipo) {
        return tipo + "[persistent=true]";
    }

    /** Il bordo dell'isola non è un cerchio perfetto. */
    private static double bordoIn(int x, int z) {
        double a = Math.atan2(z, x);
        return RAGGIO + 1.3 * Math.sin(a * 5 + 1) + 0.9 * Math.sin(a * 11);
    }

    // ------------------------------------------------------------ il terreno

    private void isola() {
        int r = RAGGIO + 3;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double d = Math.hypot(x, z);
                double b = bordoIn(x, z);
                if (d > b) {
                    continue;
                }
                metti(x, 0, z, "grass_block");
                // il fondo scende a punta, con spuntoni di roccia
                double irregolare = 1.6 * Math.sin(x * 0.42) * Math.cos(z * 0.37) + caso.nextDouble() * 1.5;
                double punta = Math.pow(Math.max(0, 1 - d / (b + 0.5)), 0.75);
                int fondo = Math.max(2, (int) Math.round(punta * 22 + irregolare + 1));
                if (caso.nextInt(55) == 0) {
                    fondo += 3 + caso.nextInt(5);
                }
                for (int y = -1; y >= -fondo; y--) {
                    metti(x, y, z, strato(x, y, z));
                }
                // cristalli e rampicanti sotto l'isola
                if (fondo > 7 && caso.nextInt(90) == 0) {
                    metti(x, -fondo - 1, z, "amethyst_block");
                    if (caso.nextBoolean()) {
                        metti(x, -fondo - 2, z, "amethyst_block");
                    }
                }
                if (d > b - 1.2 && caso.nextInt(3) == 0) {
                    int lungo = 1 + caso.nextInt(4);
                    int fx = x + (Math.abs(x) >= Math.abs(z) ? Integer.signum(x) : 0);
                    int fz = z + (Math.abs(x) >= Math.abs(z) ? 0 : Integer.signum(z));
                    if (Math.hypot(fx, fz) > bordoIn(fx, fz)) {
                        for (int y = 0; y > -lungo; y--) {
                            seVuoto(fx, y, fz, foglie("azalea_leaves"));
                        }
                    }
                }
            }
        }
    }

    private String strato(int x, int y, int z) {
        int onda = y + (int) Math.round(Math.sin(x * 0.2) + Math.cos(z * 0.23));
        if (onda >= -2) {
            return uno("dirt", "dirt", "dirt", "coarse_dirt");
        }
        if (onda >= -4) {
            return "orange_terracotta";
        }
        if (onda == -5) {
            return "terracotta";
        }
        if (onda >= -12) {
            return uno("stone", "stone", "stone", "andesite", "cobblestone");
        }
        if (onda >= -17) {
            return uno("tuff", "tuff", "andesite", "stone");
        }
        return uno("deepslate", "deepslate", "cobbled_deepslate", "tuff");
    }

    /** La piazza rotonda con la rosa dei venti al centro. */
    private void piazzale() {
        for (int x = -15; x <= 15; x++) {
            for (int z = -15; z <= 15; z++) {
                double d = Math.hypot(x, z);
                if (d > 15.4) {
                    continue;
                }
                double a = Math.atan2(z, x);
                int ax = Math.abs(x);
                int az = Math.abs(z);
                // punte lunghe verso i quattro lati, punte corte in diagonale
                boolean lunga = ax * 4 + az <= 11 || az * 4 + ax <= 11;
                boolean corta = Math.abs(ax - az) * 3 + Math.max(ax, az) <= 7;
                String blocco;
                if (d > 14.3) {
                    blocco = "polished_deepslate";
                } else if (d > 12.4) {
                    blocco = muratura();
                } else if (d > 11.4) {
                    blocco = "smooth_sandstone";
                } else if (d > 9.4) {
                    blocco = ((int) Math.floor((a + Math.PI) / (Math.PI / 12)) % 2 == 0)
                            ? "orange_terracotta" : "red_terracotta";
                } else if (d > 8.4) {
                    blocco = "polished_deepslate";
                } else if (lunga) {
                    blocco = x * z > 0 || x == 0 || z == 0 ? "orange_terracotta" : "yellow_terracotta";
                } else if (corta) {
                    blocco = "polished_andesite";
                } else if (d > 6.4 && d <= 7.4) {
                    blocco = "smooth_sandstone";
                } else {
                    blocco = "calcite";
                }
                metti(x, 0, z, blocco);
            }
        }
        // il posto del personaggio dell'SMP
        riempi(-1, 0, -1, 1, 0, 1, "chiseled_stone_bricks");
        metti(0, 0, 0, "gold_block");
    }

    private void viali() {
        // a sud l'arrivo, a nord il portale
        for (int z = -22; z <= 32; z++) {
            if (Math.abs(z) < 15) {
                continue;
            }
            for (int x = -4; x <= 4; x++) {
                int ax = Math.abs(x);
                metti(x, 0, z, ax == 4 ? "polished_deepslate" : ax == 3 ? "smooth_sandstone"
                        : ax == 0 && z % 3 == 0 ? "orange_terracotta" : muratura());
            }
        }
        // ai padiglioni
        for (int x = 15; x <= 20; x++) {
            for (int z = -3; z <= 3; z++) {
                String blocco = Math.abs(z) == 3 ? "polished_deepslate" : muratura();
                metti(x, 0, z, blocco);
                metti(-x, 0, z, blocco);
            }
        }
    }

    /** Muretto con colonnine e lanterne: dall'isola non si cade per sbaglio. */
    private void bordo() {
        List<Punto> giro = new ArrayList<>();
        int r = RAGGIO + 3;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (!dentro(x, z)) {
                    continue;
                }
                if (!dentro(x + 1, z) || !dentro(x - 1, z) || !dentro(x, z + 1) || !dentro(x, z - 1)
                        || !dentro(x + 1, z + 1) || !dentro(x - 1, z - 1) || !dentro(x + 1, z - 1)
                        || !dentro(x - 1, z + 1)) {
                    giro.add(new Punto(x, 1, z));
                }
            }
        }
        for (Punto p : giro) {
            metti(p.x(), 0, p.z(), muratura());
            metti(p.x(), 1, p.z(), caso.nextInt(4) == 0 ? "mossy_cobblestone_wall" : "stone_brick_wall");
        }
        List<Punto> colonne = new ArrayList<>();
        for (Punto p : giro) {
            if (colonne.stream().noneMatch(c -> Math.hypot(c.x() - p.x(), c.z() - p.z()) < 8)) {
                colonne.add(p);
                metti(p.x(), 1, p.z(), "chiseled_stone_bricks");
                metti(p.x(), 2, p.z(), "stone_brick_wall");
                metti(p.x(), 3, p.z(), "lantern[hanging=false]");
            }
        }
    }

    private static boolean dentro(int x, int z) {
        return Math.hypot(x, z) <= bordoIn(x, z);
    }

    // ------------------------------------------------------------ il portale

    private void portale() {
        // il basamento
        riempi(-18, 0, -30, 18, 0, -22, "polished_deepslate");
        // il muro tra le torri, con il vano ad arco
        for (int x = -13; x <= 13; x++) {
            for (int y = 1; y <= 14; y++) {
                for (int z = -26; z <= -23; z++) {
                    metti(x, y, z, muratura());
                }
            }
        }
        for (int x = -4; x <= 4; x++) {
            int alto = Math.abs(x) <= 1 ? 11 : Math.abs(x) <= 2 ? 10 : Math.abs(x) <= 3 ? 9 : 7;
            for (int y = 1; y <= alto; y++) {
                for (int z = -24; z <= -23; z++) {
                    if (Math.abs(x) == 4) {
                        metti(x, y, z, "deepslate_bricks");
                    } else {
                        blocchi.remove(new Punto(x, y, z));
                    }
                }
                if (Math.abs(x) <= 3) {
                    // il velo di luce, caldo al centro
                    double d = Math.hypot(x * 1.3, y - 5.0);
                    metti(x, y, -25, d < 2.6 ? "yellow_stained_glass"
                            : d < 5.2 ? "orange_stained_glass" : "red_stained_glass");
                    metti(x, y, -26, "sea_lantern");
                }
            }
            // la cornice dell'arco
            metti(x, alto + 1, -23, Math.abs(x) == 0 ? "gold_block" : "chiseled_stone_bricks");
        }
        riempi(-3, 0, -24, 3, 0, -22, "gilded_blackstone");
        metti(-3, 8, -23, "lantern[hanging=true]");
        metti(3, 8, -23, "lantern[hanging=true]");
        // cornicione e merli
        riempi(-13, 15, -27, 13, 15, -22, "polished_deepslate");
        for (int x = -12; x <= 12; x += 2) {
            metti(x, 16, -22, "stone_brick_wall");
            metti(x, 16, -27, "stone_brick_wall");
        }
        torre(-17, -25);
        torre(17, -25);
        // i bracieri ai piedi dell'arco
        for (int x : new int[]{-6, 6}) {
            metti(x, 1, -21, "polished_deepslate");
            metti(x, 2, -21, "chiseled_stone_bricks");
            metti(x, 3, -21, "campfire[lit=true]");
        }
    }

    private void torre(int cx, int cz) {
        for (int y = 0; y <= 20; y++) {
            double raggio = y <= 2 ? 5.4 : y >= 18 ? 5.4 : 4.5;
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > raggio) {
                        continue;
                    }
                    boolean fascia = y == 2 || y == 10 || y == 18;
                    metti(cx + dx, y, cz + dz, fascia ? "polished_deepslate" : muratura());
                }
            }
        }
        // finestre accese sui quattro lati
        for (int y : new int[]{13, 14, 19}) {
            double r = y >= 18 ? 5 : 4;
            for (int[] v : new int[][]{{0, 1}, {1, 0}, {-1, 0}, {0, -1}}) {
                metti(cx + (int) (v[0] * r), y, cz + (int) (v[1] * r), "yellow_stained_glass");
            }
        }
        // il drappo arancione con la fiamma, rivolto alla piazza
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 4; y <= 9; y++) {
                if (y == 4 && dx != 0) {
                    continue;
                }
                boolean fiamma = dx == 0 && y >= 6 && y <= 8 || y == 7;
                metti(cx + dx, y, cz + 5, fiamma ? "yellow_wool" : "orange_wool");
            }
        }
        riempi(cx - 2, 10, cz + 5, cx + 2, 10, cz + 5, "dark_oak_planks");
        tetto(cx, 21, cz, 5.9, 12);
    }

    /** Tetto a punta, con la banderuola in cima. */
    private void tetto(int cx, int y0, int cz, double raggio, int altezza) {
        for (int i = 0; i < altezza; i++) {
            double r = raggio * Math.pow(1 - i / (double) altezza, 1.05);
            int n = (int) Math.ceil(r);
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    if (Math.hypot(dx, dz) <= r + 0.25) {
                        metti(cx + dx, y0 + i, cz + dz, i == 0 ? "dark_oak_planks"
                                : uno("mangrove_planks", "mangrove_planks", "mangrove_planks",
                                "red_nether_bricks"));
                    }
                }
            }
        }
        int cima = y0 + altezza;
        metti(cx, cima, cz, "gold_block");
        metti(cx, cima + 1, cz, "spruce_fence");
        metti(cx, cima + 2, cz, "spruce_fence");
        riempi(cx + 1, cima + 1, cz, cx + 3, cima + 2, cz, "orange_wool");
    }

    /** La scritta "LOBBY" a blocchi sopra il portale. */
    private void insegna() {
        riempi(-11, 17, -23, 11, 25, -23, "polished_blackstone");
        riempi(-11, 17, -22, 11, 17, -22, "gold_block");
        riempi(-11, 25, -22, 11, 25, -22, "gold_block");
        riempi(-11, 18, -22, -11, 24, -22, "gold_block");
        riempi(11, 18, -22, 11, 24, -22, "gold_block");
        String[] righe = {
                "#...###.##..##..#.#",
                "#...#.#.#.#.#.#.#.#",
                "#...#.#.##..##...#.",
                "#...#.#.#.#.#.#..#.",
                "###.###.##..##...#."};
        for (int r = 0; r < righe.length; r++) {
            for (int c = 0; c < righe[r].length(); c++) {
                if (righe[r].charAt(c) == '#') {
                    metti(c - 9, 23 - r, -22, "glowstone");
                }
            }
        }
        for (int x : new int[]{-7, 0, 7}) {
            metti(x, 16, -23, "polished_deepslate");
        }
        metti(-11, 26, -22, "lantern[hanging=false]");
        metti(11, 26, -22, "lantern[hanging=false]");
        metti(0, 26, -22, "gold_block");
    }

    // ------------------------------------------------------------ gli edifici piccoli

    private void torretta(int cx, int cz) {
        for (int y = 0; y <= 11; y++) {
            double raggio = y <= 1 || y >= 9 ? 3.4 : 2.6;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (Math.hypot(dx, dz) <= raggio) {
                        metti(cx + dx, y, cz + dz, y == 1 || y == 9 ? "polished_deepslate" : muratura());
                    }
                }
            }
        }
        for (int[] v : new int[][]{{0, 1}, {1, 0}, {-1, 0}, {0, -1}}) {
            metti(cx + v[0] * 3, 10, cz + v[1] * 3, "yellow_stained_glass");
            metti(cx + v[0] * 2, 6, cz + v[1] * 2, "yellow_stained_glass");
        }
        tetto(cx, 12, cz, 4.4, 8);
    }

    /** Padiglione aperto con il tetto rosso; "verso" è il lato della piazza. */
    private void padiglione(int cx, int cz, int verso) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                boolean orlo = Math.abs(dx) == 5 || Math.abs(dz) == 5;
                metti(cx + dx, 0, cz + dz, orlo ? "polished_deepslate"
                        : (dx + dz) % 2 == 0 ? "spruce_planks" : "dark_oak_planks");
            }
        }
        for (int[] p : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            metti(cx + p[0], 1, cz + p[1], "polished_deepslate");
            riempi(cx + p[0], 2, cz + p[1], cx + p[0], 6, cz + p[1], "stripped_spruce_log");
            metti(cx + p[0] - Integer.signum(p[0]), 6, cz + p[1], "lantern[hanging=true]");
        }
        for (int i = 0; i <= 6; i++) {
            int r = 6 - i;
            int y = 7 + i;
            for (int d = -r; d <= r; d++) {
                if (r == 0) {
                    metti(cx, y, cz, "mangrove_planks");
                    continue;
                }
                metti(cx + d, y, cz - r, "mangrove_stairs[facing=south]");
                metti(cx + d, y, cz + r, "mangrove_stairs[facing=north]");
                if (Math.abs(d) < r) {
                    metti(cx - r, y, cz + d, "mangrove_stairs[facing=east]");
                    metti(cx + r, y, cz + d, "mangrove_stairs[facing=west]");
                }
            }
        }
        riempi(cx - 5, 7, cz - 5, cx + 5, 7, cz + 5, "dark_oak_planks");
        metti(cx, 14, cz, "gold_block");
        metti(cx, 15, cz, "lantern[hanging=false]");
        metti(cx, 6, cz, "lantern[hanging=true]");
        // il banco sul fondo, lontano dalla piazza
        int fondo = cx - verso * 3;
        riempi(fondo, 1, cz - 2, fondo, 1, cz + 2, "barrel[facing=up]");
        metti(fondo, 2, cz - 2, "lantern[hanging=false]");
        metti(fondo, 2, cz + 2, "potted_allium");
        metti(fondo, 2, cz, "potted_poppy");
        riempi(fondo - verso, 1, cz - 2, fondo - verso, 3, cz + 2, "bookshelf");
    }

    /** L'arco alle spalle di chi entra. */
    private void arrivo() {
        for (int x = -4; x <= 4; x++) {
            for (int z = 20; z <= 27; z++) {
                if (Math.hypot(x, z - 23.5) <= 4.2) {
                    metti(x, 0, z, Math.hypot(x, z - 23.5) > 3 ? "polished_deepslate"
                            : Math.abs(x) + Math.abs(z - 23) <= 1 ? "gold_block" : "smooth_sandstone");
                }
            }
        }
        for (int x : new int[]{-5, 5}) {
            riempi(x, 1, 29, x, 1, 30, "polished_deepslate");
            riempi(x, 2, 29, x, 6, 30, "stone_bricks");
            riempi(x, 7, 29, x, 7, 30, "polished_deepslate");
            metti(x, 8, 29, "lantern[hanging=false]");
            metti(x, 3, 28, "orange_wool");
            metti(x, 4, 28, "orange_wool");
            metti(x, 5, 28, "yellow_wool");
        }
        riempi(-4, 7, 29, 4, 7, 30, "dark_oak_planks");
        riempi(-3, 8, 29, 3, 8, 30, "mangrove_planks");
        riempi(-1, 9, 29, 1, 9, 30, "mangrove_planks");
        metti(0, 10, 29, "gold_block");
        metti(-2, 6, 29, "lantern[hanging=true]");
        metti(2, 6, 29, "lantern[hanging=true]");
    }

    private void fontana(int cx, int cz) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 5.3) {
                    continue;
                }
                if (d > 4.3) {
                    metti(cx + dx, 0, cz + dz, "polished_deepslate");
                } else {
                    metti(cx + dx, 0, cz + dz, "calcite");
                    metti(cx + dx, 1, cz + dz, d > 3.1 ? "stone_bricks" : "water[level=0]");
                }
            }
        }
        riempi(cx, 1, cz, cx, 3, cz, "chiseled_stone_bricks");
        // la vasca alta
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                metti(cx + dx, 4, cz + dz, dx == 0 && dz == 0 ? "sea_lantern"
                        : "stone_brick_slab[type=bottom]");
            }
        }
        metti(cx, 5, cz, "chiseled_stone_bricks");
        metti(cx, 6, cz, "sea_lantern");
    }

    // ------------------------------------------------------------ il verde

    private void giardini() {
        int[][] ciliegi = {{-17, -11}, {17, -11}, {-26, 14}, {26, 14}, {-11, 28}, {11, 28}};
        for (int[] p : ciliegi) {
            ciliegio(p[0], p[1]);
        }
        int[][] pini = {{-32, -8}, {32, -8}, {-32, 8}, {32, 8}, {-22, 26},
                {22, 26}, {-7, -33}, {7, -33}, {0, -33}, {-17, 30}, {17, 30}};
        for (int[] p : pini) {
            pino(p[0], p[1], 9 + caso.nextInt(5));
        }
        int[][] querce = {{-33, -3}, {33, -4}, {-24, -9}, {24, -9}, {-24, 8}, {24, 8}};
        for (int[] p : querce) {
            cespuglio(p[0], p[1]);
        }
    }

    private void ciliegio(int cx, int cz) {
        riempi(cx, 1, cz, cx, 5, cz, "cherry_log");
        metti(cx + 1, 4, cz, "cherry_log");
        metti(cx - 1, 5, cz, "cherry_log");
        chioma(cx, 7, cz, 4.4, 2.7, "cherry_leaves");
        chioma(cx + 2, 6, cz + 1, 2.4, 1.6, "cherry_leaves");
        chioma(cx - 2, 8, cz - 1, 2.6, 1.7, "cherry_leaves");
        aiuola(cx, cz);
    }

    private void cespuglio(int cx, int cz) {
        riempi(cx, 1, cz, cx, 3, cz, "oak_log");
        chioma(cx, 4, cz, 2.8, 2.2, caso.nextBoolean() ? "oak_leaves" : "flowering_azalea_leaves");
    }

    private void chioma(int cx, int cy, int cz, double largo, double alto, String tipo) {
        int n = (int) Math.ceil(largo);
        int m = (int) Math.ceil(alto);
        for (int dx = -n; dx <= n; dx++) {
            for (int dy = -m; dy <= m; dy++) {
                for (int dz = -n; dz <= n; dz++) {
                    double d = (dx * dx + dz * dz) / (largo * largo) + dy * dy / (alto * alto);
                    if (d <= 1 && (d < 0.7 || caso.nextInt(3) > 0) && cy + dy > 1) {
                        seVuoto(cx + dx, cy + dy, cz + dz, foglie(tipo));
                    }
                }
            }
        }
    }

    private void pino(int cx, int cz, int altezza) {
        riempi(cx, 1, cz, cx, altezza - 2, cz, "spruce_log");
        for (int y = 2; y <= altezza; y++) {
            double r = (altezza - y) * 0.33 + (y % 2 == 0 ? 0.9 : 0.3);
            int n = (int) Math.ceil(r);
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    if (Math.hypot(dx, dz) <= r) {
                        seVuoto(cx + dx, y, cz + dz, foglie("spruce_leaves"));
                    }
                }
            }
        }
        seVuoto(cx, altezza + 1, cz, foglie("spruce_leaves"));
    }

    /** Un anello di terra smossa e fiori intorno al tronco. */
    private void aiuola(int cx, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.hypot(dx, dz) <= 2.3 && "grass_block".equals(blocchi.get(
                        new Punto(cx + dx, 0, cz + dz))) && (dx != 0 || dz != 0)) {
                    seVuoto(cx + dx, 1, cz + dz, uno("allium", "azure_bluet", "oxeye_daisy", "short_grass"));
                }
            }
        }
    }

    private void lampioni() {
        int[][] posti = {{-6, -17}, {6, -17}, {-6, 17}, {6, 17}, {-17, -5}, {17, -5}, {-17, 5}, {17, 5},
                {-11, -11}, {11, -11}, {-11, 11}, {11, 11}};
        for (int[] p : posti) {
            metti(p[0], 1, p[1], "polished_deepslate");
            riempi(p[0], 2, p[1], p[0], 4, p[1], "spruce_fence");
            metti(p[0], 5, p[1], "lantern[hanging=false]");
        }
    }

    private void panchine() {
        for (int i = -1; i <= 1; i++) {
            metti(-6, 1, 21 + i, "spruce_stairs[facing=west]");
            metti(6, 1, 21 + i, "spruce_stairs[facing=east]");
            metti(-10, 1, 16 + i, "spruce_stairs[facing=east]");
            metti(10, 1, 16 + i, "spruce_stairs[facing=west]");
        }
    }

    private void fiori() {
        String[] fiori = {"poppy", "dandelion", "cornflower", "oxeye_daisy", "allium", "short_grass",
                "short_grass", "short_grass", "short_grass", "fern"};
        int r = RAGGIO + 3;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if ("grass_block".equals(blocchi.get(new Punto(x, 0, z))) && caso.nextInt(5) == 0) {
                    seVuoto(x, 1, z, fiori[caso.nextInt(fiori.length)]);
                }
            }
        }
    }

    // ------------------------------------------------------------ intorno

    /** Isolotti volanti con un albero o un cristallo, irraggiungibili. */
    private void isolotti() {
        int[][] dove = {{-55, -4, -34, 6, 0}, {56, -8, 8, 7, 0}, {-46, -12, 32, 5, 1}, {40, 4, 40, 4, 1},
                {-28, 10, -54, 5, 0}, {30, -2, -54, 6, 1}, {4, -16, 54, 4, 1}};
        for (int[] s : dove) {
            int r = s[3];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > r + 0.3) {
                        continue;
                    }
                    int fondo = (int) Math.round((1 - d / (r + 1.0)) * r * 1.6 + caso.nextDouble() * 1.5);
                    metti(s[0] + dx, s[1], s[2] + dz, "grass_block");
                    for (int y = 1; y <= fondo; y++) {
                        metti(s[0] + dx, s[1] - y, s[2] + dz, strato(dx, -y * 2, dz));
                    }
                    if (caso.nextInt(5) == 0) {
                        seVuoto(s[0] + dx, s[1] + 1, s[2] + dz,
                                uno("short_grass", "short_grass", "poppy", "oxeye_daisy"));
                    }
                }
            }
            if (s[4] == 0) {
                int alto = s[1] + 8 + r / 2;
                riempi(s[0], s[1] + 1, s[2], s[0], alto - 2, s[2], "spruce_log");
                for (int y = s[1] + 3; y <= alto; y++) {
                    double largo = (alto - y) * 0.33 + (y % 2 == 0 ? 0.9 : 0.3);
                    for (int dx = -4; dx <= 4; dx++) {
                        for (int dz = -4; dz <= 4; dz++) {
                            if (Math.hypot(dx, dz) <= largo) {
                                seVuoto(s[0] + dx, y, s[2] + dz, foglie("spruce_leaves"));
                            }
                        }
                    }
                }
            } else {
                riempi(s[0], s[1] + 1, s[2], s[0], s[1] + 4, s[2], "cherry_log");
                chioma(s[0], s[1] + 6, s[2], 3.4, 2.4, "cherry_leaves");
            }
            metti(s[0], s[1] - (int) Math.round(r * 1.6) - 2, s[2], "amethyst_block");
        }
    }

    private void mongolfiera(int cx, int cy, int cz) {
        // il pallone a spicchi
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -7; dy <= 7; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double largo = dy < 0 ? 6.0 * (1 + dy / 11.0) : 6.0;
                    double d = (dx * dx + dz * dz) / (largo * largo) + dy * dy / 46.0;
                    if (d <= 1 && d > 0.55) {
                        int spicchio = (int) Math.floor((Math.atan2(dz, dx) + Math.PI) / (Math.PI / 6));
                        metti(cx + dx, cy + 14 + dy, cz + dz,
                                spicchio % 2 == 0 ? "orange_wool" : "white_wool");
                    }
                }
            }
        }
        // la cesta e le corde
        riempi(cx - 1, cy, cz - 1, cx + 1, cy, cz + 1, "dark_oak_planks");
        for (int[] a : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            metti(cx + a[0], cy + 1, cz + a[1], "dark_oak_planks");
            riempi(cx + a[0], cy + 2, cz + a[1], cx + a[0], cy + 8, cz + a[1], "spruce_fence");
        }
        for (int i = -1; i <= 1; i++) {
            for (int[] a : new int[][]{{i, -2}, {i, 2}, {-2, i}, {2, i}}) {
                metti(cx + a[0], cy + 1, cz + a[1], "spruce_planks");
            }
        }
        metti(cx, cy + 1, cz, "campfire[lit=true]");
    }

    // ------------------------------------------------------------ rifiniture

    /** Muretti e staccionate si piazzano senza fisica: le giunzioni vanno scritte a mano. */
    private void collega() {
        Map<Punto, String> nuovi = new LinkedHashMap<>();
        blocchi.forEach((p, blocco) -> {
            boolean muro = blocco.endsWith("_wall");
            if (!muro && !blocco.endsWith("_fence")) {
                return;
            }
            StringBuilder stato = new StringBuilder(blocco).append('[');
            String[] lati = {"north", "south", "west", "east"};
            int[][] verso = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
            for (int i = 0; i < 4; i++) {
                String vicino = blocchi.get(new Punto(p.x() + verso[i][0], p.y(), p.z() + verso[i][1]));
                boolean unito = vicino != null && (muro ? vicino.endsWith("_wall") || pieno(vicino)
                        : vicino.endsWith("_fence") || pieno(vicino));
                stato.append(i > 0 ? "," : "").append(lati[i]).append('=')
                        .append(muro ? unito ? "low" : "none" : String.valueOf(unito));
            }
            if (muro) {
                stato.append(",up=true");
            }
            nuovi.put(p, stato.append(']').toString());
        });
        blocchi.putAll(nuovi);
    }

    private static boolean pieno(String b) {
        return b.indexOf('[') < 0 && (b.contains("brick") && !b.endsWith("_slab") || b.contains("polished")
                || b.endsWith("_planks") || b.equals("andesite"));
    }
}
