package it.westsmp.arene;

import java.util.ArrayList;
import java.util.List;

/** Quanto è difficile ogni ondata della cripta: solo numeri, senza Minecraft. */
final class Ondate {

    private Ondate() {
    }

    static boolean capo(int ondata) {
        return ondata % 5 == 0;
    }

    /** Quanti mostri normali (senza il capo). */
    static int quanti(int ondata, int giocatori) {
        int n = 2 + ondata + 2 * (Math.max(1, giocatori) - 1);
        return Math.min(28, capo(ondata) ? n / 2 : n);
    }

    static double vita(int ondata) {
        return 1 + 0.08 * Math.max(0, ondata - 1);
    }

    static double danno(int ondata) {
        return 1 + 0.05 * Math.max(0, ondata - 1);
    }

    static double vitaCapo(int ondata, int giocatori) {
        return Math.min(1000, 60 + 60.0 * Math.max(1, giocatori) + 14.0 * ondata);
    }

    /** I tipi di mostro che possono comparire, sempre di più andando avanti. */
    static List<String> tipi(int ondata) {
        List<String> tipi = new ArrayList<>(List.of("ZOMBIE"));
        String[] dopo = {"2:SKELETON", "3:SPIDER", "4:HUSK", "6:CAVE_SPIDER", "8:WITHER_SKELETON",
                "11:VINDICATOR", "14:PILLAGER"};
        for (String voce : dopo) {
            String[] p = voce.split(":");
            if (ondata >= Integer.parseInt(p[0])) {
                tipi.add(p[1]);
            }
        }
        return tipi;
    }

    static String tipoCapo(int ondata) {
        String[] capi = {"ZOMBIE", "SKELETON", "VINDICATOR", "WITHER_SKELETON"};
        return capi[(Math.max(5, ondata) / 5 - 1) % capi.length];
    }

    /** I soldi guadagnati superando un'ondata. */
    static double premio(int ondata, double base, double crescita) {
        return Math.max(0, base) + Math.max(0, crescita) * Math.max(0, ondata - 1);
    }
}
