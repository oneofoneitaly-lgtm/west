package it.westsmp.lobby;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;

/** La natura e il cielo dello spawn: isole, ponti, alberi, cascate, velieri e il drago. */
abstract class Paesaggio extends Costruttore {

    /** colonne (x, z) che hanno il terreno a quota 0 (o un pavimento su cui si cammina) */
    final Set<Long> suolo = new LinkedHashSet<>();

    /** Un'isola ovale: centro, raggi e profondità della roccia sotto. */
    record Isolotto(int x, int z, int rx, int rz, int fondo) {
        /** 0 al centro, 1 sul bordo (irregolare) */
        double distanza(int px, int pz) {
            double dx = (px - x) / (double) rx;
            double dz = (pz - z) / (double) rz;
            double angolo = Math.atan2(dz, dx);
            double onda = 1 + Math.sin(angolo * 5 + x) * 0.035 + Math.sin(angolo * 11 + z) * 0.028
                    + Math.sin(angolo * 23) * 0.015;
            return Math.hypot(dx, dz) / onda;
        }
    }

    abstract List<Isolotto> isolotti();

    /** cerchi (x, z, raggio) dove non devono crescere alberi né cespugli */
    abstract List<int[]> zoneLibere();

    static long colonna(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    static int colonnaX(long c) {
        return (int) (c >> 32);
    }

    static int colonnaZ(long c) {
        return (int) c;
    }

    // ---------------- le isole ----------------

    private static int rumore(int x, int z, int quanti) {
        int h = x * 73856093 ^ z * 19349663;
        h ^= h >>> 13;
        return Math.floorMod(h * 83492791, quanti);
    }

    /** Quanto scende la roccia in questo punto (negativo); 0 = fuori dalle isole. */
    int roccia(int x, int z) {
        int basso = 0;
        for (Isolotto i : isolotti()) {
            double d = i.distanza(x, z);
            if (d > 1) {
                continue;
            }
            double punte = Math.sin(x * 0.37) * Math.cos(z * 0.31) * 3.5 + Math.sin((x - z) * 0.19) * 3;
            // qualche stalattite più lunga, con le vicine un po' più corte
            int seme = rumore(x, z, 71);
            double lunga = seme == 0 ? 9 : seme == 1 ? 6 : seme < 6 ? 3 : 0;
            double quanto = 8 + (i.fondo() - 8) * Math.pow(1 - d, 0.6) + punte * (1.6 - d) + lunga;
            basso = Math.min(basso, -(int) Math.max(3, Math.min(64, Math.round(quanto))));
        }
        return basso;
    }

    private String pietra(int x, int y, int z) {
        double onda = Math.sin(x * 0.21 + y * 0.5) + Math.cos(z * 0.18 - y * 0.35);
        int n = caso.nextInt(10);
        if (y > -9) {
            return onda > 1.1 ? "mossy_cobblestone" : n < 5 ? "stone" : n < 7 ? "andesite" : "cobblestone";
        }
        if (y > -24) {
            return onda > 0.9 ? "andesite" : onda < -1.2 ? "dirt" : n < 6 ? "stone" : n < 8 ? "tuff" : "cobblestone";
        }
        if (y > -38) {
            return onda > 0.7 ? "tuff" : n < 5 ? "stone" : n < 8 ? "andesite" : "cobbled_deepslate";
        }
        return n < 6 ? "cobbled_deepslate" : n < 8 ? "deepslate" : "tuff";
    }

    void isole(int limite) {
        for (int x = -limite; x <= limite; x++) {
            for (int z = -limite; z <= limite; z++) {
                int basso = roccia(x, z);
                if (basso == 0) {
                    continue;
                }
                // si posano solo i blocchi che si vedono: il guscio della roccia
                int fino = basso + 1;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    fino = Math.max(fino, roccia(x + d[0], z + d[1]));
                }
                for (int y = basso; y <= Math.min(fino, -3); y++) {
                    metti(x, y, z, pietra(x, y, z));
                }
                terra(x, z);
                // cristalli luminosi sulle punte
                if (rumore(x, z, 71) == 0 && basso < -12 && rumore(z, x, 3) == 0) {
                    metti(x, basso - 1, z, "amethyst_block");
                    metti(x, basso - 2, z, "sea_lantern");
                    metti(x, basso - 3, z, "amethyst_block");
                }
            }
        }
    }

