package it.westsmp.lobby;

import java.util.List;

/**
 * Lo spawn: un regno su isole volanti. A nord il castello sull'altura, al centro il borgo
 * con la fontana, ai lati le isole delle scuderie, dell'arena e del parkour; sopra, il drago
 * e i velieri volanti.
 * Coordinate relative al centro; y = 0 è il terreno, la z negativa è il nord.
 */
final class Regno extends Paesaggio {

    /** area che contiene tutto */
    static final int LIMITE = 140;
    static final int FONDO = -72;
    static final int CIMA = 86;

    static final double[] ARRIVO = {0.5, 1, 48.5};
    static final float ARRIVO_GUARDA = 180f;
    static final double[] PORTALE = {42, 1, -33, 49, 10, -32};
    static final int[] AFK = {50, 1, -10};
    static final int AFK_RAGGIO = 6;
    static final int[] PARKOUR = {-66, 70};

    /** il piano del castello */
    private static final int ALTURA = 8;

    private static final List<Isolotto> ISOLE = List.of(
            new Isolotto(0, -6, 66, 70, 62),
            new Isolotto(0, -56, 48, 32, 44),
            new Isolotto(-96, -4, 25, 24, 40),
            new Isolotto(96, 6, 25, 25, 40),
            new Isolotto(-66, 70, 23, 22, 34));

    static Regno progetta() {
        Regno r = new Regno();
        r.isole(LIMITE);
        r.altura();
        r.strade();
        r.piazza();
        r.castello();
        r.taverna();
        r.borgo();
        r.padiglioneCasse();
        r.padiglioneVip();
        r.mercato();
        r.portaleAntico();
        r.giardino();
        r.miniera();
        r.fattoria();
        r.scuderie();
        r.arena();
        r.approdo();
        r.rovine();
        r.scritte();
        r.personaggi();
        r.parapetti();
        r.lampioni();
        r.ciliegi();
        r.verde();
        r.cascate();
        r.cielo();
        r.collega();
        r.versoCasse = -90f;
        r.parkour = PARKOUR;
        return r;
    }

    @Override
    List<Isolotto> isolotti() {
        return ISOLE;
    }

    @Override
    List<int[]> zoneLibere() {
        // il percorso del parkour e il gazebo
        return List.of(new int[]{PARKOUR[0], PARKOUR[1], 24}, new int[]{AFK[0], AFK[2], 10});
    }

    @Override
    double[] arrivo() {
        return ARRIVO;
    }

    @Override
    float arrivoGuarda() {
        return ARRIVO_GUARDA;
    }

    @Override
    double[] portale() {
        return PORTALE;
    }

    @Override
    int[] afk() {
        return AFK;
    }

    @Override
    int afkRaggio() {
        return AFK_RAGGIO;
    }

    @Override
    int caduta() {
        return -14;
    }

    // ---------------- strade e piazza ----------------

    private void strade() {
        ponte(-58, -4, -77, -4);
        ponte(58, 6, 76, 6);
        ponte(-37, 40, -55, 59);
        // la via maestra, dall'approdo alla piazza e dalla piazza al castello
        for (int x = -5; x <= 5; x++) {
            for (int z = -28; z <= 42; z++) {
                metti(x, 0, z, Math.abs(x) == 5 ? "polished_andesite"
                        : Math.abs(x) == 4 ? "stone_bricks" : selciato());
            }
        }
        sentiero(-8, -2, -16, -16);
        sentiero(-16, -16, -42, -17);
        sentiero(-42, -17, -60, -4);
        sentiero(-34, -17, -48, -19);
        sentiero(-8, -4, -20, -4);
        sentiero(-10, 12, -18, 19);
        sentiero(-10, 8, -45, 8);
        sentiero(-45, 8, -45, 22);
        sentiero(8, -2, 24, -14);
        sentiero(24, -14, 45, -27);
        sentiero(10, 10, 24, 13);
        sentiero(24, 13, 46, 12);
        sentiero(46, 12, 60, 6);
        sentiero(30, -14, 44, -11);
        sentiero(4, 26, 34, 25);
        sentiero(-4, 38, -37, 40);
    }

