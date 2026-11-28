package it.westsmp.chat;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Controlli sul testo della chat (senza dipendenze da Bukkit). */
final class Filtro {

    private static final Pattern IP = Pattern.compile(
            "(?<![\\d.])(?:\\d{1,3}\\.){3}\\d{1,3}(?![\\d.])");
    private static final Pattern DOMINIO = Pattern.compile(
            "(?i)(?<![a-z0-9-])((?:[a-z0-9-]+\\.)+(?:com|net|org|it|eu|gg|me|xyz|io|fun|club|online|shop))(?![a-z0-9-])");

    private Filtro() {
    }

    static boolean pubblicita(String messaggio, Collection<String> permessi) {
        if (IP.matcher(messaggio).find()) {
            return true;
        }
        Matcher m = DOMINIO.matcher(messaggio);
        while (m.find()) {
            String dominio = m.group(1).toLowerCase(Locale.ROOT);
            boolean ok = permessi.stream()
                    .map(d -> d.toLowerCase(Locale.ROOT))
                    .anyMatch(d -> dominio.equals(d) || dominio.endsWith("." + d));
            if (!ok) {
                return true;
            }
        }
        return false;
    }

    static boolean menziona(String messaggio, String nome) {
        return Pattern.compile("(?i)(?<![a-z0-9_])" + Pattern.quote(nome) + "(?![a-z0-9_])")
                .matcher(messaggio)
                .find();
    }
}
