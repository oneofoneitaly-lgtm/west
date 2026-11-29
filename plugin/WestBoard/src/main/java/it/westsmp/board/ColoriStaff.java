package it.westsmp.board;

import java.util.List;
import java.util.Locale;

/** Il colore del nome dello staff, uguale a quello della taghetta nel resource pack. */
final class ColoriStaff {

    /**
     * "simbolo" è la taghetta che compare nel prefisso; "nome" il colore esatto (chat e tab);
     * "testa" il colore sopra la testa, dove Minecraft ne permette solo 16.
     */
    record Staff(String gruppo, char simbolo, String nome, String testa) {
    }

    static final List<Staff> TUTTI = List.of(
            new Staff("helper", '', "#3ebc46", "green"),
            new Staff("srhelper", '', "#1e966a", "dark_green"),
            new Staff("mod", '', "#3c96ee", "blue"),
            new Staff("srmod", '', "#285ad0", "blue"),
            new Staff("admin", '', "#e63234", "red"),
            new Staff("sradmin", '', "#aa1622", "dark_red"),
            new Staff("manager", '', "#26c4d0", "dark_aqua"),
            new Staff("owner", '', "#f69614", "gold"),
            new Staff("founder", '', "#a626dc", "dark_purple"));

    private ColoriStaff() {
    }

    /** Il ruolo staff della taghetta mostrata, o null per giocatori e ranghi non staff. */
    static Staff daPrefisso(String prefisso) {
        if (prefisso == null) {
            return null;
        }
        for (Staff s : TUTTI) {
            if (prefisso.indexOf(s.simbolo()) >= 0) {
                return s;
            }
        }
        return null;
    }

    static boolean esadecimale(String colore) {
        return colore != null && colore.matches("#[0-9a-fA-F]{6}");
    }

    /** "#rrggbb" nel formato dei codici colore della chat. */
    static String codiceChat(String colore) {
        StringBuilder codice = new StringBuilder("§x");
        for (char c : colore.substring(1).toLowerCase(Locale.ROOT).toCharArray()) {
            codice.append('§').append(c);
        }
        return codice.toString();
    }

    /** Mette il colore davanti al nome nel formato di chat preparato da LPC. */
    static String colora(String formato, String nome, String colore) {
        String cercato = formato.contains("%1$s") ? "%1$s" : nome;
        int dove = formato.indexOf(cercato);
        if (dove < 0) {
            return formato;
        }
        return formato.substring(0, dove) + codiceChat(colore) + cercato + "§r"
                + formato.substring(dove + cercato.length());
    }
}
