package it.westsmp.common;

/** I link del sito e del Discord scritti nei config. */
public final class Link {

    private Link() {
    }

    /** Il link con https:// davanti, oppure null se manca o non è utilizzabile. */
    public static String pulisci(String link) {
        if (link == null) {
            return null;
        }
        String s = link.trim();
        // apici, spazi e segni < > romperebbero il messaggio
        if (s.isEmpty() || !s.matches("[^\\s'\"<>]+") || !s.contains(".")) {
            return null;
        }
        return s.regionMatches(true, 0, "http://", 0, 7) || s.regionMatches(true, 0, "https://", 0, 8)
                ? s : "https://" + s;
    }

    /** Mette i link al posto di {discord} e {sito}; null se ne serve uno che non c'è. */
    public static String inserisci(String testo, String discord, String sito) {
        String d = pulisci(discord);
        String s = pulisci(sito);
        if (testo.contains("{discord}") && d == null || testo.contains("{sito}") && s == null) {
            return null;
        }
        return testo.replace("{discord}", d == null ? "" : d).replace("{sito}", s == null ? "" : s);
    }
}
