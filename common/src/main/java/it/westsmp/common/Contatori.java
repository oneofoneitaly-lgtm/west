package it.westsmp.common;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * Contatori salvati sul giocatore (boss battuti, duelli vinti...). Li scrive il
 * plugin dell'attività e li leggono pass e obiettivi, senza dipendere l'uno dall'altro.
 */
public final class Contatori {

    private Contatori() {
    }

    private static NamespacedKey chiave(String nome) {
        return NamespacedKey.fromString("westsmp:conta_" + nome);
    }

    public static long leggi(Player p, String nome) {
        return p.getPersistentDataContainer().getOrDefault(chiave(nome), PersistentDataType.LONG, 0L);
    }

    public static void aggiungi(Player p, String nome, long quanto) {
        p.getPersistentDataContainer().set(chiave(nome), PersistentDataType.LONG, leggi(p, nome) + quanto);
    }
}
