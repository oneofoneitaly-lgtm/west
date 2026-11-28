package it.westsmp.lobby;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Il progetto dell'isola nel cielo: solo coordinate e nomi dei blocchi.
 * Le coordinate sono relative al centro; y = 0 è il terreno.
 * Nord (verso il portale) è la z negativa.
 */
final class Isola {

    record Punto(int x, int y, int z) {
    }

    /** Una scritta fluttuante; "chiave" indica il testo nel config. */
    record Scritta(String chiave, double x, double y, double z) {
    }

    static final int RAGGIO = 33;
    /** area che contiene tutto, usata per ripulire prima di ricostruire */
    static final int LIMITE = 52;
    static final int FONDO = -34;
    static final int CIMA = 22;

    static final double[] ARRIVO = {0.5, 1, 21.5};
    static final float ARRIVO_GUARDA = 180f;
    /** area del portale: da (x1, y1, z1) compreso a (x2, y2, z2) escluso */
    static final double[] PORTALE = {-2, 1, -24, 3, 7, -23};
    static final int[] AFK = {-17, 1, -17};
    static final int AFK_RAGGIO = 5;

    private final Map<Punto, String> blocchi = new LinkedHashMap<>();
    private final Random caso = new Random(1887);

    final Map<String, Punto> casse = new LinkedHashMap<>();
    final Map<String, double[]> classifiche = new LinkedHashMap<>();
    /** personaggio di WestNPC -> x, y, z, direzione dello sguardo */
    final Map<String, double[]> npc = new LinkedHashMap<>();
    final List<Scritta> scritte = new ArrayList<>();

    static Isola progetta() {
        Isola i = new Isola();
        i.terreno();
        i.strade();
        i.portale();
        i.saloon();
        i.banca();
        i.sceriffo();
        i.casse();
        i.torreAcqua();
        i.zonaAfk();
        i.rocce();
        i.decorazioni();
        i.isolette();
        i.scritte();
        i.personaggi();
        i.collega();
        return i;
    }

    Map<Punto, String> blocchi() {
        return blocchi;
    }

    // ---------------- strumenti ----------------

    private void metti(int x, int y, int z, String blocco) {
        blocchi.put(new Punto(x, y, z), blocco);
    }

    private void togli(int x, int y, int z) {
        blocchi.remove(new Punto(x, y, z));
    }

    private String in(int x, int y, int z) {
        return blocchi.get(new Punto(x, y, z));
    }

