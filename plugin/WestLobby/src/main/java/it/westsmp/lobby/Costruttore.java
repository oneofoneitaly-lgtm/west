package it.westsmp.lobby;

import java.util.function.Supplier;

/** Gli attrezzi da muratore: tetti, torri, archi, stendardi e case a graticcio. */
abstract class Costruttore extends Disegno {

    /** Il materiale di un tetto: blocco pieno e nome base di scale e lastre. */
    record Tetto(String pieno, String base) {
        String scala(String verso) {
            return base + "_stairs[facing=" + verso + ",half=bottom]";
        }

        String lastra() {
            return base + "_slab[type=bottom]";
        }
    }

    static final Tetto ROSSO = new Tetto("mangrove_planks", "mangrove");
    static final Tetto COTTO = new Tetto("bricks", "brick");
    static final Tetto ARDESIA = new Tetto("deepslate_tiles", "deepslate_tile");
    static final Tetto ACQUA = new Tetto("dark_prismarine", "dark_prismarine");
    static final Tetto LEGNO = new Tetto("dark_oak_planks", "dark_oak");
    static final Tetto VIOLA = new Tetto("purpur_block", "purpur");

    static final String TRAVE = "stripped_dark_oak_log";

    static String scala(String base, String verso, boolean capovolta) {
        return base + "_stairs[facing=" + verso + ",half=" + (capovolta ? "top" : "bottom") + "]";
    }

    static String opposto(String verso) {
        return switch (verso) {
            case "north" -> "south";
            case "south" -> "north";
            case "east" -> "west";
            default -> "east";
        };
    }

    /** La direzione che da (dx, dz) guarda verso il centro. */
    static String alCentro(int dx, int dz) {
        if (Math.abs(dx) > Math.abs(dz)) {
            return dx > 0 ? "west" : "east";
        }
        return dz > 0 ? "north" : "south";
    }

    // ---------------- miscele di pietre ----------------

    /** Muro di pietra vissuto: mattoni, qualcuno crepato o col muschio. */
    String muratura() {
        int n = caso.nextInt(100);
        return n < 66 ? "stone_bricks" : n < 75 ? "cracked_stone_bricks" : n < 81 ? "mossy_stone_bricks"
                : n < 91 ? "andesite" : "cobblestone";
    }

    /** La parte bassa dei muri, più scura e muschiosa. */
    String zoccolo() {
        int n = caso.nextInt(100);
        return n < 40 ? "cobblestone" : n < 62 ? "mossy_cobblestone" : n < 80 ? "mossy_stone_bricks"
                : n < 90 ? "andesite" : "stone_bricks";
    }

    String selciato() {
        int n = caso.nextInt(100);
        return n < 42 ? "stone_bricks" : n < 60 ? "andesite" : n < 76 ? "cobblestone" : n < 88
                ? "polished_andesite" : n < 94 ? "cracked_stone_bricks" : "mossy_cobblestone";
    }

