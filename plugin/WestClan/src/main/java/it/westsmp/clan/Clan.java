package it.westsmp.clan;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

final class Clan {

    static final class Membro {
        String nome;
        boolean ufficiale;

        Membro(String nome, boolean ufficiale) {
            this.nome = nome;
            this.ufficiale = ufficiale;
        }
    }

    final String tag;
    UUID capo;
    final Map<UUID, Membro> membri = new LinkedHashMap<>();
    boolean fuocoAmico;
    int uccisioni;
    int livello = 1;
    /** soldi della banca comune */
    double banca;
    /** mondo, x, y, z, rotazione, inclinazione; null se non impostata */
    String casa;

    Clan(String tag, UUID capo) {
        this.tag = tag;
        this.capo = capo;
    }

    /** Il tag senza distinzione tra maiuscole e minuscole. */
    static String chiave(String tag) {
        return tag.toLowerCase(java.util.Locale.ROOT);
    }

    static boolean tagValido(String tag, int massimo) {
        return tag.matches("[A-Za-z0-9]{2," + Math.max(2, massimo) + "}");
    }

    boolean comanda(UUID id) {
        Membro m = membri.get(id);
        return id.equals(capo) || (m != null && m.ufficiale);
    }
}
