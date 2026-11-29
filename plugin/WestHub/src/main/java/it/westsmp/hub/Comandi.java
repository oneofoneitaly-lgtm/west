package it.westsmp.hub;

import java.util.Collection;
import java.util.Locale;

/** Quali comandi si possono scrivere nella lobby d'ingresso. */
final class Comandi {

    private Comandi() {
    }

    /** Il nome del comando scritto in chat: "/Essentials:MSG ciao" diventa "msg". */
    static String nome(String messaggio) {
        String testo = messaggio.startsWith("/") ? messaggio.substring(1) : messaggio;
        String primo = testo.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        return primo.substring(primo.indexOf(':') + 1);
    }

    static boolean permesso(String messaggio, Collection<String> permessi) {
        String nome = nome(messaggio);
        return permessi.stream().anyMatch(c -> c.equalsIgnoreCase(nome));
    }
}
