package it.westsmp.common;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/** Appuntamenti scritti nei config: "21:00" (ogni giorno) oppure "sabato 18:00". */
public final class Orari {

    private static final String[] GIORNI = {"lun", "mar", "mer", "gio", "ven", "sab", "dom"};

    private Orari() {
    }

    /** Il fuso orario scritto nel config; se è sbagliato vale quello del server. */
    public static ZoneId fuso(String nome) {
        try {
            return ZoneId.of(nome);
        } catch (RuntimeException e) {
            return ZoneId.systemDefault();
        }
    }

    /** Il primo appuntamento dopo "adesso" fra quelli scritti, oppure null se nessuno è valido. */
    public static LocalDateTime prossimo(LocalDateTime adesso, List<String> orari) {
        LocalDateTime migliore = null;
        for (String testo : orari) {
            LocalDateTime t = prossimo(adesso, testo);
            if (t != null && (migliore == null || t.isBefore(migliore))) {
                migliore = t;
            }
        }
        return migliore;
    }

    public static LocalDateTime prossimo(LocalDateTime adesso, String testo) {
        if (testo == null) {
            return null;
        }
        String[] parti = testo.trim().toLowerCase(Locale.ROOT).split("\\s+");
        DayOfWeek giorno = null;
        if (parti.length == 2) {
            giorno = giorno(parti[0]);
            if (giorno == null) {
                return null;
            }
        } else if (parti.length != 1) {
            return null;
        }
        String ora = parti[parti.length - 1];
        if (!ora.matches("([01]?\\d|2[0-3]):[0-5]\\d")) {
            return null;
        }
        String[] hm = ora.split(":");
        LocalTime t = LocalTime.of(Integer.parseInt(hm[0]), Integer.parseInt(hm[1]));
        for (int avanti = 0; avanti <= 7; avanti++) {
            LocalDateTime prova = adesso.toLocalDate().plusDays(avanti).atTime(t);
            if (prova.isAfter(adesso) && (giorno == null || prova.getDayOfWeek() == giorno)) {
                return prova;
            }
        }
        return null;
    }

    /** "sabato", "sab", "SATURDAY": null se non è un giorno. */
    public static DayOfWeek giorno(String nome) {
        String s = nome.toLowerCase(Locale.ROOT).replace("ì", "i");
        for (int i = 0; i < GIORNI.length; i++) {
            if (s.startsWith(GIORNI[i]) || s.equalsIgnoreCase(DayOfWeek.of(i + 1).name())) {
                return DayOfWeek.of(i + 1);
            }
        }
        return null;
    }
}