    private void piazza() {
        int cz = 6;
        for (int x = -15; x <= 15; x++) {
            for (int z = -15; z <= 15; z++) {
                double d = Math.hypot(x, z);
                if (d > 14.4) {
                    continue;
                }
                int ax = Math.abs(x);
                int az = Math.abs(z);
                boolean raggio = ax + az * 4 <= 13 || az + ax * 4 <= 13 || Math.abs(ax - az) <= 0 && ax <= 9;
                String blocco = d > 13.2 ? "polished_andesite" : d > 11.8 ? selciato()
                        : d > 10.7 ? "polished_deepslate" : raggio ? "andesite"
                        : d > 7.6 ? "stone_bricks" : "polished_andesite";
                metti(x, 0, cz + z, blocco);
            }
        }
        // la vasca
        disco(0, 0, cz, 5.4, () -> "calcite");
        disco(0, 1, cz, 5.4, () -> "water[level=0]");
        anello(0, 1, cz, 6.3, () -> "stone_bricks");
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                if (sulBordo(dx, dz, 7.2) && in(dx, 1, cz + dz) == null) {
                    metti(dx, 1, cz + dz, scala("stone_brick", alCentro(dx, dz), false));
                }
            }
        }
        for (int[] p : new int[][]{{5, 4}, {-5, 4}, {5, -4}, {-5, -4}}) {
            metti(p[0], 2, cz + p[1], "chiseled_stone_bricks");
            metti(p[0], 3, cz + p[1], "lantern[hanging=false]");
        }
        statua(cz);
        for (int i = -1; i <= 1; i++) {
            for (int lato : new int[]{-1, 1}) {
                metti(lato * 10, 1, cz + i + 5, scala("spruce", lato < 0 ? "west" : "east", false));
                metti(lato * 10, 1, cz + i - 5, scala("spruce", lato < 0 ? "west" : "east", false));
            }
        }
    }

    /** Il cavaliere sul destriero impennato, in mezzo alla fontana. */
    private void statua(int cz) {
        impasto(-2, 1, cz - 2, 2, 2, cz + 2, this::muratura);
        anello(0, 3, cz, 2.4, () -> "stone_brick_slab[type=bottom]");
        riempi(-1, 3, cz - 1, 1, 4, cz + 1, "chiseled_stone_bricks");
        metti(0, 3, cz + 2, "gold_block");
        String c = "waxed_oxidized_copper";
        // zampe dietro piantate, zampe davanti alzate
        riempi(-1, 5, cz - 2, -1, 7, cz - 2, c);
        riempi(1, 5, cz - 2, 1, 7, cz - 2, c);
        riempi(-1, 8, cz - 2, 1, 9, cz - 1, c);
        riempi(-1, 9, cz, 1, 10, cz, c);
        riempi(-1, 10, cz + 1, 1, 11, cz + 1, c);
        metti(-1, 9, cz + 2, c);
        metti(-1, 8, cz + 3, c);
        metti(1, 10, cz + 2, c);
        metti(1, 10, cz + 3, c);
        metti(1, 9, cz + 3, c);
        // collo, testa, criniera e coda
        riempi(0, 12, cz + 1, 0, 13, cz + 2, c);
        riempi(0, 14, cz + 2, 0, 14, cz + 3, c);
        metti(0, 15, cz + 2, c);
        riempi(0, 12, cz, 0, 14, cz, "waxed_oxidized_cut_copper");
        riempi(0, 6, cz - 3, 0, 8, cz - 3, "waxed_oxidized_cut_copper");
        // cavaliere con l'elmo, il mantello rosso e la spada alzata
        riempi(0, 11, cz - 1, 0, 13, cz - 1, "iron_block");
        metti(0, 14, cz - 1, "gold_block");
        metti(0, 15, cz - 1, "red_wool");
        riempi(-1, 9, cz - 3, 1, 12, cz - 2, "red_wool");
        riempi(0, 12, cz - 2, 0, 13, cz - 2, "red_wool");
        metti(-1, 12, cz - 1, "gold_block");
        metti(1, 13, cz - 1, "iron_block");
        metti(2, 14, cz - 1, "iron_block");
        metti(2, 15, cz - 1, "gold_block");
        riempi(2, 16, cz - 1, 2, 18, cz - 1, "end_rod[facing=up]");
    }

    // ---------------- il castello ----------------

    /** L'altura di roccia con i muraglioni e la scalinata. */
    private void altura() {
        for (int x = -33; x <= 33; x++) {
            for (int z = -76; z <= -36; z++) {
                if (!suolo.contains(colonna(x, z))) {
                    continue;
                }
                boolean bordo = Math.abs(x) >= 32 || z <= -75 || z >= -37;
                if (bordo) {
                    for (int y = 1; y < ALTURA; y++) {
                        metti(x, y, z, y <= 2 ? zoccolo() : y == 6 ? "polished_andesite" : muratura());
                    }
                }
                metti(x, ALTURA, z, bordo ? "polished_andesite" : selciato());
            }
        }
        // contrafforti del muraglione
        for (int x : new int[]{-30, -21, -12, 12, 21, 30}) {
            contrafforte(x, -35, "north", 6);
        }
        for (int z = -66; z <= -40; z += 9) {
            contrafforte(-34, z, "east", 6);
            contrafforte(34, z, "west", 6);
        }
        stendardo(-17, 2, -35, true, 6, "red_wool");
        stendardo(17, 2, -35, true, 6, "red_wool");
        stendardo(-26, 2, -35, true, 6, "blue_wool");
        stendardo(26, 2, -35, true, 6, "blue_wool");
        // la scalinata
        for (int i = 0; i < ALTURA; i++) {
            int z = -28 - i;
            for (int x = -7; x <= 7; x++) {
                for (int y = 1; y <= i; y++) {
                    metti(x, y, z, muratura());
                }
                if (Math.abs(x) <= 5) {
                    metti(x, i + 1, z, scala("stone_brick", "north", false));
                } else {
                    // balaustra a gradoni
                    metti(x, i + 1, z, muratura());
                    metti(x, i + 2, z, Math.abs(x) == 6 ? "stone_brick_wall" : "polished_andesite");
                }
            }
            if (i % 3 == 0) {
                metti(-7, i + 3, z, "lantern[hanging=false]");
                metti(7, i + 3, z, "lantern[hanging=false]");
            }
        }
        // il viale del cortile
        for (int x = -27; x <= 27; x++) {
            for (int z = -57; z <= -39; z++) {
                boolean viale = Math.abs(x) <= 3 || z >= -52 && z <= -50;
                metti(x, ALTURA, z, Math.abs(x) <= 1 ? "red_nether_bricks" : viale ? "polished_andesite"
                        : (Math.floorDiv(x, 2) + Math.floorDiv(z, 2) & 1) == 0 ? "stone_bricks" : selciato());
            }
        }
    }

    private void contrafforte(int x, int z, String verso, int alto) {
        for (int y = 1; y <= alto; y++) {
            metti(x, y, z, y <= 2 ? zoccolo() : muratura());
        }
        metti(x, alto + 1, z, scala("stone_brick", verso, false));
    }

    /** Un tratto di cortina: due blocchi di spessore, feritoie, beccatelli e merli. */
    private void cortina(int x1, int z1, int x2, int z2, int dentroX, int dentroZ) {
        int base = ALTURA + 1;
        boolean lungoX = z1 == z2;
        String versoDentro = lungoX ? dentroZ > 0 ? "south" : "north" : dentroX > 0 ? "east" : "west";
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                int passo = lungoX ? x : z;
                for (int y = base; y <= base + 6; y++) {
                    metti(x, y, z, y == base ? zoccolo() : muratura());
                    metti(x + dentroX, y, z + dentroZ, muratura());
                }
                if (Math.floorMod(passo, 6) == 3) {
                    metti(x, base + 2, z, "iron_bars");
                    metti(x, base + 3, z, "iron_bars");
                }
                metti(x - dentroX, base + 5, z - dentroZ, scala("stone_brick", versoDentro, true));
                metti(x - dentroX, base + 6, z - dentroZ, "chiseled_stone_bricks");
                if (Math.floorMod(passo, 3) != 2) {
                    metti(x - dentroX, base + 7, z - dentroZ, muratura());
                    if (Math.floorMod(passo, 3) == 0) {
                        metti(x - dentroX, base + 8, z - dentroZ, "stone_brick_slab[type=bottom]");
                    }
                }
                if (Math.floorMod(passo, 8) == 0) {
                    for (int y = base; y <= base + 3; y++) {
                        metti(x - dentroX, y, z - dentroZ, "polished_andesite");
                    }
                    metti(x - dentroX, base + 4, z - dentroZ, scala("stone_brick", versoDentro, false));
                }
            }
        }
    }

    private void castello() {
        int y = ALTURA + 1;
        cortina(-28, -40, 28, -40, 0, -1);
        cortina(-28, -72, 28, -72, 0, 1);
        cortina(-28, -72, -28, -40, 1, 0);
        cortina(28, -72, 28, -40, -1, 0);
        // la porta del castello
        svuota(-3, y, -41, 3, y + 3, -39);
        svuota(-2, y + 4, -41, 2, y + 4, -39);
        for (int z = -41; z <= -39; z++) {
            metti(-3, y + 3, z, scala("stone_brick", "west", true));
            metti(3, y + 3, z, scala("stone_brick", "east", true));
        }
        riempi(-2, y + 4, -40, 2, y + 4, -40, "iron_bars");
        impasto(-4, y + 5, -42, 4, y + 10, -39, this::muratura);
        riempi(-4, y + 7, -39, 4, y + 7, -39, "polished_andesite");
        for (int x : new int[]{-3, 3}) {
            riempi(x, y + 8, -39, x, y + 9, -39, "yellow_stained_glass");
        }
        falde(-4, -42, 4, -39, y + 11, false, ROSSO, "white_terracotta");
        stendardo(0, y + 5, -38, true, 6, "red_wool");
        metti(-4, y + 3, -38, "lantern[hanging=true]");
        metti(4, y + 3, -38, "lantern[hanging=true]");
        metti(-4, y + 4, -38, "stone_brick_slab[type=top]");
        metti(4, y + 4, -38, "stone_brick_slab[type=top]");
        for (int lato : new int[]{-1, 1}) {
            torre(lato * 9, -41, y, 4, 9, ROSSO, null);
            torre(lato * 29, -56, y, 3, 12, ARDESIA, null);
            torre(lato * 28, -42, y, 5, 16, ROSSO, "blue_wool");
            torre(lato * 28, -70, y, 5, 24, ROSSO, "red_wool");
            stendardo(lato * 18, y + 1, -39, true, 6, "red_wool");
        }
        palazzo();
        cortile();
    }

    /** La sala del trono con le vetrate, le due torrette e il mastio con l'orologio. */
    private void palazzo() {
        int y = ALTURA + 1;
        for (int x = -17; x <= 17; x++) {
            for (int z = -70; z <= -58; z++) {
                if (x == -17 || x == 17 || z == -70 || z == -58) {
                    for (int h = 0; h <= 12; h++) {
                        metti(x, y + h, z, h <= 1 ? zoccolo() : h == 11 ? "polished_andesite" : muratura());
                    }
                }
            }
        }
        // contrafforti e vetrate ad arco
        for (int lato : new int[]{-1, 1}) {
            for (int x : new int[]{3, 7, 11, 15}) {
                for (int h = 0; h <= 8; h++) {
                    metti(lato * x, y + h, -57, h <= 1 ? zoccolo() : "polished_andesite");
                }
                metti(lato * x, y + 9, -57, scala("stone_brick", "north", false));
            }
            for (int x : new int[]{4, 8, 12}) {
                for (int i = 0; i <= 1; i++) {
                    int px = lato * (x + i + (x == 4 ? 0 : 0));
                    for (int h = 2; h <= 8; h++) {
                        String vetro = h == 5 ? "red_stained_glass" : h == 8 ? "blue_stained_glass"
                                : "yellow_stained_glass";
                        metti(px, y + h, -58, vetro);
                    }
                    metti(px, y + 1, -57, "stone_brick_slab[type=top]");
                    metti(px, y + 9, -57, scala("stone_brick", (i == 0) == (lato > 0) ? "west" : "east", true));
                }
            }
        }
        // portone
        svuota(-2, y, -58, 2, y + 4, -57);
        riempi(-2, y, -59, 2, y + 4, -59, "dark_oak_planks");
        riempi(0, y, -59, 0, y + 4, -59, "stripped_dark_oak_log[axis=y]");
        metti(-1, y + 2, -59, "gold_block");
        metti(1, y + 2, -59, "gold_block");
        metti(-2, y + 4, -58, scala("stone_brick", "west", true));
        metti(2, y + 4, -58, scala("stone_brick", "east", true));
        riempi(-3, y + 5, -57, 3, y + 5, -57, "chiseled_stone_bricks");
        riempi(-1, y + 6, -57, 1, y + 6, -57, "gold_block");
        stendardo(0, y + 7, -57, true, 5, "blue_wool");
        // il tetto grande e gli abbaini
        falde(-17, -70, 17, -58, y + 13, false, ROSSO, "stone_bricks");
        for (int x : new int[]{-10, 10}) {
            int su = y + 15;
            impasto(x - 1, su - 1, -61, x + 1, su + 1, -58, () -> "white_terracotta");
            riempi(x, su, -58, x, su + 1, -58, "yellow_stained_glass");
            angoli(x - 1, su - 1, -61, x + 1, su + 1, -58, TRAVE + "[axis=y]");
            falde(x - 1, -61, x + 1, -58, su + 2, true, ROSSO, "white_terracotta");
        }
        for (int lato : new int[]{-1, 1}) {
            torre(lato * 19, -61, y, 3, 17, ARDESIA, null);
        }
        mastio();
    }

    private void mastio() {
        int y = ALTURA + 1;
        torre(0, -67, y, 6, 35, ROSSO, "red_wool");
        // l'orologio, rivolto a sud
        int quota = y + 30;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                double d = Math.hypot(dx, dy);
                if (d <= 4.3) {
                    metti(dx, quota + dy, -60, d > 3.3 ? "gold_block" : "smooth_quartz");
                    if (d > 3.3) {
                        metti(dx, quota + dy, -61, "polished_deepslate");
                    }
                }
            }
        }
        riempi(0, quota, -59, 0, quota + 2, -59, "polished_blackstone");
        riempi(1, quota, -59, 2, quota, -59, "polished_blackstone");
        for (int[] p : new int[][]{{0, 3}, {0, -3}, {3, 0}, {-3, 0}}) {
            metti(p[0], quota + p[1], -60, "polished_deepslate");
        }
    }

    private void cortile() {
        int y = ALTURA + 1;
        for (int x : new int[]{-5, 5}) {
            braciere(x, y, -55);
            braciere(x, y, -44);
        }
        // aiuole
        for (int lato : new int[]{-1, 1}) {
            for (int x = 6; x <= 9; x++) {
                for (int z = -48; z <= -46; z++) {
                    boolean orlo = x == 6 || x == 9 || z == -48 || z == -46;
                    metti(lato * x, ALTURA, z, orlo ? "stone_bricks" : "grass_block");
                    metti(lato * x, y, z, orlo ? "stone_brick_slab[type=bottom]"
                            : (x + z & 1) == 0 ? "poppy" : "cornflower");
                }
            }
            // manichini per allenarsi
            metti(lato * 23, y, -54, "spruce_fence");
            metti(lato * 23, y + 1, -54, "hay_block[axis=y]");
            metti(lato * 23, y + 2, -54, "carved_pumpkin[facing=south]");
            // rastrelliera e botti
            riempi(lato * 15, y, -43, lato * 15, y, -43, "barrel[facing=up]");
            metti(lato * 16, y, -43, "barrel[facing=up]");
            metti(lato * 15, y + 1, -43, "barrel[facing=up]");
            metti(lato * 18, y, -43, "grindstone[face=floor,facing=north]");
        }
        metti(15, y, -55, "anvil[facing=east]");
        metti(16, y, -55, "smithing_table");
        // il pozzo
        anello(22, y, -45, 1.2, () -> "cobblestone");
        metti(22, y, -45, "water[level=0]");
        riempi(21, y + 1, -45, 21, y + 2, -45, "spruce_fence");
        riempi(23, y + 1, -45, 23, y + 2, -45, "spruce_fence");
        riempi(21, y + 3, -45, 23, y + 3, -45, "dark_oak_slab[type=bottom]");
    }

    // ---------------- il borgo ----------------

    private void taverna() {
        casa(-37, -12, 15, 14, "east", ROSSO, "white_terracotta", true);
        // bancone, botti e scaffali
        riempi(-33, 1, -9, -33, 1, 0, "spruce_slab[type=top]");
        riempi(-36, 1, -10, -36, 1, 0, "barrel[facing=up]");
        riempi(-36, 2, -9, -36, 3, -1, "bookshelf");
        for (int z : new int[]{-9, -1}) {
            metti(-27, 1, z, "spruce_fence");
            metti(-27, 2, z, "spruce_pressure_plate");
        }
        for (int x : new int[]{-34, -28}) {
            for (int z : new int[]{-8, -4, 0}) {
                metti(x, 4, z, "lantern[hanging=true]");
            }
        }
        // tappeto, camino e botti
        riempi(-31, 1, -7, -26, 1, -3, "red_carpet");
        riempi(-32, 1, -11, -30, 3, -11, "bricks");
        metti(-31, 1, -11, "campfire[lit=true]");
        togli(-31, 2, -11);
        for (int[] p : new int[][]{{-30, -8}, {-30, -2}, {-27, -5}}) {
            metti(p[0], 1, p[1], "spruce_fence");
            metti(p[0], 2, p[1], "spruce_pressure_plate");
            metti(p[0], 1, p[1] - 1, "spruce_stairs[facing=north,half=bottom]");
            metti(p[0], 1, p[1] + 1, "spruce_stairs[facing=south,half=bottom]");
        }
        riempi(-26, 1, -11, -25, 1, -11, "barrel[facing=up]");
        metti(-26, 2, -11, "barrel[facing=south]");
        riempi(-26, 1, 1, -25, 1, 1, "barrel[facing=up]");
        // insegna
        riempi(-22, 4, -9, -21, 4, -9, "dark_oak_fence");
        metti(-21, 3, -9, "barrel[facing=east]");
        // tavoli all'aperto
        for (int[] p : new int[][]{{-19, -9}, {-19, 1}, {-22, 5}}) {
            metti(p[0], 1, p[1], "spruce_fence");
            metti(p[0], 2, p[1], "spruce_pressure_plate");
            metti(p[0] - 1, 1, p[1], "spruce_stairs[facing=west,half=bottom]");
            metti(p[0] + 1, 1, p[1], "spruce_stairs[facing=east,half=bottom]");
        }
        riempi(-26, 1, 4, -25, 1, 4, "barrel[facing=up]");
        metti(-26, 2, 4, "barrel[facing=south]");
    }

    private void borgo() {
        casa(-23, -29, 9, 8, "south", ARDESIA, "white_terracotta", false);
        casa(12, -29, 9, 8, "south", ROSSO, "calcite", false);
        casa(25, -29, 9, 8, "south", COTTO, "white_terracotta", false);
        casa(37, -56, 9, 9, "south", ARDESIA, "calcite", false);
        casa(52, -27, 9, 8, "west", ACQUA, "white_terracotta", false);
        casa(35, -2, 9, 8, "east", ROSSO, "white_terracotta", false);
        casa(47, 19, 9, 8, "west", ARDESIA, "calcite", false);
        casa(-31, 29, 9, 8, "east", COTTO, "calcite", false);
        casa(-24, 44, 9, 8, "north", ACQUA, "white_terracotta", false);
        casa(16, 44, 9, 8, "north", ROSSO, "white_terracotta", false);
        casa(29, 40, 9, 8, "north", COTTO, "calcite", false);
        // aiuole lungo la via maestra
        for (int z = -26; z <= 36; z++) {
            if (z > -10 && z < 22) {
                continue;
            }
            for (int x : new int[]{-7, 7}) {
                if ("grass_block".equals(in(x, 0, z)) && Math.floorMod(z, 7) != 0) {
                    metti(x, 1, z, Math.floorMod(z, 2) == 0 ? "poppy" : "oxeye_daisy");
                }
            }
        }
        carretto(14, -8);
        carretto(-14, 24);
    }

    /** Un carretto di fieno. */
    private void carretto(int x, int z) {
        riempi(x, 1, z, x + 2, 1, z, "spruce_slab[type=top]");
        riempi(x, 1, z + 1, x + 2, 1, z + 1, "spruce_slab[type=top]");
        for (int dx : new int[]{0, 2}) {
            metti(x + dx, 1, z - 1, "spruce_trapdoor[facing=north,half=bottom,open=true]");
            metti(x + dx, 1, z + 2, "spruce_trapdoor[facing=south,half=bottom,open=true]");
        }
        riempi(x, 2, z, x + 1, 2, z + 1, "hay_block[axis=x]");
        metti(x + 2, 2, z, "barrel[facing=up]");
        metti(x - 1, 1, z, "spruce_fence");
        metti(x - 1, 1, z + 1, "spruce_fence");
    }

    /** La loggia delle casse: colonne, archi e il grande tetto viola. */
    private void padiglioneCasse() {
        int x1 = -33;
        int x2 = -20;
        int z1 = 12;
        int z2 = 27;
        riempi(x1, 0, z1, x2, 0, z2, "polished_andesite");
        riempi(x1 + 1, 0, z1 + 1, x2 - 1, 0, z2 - 1, "smooth_stone");
        riempi(x1 + 3, 0, z1 + 3, x2 - 2, 0, z2 - 3, "purpur_block");
        riempi(x1 + 4, 0, z1 + 4, x2 - 3, 0, z2 - 4, "calcite");
        impasto(x1, 1, z1 + 1, x1, 5, z2 - 1, this::muratura);
        for (int z : new int[]{12, 17, 22, 27}) {
            for (int x : new int[]{x1, x2}) {
                metti(x, 1, z, "chiseled_stone_bricks");
                riempi(x, 2, z, x, 5, z, "quartz_pillar[axis=y]");
            }
        }
        for (int x : new int[]{x1 + 6, x2 - 6}) {
            for (int z : new int[]{z1, z2}) {
                metti(x, 1, z, "chiseled_stone_bricks");
                riempi(x, 2, z, x, 5, z, "quartz_pillar[axis=y]");
            }
        }
        muri(x1, 6, z1, x2, 6, z2, "stone_bricks");
        // gli archi accanto alle colonne
        for (int z : new int[]{12, 17, 22, 27}) {
            if (z > z1) {
                metti(x2, 5, z - 1, scala("stone_brick", "south", true));
            }
            if (z < z2) {
                metti(x2, 5, z + 1, scala("stone_brick", "north", true));
            }
        }
        int cima = padiglione(x1 - 1, z1 - 1, x2 + 1, z2 + 1, 7, ARDESIA);
        for (int k = 0; 7 + k < cima; k++) {
            for (int[] p : new int[][]{{x1 - 1 + k, z1 - 1 + k}, {x2 + 1 - k, z1 - 1 + k}, {x1 - 1 + k, z2 + 1 - k},
                    {x2 + 1 - k, z2 + 1 - k}}) {
                metti(p[0], 7 + k, p[1], "purpur_block");
            }
        }
        riempi(-27, cima, 18, -26, cima, 21, "gold_block");
        riempi(-27, cima + 1, 19, -27, cima + 3, 19, "dark_oak_fence");
        metti(-27, cima + 4, 19, "sea_lantern");
        stendardo(x1 + 1, 2, 16, false, 4, "purple_wool");
        stendardo(x1 + 1, 2, 23, false, 4, "purple_wool");
        String[][] tipi = {{"comune", "barrel[facing=up]"}, {"raro", "chest[facing=east]"},
                {"epico", "amethyst_block"}, {"leggendario", "gold_block"}};
        int z = 15;
        for (String[] tipo : tipi) {
            metti(x1 + 3, 1, z, "chiseled_stone_bricks");
            metti(x1 + 3, 2, z, tipo[1]);
            casse.put(tipo[0], new Punto(x1 + 3, 2, z));
            z += 3;
        }
        for (int zl : new int[]{15, 20, 24}) {
            metti(x1 + 9, 5, zl, "lantern[hanging=true]");
        }
        riempi(x1 + 9, 6, z1 + 1, x1 + 9, 6, z2 - 1, TRAVE + "[axis=z]");
    }

    /** La parete reale che regge il cartellone VIP, rivolta verso la piazza. */
    private void padiglioneVip() {
        riempi(19, 0, -7, 29, 0, 11, "polished_deepslate");
        riempi(20, 0, -5, 26, 0, 9, "calcite");
        riempi(18, 0, 0, 26, 0, 4, "red_nether_bricks");
        impasto(27, 1, -5, 28, 8, 9, this::muratura);
        riempi(27, 1, -3, 27, 7, 7, "red_wool");
        riempi(27, 8, -4, 27, 8, 8, "gold_block");
        riempi(27, 1, -3, 27, 1, 7, "gold_block");
        for (int z : new int[]{-6, 10}) {
            riempi(27, 1, z, 27, 9, z, "quartz_pillar[axis=y]");
            metti(26, 1, z, "gold_block");
            metti(26, 2, z, "lantern[hanging=false]");
            metti(27, 10, z, "gold_block");
        }
        stendardo(29, 2, -2, false, 6, "red_wool");
        stendardo(29, 2, 6, false, 6, "red_wool");
        riempi(27, 9, -5, 28, 9, 9, "chiseled_stone_bricks");
        int cima = padiglione(25, -7, 30, 11, 10, ROSSO);
        metti(27, cima, 2, "gold_block");
        metti(27, cima + 1, 2, "end_rod[facing=up]");
        braciere(21, 1, -6);
        vip = new double[]{26.85, 4.0, 2.0, 90};
    }

    private void bancarella(int cx, int cz, String colore) {
        riempi(cx - 2, 0, cz, cx + 2, 0, cz + 4, "spruce_planks");
        for (int x : new int[]{cx - 2, cx + 2}) {
            riempi(x, 1, cz, x, 4, cz, "spruce_fence");
            riempi(x, 1, cz + 3, x, 3, cz + 3, "spruce_fence");
        }
        riempi(cx - 1, 1, cz, cx + 1, 2, cz, "stripped_spruce_log[axis=x]");
        riempi(cx - 1, 1, cz + 1, cx + 1, 1, cz + 1, "barrel[facing=up]");
        String[] merce = {"pumpkin", "melon", "hay_block[axis=y]", "potted_poppy", "lantern[hanging=false]",
                "composter"};
        metti(cx - 1, 2, cz + 1, merce[caso.nextInt(merce.length)]);
        metti(cx + 1, 2, cz + 1, merce[caso.nextInt(merce.length)]);
        for (int x = cx - 2; x <= cx + 2; x++) {
            String stoffa = Math.floorMod(x - cx, 2) == 0 ? colore : "white_wool";
            riempi(x, 5, cz, x, 5, cz + 1, stoffa);
            riempi(x, 4, cz + 2, x, 4, cz + 3, stoffa);
            if (stoffa.equals(colore)) {
                metti(x, 3, cz + 4, stoffa);
            }
            metti(x, 4, cz + 4, stoffa);
        }
        metti(cx, 4, cz + 1, "lantern[hanging=true]");
    }

    private void mercato() {
        bancarella(20, 18, "red_wool");
        bancarella(28, 18, "blue_wool");
        bancarella(36, 18, "green_wool");
        bancarella(18, 29, "yellow_wool");
        bancarella(26, 31, "orange_wool");
        bancarella(42, 14, "purple_wool");
        for (int[] p : new int[][]{{24, 19}, {32, 19}, {23, 30}, {40, 21}, {31, 33}}) {
            metti(p[0], 1, p[1], "barrel[facing=up]");
            metti(p[0], 2, p[1], caso.nextBoolean() ? "hay_block[axis=x]" : "barrel[facing=south]");
            metti(p[0], 1, p[1] + 1, "pumpkin");
        }
        // il tendone del mercante
        int cx = 39;
        int cz = 31;
        disco(cx, 0, cz, 5, () -> "spruce_planks");
        disco(cx, 0, cz, 3, () -> "red_nether_bricks");
        for (int[] p : new int[][]{{4, 3}, {-4, 3}, {4, -3}, {-4, -3}, {0, -5}}) {
            riempi(cx + p[0], 1, cz + p[1], cx + p[0], 4, cz + p[1], "spruce_fence");
        }
        for (int k = 0; k <= 6; k++) {
            double r = 6.2 * (1 - k / 7.0);
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    double sopra = 6.2 * (1 - (k + 1) / 7.0);
                    if (nelDisco(dx, dz, r) && (sulBordo(dx, dz, r) || !nelDisco(dx, dz, sopra))) {
                        int spicchio = (int) Math.floor((Math.atan2(dz, dx) + Math.PI) / (Math.PI / 6));
                        metti(cx + dx, 5 + k, cz + dz, spicchio % 2 == 0 ? "red_wool" : "white_wool");
                    }
                }
            }
        }
        metti(cx, 12, cz, "gold_block");
        metti(cx, 13, cz, "end_rod[facing=up]");
        riempi(cx - 2, 1, cz - 2, cx + 2, 1, cz - 2, "barrel[facing=up]");
        metti(cx - 1, 2, cz - 2, "melon");
        metti(cx + 1, 2, cz - 2, "pumpkin");
        riempi(cx, 5, cz, cx, 11, cz, "spruce_fence");
        metti(cx, 4, cz, "lantern[hanging=true]");
    }

    // ---------------- portale e giardino ----------------

    /** Il portale antico verso l'SMP: due torrioni, l'arco a sesto acuto e i cristalli. */
    private void portaleAntico() {
        int cx = 45;
        int cz = -34;
        for (int x = cx - 9; x <= cx + 9; x++) {
            for (int z = cz - 3; z <= cz + 4; z++) {
                if (suolo.contains(colonna(x, z))) {
                    int n = caso.nextInt(10);
                    metti(x, 0, z, n < 5 ? "polished_blackstone_bricks" : n < 8 ? "polished_deepslate"
                            : "deepslate_tiles");
                }
            }
        }
        for (int lato : new int[]{-1, 1}) {
            int a = cx + Math.min(4 * lato, 8 * lato);
            int b = cx + Math.max(4 * lato, 8 * lato);
            impasto(a, 1, cz - 2, b, 12, cz + 1, () -> {
                int n = caso.nextInt(12);
                return n < 6 ? "deepslate_bricks" : n < 8 ? "cracked_deepslate_bricks" : n < 10
                        ? "cobbled_deepslate" : "mossy_stone_bricks";
            });
            for (int y : new int[]{4, 9, 13}) {
                muri(a, y, cz - 2, b, y, cz + 1, "polished_blackstone_bricks");
            }
            angoli(a, 1, cz - 2, b, 14, cz + 1, "polished_blackstone_bricks");
            riempi(cx + 6 * lato, 5, cz + 1, cx + 6 * lato, 8, cz + 1, "purple_stained_glass");
            int su = padiglione(a - 1, cz - 3, b + 1, cz + 2, 14, ARDESIA);
            metti(cx + 6 * lato, su, cz - 1, "stone_brick_wall");
            metti(cx + 6 * lato, su + 1, cz - 1, "soul_lantern[hanging=false]");
        }
        riempi(cx - 3, 1, cz - 2, cx + 3, 11, cz - 1, "polished_blackstone");
        riempi(cx - 3, 1, cz, cx + 3, 8, cz, "purple_stained_glass");
        // la cornice a sesto acuto
        for (int y = 1; y <= 9; y++) {
            metti(cx - 3, y, cz, y > 7 ? "crying_obsidian" : "purple_stained_glass");
            metti(cx + 3, y, cz, y > 7 ? "crying_obsidian" : "purple_stained_glass");
        }
        riempi(cx - 2, 9, cz, cx + 2, 9, cz, "magenta_stained_glass");
        riempi(cx - 3, 10, cz, cx - 2, 10, cz, "crying_obsidian");
        riempi(cx + 2, 10, cz, cx + 3, 10, cz, "crying_obsidian");
        riempi(cx - 1, 10, cz, cx + 1, 10, cz, "magenta_stained_glass");
        riempi(cx - 3, 11, cz, cx + 3, 12, cz, "crying_obsidian");
        metti(cx, 11, cz, "magenta_stained_glass");
        riempi(cx - 3, 12, cz - 2, cx + 3, 13, cz + 1, "polished_blackstone_bricks");
        riempi(cx - 2, 14, cz - 1, cx + 2, 14, cz, "deepslate_bricks");
        riempi(cx - 1, 15, cz - 1, cx + 1, 15, cz, "deepslate_bricks");
        metti(cx, 16, cz, "amethyst_block");
        metti(cx, 17, cz, "sea_lantern");
        metti(cx, 18, cz, "amethyst_block");
        for (int lato : new int[]{-1, 1}) {
            int x = cx + 4 * lato;
            metti(x, 1, cz + 3, "polished_blackstone_bricks");
            metti(x, 2, cz + 3, "soul_campfire[lit=true]");
            // cristalli che spuntano dal terreno
            int px = cx + 9 * lato;
            riempi(px, 1, cz + 2, px, 3, cz + 2, "amethyst_block");
            metti(px, 4, cz + 2, "sea_lantern");
            metti(px - lato, 1, cz + 3, "amethyst_block");
        }
    }

    /** La zona AFK: un gazebo nel giardino dei ciliegi. */
    private void giardino() {
        int cx = AFK[0];
        int cz = AFK[2];
        disco(cx, 0, cz, 7.3, () -> "moss_block");
        anello(cx, 0, cz, 7.3, () -> "polished_andesite");
        disco(cx, 0, cz, 4.5, () -> "calcite");
        anello(cx, 0, cz, 4.5, () -> "stone_bricks");
        int[][] pali = {{5, 3}, {-5, 3}, {5, -3}, {-5, -3}, {0, 6}, {0, -6}};
        for (int[] p : pali) {
            metti(cx + p[0], 1, cz + p[1], "chiseled_stone_bricks");
            riempi(cx + p[0], 2, cz + p[1], cx + p[0], 4, cz + p[1], "quartz_pillar[axis=y]");
        }
        anello(cx, 5, cz, 6.2, () -> "stripped_spruce_log[axis=y]");
        int cima = cono(cx, 6, cz, 7, 6, ACQUA);
        metti(cx, cima, cz, "gold_block");
        metti(cx, cima + 1, cz, "end_rod[facing=up]");
        metti(cx, 1, cz, "campfire[lit=true]");
        for (int d = -1; d <= 1; d++) {
            metti(cx + 3, 1, cz + d, "spruce_stairs[facing=east,half=bottom]");
            metti(cx + d, 1, cz - 3, "spruce_stairs[facing=north,half=bottom]");
            metti(cx + d, 1, cz + 3, "spruce_stairs[facing=south,half=bottom]");
        }
    }

    private void ciliegi() {
        for (int[] p : new int[][]{{61, -6}, {61, 2}, {43, -19}, {58, 14}}) {
            if (prato(p[0], p[1], 1)) {
                quercia(p[0], p[1], "cherry", "cherry_leaves");
            }
        }
    }

    // ---------------- miniera, campi, scuderie ----------------

    private static int altezzaMonte(int dx, int dz) {
        double d = Math.hypot(dx, dz);
        if (d > 15.4) {
            return 0;
        }
        double creste = Math.sin(dx * 0.62) * 1.8 + Math.cos(dz * 0.5) * 1.6 + Math.sin((dx + dz) * 0.37) * 1.7;
        int alto = (int) Math.round(Math.pow(1 - d / 15.8, 1.15) * 25 + creste + 1);
        return Math.max(2, alto / 2 * 2);
    }

    private void miniera() {
        int cx = -48;
        int cz = -37;
        for (int dx = -15; dx <= 15; dx++) {
            for (int dz = -15; dz <= 15; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                if (!suolo.contains(colonna(x, z)) || x >= -35 && z <= -34) {
                    continue;
                }
                int alto = altezzaMonte(dx, dz);
                if (alto == 0) {
                    continue;
                }
                int basso = alto;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    basso = Math.min(basso, altezzaMonte(dx + d[0], dz + d[1]));
                    if (!suolo.contains(colonna(x + d[0], z + d[1]))) {
                        basso = 1;
                        alto = Math.max(alto, 4);
                    }
                }
                for (int y = Math.max(1, basso); y <= alto; y++) {
                    int n = caso.nextInt(60);
                    double vena = Math.sin(x * 0.4 + y * 0.7) + Math.cos(z * 0.45 - y * 0.3);
                    String blocco = n == 0 ? "gold_ore" : n == 1 ? "iron_ore" : n == 2 ? "coal_ore"
                            : vena > 1 ? "andesite" : vena < -1.1 ? "tuff" : n < 18 ? "cobblestone" : "stone";
                    if (y >= alto - 1 && alto >= 18) {
                        blocco = "snow_block";
                    } else if (y == alto && alto < 9 && n % 3 == 0) {
                        blocco = "moss_block";
                    }
                    metti(x, y, z, blocco);
                }
                if (alto >= 8 && alto <= 14 && caso.nextInt(14) == 0) {
                    riempi(x, alto + 1, z, x, alto + 2, z, "spruce_leaves[persistent=true]");
                    metti(x, alto + 3, z, "spruce_leaves[persistent=true]");
                }
            }
        }
        // la galleria
        int bocca = cz + 14;
        svuota(cx - 2, 1, cz + 5, cx + 2, 5, bocca + 2);
        riempi(cx - 2, 1, cz + 4, cx + 2, 5, cz + 4, "polished_blackstone");
        for (int z = cz + 5; z <= bocca + 2; z++) {
            metti(cx, 1, z, "rail[shape=north_south]");
        }
        for (int z : new int[]{cz + 7, cz + 10}) {
            riempi(cx - 2, 1, z, cx - 2, 4, z, TRAVE + "[axis=y]");
            riempi(cx + 2, 1, z, cx + 2, 4, z, TRAVE + "[axis=y]");
            riempi(cx - 2, 5, z, cx + 2, 5, z, TRAVE + "[axis=x]");
            metti(cx, 4, z, "lantern[hanging=true]");
        }
        // il portale di pietra dei minatori
        for (int lato : new int[]{-1, 1}) {
            impasto(cx + Math.min(3 * lato, 4 * lato), 1, bocca - 1, cx + Math.max(3 * lato, 4 * lato), 7,
                    bocca, this::muratura);
            riempi(cx + 3 * lato, 1, bocca + 1, cx + 3 * lato, 5, bocca + 1, "polished_andesite");
            metti(cx + 3 * lato, 6, bocca + 1, "chiseled_stone_bricks");
            metti(cx + 3 * lato, 7, bocca + 1, "lantern[hanging=false]");
            metti(cx + 2 * lato, 5, bocca, scala("stone_brick", lato < 0 ? "west" : "east", true));
            braciere(cx + 5 * lato, 1, bocca + 2);
        }
        impasto(cx - 4, 6, bocca - 1, cx + 4, 7, bocca, this::muratura);
        riempi(cx - 4, 8, bocca, cx + 4, 8, bocca, "stone_brick_slab[type=bottom]");
        riempi(cx - 1, 8, bocca - 1, cx + 1, 9, bocca - 1, "chiseled_stone_bricks");
        metti(cx, 7, bocca + 1, "gold_block");
        // il materiale estratto
        metti(cx - 4, 1, bocca + 4, "barrel[facing=up]");
        metti(cx - 3, 1, bocca + 4, "raw_iron_block");
        metti(cx + 3, 1, bocca + 4, "cauldron");
        metti(cx + 4, 1, bocca + 4, "raw_gold_block");
    }

    private void fattoria() {
        String[] colture = {"wheat[age=7]", "carrots[age=7]", "wheat[age=7]", "potatoes[age=7]"};
        for (int x = -53; x <= -38; x++) {
            for (int z = 13; z <= 30; z++) {
                if (x >= -47 && x <= -43 && z <= 24) {
                    continue;
                }
                boolean orlo = x == -53 || x == -38 || z == 13 || z == 30 || x == -48 || x == -42;
                if (orlo) {
                    metti(x, 0, z, "coarse_dirt");
                } else if (Math.floorMod(z - 13, 5) == 3) {
                    metti(x, 0, z, "water[level=0]");
                } else {
                    metti(x, 0, z, "farmland[moisture=7]");
                    metti(x, 1, z, colture[Math.floorDiv(z - 13, 5) % 4]);
                }
            }
        }
        // spaventapasseri
        riempi(-45, 1, 28, -45, 2, 28, "spruce_fence");
        metti(-46, 2, 28, "spruce_fence");
        metti(-44, 2, 28, "spruce_fence");
        metti(-45, 3, 28, "hay_block[axis=y]");
        metti(-45, 4, 28, "carved_pumpkin[facing=south]");
        for (int[] p : new int[][]{{-41, 32}, {-39, 31}, {-44, 32}, {-35, 11}}) {
            metti(p[0], 1, p[1], "pumpkin");
        }
        metti(-42, 1, 33, "melon");
        for (int[] p : new int[][]{{-49, 32}, {-50, 32}, {-49, 33}}) {
            riempi(p[0], 1, p[1], p[0], p[0] == -49 && p[1] == 32 ? 2 : 1, p[1], "hay_block[axis=y]");
        }
        mulino(-54, 1);
    }

    private void mulino(int cx, int cz) {
        for (int y = 1; y <= 12; y++) {
            int quota = y;
            anello(cx, y, cz, y <= 5 ? 3.4 : 2.9, () -> quota <= 3 ? zoccolo()
                    : quota == 6 || quota == 12 ? TRAVE + "[axis=y]" : "white_terracotta");
        }
        metti(cx, 8, cz + 3, "yellow_stained_glass");
        cono(cx, 13, cz, 4.2, 7, LEGNO);
        int z = cz + 5;
        riempi(cx, 12, cz + 3, cx, 12, cz + 4, TRAVE + "[axis=z]");
        metti(cx, 12, z, "gold_block");
        for (int i = 1; i <= 8; i++) {
            for (int[] d : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) {
                int x = cx + d[0] * i;
                int y = 12 + d[1] * i;
                if (y < 4) {
                    continue;
                }
                metti(x, y, z, "dark_oak_planks");
                if (i >= 3) {
                    metti(x - d[0], y, z, "white_wool");
                    metti(x - d[0] * 2, y, z, "spruce_fence");
                }
            }
        }
    }

    /** L'isola a ovest: la grande stalla, la torretta, il recinto. */
    private void scuderie() {
        int x1 = -111;
        int x2 = -99;
        int z1 = -20;
        int z2 = -7;
        riempi(x1, 0, z1, x2, 0, z2, "coarse_dirt");
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                if (x == x1 || x == x2 || z == z1 || z == z2) {
                    boolean montante = (x - x1) % 4 == 0 && (z == z1 || z == z2)
                            || (z - z1) % 4 == 1 && (x == x1 || x == x2) || (x == x1 || x == x2)
                            && (z == z1 || z == z2);
                    for (int y = 1; y <= 7; y++) {
                        metti(x, y, z, y <= 2 ? zoccolo() : montante ? TRAVE + "[axis=y]"
                                : y == 5 ? "dark_oak_planks" : "spruce_planks");
                    }
                }
            }
        }
        falde(x1, z1, x2, z2, 8, true, ROSSO, "spruce_planks");
        svuota(-108, 1, z2, -102, 4, z2);
        riempi(-109, 1, z2 + 1, -109, 5, z2 + 1, TRAVE + "[axis=y]");
        riempi(-101, 1, z2 + 1, -101, 5, z2 + 1, TRAVE + "[axis=y]");
        riempi(-109, 5, z2 + 1, -101, 5, z2 + 1, TRAVE + "[axis=x]");
        metti(-108, 4, z2, scala("dark_oak", "west", true));
        metti(-102, 4, z2, scala("dark_oak", "east", true));
        for (int z = z1 + 3; z <= z2 - 3; z += 4) {
            riempi(x1 + 1, 1, z, x1 + 3, 1, z, "spruce_fence");
            riempi(x2 - 3, 1, z, x2 - 1, 1, z, "spruce_fence");
            riempi(x1 + 1, 1, z + 1, x1 + 2, 1, z + 2, "hay_block[axis=x]");
            riempi(x1 + 1, 8, z, x2 - 1, 8, z, TRAVE + "[axis=x]");
            metti(-105, 7, z, "lantern[hanging=true]");
        }
        torre(-86, -16, 1, 3, 11, ARDESIA, "blue_wool");
        // recinto
        muri(-112, 1, 0, -98, 1, 14, "spruce_fence");
        svuota(-98, 1, 6, -98, 1, 8);
        for (int x : new int[]{-112, -98}) {
            for (int z : new int[]{0, 14}) {
                riempi(x, 1, z, x, 2, z, TRAVE + "[axis=y]");
                metti(x, 3, z, "lantern[hanging=false]");
            }
        }
        riempi(-110, 1, 3, -106, 1, 3, "cauldron");
        for (int[] p : new int[][]{{-111, 12}, {-110, 12}, {-111, 11}, {-101, 12}}) {
            metti(p[0], 1, p[1], "hay_block[axis=y]");
        }
        for (int x = -111; x <= -99; x++) {
            for (int z = 1; z <= 13; z++) {
                if (caso.nextInt(3) > 0) {
                    metti(x, 0, z, "coarse_dirt");
                }
            }
        }
        // pozzo
        anello(-86, 1, 11, 1.2, () -> "mossy_cobblestone");
        metti(-86, 1, 11, "water[level=0]");
        riempi(-87, 2, 11, -87, 3, 11, "spruce_fence");
        riempi(-85, 2, 11, -85, 3, 11, "spruce_fence");
        riempi(-87, 4, 11, -85, 4, 11, "dark_oak_slab[type=bottom]");
        sentiero(-78, -4, -92, -4);
        sentiero(-92, -4, -105, -5);
        sentiero(-92, -4, -97, 7);
    }

    // ---------------- l'arena ----------------

    /** L'isola a est: l'anfiteatro dei duelli, con due ordini di archi. */
    private void arena() {
        int cx = 96;
        int cz = 6;
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 22; dz++) {
                double d = Math.hypot(dx, dz);
                boolean ingresso = dx < 0 && Math.abs(dz) <= 3;
                int x = cx + dx;
                int z = cz + dz;
                if (d <= 12.5) {
                    boolean stemma = d > 8.2 && d <= 9.4 || Math.abs(dx) + Math.abs(dz) <= 4;
                    metti(x, 0, z, stemma ? "red_sand" : caso.nextInt(14) == 0 ? "coarse_dirt" : "sand");
                } else if (d <= 13.8) {
                    metti(x, 0, z, "cut_sandstone");
                    if (!ingresso) {
                        riempi(x, 1, z, x, 2, z, "cut_sandstone");
                        metti(x, 3, z, "sandstone_wall");
                    }
                } else if (d <= 18.6) {
                    metti(x, 0, z, "sandstone");
                    if (!ingresso) {
                        int alto = 2 + (int) ((d - 13.8) / 1.25);
                        for (int y = Math.max(1, alto - 2); y < alto; y++) {
                            metti(x, y, z, "sandstone");
                        }
                        metti(x, alto, z, scala("sandstone", opposto(alCentro(dx, dz)), false));
                        // il velario a spicchi sopra l'ultima gradinata
                        if (d > 16.6) {
                            int spicchio = Math.floorDiv((int) Math.round(Math.toDegrees(Math.atan2(dz, dx))), 15);
                            metti(x, d > 17.7 ? 10 : 9, z, Math.floorMod(spicchio, 2) == 0 ? "red_wool" : "white_wool");
                        }
                    }
                } else if (d <= 20.7) {
                    metti(x, 0, z, "cut_sandstone");
                    if (ingresso) {
                        continue;
                    }
                    double gradi = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dz, dx)) * 10), 150) / 10.0;
                    double daPilastro = Math.min(gradi, 15 - gradi);
                    for (int y = 1; y <= 10; y++) {
                        if (daPilastro <= 2.6) {
                            metti(x, y, z, y == 5 || y == 10 ? "chiseled_sandstone" : "cut_sandstone");
                        } else if (y == 5 || y >= 9) {
                            metti(x, y, z, y == 5 || y == 10 ? "smooth_sandstone" : "sandstone");
                        } else if ((y == 4 || y == 8) && daPilastro <= 4.8) {
                            metti(x, y, z, scala("sandstone", alCentro(dx, dz), true));
                        }
                    }
                    if (daPilastro <= 2.6) {
                        metti(x, 11, z, "sandstone_wall");
                    } else if (((dx + dz) & 1) == 0) {
                        metti(x, 11, z, "smooth_sandstone_slab[type=bottom]");
                    }
                }
            }
        }
        for (int gradi = -150; gradi <= 150; gradi += 30) {
            int x = cx + (int) Math.round(Math.cos(Math.toRadians(gradi)) * 20);
            int z = cz + (int) Math.round(Math.sin(Math.toRadians(gradi)) * 20);
            riempi(x, 11, z, x, 15, z, "dark_oak_fence");
            String colore = Math.floorMod(gradi, 60) == 0 ? "red_wool" : "yellow_wool";
            riempi(x + 1, 14, z, x + 2, 15, z, colore);
            metti(x + 3, 15, z, colore);
        }
        for (int lato : new int[]{-1, 1}) {
            torre(cx - 19, cz + lato * 7, 1, 3, 13, ROSSO, "red_wool");
        }
        riempi(cx - 20, 9, cz - 3, cx - 19, 10, cz + 3, "stone_bricks");
        riempi(cx - 20, 11, cz - 3, cx - 20, 11, cz + 3, "stone_brick_slab[type=bottom]");
        metti(cx - 20, 8, cz - 3, scala("stone_brick", "north", true));
        metti(cx - 20, 8, cz + 3, scala("stone_brick", "south", true));
        stendardo(cx - 21, 7, cz, false, 4, "red_wool");
        sentiero(74, 6, 78, 6);
    }

    // ---------------- l'approdo ----------------

    /** La piazzola d'arrivo, la porta con le due torrette e il veliero ormeggiato. */
    private void approdo() {
        for (int x = -10; x <= 10; x++) {
            for (int z = 42; z <= 57; z++) {
                int dz = z - 49;
                double d = Math.hypot(x, dz);
                if (d > 9.6) {
                    continue;
                }
                boolean rosa = Math.abs(x) * 3 + Math.abs(dz) <= 8 || Math.abs(dz) * 3 + Math.abs(x) <= 8;
                metti(x, 0, z, d > 8.4 ? "polished_deepslate" : d > 7.2 ? selciato() : rosa
                        ? "red_nether_bricks" : d > 5.8 ? "polished_andesite" : "calcite");
            }
        }
        metti(0, 0, 48, "gold_block");
        for (int lato : new int[]{-1, 1}) {
            torre(lato * 9, 56, 1, 3, 9, ROSSO, "blue_wool");
        }
        impasto(-6, 1, 56, 6, 10, 57, this::muratura);
        svuota(-4, 1, 56, 4, 5, 57);
        svuota(-3, 6, 56, 3, 6, 57);
        for (int z : new int[]{56, 57}) {
            metti(-4, 5, z, scala("stone_brick", "west", true));
            metti(4, 5, z, scala("stone_brick", "east", true));
            metti(-3, 6, z, scala("stone_brick", "west", true));
            metti(3, 6, z, scala("stone_brick", "east", true));
        }
        falde(-6, 56, 6, 57, 11, false, ROSSO, "stone_bricks");
        stendardo(-5, 7, 55, true, 4, "red_wool");
        stendardo(5, 7, 55, true, 4, "red_wool");
        riempi(-1, 8, 55, 1, 8, 55, "gold_block");
        metti(-2, 6, 56, "lantern[hanging=true]");
        metti(2, 6, 56, "lantern[hanging=true]");
        // pontile
        for (int z = 56; z <= 89; z++) {
            for (int x = -3; x <= 3; x++) {
                if (suolo.add(colonna(x, z))) {
                    metti(x, 0, z, Math.abs(x) == 3 ? TRAVE + "[axis=z]" : "spruce_planks");
                    metti(x, -1, z, Math.abs(x) == 3 ? "dark_oak_planks" : "dark_oak_slab[type=top]");
                    if (Math.abs(x) == 3 && z % 6 == 0) {
                        riempi(x, -9, z, x, -2, z, TRAVE + "[axis=y]");
                    }
                }
            }
        }
        veliero(0, 0, 95, 18, 6, true);
        svuota(-2, 1, 89, 2, 2, 89);
    }

    /** L'isola del parkour: le rovine della torre del mago (il percorso lo posa WestArene). */
    private void rovine() {
        int px = PARKOUR[0];
        int pz = PARKOUR[1];
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -17; dz <= 17; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= 17 && suolo.contains(colonna(px + dx, pz + dz))) {
                    int n = caso.nextInt(10);
                    metti(px + dx, 0, pz + dz, d < 7 ? selciato() : d > 11 && d < 16
                            ? (n < 6 ? "coarse_dirt" : "moss_block") : n < 7 ? "moss_block" : "mossy_cobblestone");
                }
            }
        }
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (!sulBordo(dx, dz, 4.4)) {
                    continue;
                }
                double angolo = Math.atan2(dz, dx);
                int alto = (int) Math.round(15 + Math.sin(angolo * 2 + 1) * 6 + Math.sin(angolo * 5) * 2);
                for (int y = 1; y <= alto; y++) {
                    boolean finestra = (dx == 0 || dz == 0) && y % 6 >= 3 && y % 6 <= 4;
                    if (!finestra && !(dz > 3 && Math.abs(dx) <= 1 && y <= 4)) {
                        metti(px + dx, y, pz + dz, y <= 5 ? zoccolo() : muratura());
                    }
                }
                if (caso.nextInt(4) == 0) {
                    riempi(px + dx, alto + 1, pz + dz, px + dx, alto + 1, pz + dz, "oak_leaves[persistent=true]");
                }
            }
        }
        riempi(px, 1, pz, px, 2, pz, "chiseled_stone_bricks");
        riempi(px, 4, pz, px, 6, pz, "amethyst_block");
        metti(px, 5, pz, "sea_lantern");
        for (int[] p : new int[][]{{8, 1}, {-7, 4}, {2, -8}, {-4, -7}, {5, 7}}) {
            int alto = 2 + caso.nextInt(4);
            riempi(px + p[0], 1, pz + p[1], px + p[0], alto, pz + p[1], "mossy_stone_bricks");
            metti(px + p[0], alto + 1, pz + p[1], "stone_brick_slab[type=bottom]");
        }
    }

    // ---------------- lampioni, cascate, cielo ----------------

    private void lampioni() {
        for (int z : new int[]{-24, -16, 24, 33}) {
            lampione(-6, z, 1);
            lampione(6, z, 1);
        }
        for (int[] p : new int[][]{{-12, -6}, {12, -6}, {-12, 18}, {12, 18}, {-27, -20}, {-53, -8},
                {-15, 4}, {-33, 11}, {16, -12}, {35, -17}, {17, 16}, {45, 8}, {56, 2}, {-17, 35},
                {-31, 44}, {14, 29}, {-84, -8}, {-84, 0}, {-40, -13}, {32, 28}}) {
            lampione(p[0], p[1], 1);
        }
    }

    private void cascate() {
        cascata(-52, 36);
        cascata(60, -30);
        cascata(-104, 17);
        cascata(44, 50);
        cascata(108, -12);
    }

    private void cielo() {
        drago(-68, 50, -52);
        // il galeone appeso al pallone, a nord-est
        veliero(84, 28, -62, 13, 4, false);
        pallone(84, 44, -62, 18, 7, "white_wool", "red_wool");
        for (int x : new int[]{75, 93}) {
            for (int z : new int[]{-65, -59}) {
                riempi(x, 31, z, x, 39, z, "dark_oak_fence");
            }
        }
        // una barca volante più piccola, a sud-ovest
        veliero(-122, -22, 52, 9, 3, false);
        pallone(-122, -9, 52, 13, 5, "blue_wool", "white_wool");
        riempi(-127, -19, 52, -127, -14, 52, "dark_oak_fence");
        riempi(-115, -19, 52, -115, -14, 52, "dark_oak_fence");
        mongolfiera(-122, 26, -58, "red_wool", "yellow_wool");
        mongolfiera(88, 22, 66, "purple_wool", "white_wool");
        mongolfiera(54, 46, -92, "orange_wool", "red_wool");
        scoglio(-112, -4, -88, 6, true);
        scoglio(122, 12, -30, 5, false);
        scoglio(52, -8, 94, 5, true);
        scoglio(-34, -14, 102, 4, false);
        scoglio(118, -10, 52, 4, true);
        scoglio(-124, -12, 14, 4, false);
        scoglio(-22, 20, -112, 6, true);
        // nuvole: x, y, z, grandezza
        int[][] nuvole = {{-78, -28, -72, 9}, {74, -24, -70, 8}, {-126, -40, 14, 7}, {124, -22, -12, 7},
                {104, -34, 48, 9}, {-34, -44, 94, 10}, {44, -36, 82, 8}, {-96, -46, 96, 7},
                {24, -50, -96, 10}, {96, 6, -100, 6}, {-70, 16, -104, 7}};
        for (int[] n : nuvole) {
            nuvola(n[0], n[1], n[2], n[3]);
        }
    }

    // ---------------- scritte e personaggi ----------------

    private void scritte() {
        scritte.add(new Scritta("benvenuto", 0.5, 2.6, 38.5, 0f, 1.3f));
        scritte.add(new Scritta("portale", 45.5, 15.0, -29.4, 0f, 2.5f));
        scritte.add(new Scritta("castello", 0.5, 17.2, -34.5, 0f, 2.4f));
        scritte.add(new Scritta("taverna", -19.2, 5.8, -4.5, -90f, 1.6f));
        scritte.add(new Scritta("mercato", 28.5, 6.8, 23.5, 0f, 1.8f));
        scritte.add(new Scritta("casse", -17.4, 6.0, 20.0, -90f, 2f));
        scritte.add(new Scritta("vip", 23.6, 9.4, 2.0, 90f, 2f));
        scritte.add(new Scritta("miniera", -47.5, 9.6, -20.6, 0f, 1.7f));
        scritte.add(new Scritta("fattoria", -45.5, 4.4, 11.5, 0f, 1.6f));
        scritte.add(new Scritta("scuderie", -79.5, 6.4, -3.5, -90f, 2f));
        scritte.add(new Scritta("arena", 71.6, 12.4, 6.5, 90f, 2.4f));
        scritte.add(new Scritta("parkour", -59.5, 6.4, 54.5, -135f, 1.8f));
        scritte.add(new Scritta("afk", AFK[0] + 0.5, 3.4, AFK[2] + 0.5, 90f, 1.3f));
        classifiche.put("soldi", new double[]{-10.5, 1.5, 40.1, 0});
        classifiche.put("tempo", new double[]{11.5, 1.5, 40.1, 0});
        bacheche();
    }

    /** Le bacheche di legno dietro le classifiche. */
    private void bacheche() {
        for (int x1 : new int[]{-13, 9}) {
            riempi(x1 - 1, 0, 37, x1 + 5, 0, 42, "spruce_planks");
            for (int x = x1 - 1; x <= x1 + 5; x++) {
                for (int y = 1; y <= 9; y++) {
                    for (int z = 38; z <= 42; z++) {
                        togli(x, y, z);
                    }
                }
            }
            riempi(x1, 1, 39, x1 + 4, 1, 39, "cobblestone");
            riempi(x1, 2, 39, x1 + 4, 5, 39, "dark_oak_planks");
            for (int x : new int[]{x1 - 1, x1 + 5}) {
                riempi(x, 1, 39, x, 6, 39, TRAVE + "[axis=y]");
                metti(x, 7, 39, "lantern[hanging=false]");
            }
            riempi(x1, 6, 39, x1 + 4, 6, 39, TRAVE + "[axis=x]");
            riempi(x1, 7, 38, x1 + 4, 7, 38, "mangrove_stairs[facing=south,half=bottom]");
            riempi(x1, 7, 39, x1 + 4, 7, 39, "mangrove_slab[type=top]");
        }
    }

    private void persona(String tipo, double x, double z, int verso) {
        persona(tipo, x, 1, z, verso);
    }

    private void persona(String tipo, double x, double y, double z, int verso) {
        npc.put(tipo, new double[]{x, y, z, verso});
    }

    /** Direzione dello sguardo: 0 = sud, 90 = ovest, 180 = nord, -90 = est. */
    private void personaggi() {
        // approdo
        persona("guida", 6.5, 45.5, 63);
        persona("attivita", -5.5, 45.5, -63);
        // nel cortile del castello
        double su = ALTURA + 1;
        persona("regole", -18.5, su, -50.5, 0);
        persona("titoli", -11.5, su, -50.5, 0);
        persona("pass", 12.5, su, -50.5, 0);
        persona("voto", 19.5, su, -50.5, 0);
        persona("abilita", -19.5, su, -46.5, -90);
        // taverna
        persona("lavori", -34.5, -7.5, -90);
        persona("kit", -34.5, 0.5, -90);
        // mercato
        persona("negozio", 20.5, 21.5, 0);
        persona("aste", 28.5, 21.5, 0);
        persona("vendi", 36.5, 21.5, 0);
        // casse e VIP
        persona("casse", -22.5, 14.5, -90);
        persona("premi", -22.5, 25.5, -90);
        persona("vip", 21.5, 9.5, 90);
        // miniera
        persona("miniere", -42.5, -17.5, 0);
        persona("risorse", -35.5, -20.5, 0);
        persona("tesoro", -54.5, -15.5, 0);
        // scuderie e arena
        persona("stalla", -93.5, -9.5, 0);
        persona("pet", -88.5, -8.5, 0);
        persona("corse", -94.5, 9.5, -90);
        persona("duelli", 73.5, 8.5, 90);
    }
}
