package it.westsmp.staff;

import org.bukkit.Material;

import java.time.Duration;

/** Le punizioni disponibili nel menu /punisci. */
enum Tipo {
    AVVISO("Avviso", "avviso", Material.PAPER, null),
    ESPULSIONE("Espulsione", "espulsione", Material.LEATHER_BOOTS, null),
    MUTO_10M("Muto 10 minuti", "muto", Material.YELLOW_DYE, Duration.ofMinutes(10)),
    MUTO_1H("Muto 1 ora", "muto", Material.ORANGE_DYE, Duration.ofHours(1)),
    MUTO_1G("Muto 1 giorno", "muto", Material.RED_DYE, Duration.ofDays(1)),
    BAN_1G("Ban 1 giorno", "ban", Material.IRON_BARS, Duration.ofDays(1)),
    BAN_7G("Ban 7 giorni", "ban", Material.IRON_DOOR, Duration.ofDays(7)),
    BAN_SEMPRE("Ban permanente", "banperm", Material.BARRIER, null);

    final String nome;
    /** serve il permesso weststaff.punisci.<famiglia> */
    final String famiglia;
    final Material icona;
    /** null = istantanea o permanente */
    final Duration durata;

    Tipo(String nome, String famiglia, Material icona, Duration durata) {
        this.nome = nome;
        this.famiglia = famiglia;
        this.icona = icona;
        this.durata = durata;
    }

    boolean muto() {
        return famiglia.equals("muto");
    }

    boolean ban() {
        return famiglia.startsWith("ban");
    }

    /** Si può punire solo chi ha un livello staff più basso del proprio. */
    static boolean livelloSufficiente(int mio, int suo) {
        return suo == 0 || mio > suo;
    }
}
