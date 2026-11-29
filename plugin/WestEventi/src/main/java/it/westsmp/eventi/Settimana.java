package it.westsmp.eventi;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;

/** Le settimane della sfida (da lunedì a domenica). */
final class Settimana {

    private Settimana() {
    }

    static String chiave(LocalDate giorno) {
        return giorno.get(IsoFields.WEEK_BASED_YEAR) + "-W" + giorno.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    /** Quale obiettivo tocca: cambia ogni settimana e gira su tutti. */
    static int turno(LocalDate giorno, int quanti) {
        long lunedi = giorno.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay();
        return (int) Math.floorMod(Math.floorDiv(lunedi, 7), (long) Math.max(1, quanti));
    }

    static long millisecondiAllaFine(LocalDateTime adesso) {
        LocalDateTime fine = adesso.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay();
        return java.time.Duration.between(adesso, fine).toMillis();
    }
}
