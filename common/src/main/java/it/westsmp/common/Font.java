package it.westsmp.common;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converte il testo nel font a piccole maiuscole: ᴘʀᴏᴠᴀ ꜰᴏɴᴛ
 * Non tocca tag MiniMessage, codici colore, link e segnaposto.
 */
public final class Font {

    private static final String PICCOLE = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    private static final Pattern DA_SALTARE = Pattern.compile(
            "<[a-zA-Z/#!](?:'[^']*'|\"[^\"]*\"|[^<>'\"])*>"   // tag MiniMessage
            + "|[&§]#[0-9a-fA-F]{6}"                          // colori esadecimali
            + "|[&§][0-9a-fk-orxA-FK-ORX]"                    // colori classici
            + "|(?i:https?://|www\\.)[^\\s<'\"]+"              // link
            + "|(?i:discord\\.gg/)[^\\s<'\"]+"                 // inviti discord
            + "|%[a-zA-Z0-9_]+%"                              // segnaposto %x%
            + "|\\{[a-zA-Z0-9_\\-]+\\}");                     // segnaposto {x}

    private Font() {
    }

    public static String piccolo(String testo) {
        if (testo == null || testo.isEmpty()) {
            return testo;
        }
        StringBuilder risultato = new StringBuilder(testo.length());
        Matcher m = DA_SALTARE.matcher(testo);
        int ultimo = 0;
        while (m.find()) {
            converti(testo, ultimo, m.start(), risultato);
            risultato.append(m.group());
            ultimo = m.end();
        }
        converti(testo, ultimo, testo.length(), risultato);
        return risultato.toString();
    }

    private static void converti(String testo, int da, int a, StringBuilder out) {
        for (int i = da; i < a; i++) {
            char c = testo.charAt(i);
            if (c >= 'a' && c <= 'z') {
                out.append(PICCOLE.charAt(c - 'a'));
            } else if (c >= 'A' && c <= 'Z') {
                out.append(PICCOLE.charAt(c - 'A'));
            } else {
                out.append(c);
            }
        }
    }
}
