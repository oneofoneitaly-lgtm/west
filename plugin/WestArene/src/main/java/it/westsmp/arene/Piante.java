package it.westsmp.arene;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** I disegni di arene, pista, miniere e parkour: solo numeri, senza Minecraft. */
final class Piante {

    record Punto(int x, int y, int z) {
    }

    /** Un posto dove mettere un giocatore o un mostro. */
    record Posto(double x, double y, double z, float guarda) {
    }

    static final int QUOTA = 100;

    private Piante() {
    }

    private static void riempi(Map<Punto, String> m, int ax, int ay, int az, int bx, int by, int bz, String b) {
        for (int x = ax; x <= bx; x++) {
            for (int y = ay; y <= by; y++) {
                for (int z = az; z <= bz; z++) {
                    m.put(new Punto(x, y, z), b);
                }
            }
        }
    }

    // ---------------- duelli ----------------

    static final int ARENE = 3;
    static final int ARENA_RAGGIO = 12;
    static final Posto DUELLO_UNO = new Posto(-8.5, 0, 0.5, -90);
    static final Posto DUELLO_DUE = new Posto(9.5, 0, 0.5, 90);

    static Punto origineArena(int i) {
        return new Punto(i * 80, QUOTA, 0);
    }

    static Map<Punto, String> arena() {
        Map<Punto, String> m = new LinkedHashMap<>();
        int r = ARENA_RAGGIO;
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                boolean muro = Math.abs(x) > r || Math.abs(z) > r;
                m.put(new Punto(x, -1, z), !muro && x % 6 == 0 && z % 6 == 0 ? "glowstone" : "smooth_sandstone");
                if (muro) {
                    riempi(m, x, 0, z, x, 2, z, "cut_sandstone");
                    riempi(m, x, 3, z, x, 8, z, "barrier");
                }
                m.put(new Punto(x, 9, z), "barrier");
            }
        }
        for (int x : new int[]{-4, 4}) {
            for (int z : new int[]{-5, 5}) {
                riempi(m, x, 0, z, x, 1, z, "stripped_oak_log");
            }
        }
        return m;
    }

    // ---------------- pista dei cavalli ----------------

    static final Punto PISTA = new Punto(0, QUOTA, 500);
    static final int RETTILINEO = 30;
    static final int CURVA = 24;
    static final int META_PISTA = 4;
    static final int GIRI = 2;
    static final int MAX_CAVALIERI = 6;
    /** Da passare in ordine a ogni giro; l'ultimo è il traguardo. */
    static final double[][] TRAGUARDI = {
            {RETTILINEO + CURVA, 0}, {0, -CURVA}, {-RETTILINEO - CURVA, 0}, {0, CURVA}};

    /** Distanza dalla linea di mezzo della pista (0 = al centro della corsia). */
    static double fuoriCentro(double x, double z) {
        double sulSegmento = Math.max(-RETTILINEO, Math.min(RETTILINEO, x));
        return Math.abs(Math.hypot(x - sulSegmento, z) - CURVA);
    }

    static Map<Punto, String> pista() {
        Map<Punto, String> m = new LinkedHashMap<>();
        int maxX = RETTILINEO + CURVA + META_PISTA + 2;
        int maxZ = CURVA + META_PISTA + 2;
        for (int x = -maxX; x <= maxX; x++) {
            for (int z = -maxZ; z <= maxZ; z++) {
                double d = fuoriCentro(x, z);
                if (d <= META_PISTA) {
                    boolean linea = x == 0 && z > 0;
                    m.put(new Punto(x, -1, z), linea ? (z % 2 == 0 ? "white_wool" : "black_wool")
                            : x % 8 == 0 && d < 0.6 ? "glowstone" : "coarse_dirt");
                    // soffitto invisibile: dalla pista non si esce
                    m.put(new Punto(x, 6, z), "barrier");
                } else if (d <= META_PISTA + 1.5) {
                    m.put(new Punto(x, -1, z), "coarse_dirt");
                    riempi(m, x, 0, z, x, 1, z, "stripped_spruce_log");
                    riempi(m, x, 2, z, x, 5, z, "barrier");
                }
            }
        }
        return m;
    }

    static Posto partenza(int i) {
        return new Posto(-3.5 - 3 * (i / 2), 0, CURVA + (i % 2 == 0 ? -1.5 : 2.5), -90);
    }

    /** Il traguardo è vicino abbastanza da contare? */
    static boolean passato(int traguardo, double x, double z) {
        double[] t = TRAGUARDI[traguardo % TRAGUARDI.length];
        return Math.hypot(x - t[0], z - t[1]) <= 7;
    }

    // ---------------- miniere abbandonate ----------------

    static final int MINIERE = 3;
    /** Stanze: 0 ingresso, 1-3 combattimento, 4 capo. */
    static final int STANZE = 5;
    static final int PASSO = 17;
    static final Posto INGRESSO = new Posto(3.5, 0, 0.5, -90);

    static Punto origineMiniera(int i) {
        return new Punto(0, QUOTA, 1000 + i * 80);
    }

    static Map<Punto, String> miniera() {
        Map<Punto, String> m = new LinkedHashMap<>();
        int fine = STANZE * PASSO;
        for (int x = 0; x <= fine; x++) {
            for (int z = -9; z <= 9; z++) {
                boolean parete = x % PASSO == 0 || Math.abs(z) == 9;
                m.put(new Punto(x, -1, z), (x + 3 * Math.abs(z)) % 11 == 0 ? "gravel" : "cobbled_deepslate");
                if (x % PASSO == 8 && z % 4 == 0 && Math.abs(z) < 9) {
                    m.put(new Punto(x, -1, z), "glowstone");
                }
                m.put(new Punto(x, 6, z), "deepslate");
                if (parete) {
                    for (int y = 0; y <= 5; y++) {
                        boolean vena = Math.floorMod(x * 7 + y * 13 + z * 5, 23) == 0;
                        m.put(new Punto(x, y, z), vena ? "deepslate_gold_ore" : "deepslate_bricks");
                    }
                }
            }
        }
        for (int k = 0; k < STANZE; k++) {
            int mezzo = k * PASSO + 6;
            for (int z : new int[]{-6, 6}) {
                riempi(m, mezzo, 0, z, mezzo, 5, z, "stripped_oak_log");
            }
            riempi(m, mezzo, 5, -5, mezzo, 5, 5, "oak_planks");
            m.put(new Punto(mezzo, 4, -3), "lantern[hanging=true]");
            m.put(new Punto(mezzo, 4, 3), "lantern[hanging=true]");
        }
        // passaggi fra le stanze: il primo è aperto, gli altri chiusi da sbarre
        for (int k = 0; k < STANZE - 1; k++) {
            for (Punto p : cancello(k)) {
                m.put(p, k == 0 ? "air" : "iron_bars[north=true,south=true]");
            }
        }
        return m;
    }

    /** I blocchi del passaggio fra la stanza k e la k+1. */
    static List<Punto> cancello(int k) {
        List<Punto> lista = new ArrayList<>();
        for (int z = -1; z <= 1; z++) {
            for (int y = 0; y <= 2; y++) {
                lista.add(new Punto((k + 1) * PASSO, y, z));
            }
        }
        return lista;
    }

    static List<Posto> mostri(int stanza) {
        int inizio = stanza * PASSO;
        List<Posto> lista = new ArrayList<>();
        for (double[] p : new double[][]{{12.5, 0.5}, {11.5, -4.5}, {11.5, 5.5}, {14.5, -2.5}, {14.5, 3.5},
                {10.5, -1.5}, {10.5, 2.5}, {13.5, -6.5}, {13.5, 7.5}}) {
            lista.add(new Posto(inizio + p[0], 0, p[1], 90));
        }
        return lista;
    }

    // ---------------- la cripta delle ondate ----------------

    static final int CRIPTE = 2;
    static final int CRIPTA_RAGGIO = 14;
    static final Posto CRIPTA_INGRESSO = new Posto(0.5, 0, 0.5, 0);
    /** lungo i bordi, lontano da chi entra */
    static final List<Posto> CRIPTA_MOSTRI = List.of(
            new Posto(-10.5, 0, -10.5, -45), new Posto(11.5, 0, 11.5, 135), new Posto(11.5, 0, -10.5, 45),
            new Posto(-10.5, 0, 11.5, -135), new Posto(0.5, 0, -11.5, 0), new Posto(0.5, 0, 12.5, 180),
            new Posto(-11.5, 0, 0.5, -90), new Posto(12.5, 0, 0.5, 90));

    static Punto origineCripta(int i) {
        return new Punto(i * 80, QUOTA, 2000);
    }

    static Map<Punto, String> cripta() {
        Map<Punto, String> m = new LinkedHashMap<>();
        int r = CRIPTA_RAGGIO;
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                boolean parete = Math.abs(x) > r || Math.abs(z) > r;
                boolean luce = x % 7 == 0 && z % 7 == 0;
                m.put(new Punto(x, -1, z), luce ? "shroomlight"
                        : Math.floorMod(x * 5 + z * 3, 13) == 0 ? "cracked_deepslate_tiles" : "deepslate_tiles");
                // il soffitto pieno: i non morti non devono bruciare al sole
                m.put(new Punto(x, 6, z), luce ? "shroomlight" : "polished_blackstone_bricks");
                if (parete) {
                    for (int y = 0; y <= 5; y++) {
                        boolean teschio = y == 2 && Math.floorMod(x + z, 8) == 0;
                        m.put(new Punto(x, y, z), teschio ? "chiseled_polished_blackstone"
                                : "polished_blackstone_bricks");
                    }
                }
            }
        }
        for (int x : new int[]{-7, 7}) {
            for (int z : new int[]{-7, 7}) {
                riempi(m, x, 0, z, x, 5, z, "polished_basalt");
                m.put(new Punto(x + (x < 0 ? 1 : -1), 2, z), "soul_lantern");
                m.put(new Punto(x + (x < 0 ? 1 : -1), 1, z), "cobbled_deepslate_wall");
                m.put(new Punto(x + (x < 0 ? 1 : -1), 0, z), "cobbled_deepslate_wall");
            }
        }
        return m;
    }

    // ---------------- parkour in lobby ----------------

    static final int SALTI = 36;
    static final int[] CHECKPOINT = {0, 9, 18, 27};
    /** centro della spirale: quello di partenza (accanto alla vecchia isola) */
    static final int CENTRO_X = 85;
    static final int CENTRO_Z = 0;
    static final int RAGGIO = 14;

    /** Una piattaforma: centro, mezzo lato (0 = un blocco) e materiale. */
    record Piattaforma(int x, int y, int z, int meta, String blocco) {
    }

    /** Una spirale accanto all'isola: coordinate riferite alla quota della lobby. */
    static List<Piattaforma> parkour() {
        return parkour(CENTRO_X, CENTRO_Z);
    }

    static List<Piattaforma> parkour(int cx, int cz) {
        List<Piattaforma> lista = new ArrayList<>();
        double angolo = Math.PI;
        double passo = 2 * Math.asin(3.2 / (2 * RAGGIO));
        String[] colori = {"orange_terracotta", "red_sandstone", "acacia_planks", "yellow_terracotta"};
        for (int i = 0; i <= SALTI; i++) {
            int x = (int) Math.round(cx + RAGGIO * Math.cos(angolo));
            int z = (int) Math.round(cz + RAGGIO * Math.sin(angolo));
            boolean estremo = i == 0 || i == SALTI;
            String blocco = i == 0 ? "emerald_block" : i == SALTI ? "diamond_block"
                    : checkpoint(i) ? "gold_block" : colori[i % colori.length];
            lista.add(new Piattaforma(x, 1 + i / 2, z, estremo ? 1 : 0, blocco));
            // dopo e prima delle piattaforme grandi il passo è un po' più lungo
            angolo += i == 0 || i == SALTI - 1 ? passo * 1.2 : passo;
        }
        return lista;
    }

    static boolean checkpoint(int i) {
        for (int c : CHECKPOINT) {
            if (c == i) {
                return true;
            }
        }
        return false;
    }

    /** Su quale piattaforma sta appoggiato chi si trova qui, oppure -1. */
    static int tappa(List<Piattaforma> percorso, double x, double y, double z) {
        for (int i = 0; i < percorso.size(); i++) {
            Piattaforma p = percorso.get(i);
            if (Math.abs(y - (p.y() + 1)) < 0.05 && Math.abs(x - (p.x() + 0.5)) <= p.meta() + 0.8
                    && Math.abs(z - (p.z() + 0.5)) <= p.meta() + 0.8) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Avanzamento nel parkour.
     *
     * @param preso ultimo checkpoint preso (indice in CHECKPOINT)
     * @return nuovo checkpoint preso, SALTI se è arrivato in fondo, altrimenti lo stesso di prima
     */
    static int avanza(int preso, int tappa) {
        if (preso + 1 < CHECKPOINT.length && tappa == CHECKPOINT[preso + 1]) {
            return preso + 1;
        }
        return tappa == SALTI && preso == CHECKPOINT.length - 1 ? SALTI : preso;
    }
}
