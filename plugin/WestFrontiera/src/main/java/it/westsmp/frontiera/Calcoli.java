package it.westsmp.frontiera;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

/** Orari, direzioni, pesi e pesci: senza niente di Minecraft. */
final class Calcoli {

    private Calcoli() {
    }

    /** Il prossimo "giorno alle ore" dopo adesso. */
    static ZonedDateTime prossimo(ZonedDateTime adesso, DayOfWeek giorno, LocalTime ora) {
        ZonedDateTime prova = adesso.with(TemporalAdjusters.nextOrSame(giorno)).with(ora);
        return prova.isAfter(adesso) ? prova : adesso.with(TemporalAdjusters.next(giorno)).with(ora);
    }

    static DayOfWeek giorno(String nome) {
        return switch (nome == null ? "" : nome.toLowerCase(Locale.ROOT).replace("ì", "i")) {
            case "lunedi" -> DayOfWeek.MONDAY;
            case "martedi" -> DayOfWeek.TUESDAY;
            case "mercoledi" -> DayOfWeek.WEDNESDAY;
            case "giovedi" -> DayOfWeek.THURSDAY;
            case "venerdi" -> DayOfWeek.FRIDAY;
            case "domenica" -> DayOfWeek.SUNDAY;
            default -> DayOfWeek.SATURDAY;
        };
    }

    /**
     * La freccia da mostrare a chi guarda verso "yaw" (gradi di Minecraft) per
     * andare verso un punto distante dx, dz.
     */
    static String freccia(float yaw, double dx, double dz) {
        double verso = Math.toDegrees(Math.atan2(-dx, dz));
        double differenza = ((verso - yaw) % 360 + 360) % 360;
        String[] frecce = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        return frecce[(int) Math.round(differenza / 45) % 8];
    }

    /** Estrazione a pesi: "caso" fra 0 (compreso) e 1 (escluso). */
    static <T> T estrai(List<T> voci, ToIntFunction<T> peso, double caso) {
        long totale = voci.stream().mapToLong(v -> Math.max(0, peso.applyAsInt(v))).sum();
        if (totale == 0) {
            return null;
        }
        double soglia = caso * totale;
        for (T voce : voci) {
            soglia -= Math.max(0, peso.applyAsInt(voce));
            if (soglia < 0) {
                return voce;
            }
        }
        return voci.get(voci.size() - 1);
    }

    /** Lunghezza in centimetri di un pesce: quelli grandi sono rari. */
    static int taglia(String tipo, double caso) {
        int[] limiti = switch (tipo) {
            case "SALMON" -> new int[]{30, 110};
            case "TROPICAL_FISH" -> new int[]{8, 90};
            case "PUFFERFISH" -> new int[]{10, 95};
            default -> new int[]{20, 100};
        };
        return limiti[0] + (int) Math.floor(caso * caso * caso * (limiti[1] - limiti[0] + 1));
    }
}
