package it.westsmp.premi;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Calcoli su giorni, settimane e scelta delle missioni. */
final class Calendario {

    private Calendario() {
    }

    /** La serie continua solo se l'ultimo premio è di ieri. */
    static int nuovaSerie(String ultimo, int serie, LocalDate oggi) {
        return oggi.minusDays(1).toString().equals(ultimo) ? serie + 1 : 1;
    }

    static String settimana(LocalDate giorno) {
        return giorno.get(IsoFields.WEEK_BASED_YEAR) + "-" + giorno.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    /** Sempre le stesse missioni per lo stesso giocatore nello stesso periodo. */
    static List<String> scegli(List<String> tutte, int quante, UUID giocatore, String periodo) {
        List<String> mescolate = new ArrayList<>(tutte);
        Collections.shuffle(mescolate, new Random(giocatore.hashCode() * 31L + periodo.hashCode()));
        return mescolate.subList(0, Math.max(0, Math.min(quante, mescolate.size())));
    }
}