    private void terra(int x, int z) {
        suolo.add(colonna(x, z));
        metti(x, -2, z, "dirt");
        metti(x, -1, z, "dirt");
        double d = Math.sin(x * 0.23) + Math.cos(z * 0.17) + Math.sin((x + z) * 0.11);
        metti(x, 0, z, d > 1.9 ? "moss_block" : d < -2.3 ? "coarse_dirt" : "grass_block");
    }

    // ---------------- strade e ponti ----------------

    void strada(int x1, int z1, int x2, int z2) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                metti(x, 0, z, selciato());
            }
        }
    }

    /** Un sentiero di ciottoli in linea retta fra due punti, con i bordi di terra battuta. */
    void sentiero(int x1, int z1, int x2, int z2) {
        int passi = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1)) * 2;
        for (int i = 0; i <= passi; i++) {
            double t = i / (double) passi;
            double cx = x1 + (x2 - x1) * t;
            double cz = z1 + (z2 - z1) * t;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    int x = (int) Math.round(cx) + dx;
                    int z = (int) Math.round(cz) + dz;
                    double d = Math.hypot(x - cx, z - cz);
                    if (d > 2.8 || !suolo.contains(colonna(x, z))) {
                        continue;
                    }
                    String ora = in(x, 0, z);
                    boolean erba = ora != null && (ora.equals("grass_block") || ora.equals("moss_block")
                            || ora.equals("coarse_dirt"));
                    if (d <= 1.7) {
                        if (erba || "dirt_path".equals(ora)) {
                            metti(x, 0, z, selciato());
                        }
                    } else if (erba) {
                        metti(x, 0, z, caso.nextInt(4) == 0 ? "coarse_dirt" : "dirt_path");
                    }
                }
            }
        }
    }

    /** Un ponte di pietra ad arco fra due isole; i parapetti li mette parapetti(). */
    void ponte(int x1, int z1, int x2, int z2) {
        int passi = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1)) * 2;
        for (int i = 0; i <= passi; i++) {
            double t = i / (double) passi;
            double cx = x1 + (x2 - x1) * t;
            double cz = z1 + (z2 - z1) * t;
            int spessore = 2 + (int) Math.round(Math.pow(2 * t - 1, 4) * 6);
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    int x = (int) Math.round(cx) + dx;
                    int z = (int) Math.round(cz) + dz;
                    double d = Math.hypot(x - cx, z - cz);
                    if (d > 3.4 || suolo.contains(colonna(x, z))) {
                        continue;
                    }
                    suolo.add(colonna(x, z));
                    metti(x, 0, z, d > 2.3 ? "polished_andesite" : selciato());
                    for (int y = -1; y > -spessore; y--) {
                        metti(x, y, z, y == -1 ? "stone_bricks" : muratura());
                    }
                    if (spessore <= 3) {
                        metti(x, -spessore, z, "stone_brick_slab[type=top]");
                    }
                }
            }
        }
    }

    /** I muretti lungo tutti i bordi, così non si cade nel vuoto, con qualche lanterna. */
    void parapetti() {
        List<Long> orli = new ArrayList<>();
        for (long c : suolo) {
            int x = colonnaX(c);
            int z = colonnaZ(c);
            boolean orlo = false;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    orlo |= !suolo.contains(colonna(x + dx, z + dz));
                }
            }
            if (orlo && in(x, 1, z) == null && in(x, 0, z) != null) {
                orli.add(c);
            }
        }
        List<int[]> pali = new ArrayList<>();
        for (long c : orli) {
            int x = colonnaX(c);
            int z = colonnaZ(c);
            boolean palo = pali.stream().noneMatch(p -> Math.hypot(p[0] - x, p[1] - z) < 11);
            if (palo) {
                pali.add(new int[]{x, z});
                metti(x, 1, z, "chiseled_stone_bricks");
                metti(x, 2, z, "lantern[hanging=false]");
            } else {
                int n = caso.nextInt(10);
                metti(x, 1, z, n < 5 ? "cobblestone_wall" : n < 8 ? "mossy_cobblestone_wall" : "stone_brick_wall");
            }
        }
    }

    // ---------------- verde ----------------

    boolean prato(int x, int z, int raggio) {
        for (int dx = -raggio; dx <= raggio; dx++) {
            for (int dz = -raggio; dz <= raggio; dz++) {
                String sotto = in(x + dx, 0, z + dz);
                if (!"grass_block".equals(sotto) && !"moss_block".equals(sotto)
                        && !"coarse_dirt".equals(sotto)) {
                    return false;
                }
                for (int y = 1; y <= 12; y++) {
                    if (in(x + dx, y, z + dz) != null) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void fogliame(int cx, int cy, int cz, double rx, double ry, String foglie) {
        int n = (int) Math.ceil(rx);
        int m = (int) Math.ceil(ry);
        for (int dx = -n; dx <= n; dx++) {
            for (int dy = -m; dy <= m; dy++) {
                for (int dz = -n; dz <= n; dz++) {
                    double d = (dx * dx + dz * dz) / (rx * rx) + dy * dy / (ry * ry);
                    if (d > 1.12 || d > 0.7 && caso.nextInt(5) == 0 || in(cx + dx, cy + dy, cz + dz) != null) {
                        continue;
                    }
                    String f = foglie.equals("oak_leaves") && caso.nextInt(14) == 0 ? "azalea_leaves" : foglie;
                    metti(cx + dx, cy + dy, cz + dz, f + "[persistent=true]");
                }
            }
        }
    }

    /** Una quercia con i rami e la chioma a nuvole. */
    void quercia(int x, int z, String legno, String foglie) {
        int alto = 5 + caso.nextInt(3);
        riempi(x, 1, z, x, alto, z, legno + "_log[axis=y]");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (caso.nextBoolean()) {
                metti(x + d[0], 1, z + d[1], legno + "_log[axis=" + (d[0] != 0 ? "x" : "z") + "]");
            }
        }
        fogliame(x, alto + 1, z, 2.9, 2.4, foglie);
        int[][] versi = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int primo = caso.nextInt(4);
        for (int k = 0; k < 2; k++) {
            int[] d = versi[(primo + k * (1 + caso.nextInt(2))) % 4];
            int y = alto - 2 + k;
            metti(x + d[0], y, z + d[1], legno + "_log[axis=" + (d[0] != 0 ? "x" : "z") + "]");
            fogliame(x + d[0] * 3, y + 1, z + d[1] * 3, 1.8, 1.5, foglie);
        }
    }

    /** Il cipresso alto e sottile dei giardini medievali. */
    void cipresso(int x, int z) {
        int alto = 9 + caso.nextInt(6);
        riempi(x, 1, z, x, alto - 2, z, "spruce_log[axis=y]");
        for (int y = 2; y <= alto + 1; y++) {
            double t = (y - 2) / (double) (alto - 1);
            double r = y > alto - 1 ? 0 : t < 0.12 ? 1 : t < 0.62 ? 1.5 : 1;
            int n = (int) Math.ceil(r);
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    if (dx * dx + dz * dz <= r * r + 0.1 && in(x + dx, y, z + dz) == null
                            && !(r > 1 && dx * dx + dz * dz == 2 && caso.nextInt(3) == 0)) {
                        metti(x + dx, y, z + dz, "spruce_leaves[persistent=true]");
                    }
                }
            }
        }
    }

    void abete(int x, int z) {
        int alto = 8 + caso.nextInt(5);
        riempi(x, 1, z, x, alto, z, "spruce_log[axis=y]");
        for (int y = 3; y <= alto + 2; y++) {
            double r = y > alto ? (y == alto + 1 ? 1 : 0) : ((alto - y) % 2 == 0 ? 0.28 : 0.45) * (alto - y) + 0.9;
            r = Math.min(r, 3);
            int n = (int) Math.ceil(r);
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    if (dx * dx + dz * dz <= r * r + 0.3 && in(x + dx, y, z + dz) == null) {
                        metti(x + dx, y, z + dz, "spruce_leaves[persistent=true]");
                    }
                }
            }
        }
    }

    private void cespuglio(int x, int z) {
        String f = caso.nextBoolean() ? "oak_leaves" : "flowering_azalea_leaves";
        metti(x, 1, z, f + "[persistent=true]");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (caso.nextInt(3) == 0 && in(x + d[0], 1, z + d[1]) == null
                    && "grass_block".equals(in(x + d[0], 0, z + d[1]))) {
                metti(x + d[0], 1, z + d[1], f + "[persistent=true]");
            }
        }
    }

    private void masso(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (caso.nextInt(3) > Math.abs(dx) + Math.abs(dz) - 1 && in(x + dx, 1, z + dz) == null) {
                    metti(x + dx, 1, z + dz, caso.nextBoolean() ? "mossy_cobblestone" : "andesite");
                }
            }
        }
        metti(x, 2, z, "stone_brick_slab[type=bottom]");
    }

    /** True se qui un albero coprirebbe un personaggio o una scritta, o la vista dall'arrivo. */
    private boolean riservato(int x, int z) {
        if (x > -16 && x < 16 && z > -30 && z < 57) {
            return true;
        }
        for (int[] libera : zoneLibere()) {
            if (Math.hypot(libera[0] - x, libera[1] - z) < libera[2]) {
                return true;
            }
        }
        for (double[] p : npc.values()) {
            if (Math.hypot(p[0] - x, p[2] - z) < 6) {
                return true;
            }
        }
        for (Scritta s : scritte) {
            if (Math.hypot(s.x() - x, s.z() - z) < 7) {
                return true;
            }
        }
        return false;
    }

    void verde() {
        List<Long> posti = new ArrayList<>(suolo);
        int alberi = 0;
        for (int prova = 0; prova < 40000 && alberi < 230; prova++) {
            long c = posti.get(caso.nextInt(posti.size()));
            int x = colonnaX(c);
            int z = colonnaZ(c);
            if (riservato(x, z)) {
                continue;
            }
            int tipo = caso.nextInt(10);
            if (tipo < 3 && prato(x, z, 2)) {
                cipresso(x, z);
            } else if (tipo < 5 && prato(x, z, 3)) {
                abete(x, z);
            } else if (tipo >= 5 && prato(x, z, 3)) {
                quercia(x, z, "oak", "oak_leaves");
            } else {
                continue;
            }
            alberi++;
        }
        String[] fiori = {"poppy", "dandelion", "cornflower", "allium", "oxeye_daisy", "azure_bluet"};
        for (long c : posti) {
            int x = colonnaX(c);
            int z = colonnaZ(c);
            if (!"grass_block".equals(in(x, 0, z)) || in(x, 1, z) != null) {
                continue;
            }
            int n = caso.nextInt(1000);
            // macchie di fiori dello stesso colore
            double macchia = Math.sin(x * 0.31) + Math.cos(z * 0.27);
            if (n < 14 && !riservato(x, z)) {
                cespuglio(x, z);
            } else if (n < 18 && !riservato(x, z) && prato(x, z, 1)) {
                masso(x, z);
            } else if (macchia > 1.35 && n < 520) {
                metti(x, 1, z, fiori[Math.floorMod((x >> 4) * 3 + (z >> 4), fiori.length)]);
            } else if (n > 880) {
                metti(x, 1, z, n > 975 ? "fern" : "short_grass");
            }
        }
        // fogliame che pende dai bordi
        for (long c : posti) {
            int x = colonnaX(c);
            int z = colonnaZ(c);
            if (roccia(x, z) == 0 || caso.nextInt(4) != 0) {
                continue;
            }
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int px = x + d[0];
                int pz = z + d[1];
                if (suolo.contains(colonna(px, pz))) {
                    continue;
                }
                int lungo = 1 + caso.nextInt(caso.nextInt(8) == 0 ? 12 : 5);
                for (int y = 0; y > -lungo; y--) {
                    metti(px, y, pz, "oak_leaves[persistent=true]");
                }
            }
        }
    }

    /** Un velo d'acqua finto (vetro colorato: l'acqua vera colerebbe all'infinito). */
    void cascata(int x, int z) {
        // si allontana dal centro fino al primo vuoto
        double passo = 1 / Math.hypot(x, z);
        double px = x;
        double pz = z;
        for (int i = 0; i < 60 && suolo.contains(colonna((int) Math.round(px), (int) Math.round(pz))); i++) {
            px += x * passo;
            pz += z * passo;
        }
        int cx = (int) Math.round(px);
        int cz = (int) Math.round(pz);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (suolo.contains(colonna(cx + dx, cz + dz)) || Math.abs(dx) + Math.abs(dz) > 2) {
                    continue;
                }
                int lungo = 34 - (Math.abs(dx) + Math.abs(dz)) * 6 + caso.nextInt(5);
                for (int y = 0; y >= -lungo; y--) {
                    metti(cx + dx, y, cz + dz, caso.nextInt(6) == 0 || y < -lungo + 3 ? "white_stained_glass"
                            : "light_blue_stained_glass");
                }
            }
        }
    }

    // ---------------- cielo ----------------

    private static boolean dentro(int dx, int dy, int dz, double rx, double ry, double rz) {
        double a = dx / (rx + 0.4);
        double b = dy / (ry + 0.4);
        double c = dz / (rz + 0.4);
        return a * a + b * b + c * c <= 1;
    }

    /** La superficie di un ellissoide. */
    void guscio(int cx, int cy, int cz, int rx, int ry, int rz, IntFunction<String> colore) {
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    if (dentro(dx, dy, dz, rx, ry, rz)
                            && !(dentro(dx + 1, dy, dz, rx, ry, rz) && dentro(dx - 1, dy, dz, rx, ry, rz)
                            && dentro(dx, dy + 1, dz, rx, ry, rz) && dentro(dx, dy - 1, dz, rx, ry, rz)
                            && dentro(dx, dy, dz + 1, rx, ry, rz) && dentro(dx, dy, dz - 1, rx, ry, rz))) {
                        metti(cx + dx, cy + dy, cz + dz, colore.apply(dx));
                    }
                }
            }
        }
    }

    /** Una linea di blocchi spessa "r". */
    void linea(double[] a, double[] b, double r, String blocco) {
        int passi = (int) Math.ceil(Math.max(1, Math.sqrt(Math.pow(b[0] - a[0], 2) + Math.pow(b[1] - a[1], 2)
                + Math.pow(b[2] - a[2], 2)) * 2));
        for (int i = 0; i <= passi; i++) {
            double t = i / (double) passi;
            palla(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, r, blocco);
        }
    }

    void palla(double x, double y, double z, double r, String blocco) {
        for (int px = (int) Math.floor(x - r); px <= Math.ceil(x + r); px++) {
            for (int py = (int) Math.floor(y - r); py <= Math.ceil(y + r); py++) {
                for (int pz = (int) Math.floor(z - r); pz <= Math.ceil(z + r); pz++) {
                    double d = (px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z);
                    if (d <= Math.max(0.3, r * r)) {
                        metti(px, py, pz, blocco);
                    }
                }
            }
        }
    }

    /** Un triangolo di blocchi: ali e vele. */
    void telo(double[] a, double[] b, double[] c, IntFunction<String> colore) {
        double lato = 0;
        for (int i = 0; i < 3; i++) {
            lato = Math.max(lato, Math.max(Math.abs(b[i] - a[i]), Math.max(Math.abs(c[i] - a[i]),
                    Math.abs(c[i] - b[i]))));
        }
        int n = (int) Math.ceil(lato * 2.5);
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= n - i; j++) {
                double u = i / (double) n;
                double v = j / (double) n;
                int x = (int) Math.round(a[0] + (b[0] - a[0]) * u + (c[0] - a[0]) * v);
                int y = (int) Math.round(a[1] + (b[1] - a[1]) * u + (c[1] - a[1]) * v);
                int z = (int) Math.round(a[2] + (b[2] - a[2]) * u + (c[2] - a[2]) * v);
                metti(x, y, z, colore.apply(y));
            }
        }
    }

    void mongolfiera(int cx, int cy, int cz, String uno, String due) {
        guscio(cx, cy, cz, 7, 8, 7, dx -> Math.floorMod(dx, 4) < 2 ? uno : due);
        anello(cx, cy, cz, 7, () -> "gold_block");
        for (int dx : new int[]{-2, 2}) {
            for (int dz : new int[]{-2, 2}) {
                riempi(cx + dx, cy - 12, cz + dz, cx + dx, cy - 8, cz + dz, "dark_oak_fence");
            }
        }
        riempi(cx - 2, cy - 14, cz - 2, cx + 2, cy - 14, cz + 2, "spruce_planks");
        muri(cx - 2, cy - 13, cz - 2, cx + 2, cy - 13, cz + 2, "stripped_spruce_log[axis=x]");
        metti(cx, cy - 9, cz, "lantern[hanging=true]");
    }

    /**
     * Un veliero volante lungo l'asse x, con la prua a est. "lungo" è metà lunghezza,
     * "largo" metà larghezza; il ponte è alla quota y.
     */
    void veliero(int cx, int y, int cz, int lungo, int largo, boolean vele) {
        for (int dx = -lungo; dx <= lungo; dx++) {
            double t = dx / (double) lungo;
            double mezzo = largo * Math.pow(Math.max(0, 1 - Math.pow(Math.abs(t), t < 0 ? 4 : 2.2)), 0.62);
            int w = (int) Math.round(mezzo);
            int chiglia = (int) Math.round(2 + (1 - t * t) * largo * 0.8);
            for (int k = 0; k <= chiglia; k++) {
                int qui = (int) Math.round(mezzo * Math.sqrt(Math.max(0, 1 - Math.pow(k / (chiglia + 0.6), 2))));
                int sotto = k == chiglia ? -1 : (int) Math.round(mezzo
                        * Math.sqrt(Math.max(0, 1 - Math.pow((k + 1) / (chiglia + 0.6), 2))));
                String fasciame = k == 1 ? "gold_block" : k == 2 ? "mangrove_planks"
                        : k % 2 == 0 ? "dark_oak_planks" : "spruce_planks";
                for (int dz = -qui; dz <= qui; dz++) {
                    if (k > 0 && (Math.abs(dz) >= Math.max(0, sotto) || k == chiglia)) {
                        metti(cx + dx, y - k, cz + dz, fasciame);
                    }
                }
            }
            for (int dz = -w; dz <= w; dz++) {
                suolo.add(colonna(cx + dx, cz + dz));
                metti(cx + dx, y, cz + dz, "spruce_planks");
                boolean orlo = Math.abs(dz) == w || Math.abs(dx) == lungo
                        || Math.abs(dz) >= (int) Math.round(largo * Math.pow(Math.max(0, 1
                        - Math.pow(Math.abs((dx + Math.signum(dx)) / (double) lungo), t < 0 ? 4 : 2.2)), 0.62));
                if (orlo) {
                    metti(cx + dx, y + 1, cz + dz, "dark_oak_planks");
                    metti(cx + dx, y + 2, cz + dz, "dark_oak_fence");
                }
            }
        }
        // castello di poppa
        int x1 = cx - lungo + 1;
        int x2 = cx - lungo + Math.max(5, lungo / 3);
        int w = Math.max(1, largo - 2);
        muri(x1, y + 1, cz - w, x2, y + 4, cz + w, "dark_oak_planks");
        for (int x = x1 + 1; x < x2; x += 2) {
            for (int z : new int[]{cz - w, cz + w}) {
                riempi(x, y + 2, z, x, y + 3, z, "yellow_stained_glass");
            }
        }
        riempi(x1 - 1, y + 5, cz - w - 1, x2, y + 5, cz + w + 1, "spruce_planks");
        muri(x1 - 1, y + 6, cz - w - 1, x2, y + 6, cz + w + 1, "dark_oak_fence");
        metti(x1 - 1, y + 7, cz, "lantern[hanging=false]");
        // bompresso e fanale di prua
        linea(new double[]{cx + lungo, y + 2, cz}, new double[]{cx + lungo + largo + 2, y + 6, cz}, 0.5,
                "stripped_dark_oak_log[axis=x]");
        metti(cx + lungo + largo + 2, y + 5, cz, "lantern[hanging=true]");
        if (!vele) {
            return;
        }
        int[] alberi = {-lungo / 5, lungo / 2};
        for (int i = 0; i < 2; i++) {
            int x = cx + alberi[i];
            int cima = y + (i == 0 ? largo * 4 : largo * 3);
            // vela latina, un po' gonfia
            int boma = x + (i == 0 ? lungo / 2 + 1 : lungo / 2 - 1);
            for (int gonfio = 0; gonfio < 1; gonfio++) {
                telo(new double[]{x + 1, cima - 1, cz}, new double[]{x + 1, y + 7, cz},
                        new double[]{boma, y + 7, cz + 2},
                        h -> Math.floorMod(h, 6) < 2 ? "red_wool" : "white_wool");
            }
            linea(new double[]{x, y + 6, cz}, new double[]{boma, y + 6, cz + 2}, 0.5, "dark_oak_planks");
            riempi(x, y + 1, cz, x, cima + 1, cz, "stripped_dark_oak_log[axis=y]");
            // vela quadra di dietro
            telo(new double[]{x - 1, cima - 3, cz}, new double[]{x - 1, y + 9, cz},
                    new double[]{x - lungo / 3, cima - 5, cz - 1}, h -> "white_wool");
            metti(x, cima + 2, cz, "gold_block");
            for (int k = 1; k <= 5; k++) {
                riempi(x - k, cima + 2 - (k > 3 ? 1 : 0), cz, x - k, cima + 3 - (k > 2 ? 1 : 0), cz,
                        k % 2 == 0 ? "yellow_wool" : "red_wool");
            }
        }
    }

    /** Il pallone allungato, con le costole d'oro e i timoni a poppa (ovest). */
    void pallone(int cx, int cy, int cz, int lungo, int raggio, String stoffa, String fascia) {
        guscio(cx, cy, cz, lungo, raggio, raggio,
                dx -> Math.floorMod(dx, 8) == 0 ? "gold_block" : Math.floorMod(dx + 4, 8) < 2 ? fascia : stoffa);
        double x = cx - lungo + 2;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            telo(new double[]{x + 3, cy + d[0] * raggio * 0.5, cz + d[1] * raggio * 0.5},
                    new double[]{x - 4, cy + d[0] * (raggio + 3), cz + d[1] * (raggio + 3)},
                    new double[]{x - 3, cy, cz}, h -> fascia);
        }
    }

    /** Il drago rosso in volo, col muso a est; (ox, oy, oz) è il petto. */
    void drago(int ox, int oy, int oz) {
        double[][] schiena = {{-40, 2, 8}, {-33, -6, 5}, {-24, -8, -1}, {-14, -5, -2}, {-7, -2, 0}, {0, 0, 0},
                {6, 2, 0}, {10, 7, 1}, {13, 12, 3}, {18, 13, 5}, {21, 12, 6}};
        double[] raggi = {0.5, 1.0, 1.6, 2.6, 3.8, 4.1, 3.0, 2.2, 2.0, 1.9, 1.9};
        List<double[]> punti = new ArrayList<>();
        for (int i = 0; i + 1 < schiena.length; i++) {
            double[] p0 = schiena[Math.max(0, i - 1)];
            double[] p1 = schiena[i];
            double[] p2 = schiena[i + 1];
            double[] p3 = schiena[Math.min(schiena.length - 1, i + 2)];
            for (int s = 0; s < 12; s++) {
                double t = s / 12.0;
                double[] p = new double[4];
                for (int k = 0; k < 3; k++) {
                    p[k] = 0.5 * (2 * p1[k] + (p2[k] - p0[k]) * t + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t * t
                            + (3 * p1[k] - p0[k] - 3 * p2[k] + p3[k]) * t * t * t);
                }
                p[3] = raggi[i] + (raggi[i + 1] - raggi[i]) * t;
                punti.add(p);
            }
        }
        for (double[] p : punti) {
            double r = p[3];
            double x = ox + p[0];
            double y = oy + p[1];
            double z = oz + p[2];
            palla(x, y, z, r, "red_nether_bricks");
        }
        // pancia chiara, squame e cresta
        int k = 0;
        for (double[] p : punti) {
            int x = (int) Math.round(ox + p[0]);
            int z = (int) Math.round(oz + p[2]);
            int sotto = (int) Math.round(oy + p[1] - p[3] * 0.85);
            for (int dz = -1; dz <= 1; dz++) {
                if (in(x, sotto, z + dz) != null && p[3] > 1.4) {
                    metti(x, sotto, z + dz, x % 2 == 0 ? "yellow_terracotta" : "orange_terracotta");
                }
            }
            if (k % 5 == 0 && k > 6 && k < punti.size() - 8) {
                int su = (int) Math.floor(oy + p[1] + p[3]) + 1;
                metti(x, su, z, "gold_block");
                if (p[3] > 2) {
                    metti(x - 1, su + 1, z, "gold_block");
                }
            }
            k++;
        }
        // punta della coda
        telo(new double[]{ox - 40, oy + 2, oz + 8}, new double[]{ox - 47, oy + 7, oz + 10},
                new double[]{ox - 45, oy - 1, oz + 9}, h -> "gold_block");
        // testa
        int hx = ox + 21;
        int hy = oy + 12;
        int hz = oz + 6;
        riempi(hx, hy - 1, hz - 2, hx + 4, hy + 2, hz + 2, "red_nether_bricks");
        riempi(hx + 5, hy, hz - 1, hx + 9, hy + 1, hz + 1, "red_nether_bricks");
        riempi(hx + 3, hy - 3, hz - 1, hx + 8, hy - 3, hz + 1, "mangrove_planks");
        riempi(hx + 2, hy - 2, hz - 1, hx + 3, hy - 2, hz + 1, "red_nether_bricks");
        for (int x = hx + 5; x <= hx + 9; x += 2) {
            metti(x, hy - 1, hz - 1, "bone_block");
            metti(x, hy - 1, hz + 1, "bone_block");
            metti(x, hy - 2, hz + 1, "bone_block");
        }
        metti(hx + 9, hy + 2, hz - 1, "polished_blackstone");
        metti(hx + 9, hy + 2, hz + 1, "polished_blackstone");
        for (int lato : new int[]{-1, 1}) {
            metti(hx + 3, hy + 1, hz + lato * 2, "glowstone");
            metti(hx + 4, hy + 1, hz + lato * 2, "glowstone");
            riempi(hx + 3, hy + 3, hz + lato * 2, hx + 4, hy + 3, hz + lato * 2, "mangrove_planks");
            linea(new double[]{hx + 2, hy + 3, hz + lato * 2}, new double[]{hx - 4, hy + 7, hz + lato * 3}, 0.5,
                    "bone_block");
        }
        // fiammata
        for (int i = 0; i < 260; i++) {
            double t = Math.sqrt(caso.nextDouble());
            double x = hx + 9 + t * 15;
            double y = hy - 1.5 - t * 6 + (caso.nextDouble() - 0.5) * t * 6;
            double z = hz + t * 5 + (caso.nextDouble() - 0.5) * t * 6;
            palla(x, y, z, 0.5, t < 0.3 ? "glowstone" : caso.nextBoolean() ? "orange_stained_glass"
                    : t < 0.75 ? "yellow_stained_glass" : "red_stained_glass");
        }
        // ali
        for (int lato : new int[]{-1, 1}) {
            double[] spalla = {ox, oy + 2, oz + lato * 3};
            // l'ala dalla parte di chi guarda sta più alta, così si vede intera
            int su = lato > 0 ? 3 : 0;
            double[] polso = {ox - 3, oy + 17 + su, oz + lato * 11};
            double[][] dita = {{ox + 8, oy + 25 + su, oz + lato * 20}, {ox - 8, oy + 20 + su, oz + lato * 24},
                    {ox - 21, oy + 13 + su, oz + lato * 20}, {ox - 24, oy + 4, oz + lato * 12}};
            double[] fianco = {ox - 13, oy - 1, oz + lato * 3};
            String[] pelle = {"red_wool", "red_wool"};
            for (int i = 0; i < dita.length; i++) {
                double[] a = dita[i];
                double[] b = i + 1 < dita.length ? dita[i + 1] : fianco;
                // il bordo fra due dita rientra a festone
                double[] m = new double[3];
                for (int j = 0; j < 3; j++) {
                    m[j] = (a[j] + b[j]) / 2 * 0.76 + polso[j] * 0.24;
                }
                int n = i;
                telo(polso, a, m, h -> n % 2 == 0 ? pelle[0] : "mangrove_planks");
                telo(polso, m, b, h -> n % 2 == 0 ? pelle[1] : "mangrove_planks");
            }
            telo(spalla, polso, fianco, h -> "red_wool");
            linea(spalla, polso, 1.2, "red_nether_bricks");
            for (double[] dito : dita) {
                linea(polso, dito, 0.5, "polished_blackstone");
                metti((int) dito[0], (int) dito[1] + 1, (int) dito[2], "bone_block");
            }
            // zampe
            linea(new double[]{ox + 2, oy - 2, oz + lato * 3}, new double[]{ox + 4, oy - 7, oz + lato * 4}, 1.1,
                    "red_nether_bricks");
            linea(new double[]{ox - 13, oy - 5, oz - 2 + lato * 3}, new double[]{ox - 11, oy - 11,
                    oz - 2 + lato * 4}, 1.1, "red_nether_bricks");
            metti(ox + 5, oy - 8, oz + lato * 4, "bone_block");
            metti(ox - 10, oy - 12, oz - 2 + lato * 4, "bone_block");
        }
    }

    /** Uno scoglio che galleggia da solo, con un albero sopra. */
    void scoglio(int cx, int cy, int cz, int r, boolean albero) {
        for (int k = 0; k <= r * 2; k++) {
            double qui = r * Math.pow(1 - k / (r * 2.0 + 1), 0.8);
            int y = cy - k;
            int n = (int) Math.ceil(qui);
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    if (nelDisco(dx, dz, qui) && caso.nextInt(12) > 0) {
                        metti(cx + dx, y, cz + dz, k == 0 ? "grass_block" : k == 1 ? "dirt"
                                : pietra(cx + dx, -12 - k * 3, cz + dz));
                    }
                }
            }
        }
        if (albero) {
            int alto = 4;
            riempi(cx, cy + 1, cz, cx, cy + alto, cz, "oak_log[axis=y]");
            fogliame(cx, cy + alto + 1, cz, 2.6, 2.1, "oak_leaves");
        } else {
            metti(cx, cy + 1, cz, "chiseled_stone_bricks");
            metti(cx, cy + 2, cz, "amethyst_block");
            metti(cx, cy + 3, cz, "sea_lantern");
        }
    }

    void nuvola(int cx, int cy, int cz, int r) {
        int[][] sbuffi = {{0, 0, 0, r}, {r, -1, 2, r * 2 / 3}, {-r, -1, -1, r * 3 / 4}, {2, 2, -2, r / 2}};
        for (int[] s : sbuffi) {
            int rx = Math.max(2, s[3]);
            guscio(cx + s[0], cy + s[1], cz + s[2], rx, Math.max(1, rx / 3), Math.max(2, rx * 2 / 3),
                    dx -> "white_wool");
        }
    }
}
