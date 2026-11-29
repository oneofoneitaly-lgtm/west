package it.westsmp.board;

import java.util.ArrayList;
import java.util.List;

/** Le scritte delle versioni precedenti da sostituire nei config già presenti sul server. */
final class Aggiorna {

    static final String LOGO = "<white>\uE100";
    static final String LOGO_PICCOLO = "<white>\uE101";
    /** nella lobby il titolo ora è già "LOBBY": la riga uguale è di troppo */
    private static final String RIGA_LOBBY = "<gradient:#ff9a3c:#ffd56b><bold>LOBBY</bold></gradient>";

    private Aggiorna() {
    }

    static List<String> righe(List<String> prima, boolean lobby) {
        List<String> dopo = new ArrayList<>();
        boolean saltaVuota = false;
        for (String riga : prima) {
            if (lobby && riga.equals(RIGA_LOBBY)) {
                saltaVuota = true;
                continue;
            }
            if (saltaVuota && riga.isBlank()) {
                saltaVuota = false;
                continue;
            }
            saltaVuota = false;
            dopo.add(riga.replace("Rango: <rango>", "Rank: <rango>"));
        }
        return dopo;
    }
}