    void impasto(int x1, int y1, int z1, int x2, int y2, int z2, Supplier<String> quale) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    metti(x, y, z, quale.get());
                }
            }
        }
    }

    // ---------------- forme tonde ----------------

    static boolean nelDisco(int dx, int dz, double r) {
        return dx * dx + dz * dz <= (r + 0.45) * (r + 0.45);
    }

    static boolean sulBordo(int dx, int dz, double r) {
        return nelDisco(dx, dz, r) && !(nelDisco(dx + 1, dz, r) && nelDisco(dx - 1, dz, r)
                && nelDisco(dx, dz + 1, r) && nelDisco(dx, dz - 1, r));
    }

    void disco(int cx, int y, int cz, double r, Supplier<String> quale) {
        int n = (int) Math.ceil(r);
        for (int dx = -n; dx <= n; dx++) {
            for (int dz = -n; dz <= n; dz++) {
                if (nelDisco(dx, dz, r)) {
                    metti(cx + dx, y, cz + dz, quale.get());
                }
            }
        }
    }

    void anello(int cx, int y, int cz, double r, Supplier<String> quale) {
        int n = (int) Math.ceil(r);
        for (int dx = -n; dx <= n; dx++) {
            for (int dz = -n; dz <= n; dz++) {
                if (sulBordo(dx, dz, r)) {
                    metti(cx + dx, y, cz + dz, quale.get());
                }
            }
        }
    }

    /** Il tetto a cono delle torri; restituisce la prima quota libera in cima. */
    int cono(int cx, int y, int cz, double r, int alto, Tetto t) {
        int n = (int) Math.ceil(r);
        for (int k = 0; k < alto; k++) {
            double qui = r * Math.pow(1 - k / (double) alto, 1.08);
            double sopra = k + 1 >= alto ? -1 : r * Math.pow(1 - (k + 1) / (double) alto, 1.08);
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    if (!nelDisco(dx, dz, qui)) {
                        continue;
                    }
                    boolean scoperto = sopra < 0 || !nelDisco(dx, dz, sopra);
                    if (!scoperto && !sulBordo(dx, dz, qui)) {
                        continue;
                    }
                    String blocco = scoperto && Math.abs(dx) != Math.abs(dz) ? t.scala(alCentro(dx, dz)) : t.pieno();
                    metti(cx + dx, y + k, cz + dz, blocco);
                }
            }
        }
        return y + alto;
    }

    /** Pennacchio e bandiera in cima a una guglia. */
    void punta(int x, int y, int z, String colore) {
        metti(x, y, z, "stone_brick_wall");
        metti(x, y + 1, z, "gold_block");
        riempi(x, y + 2, z, x, y + 5, z, "dark_oak_fence");
        if (colore != null) {
            for (int i = 1; i <= 4; i++) {
                riempi(x + i, y + (i == 3 ? 3 : i == 4 ? 4 : 4), z, x + i, y + (i == 3 ? 4 : 5), z,
                        i == 2 ? "yellow_wool" : colore);
            }
        }
    }

    /**
     * Una torre tonda di pietra: scarpa alla base, finestre illuminate, beccatelli e tetto a cono.
     * y = prima quota del muro, alto = altezza fino ai beccatelli.
     */
    void torre(int cx, int cz, int y, int r, int alto, Tetto t, String bandiera) {
        int n = r + 2;
        // scarpa
        for (int k = 0; k < 2; k++) {
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    if (sulBordo(dx, dz, r + 1)) {
                        metti(cx + dx, y + k, cz + dz, k == 0 ? zoccolo() : Math.abs(dx) == Math.abs(dz)
                                ? "cobblestone" : scala("stone_brick", alCentro(dx, dz), false));
                    }
                }
            }
        }
        for (int h = 0; h < alto; h++) {
            int quota = y + h;
            boolean fascia = h % 7 == 5;
            anello(cx, quota, cz, r, () -> fascia ? "polished_andesite" : quota < y + 3 ? zoccolo() : muratura());
        }
        // finestre alte due, con l'architrave sporgente
        for (int h = 6; h + 3 < alto; h += 7) {
            for (int[] d : new int[][]{{0, 1}, {1, 0}, {-1, 0}, {0, -1}}) {
                int x = cx + d[0] * r;
                int z = cz + d[1] * r;
                metti(x, y + h + 1, z, "yellow_stained_glass");
                metti(x, y + h + 2, z, "yellow_stained_glass");
                String verso = alCentro(d[0], d[1]);
                metti(x + d[0], y + h + 3, z + d[1], scala("stone_brick", verso, true));
                metti(x + d[0], y + h, z + d[1], "stone_brick_slab[type=top]");
            }
        }
        // costoloni sulle diagonali
        int q = (int) Math.round(r * 0.72);
        for (int[] d : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            riempi(cx + d[0] * q, y, cz + d[1] * q, cx + d[0] * q, y + alto - 1, cz + d[1] * q,
                    "polished_andesite");
        }
        // beccatelli, ballatoio e tetto
        int su = y + alto;
        for (int dx = -n; dx <= n; dx++) {
            for (int dz = -n; dz <= n; dz++) {
                if (sulBordo(dx, dz, r + 1)) {
                    metti(cx + dx, su - 1, cz + dz, Math.abs(dx) == Math.abs(dz) ? "stone_bricks"
                            : scala("stone_brick", alCentro(dx, dz), true));
                    metti(cx + dx, su, cz + dz, "chiseled_stone_bricks");
                    metti(cx + dx, su + 1, cz + dz, muratura());
                    boolean luce = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz));
                    metti(cx + dx, su + 2, cz + dz, luce ? "yellow_stained_glass" : "white_terracotta");
                    metti(cx + dx, su + 3, cz + dz, TRAVE + "[axis=" + (Math.abs(dx) > Math.abs(dz) ? "z" : "x") + "]");
                }
            }
        }
        int cima = cono(cx, su + 4, cz, r + 2.2, (int) Math.round(r * 2.4) + 4, t);
        punta(cx, cima, cz, bandiera);
    }

    // ---------------- tetti a falde ----------------

    /**
     * Tetto a due falde su un rettangolo, con lo sporto di un blocco. Se lungoZ il colmo va da
     * nord a sud. "timpano" riempie i due triangoli di testa (null per lasciarli aperti).
     * Restituisce la quota del colmo.
     */
    int falde(int x1, int z1, int x2, int z2, int y, boolean lungoZ, Tetto t, String timpano) {
        int a = (lungoZ ? x1 : z1) - 1;
        int b = (lungoZ ? x2 : z2) + 1;
        int c = (lungoZ ? z1 : x1) - 1;
        int d = (lungoZ ? z2 : x2) + 1;
        String sale = lungoZ ? "east" : "south";
        String scende = lungoZ ? "west" : "north";
        int su = y;
        while (a < b) {
            for (int v = c; v <= d; v++) {
                boolean testa = v == c || v == d;
                posa(lungoZ, a, su, v, testa ? "dark_oak_stairs[facing=" + sale + ",half=bottom]" : t.scala(sale));
                posa(lungoZ, b, su, v, testa ? "dark_oak_stairs[facing=" + scende + ",half=bottom]"
                        : t.scala(scende));
            }
            if (b - a > 1 && timpano != null) {
                for (int u = a + 1; u < b; u++) {
                    boolean trave = u == a + 1 || u == b - 1 || (a + b) / 2 == u || (su - y) == 0;
                    for (int v : new int[]{c + 1, d - 1}) {
                        posa(lungoZ, u, su, v, trave ? TRAVE + "[axis=y]" : timpano);
                    }
                }
            }
            a++;
            b--;
            su++;
        }
        for (int v = c; v <= d; v++) {
            if (a == b) {
                posa(lungoZ, a, su, v, t.pieno());
                posa(lungoZ, a, su + 1, v, t.lastra());
            } else {
                posa(lungoZ, a, su - 1, v, t.pieno());
                posa(lungoZ, b, su - 1, v, t.pieno());
                posa(lungoZ, a, su, v, t.lastra());
                posa(lungoZ, b, su, v, t.lastra());
            }
        }
        // occhio illuminato nei timpani abbastanza alti
        int mezzo = ((lungoZ ? x1 : z1) + (lungoZ ? x2 : z2)) / 2;
        if (timpano != null && su - y >= 4) {
            for (int v : new int[]{c + 1, d - 1}) {
                posa(lungoZ, mezzo, y + 1, v, "yellow_stained_glass");
                posa(lungoZ, mezzo, y + 2, v, "yellow_stained_glass");
            }
        }
        return su;
    }

    private void posa(boolean lungoZ, int u, int y, int v, String blocco) {
        if (lungoZ) {
            metti(u, y, v, blocco);
        } else {
            metti(v, y, u, blocco);
        }
    }

    /** Tetto a padiglione (quattro falde). Restituisce la prima quota libera in cima. */
    int padiglione(int x1, int z1, int x2, int z2, int y, Tetto t) {
        while (x1 <= x2 && z1 <= z2) {
            for (int x = x1; x <= x2; x++) {
                metti(x, y, z1, t.scala("south"));
                metti(x, y, z2, t.scala("north"));
            }
            for (int z = z1 + 1; z < z2; z++) {
                metti(x1, y, z, t.scala("east"));
                metti(x2, y, z, t.scala("west"));
            }
            angoli(x1, y, z1, x2, y, z2, t.pieno());
            if (x2 - x1 <= 2 || z2 - z1 <= 2) {
                riempi(x1, y, z1, x2, y, z2, t.pieno());
                return y + 1;
            }
            x1++;
            z1++;
            x2--;
            z2--;
            y++;
        }
        return y;
    }

    // ---------------- ornamenti ----------------

    /** Uno stendardo appeso a un muro, largo tre, con la punta a coda di rondine. */
    void stendardo(int x, int y, int z, boolean lungoX, int alto, String colore) {
        for (int i = -1; i <= 1; i++) {
            int px = lungoX ? x + i : x;
            int pz = lungoX ? z : z + i;
            for (int h = 0; h < alto; h++) {
                if (h == 0 && i != 0) {
                    continue;
                }
                int dalCentro = Math.abs(h - alto / 2 - 1);
                boolean stemma = i == 0 && dalCentro <= 1 || dalCentro == 0;
                metti(px, y + h, pz, h == alto - 1 ? "dark_oak_planks" : stemma ? "yellow_wool" : colore);
            }
        }
        for (int i = -2; i <= 2; i += 4) {
            metti(lungoX ? x + i : x, y + alto - 1, lungoX ? z : z + i, "dark_oak_fence");
        }
    }

    /** Un lampione: base di pietra, palo e lanterna. */
    void lampione(int x, int z, int y) {
        String sotto = in(x, y - 1, z);
        if (sotto == null || sotto.startsWith("water") || sotto.startsWith("farmland")) {
            return;
        }
        for (int h = 0; h <= 4; h++) {
            if (in(x, y + h, z) != null) {
                return;
            }
        }
        metti(x, y, z, "stone_brick_wall");
        riempi(x, y + 1, z, x, y + 3, z, "dark_oak_fence");
        metti(x, y + 4, z, "lantern[hanging=false]");
    }

    /** Un braciere acceso su una colonnina. */
    void braciere(int x, int y, int z) {
        metti(x, y, z, "chiseled_stone_bricks");
        metti(x, y + 1, z, "stone_brick_wall");
        metti(x, y + 2, z, "campfire[lit=true]");
    }

    // ---------------- case a graticcio ----------------

    /**
     * Passa dalle coordinate della casa (u = lungo la facciata, v = verso il retro) a quelle
     * del mondo; "lato" è da che parte guarda la facciata.
     */
    private record Casa(int x, int z, int largo, int fondo, String lato) {
        int wx(int u, int v) {
            return switch (lato) {
                case "south" -> x + u;
                case "north" -> x + largo - 1 - u;
                case "east" -> x + fondo - 1 - v;
                default -> x + v;
            };
        }

        int wz(int u, int v) {
            return switch (lato) {
                case "south" -> z + fondo - 1 - v;
                case "north" -> z + v;
                case "east" -> z + largo - 1 - u;
                default -> z + u;
            };
        }

        /** "front", "back", "left", "right" diventano i punti cardinali */
        String verso(String locale) {
            String[] giro = switch (lato) {
                case "south" -> new String[]{"south", "north", "west", "east"};
                case "north" -> new String[]{"north", "south", "east", "west"};
                case "east" -> new String[]{"east", "west", "south", "north"};
                default -> new String[]{"west", "east", "north", "south"};
            };
            return giro[switch (locale) {
                case "front" -> 0;
                case "back" -> 1;
                case "left" -> 2;
                default -> 3;
            }];
        }

        /** l'asse dei tronchi stesi lungo la facciata (o di fianco) */
        String asse(boolean facciata) {
            boolean ns = lato.equals("south") || lato.equals("north");
            return ns == facciata ? "x" : "z";
        }
    }

    private void in(Casa c, int u, int y, int v, String blocco) {
        metti(c.wx(u, v), y, c.wz(u, v), blocco);
    }

    /**
     * Una casa medievale: pianterreno di pietra, piano di sopra a graticcio che sporge sulla
     * strada, tetto ripido e comignolo. (x, z) è l'angolo nord-ovest, largo = facciata.
     * Se aperta, ha un portone largo senza porta e si può entrare.
     */
    void casa(int x, int z, int largo, int fondo, String lato, Tetto t, String intonaco, boolean aperta) {
        Casa c = new Casa(x, z, largo, fondo, lato);
        int mezzo = largo / 2;
        int ultimo = fondo - 1;
        for (int u = 0; u < largo; u++) {
            for (int v = 0; v < fondo; v++) {
                boolean muro = u == 0 || u == largo - 1 || v == 0 || v == ultimo;
                in(c, u, 0, v, muro ? "cobblestone" : "spruce_planks");
                for (int y = 1; y <= 4; y++) {
                    if (muro) {
                        in(c, u, y, v, y == 1 ? zoccolo() : muratura());
                    } else {
                        togli(c.wx(u, v), y, c.wz(u, v));
                    }
                }
                in(c, u, 5, v, "spruce_planks");
            }
        }
        for (int u : new int[]{0, largo - 1}) {
            for (int v : new int[]{0, ultimo}) {
                for (int y = 1; y <= 4; y++) {
                    in(c, u, y, v, TRAVE + "[axis=y]");
                }
            }
        }
        // finestre del pianterreno, con le imposte
        for (int u : new int[]{2, largo - 3}) {
            if (Math.abs(u - mezzo) < (aperta ? 3 : 2)) {
                continue;
            }
            in(c, u, 2, 0, "glass_pane");
            in(c, u, 3, 0, "glass_pane");
            for (int du : new int[]{-1, 1}) {
                if (u + du > 0 && u + du < largo - 1 && Math.abs(u + du - mezzo) > 1) {
                    for (int y = 2; y <= 3; y++) {
                        in(c, u + du, y, -1, "spruce_trapdoor[facing=" + c.verso("front")
                                + ",half=bottom,open=true]");
                    }
                }
            }
            in(c, u, 1, -1, caso.nextBoolean() ? "flowering_azalea_leaves[persistent=true]"
                    : "azalea_leaves[persistent=true]");
        }
        for (int v = 3; v < fondo - 2; v += 3) {
            for (int u : new int[]{0, largo - 1}) {
                in(c, u, 2, v, "glass_pane");
                in(c, u, 3, v, "glass_pane");
            }
        }
        // portone
        if (aperta) {
            for (int u = mezzo - 1; u <= mezzo + 1; u++) {
                for (int y = 1; y <= 3; y++) {
                    togli(c.wx(u, 0), y, c.wz(u, 0));
                }
            }
            in(c, mezzo - 1, 3, 0, scala("dark_oak", c.verso("left"), true));
            in(c, mezzo + 1, 3, 0, scala("dark_oak", c.verso("right"), true));
        } else {
            for (int y = 1; y <= 2; y++) {
                in(c, mezzo, y, 0, "spruce_door[facing=" + c.verso("back") + ",half="
                        + (y == 1 ? "lower" : "upper") + ",hinge=left]");
            }
            in(c, mezzo, 3, 0, "chiseled_stone_bricks");
            in(c, mezzo - 1, 3, 0, TRAVE + "[axis=" + c.asse(true) + "]");
            in(c, mezzo + 1, 3, 0, TRAVE + "[axis=" + c.asse(true) + "]");
        }
        for (int u = mezzo - 1; u <= mezzo + 1; u++) {
            in(c, u, 0, -1, "polished_andesite");
        }
        // piano di sopra, sporgente di un blocco sulla facciata
        for (int u = 0; u < largo; u++) {
            for (int v = -1; v < fondo; v++) {
                boolean muro = u == 0 || u == largo - 1 || v == -1 || v == ultimo;
                if (!muro) {
                    if (v == 0) {
                        in(c, u, 5, v, "spruce_planks");
                    }
                    continue;
                }
                boolean fianco = u == 0 || u == largo - 1;
                in(c, u, 5, v, TRAVE + "[axis=" + c.asse(!fianco) + "]");
                int passo = fianco ? v + 1 : u;
                int lungo = fianco ? fondo : largo - 1;
                boolean montante = passo % 3 == 0 || passo == lungo || fianco && (v == -1 || v == ultimo);
                for (int y = 6; y <= 8; y++) {
                    String blocco = montante ? TRAVE + "[axis=y]" : intonaco;
                    // saette in diagonale nei riquadri sui fianchi
                    if (!montante && fianco && ((passo / 3) % 2 == 0 ? passo % 3 == y - 6 : passo % 3 == 8 - y)) {
                        blocco = "dark_oak_planks";
                    }
                    in(c, u, y, v, blocco);
                }
                in(c, u, 9, v, TRAVE + "[axis=" + c.asse(!fianco) + "]");
                if (!montante && !fianco && passo % 3 == 1 && u + 1 < largo - 1) {
                    for (int du = 0; du <= 1; du++) {
                        in(c, u + du, 7, v, "glass_pane");
                        in(c, u + du, 8, v, "glass_pane");
                    }
                }
                if (fianco && passo % 3 == 1 && v > 0 && v < ultimo - 1) {
                    in(c, u, 7, v, "yellow_stained_glass");
                    in(c, u, 7, v + 1, "yellow_stained_glass");
                }
            }
        }
        // finestre della facciata: sovrascrivono i riquadri interi
        for (int u = 1; u + 1 < largo - 1; u += 3) {
            for (int du = 0; du <= 1; du++) {
                String vetro = caso.nextInt(3) == 0 ? "yellow_stained_glass" : "glass_pane";
                in(c, u + du, 7, -1, vetro);
                in(c, u + du, 8, -1, vetro);
                in(c, u + du, 6, -2, "spruce_trapdoor[facing=" + c.verso("front") + ",half=top,open=false]");
            }
        }
        // mensole sotto lo sporto
        for (int u : new int[]{0, mezzo - 2, mezzo + 2, largo - 1}) {
            if (u >= 0 && u < largo) {
                in(c, u, 4, -1, scala("dark_oak", c.verso("back"), true));
            }
        }
        in(c, mezzo + (aperta ? 2 : 1), 3, -1, "lantern[hanging=true]");
        in(c, mezzo + (aperta ? 2 : 1), 4, -1, scala("dark_oak", c.verso("back"), true));
        // tetto: il colmo va dalla facciata al retro, lo sporto copre anche il piano sporgente
        boolean lungoZ = lato.equals("south") || lato.equals("north");
        int ax = Math.min(c.wx(0, -1), c.wx(largo - 1, ultimo));
        int bx = Math.max(c.wx(0, -1), c.wx(largo - 1, ultimo));
        int az = Math.min(c.wz(0, -1), c.wz(largo - 1, ultimo));
        int bz = Math.max(c.wz(0, -1), c.wz(largo - 1, ultimo));
        int colmo = falde(ax, az, bx, bz, 10, lungoZ, t, intonaco);
        // comignolo che fuma
        int uc = caso.nextBoolean() ? 1 : largo - 2;
        for (int y = 6; y <= colmo; y++) {
            in(c, uc, y, fondo - 3, y % 3 == 0 ? "cobblestone" : "bricks");
        }
        in(c, uc, colmo + 1, fondo - 3, "stone_brick_wall");
        in(c, uc, colmo + 2, fondo - 3, "campfire[lit=true]");
        // cose appoggiate al muro
        int lato1 = caso.nextBoolean() ? 0 : largo - 1;
        in(c, lato1, 1, -1, "barrel[facing=up]");
        if (caso.nextBoolean()) {
            in(c, lato1, 2, -1, "lantern[hanging=false]");
        }
    }
}
