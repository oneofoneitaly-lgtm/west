package it.westsmp.sociale;

import it.westsmp.common.Cifre;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** /profilo: le statistiche di un giocatore in un menu. */
final class Profilo implements Listener {

    private static final DateTimeFormatter GIORNO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final WestSociale plugin;
    private final Amici amici;

    Profilo(WestSociale plugin, Amici amici) {
        this.plugin = plugin;
        this.amici = amici;
    }

    void comando(Player p, String[] args) {
        OfflinePlayer chi = args.length > 0 ? plugin.cerca(p, args[0]) : p;
        if (chi == null) {
            plugin.invia(p, "mai-visto", WestSociale.val("giocatore", args[0]));
        } else {
            apri(p, chi);
        }
    }

    /** Accovacciato + clic destro su un giocatore apre il suo profilo. */
    @EventHandler
    public void clic(PlayerInteractEntityEvent event) {
        Player p = event.getPlayer();
        // in staff mode il clic su un giocatore serve agli attrezzi dello staff
        if (event.getHand() == EquipmentSlot.HAND && p.isSneaking() && !p.hasMetadata("westsmp_staff")
                && event.getRightClicked() instanceof Player altro && p.canSee(altro)
                && !altro.hasMetadata("NPC") && plugin.getConfig().getBoolean("profilo.clic-accovacciato", true)) {
            apri(p, altro);
        }
    }

    private void apri(Player p, OfflinePlayer chi) {
        String nome = chi.getName() == null ? "?" : chi.getName();
        Gui gui = new Gui(4, plugin.testo("<dark_gray>Profilo di " + nome.replace("<", "")));
        Player online = chi.getPlayer() != null && p.canSee(chi.getPlayer()) ? chi.getPlayer() : null;

        ItemStack testa = Oggetti.crea(plugin, Material.PLAYER_HEAD, "<gold><bold>" + nome,
                online != null ? "<green>Connesso" : "<gray>Non connesso",
                "<gray>Su WestSMP dal <white>" + giorno(chi.getFirstPlayed()));
        if (testa.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(chi);
            testa.setItemMeta(meta);
        }
        gui.metti(4, testa);

        long minuti = chi.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200L;
        voce(gui, 19, Material.CLOCK, "<yellow>Tempo di gioco", minuti / 60 + "h " + minuti % 60 + "m");
        voce(gui, 20, Material.GOLD_INGOT, "<green>Soldi",
                Soldi.disponibile() ? Cifre.soldi(Soldi.saldo(chi)) : "-");
        int uccisioni = chi.getStatistic(Statistic.PLAYER_KILLS);
        int morti = chi.getStatistic(Statistic.DEATHS);
        voce(gui, 21, Material.IRON_SWORD, "<red>Giocatori uccisi", String.valueOf(uccisioni));
        voce(gui, 22, Material.SKELETON_SKULL, "<gray>Morti", String.valueOf(morti));
        voce(gui, 23, Material.ZOMBIE_HEAD, "<dark_green>Mostri uccisi",
                String.valueOf(chi.getStatistic(Statistic.MOB_KILLS)));
        voce(gui, 24, Material.FISHING_ROD, "<aqua>Pesci presi",
                String.valueOf(chi.getStatistic(Statistic.FISH_CAUGHT)));
        String clan = online != null && !online.getMetadata("westsmp_clan").isEmpty()
                ? online.getMetadata("westsmp_clan").get(0).asString() : "-";
        voce(gui, 25, Material.WHITE_BANNER, "<gold>Clan", clan);

        if (online != null && !online.equals(p)) {
            if (amici.sono(p.getUniqueId(), online.getUniqueId())) {
                gui.metti(31, Oggetti.crea(plugin, Material.POPPY, "<light_purple>Siete amici"));
            } else {
                gui.metti(31, Oggetti.crea(plugin, Material.POPPY, "<light_purple><bold>Aggiungi agli amici",
                        "<yellow>Clicca per inviare la richiesta"), clic -> {
                    clic.giocatore().closeInventory();
                    if (online.isOnline()) {
                        amici.chiedi(clic.giocatore(), online);
                    }
                });
            }
        }
        gui.apri(p);
    }

    private void voce(Gui gui, int slot, Material materiale, String nome, String valore) {
        gui.metti(slot, Oggetti.crea(plugin, materiale, nome, "<white>" + valore.replace("<", "")));
    }

    private static String giorno(long millisecondi) {
        return millisecondi <= 0 ? "oggi"
                : GIORNO.format(Instant.ofEpochMilli(millisecondi).atZone(ZoneId.systemDefault()));
    }
}