    private void riempi(int x1, int y1, int z1, int x2, int y2, int z2, String blocco) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    metti(x, y, z, blocco);
                }
            }
        }
    }

    private void svuota(int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    togli(x, y, z);
                }
            }
        }
    }

    /** Solo i muri di un rettangolo. */
    private void muri(int x1, int y1, int z1, int x2, int y2, int z2, String blocco) {
        riempi(x1, y1, z1, x2, y2, z1, blocco);
        riempi(x1, y1, z2, x2, y2, z2, blocco);
        riempi(x1, y1, z1, x1, y2, z2, blocco);
        riempi(x2, y1, z1, x2, y2, z2, blocco);
    }

    private void angoli(int x1, int y1, int z1, int x2, int y2, int z2, String blocco) {
        for (int x : new int[]{x1, x2}) {
            for (int z : new int[]{z1, z2}) {
                riempi(x, y1, z, x, y2, z, blocco);
            }
        }
    }

    private static String strato(int y) {
        String[] strati = {"terracotta", "orange_terracotta", "orange_terracotta", "red_terracotta",
                "terracotta", "white_terracotta", "brown_terracotta", "terracotta", "yellow_terracotta",
                "red_terracotta", "light_gray_terracotta", "orange_terracotta", "brown_terracotta"};
        return strati[Math.floorMod(-y, strati.length)];
    }

    // ---------------- terreno ----------------

    private static double bordo(double angolo) {
        return RAGGIO + Math.sin(angolo * 3 + 1) * 1.4 + Math.sin(angolo * 7) * 0.9;
    }

    private boolean terra(int x, int z) {
        return Math.hypot(x, z) <= bordo(Math.atan2(z, x));
    }

    private void terreno() {
        for (int x = -LIMITE; x <= LIMITE; x++) {
            for (int z = -LIMITE; z <= LIMITE; z++) {
                if (!terra(x, z)) {
                    continue;
                }
                double quanto = Math.hypot(x, z) / bordo(Math.atan2(z, x));
                double onda = Math.sin(x * 0.45) * Math.cos(z * 0.38) * 2.2;
                int fondo = (int) Math.round((1 - Math.pow(quanto, 2.4)) * 21 + onda + caso.nextDouble() * 1.5);
                fondo = Math.max(4, fondo);
                if (fondo > 13 && caso.nextDouble() < 0.02) {
                    fondo += 2 + caso.nextInt(5); // spuntoni sotto l'isola
                }
                boolean chiaro = Math.sin(x * 0.17 + 2) + Math.cos(z * 0.21) > 0.7;
                metti(x, 0, z, quanto > 0.95 ? "red_sandstone" : chiaro ? "sand" : "red_sand");
                metti(x, -1, z, chiaro ? "sandstone" : "red_sandstone");
                for (int y = -2; y >= -fondo; y--) {
                    boolean oro = y < -6 && caso.nextDouble() < 0.012;
                    metti(x, y, z, oro ? "gold_ore" : strato(y));
                }
            }
        }
    }

    private void strade() {
        for (int z = -24; z <= 25; z++) {
            for (int x = -3; x <= 3; x++) {
                metti(x, 0, z, Math.abs(x) == 3 ? "smooth_sandstone"
                        : caso.nextDouble() < 0.25 ? "coarse_dirt" : "packed_mud");
            }
        }
        for (int x = -12; x <= 12; x++) {
            for (int z = -2; z <= 2; z++) {
                metti(x, 0, z, Math.abs(z) == 2 ? "smooth_sandstone"
                        : caso.nextDouble() < 0.25 ? "coarse_dirt" : "packed_mud");
            }
        }
        // piazza centrale con la stella
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                double d = Math.hypot(x, z);
                if (d <= 7.3) {
                    String blocco = d > 6.3 ? "smooth_sandstone" : "white_terracotta";
                    int ax = Math.abs(x);
                    int az = Math.abs(z);
                    if (d <= 6.3 && (ax + az * 3 <= 6 || az + ax * 3 <= 6)) {
                        blocco = "orange_terracotta";
                    } else if (d <= 6.3 && ax == az && ax <= 3) {
                        blocco = "red_terracotta";
                    }
                    metti(x, 0, z, blocco);
                }
            }
        }
        metti(0, 0, 0, "gold_block");
        for (int z : new int[]{-19, -10, 10, 18}) {
            for (int x : new int[]{-4, 4}) {
                riempi(x, 1, z, x, 3, z, "spruce_fence");
                metti(x, 4, z, "lantern[hanging=false]");
            }
        }
    }

    // ---------------- portale ----------------

    private void portale() {
        riempi(-5, 0, -26, 5, 0, -23, "dark_oak_planks");
        for (int lato : new int[]{-1, 1}) {
            riempi(3 * lato, 1, -25, 3 * lato, 7, -25, "stripped_dark_oak_log[axis=y]");
            riempi(4 * lato, 1, -25, 4 * lato, 6, -25, "stripped_spruce_log[axis=y]");
            riempi(3 * lato, 1, -24, 3 * lato, 6, -24, "dark_oak_fence");
            metti(3 * lato, 7, -24, "lantern[hanging=false]");
            metti(4 * lato, 1, -24, "barrel[facing=up]");
        }
        riempi(-5, 7, -25, 5, 7, -25, "dark_oak_log[axis=x]");
        riempi(-3, 8, -25, 3, 8, -25, "spruce_planks");
        riempi(-2, 9, -25, 2, 9, -25, "dark_oak_slab[type=bottom]");
        riempi(-2, 1, -25, 2, 6, -25, "orange_stained_glass");
        for (int x = -2; x <= 2; x++) {
            metti(x, 6, -25, "red_stained_glass");
            metti(x, 1, -25, "yellow_stained_glass");
        }
    }

    // ---------------- edifici ----------------

    private void saloon() {
        int x1 = -24;
        int x2 = -13;
        int z1 = -8;
        int z2 = 6;
        riempi(x1, 0, z1, x2, 0, z2, "spruce_planks");
        muri(x1, 1, z1, x2, 8, z2, "spruce_planks");
        muri(x1, 5, z1, x2, 5, z2, "stripped_dark_oak_log[axis=y]");
        riempi(x1 + 1, 5, z1 + 1, x2 - 1, 5, z2 - 1, "dark_oak_planks");
        angoli(x1, 1, z1, x2, 9, z2, "stripped_spruce_log[axis=y]");
        riempi(x1, 9, z1, x2, 9, z2, "dark_oak_slab[type=bottom]");
        // facciata alta, tipica del West
        riempi(x2, 9, z1, x2, 10, z2, "spruce_planks");
        riempi(x2, 11, z1 + 3, x2, 11, z2 - 3, "spruce_planks");
        riempi(x2, 12, z1 + 5, x2, 12, z2 - 5, "dark_oak_slab[type=bottom]");
        for (int z : new int[]{-6, -5, 3, 4}) {
            riempi(x2, 2, z, x2, 3, z, "glass_pane");
        }
        for (int z : new int[]{-6, -5, -2, -1, 0, 3, 4}) {
            riempi(x2, 6, z, x2, 7, z, "glass_pane");
        }
        for (int x : new int[]{-21, -17}) {
            for (int z : new int[]{z1, z2}) {
                riempi(x, 2, z, x + 1, 3, z, "glass_pane");
                riempi(x, 6, z, x + 1, 7, z, "glass_pane");
            }
        }
        // porte aperte
        svuota(x2, 1, -2, x2, 3, 0);
        metti(x2, 3, -1, "dark_oak_slab[type=top]");
        for (int y = 1; y <= 2; y++) {
            String meta = y == 1 ? "lower" : "upper";
            metti(x2, y, -2, "spruce_door[facing=east,half=" + meta + ",hinge=left,open=true]");
            metti(x2, y, 0, "spruce_door[facing=east,half=" + meta + ",hinge=right,open=true]");
        }
        // veranda
        riempi(-12, 0, z1, -10, 0, z2, "spruce_planks");
        riempi(-12, 4, z1, -10, 4, z2, "dark_oak_slab[type=bottom]");
        for (int z : new int[]{z1, -4, 2, z2}) {
            riempi(-10, 1, z, -10, 3, z, "spruce_fence");
        }
        metti(-11, 1, z1, "hay_block[axis=y]");
        metti(-11, 1, z2, "barrel[facing=up]");
        metti(-11, 3, -5, "lantern[hanging=true]");
        metti(-11, 3, 3, "lantern[hanging=true]");
        // bancone, sgabelli, scaffali e tavoli
        riempi(-20, 1, -5, -20, 1, 3, "spruce_slab[type=top]");
        for (int z = -4; z <= 2; z += 2) {
            metti(-19, 1, z, "spruce_stairs[facing=west,half=bottom]");
        }
        riempi(-23, 1, -6, -23, 1, 4, "barrel[facing=up]");
        riempi(-23, 2, -5, -23, 3, 3, "bookshelf");
        for (int z : new int[]{-5, 3}) {
            metti(-16, 1, z, "spruce_fence");
            metti(-16, 2, z, "spruce_pressure_plate");
        }
        for (int z : new int[]{-5, -1, 3}) {
            metti(-18, 4, z, "lantern[hanging=true]");
        }
    }

    private void banca() {
        int x1 = 13;
        int x2 = 23;
        int z1 = -15;
        int z2 = -5;
        riempi(x1, 0, z1, x2, 0, z2, "smooth_stone");
        muri(x1, 1, z1, x2, 5, z2, "cut_sandstone");
        muri(x1, 5, z1, x2, 5, z2, "chiseled_sandstone");
        angoli(x1, 1, z1, x2, 6, z2, "smooth_sandstone");
        riempi(x1, 6, z1, x2, 6, z2, "smooth_sandstone_slab[type=bottom]");
        riempi(x1, 6, -12, x1, 7, -8, "cut_sandstone");
        metti(x1, 8, -10, "gold_block");
        svuota(x1, 1, -11, x1, 3, -9);
        for (int z : new int[]{-13, -7}) {
            riempi(x1, 2, z, x1, 3, z, "glass_pane");
        }
        for (int x : new int[]{16, 19}) {
            for (int z : new int[]{z1, z2}) {
                riempi(x, 2, z, x + 1, 3, z, "glass_pane");
            }
        }
        // portico con colonne
        riempi(10, 0, z1, 12, 0, z2, "smooth_sandstone");
        riempi(10, 5, z1, 12, 5, z2, "smooth_sandstone_slab[type=bottom]");
        for (int z : new int[]{z1, -12, -8, z2}) {
            riempi(10, 1, z, 10, 4, z, "quartz_pillar[axis=y]");
        }
        // sportello e cassaforte
        riempi(17, 1, -13, 17, 1, -7, "smooth_stone_slab[type=double]");
        riempi(20, 1, z1 + 1, 20, 4, z2 - 1, "iron_bars");
        riempi(22, 1, -13, 22, 1, -7, "gold_block");
        riempi(22, 2, -12, 22, 2, -8, "gold_block");
        riempi(22, 3, -11, 22, 3, -9, "gold_block");
        metti(15, 4, -10, "lantern[hanging=true]");
        metti(15, 5, -10, "smooth_sandstone");
    }

    private void sceriffo() {
        int x1 = 13;
        int x2 = 22;
        int z1 = 5;
        int z2 = 15;
        riempi(x1, 0, z1, x2, 0, z2, "dark_oak_planks");
        muri(x1, 1, z1, x2, 5, z2, "stripped_oak_log[axis=y]");
        angoli(x1, 1, z1, x2, 6, z2, "stripped_dark_oak_log[axis=y]");
        riempi(x1, 6, z1, x2, 6, z2, "spruce_slab[type=bottom]");
        riempi(x1, 6, z1 + 2, x1, 7, z2 - 2, "dark_oak_planks");
        riempi(x1, 8, z1 + 4, x1, 8, z2 - 4, "dark_oak_slab[type=bottom]");
        svuota(x1, 1, 9, x1, 3, 11);
        for (int z : new int[]{7, 13}) {
            riempi(x1, 2, z, x1, 3, z, "glass_pane");
        }
        for (int x : new int[]{15, 19}) {
            for (int z : new int[]{z1, z2}) {
                riempi(x, 2, z, x + 1, 3, z, "glass_pane");
            }
        }
        // veranda
        riempi(11, 0, z1, 12, 0, z2, "spruce_planks");
        riempi(11, 4, z1, 12, 4, z2, "spruce_slab[type=bottom]");
        for (int z : new int[]{z1, 8, 12, z2}) {
            riempi(11, 1, z, 11, 3, z, "dark_oak_fence");
        }
        // cella e scrivania
        riempi(19, 1, z1 + 1, 19, 5, z2 - 1, "iron_bars");
        metti(21, 1, z1 + 1, "hay_block[axis=x]");
        riempi(16, 1, 12, 16, 1, 13, "spruce_slab[type=top]");
        metti(17, 1, 13, "spruce_stairs[facing=east,half=bottom]");
        metti(15, 5, 10, "lantern[hanging=true]");
    }

    private void casse() {
        riempi(-23, 0, 11, -9, 0, 18, "smooth_sandstone");
        angoli(-23, 1, 11, -9, 4, 18, "dark_oak_fence");
        // tendone a strisce
        for (int x = -23; x <= -9; x++) {
            String stoffa = Math.floorMod(x, 4) < 2 ? "red_wool" : "white_wool";
            riempi(x, 5, 11, x, 5, 18, stoffa);
            riempi(x, 6, 13, x, 6, 16, stoffa);
        }
        String[][] tipi = {{"comune", "barrel[facing=up]"}, {"raro", "chest[facing=north]"},
                {"epico", "amethyst_block"}, {"leggendario", "gold_block"}};
        int x = -21;
        for (String[] tipo : tipi) {
            metti(x, 1, 16, "chiseled_sandstone");
            metti(x, 2, 16, tipo[1]);
            casse.put(tipo[0], new Punto(x, 2, 16));
            x += tipo[0].equals("raro") ? 4 : 3;
        }
        metti(-16, 4, 15, "lantern[hanging=true]");
    }

    private void torreAcqua() {
        int cx = 14;
        int cz = 23;
        angoli(cx - 2, 1, cz - 2, cx + 2, 7, cz + 2, "stripped_spruce_log[axis=y]");
        riempi(cx - 2, 4, cz - 2, cx + 2, 4, cz - 2, "spruce_fence");
        riempi(cx - 2, 4, cz + 2, cx + 2, 4, cz + 2, "spruce_fence");
        for (int y = 8; y <= 14; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    double d = Math.hypot(x, z);
                    double largo = y <= 12 ? 3.4 : y == 13 ? 2.5 : 1.2;
                    if (d > largo) {
                        continue;
                    }
                    String blocco = y >= 13 ? "dark_oak_planks"
                            : y == 9 || y == 11 ? "stripped_dark_oak_wood[axis=y]" : "spruce_planks";
                    metti(cx + x, y, cz + z, blocco);
                }
            }
        }
        metti(cx, 15, cz, "dark_oak_fence");
    }

    private void zonaAfk() {
        int cx = AFK[0];
        int cz = AFK[2];
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (Math.hypot(x, z) <= 4.3) {
                    metti(cx + x, 0, cz + z, "coarse_dirt");
                }
            }
        }
        metti(cx, 0, cz, "stone_bricks");
        metti(cx, 1, cz, "campfire[lit=true]");
        for (int d = -1; d <= 1; d++) {
            metti(cx - 3, 1, cz + d, "stripped_oak_log[axis=z]");
            metti(cx + 3, 1, cz + d, "stripped_oak_log[axis=z]");
            metti(cx + d, 1, cz - 3, "stripped_oak_log[axis=x]");
        }
    }

    /** Pinnacoli di roccia che fanno da sfondo. */
    private void rocce() {
        int[][] posti = {{-9, -28, 11}, {-12, -27, 7}, {10, -28, 13}, {13, -26, 8}, {26, 2, 7}, {-28, -3, 6}};
        for (int[] p : posti) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    double d = Math.hypot(x, z);
                    int alto = (int) Math.round(p[2] * (1 - d / 3.2) - caso.nextDouble() * 1.5);
                    for (int y = 1; y <= alto; y++) {
                        if (terra(p[0] + x, p[1] + z) && in(p[0] + x, y, p[1] + z) == null) {
                            metti(p[0] + x, y, p[1] + z, strato(-y - 3));
                        }
                    }
                }
            }
        }
    }

    private boolean sabbia(int x, int z) {
        String sotto = in(x, 0, z);
        return "sand".equals(sotto) || "red_sand".equals(sotto);
    }

    private boolean libero(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = 1; y <= 5; y++) {
                    if (in(x + dx, y, z + dz) != null) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void decorazioni() {
        // staccionata sul bordo
        for (int x = -LIMITE; x <= LIMITE; x++) {
            for (int z = -LIMITE; z <= LIMITE; z++) {
                boolean estremo = terra(x, z) && (!terra(x + 1, z) || !terra(x - 1, z)
                        || !terra(x, z + 1) || !terra(x, z - 1));
                if (estremo && in(x, 1, z) == null) {
                    metti(x, 0, z, "red_sandstone");
                    metti(x, 1, z, "spruce_fence");
                }
            }
        }
        int cactus = 0;
        int cespugli = 0;
        for (int prova = 0; prova < 3000 && (cactus < 22 || cespugli < 45); prova++) {
            int x = caso.nextInt(RAGGIO * 2) - RAGGIO;
            int z = caso.nextInt(RAGGIO * 2) - RAGGIO;
            boolean classifica = Math.abs(Math.abs(x) - 7) <= 2 && Math.abs(z - 16) <= 3;
            if (!sabbia(x, z) || !libero(x, z) || classifica || (Math.abs(x) <= 5 && z > -27)) {
                continue;
            }
            if (cactus < 22) {
                int alto = 1 + caso.nextInt(3);
                riempi(x, 1, z, x, alto, z, "cactus");
                cactus++;
            } else {
                metti(x, 1, z, "dead_bush");
                cespugli++;
            }
        }
    }

    private void isolette() {
        int[][] posti = {{-45, 5, -14, 4}, {43, -3, 18, 5}, {30, 9, -38, 3}, {-34, -8, 34, 4}};
        for (int[] p : posti) {
            int r = p[3];
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    double d = Math.hypot(x, z);
                    if (d > r + 0.3) {
                        continue;
                    }
                    metti(p[0] + x, p[1], p[2] + z, "red_sand");
                    int fondo = (int) Math.round((r + 1 - d) * 1.4) + caso.nextInt(2);
                    for (int y = 1; y <= Math.max(1, fondo); y++) {
                        metti(p[0] + x, p[1] - y, p[2] + z, strato(p[1] - y));
                    }
                }
            }
            riempi(p[0], p[1] + 1, p[2], p[0], p[1] + 2, p[2], "cactus");
        }
    }

    private void scritte() {
        scritte.add(new Scritta("benvenuto", 0.5, 4.2, 12.5));
        scritte.add(new Scritta("portale", 0.5, 10.6, -23.5));
        scritte.add(new Scritta("saloon", -11.4, 9.6, -0.5));
        scritte.add(new Scritta("banca", 11.4, 7.4, -9.5));
        scritte.add(new Scritta("sceriffo", 11.4, 7.4, 10.5));
        scritte.add(new Scritta("casse", -16, 7.5, 14.5));
        scritte.add(new Scritta("afk", AFK[0] + 0.5, 3.2, AFK[2] + 0.5));
        classifiche.put("soldi", new double[]{-6.5, 1.6, 16.5});
        classifiche.put("tempo", new double[]{7.5, 1.6, 16.5});
    }

    /** Direzione dello sguardo: 0 = sud, 90 = ovest, 180 = nord, -90 = est. */
    private void personaggi() {
        // in banca, dietro lo sportello
        npc.put("negozio", new double[]{18.5, 1, -11.5, 90});
        npc.put("aste", new double[]{18.5, 1, -9.5, 90});
        npc.put("vendi", new double[]{18.5, 1, -7.5, 90});
        // nel saloon, dietro il bancone
        npc.put("lavori", new double[]{-20.5, 1, -2.5, -90});
        npc.put("kit", new double[]{-20.5, 1, 1.5, -90});
        npc.put("regole", new double[]{17.5, 1, 10.5, 90});
        // sotto il tendone delle casse
        npc.put("casse", new double[]{-12.5, 1, 13.5, 180});
        npc.put("premi", new double[]{-19.5, 1, 13.5, 180});
        // vicino all'arrivo
        npc.put("guida", new double[]{-2.5, 1, 15.5, -27});
        npc.put("attivita", new double[]{3.5, 1, 15.5, 27});
    }

    // ---------------- collegamenti di staccionate e vetri ----------------

    private static String base(String blocco) {
        int quadra = blocco.indexOf('[');
        return quadra < 0 ? blocco : blocco.substring(0, quadra);
    }

    private static boolean sbarra(String b) {
        return b.equals("iron_bars") || b.endsWith("glass_pane");
    }

    private static boolean pieno(String b) {
        return !(b.endsWith("_fence") || sbarra(b) || b.endsWith("_slab") || b.endsWith("_door")
                || b.endsWith("_stairs") || b.endsWith("_plate") || b.equals("lantern") || b.equals("cactus")
                || b.equals("dead_bush") || b.equals("campfire") || b.equals("chest"));
    }

    /** I blocchi vengono posati senza fisica: le unioni vanno calcolate qui. */
    private void collega() {
        Map<Punto, String> nuovi = new LinkedHashMap<>();
        String[] nomi = {"north", "south", "west", "east"};
        int[][] versi = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        blocchi.forEach((p, blocco) -> {
            boolean staccionata = blocco.endsWith("_fence");
            if (!staccionata && !sbarra(blocco)) {
                return;
            }
            StringBuilder stato = new StringBuilder(blocco).append('[');
            for (int i = 0; i < 4; i++) {
                String vicino = in(p.x() + versi[i][0], p.y(), p.z() + versi[i][1]);
                boolean unito = false;
                if (vicino != null) {
                    String v = base(vicino);
                    unito = pieno(v) || (staccionata ? v.endsWith("_fence") : sbarra(v));
                }
                stato.append(i == 0 ? "" : ",").append(nomi[i]).append('=').append(unito);
            }
            nuovi.put(p, stato.append(']').toString());
        });
        blocchi.putAll(nuovi);
    }
}
