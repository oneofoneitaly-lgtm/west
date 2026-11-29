package it.westsmp.extra;

import it.westsmp.common.Oggetti;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Chi viene ucciso da un altro giocatore lascia la sua testa. */
final class Teste implements Listener {

    private final WestExtra plugin;
    /** "uccisore:vittima" -> prima di quando non cade un'altra testa */
    private final Map<String, Long> recenti = new HashMap<>();

    Teste(WestExtra plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void muore(PlayerDeathEvent event) {
        Player vittima = event.getEntity();
        Player uccisore = vittima.getKiller();
        if (uccisore == null || uccisore.equals(vittima) || vittima.hasMetadata("westsmp_arena")
                || ThreadLocalRandom.current().nextInt(100) >= plugin.getConfig().getInt("teste.probabilita", 100)) {
            return;
        }
        // due amici che si uccidono a vicenda non riempiono il server di teste
        String coppia = uccisore.getUniqueId() + ":" + vittima.getUniqueId();
        long adesso = System.currentTimeMillis();
        if (adesso < recenti.getOrDefault(coppia, 0L)) {
            return;
        }
        recenti.put(coppia, adesso + plugin.getConfig().getInt("teste.attesa-minuti", 60) * 60_000L);
        ItemStack testa = Oggetti.crea(plugin, new ItemStack(Material.PLAYER_HEAD),
                "<red>Testa di " + vittima.getName(), List.of("<gray>Presa da <white>" + uccisore.getName(),
                        "<dark_gray>" + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
        if (testa.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(vittima);
            testa.setItemMeta(meta);
        }
        vittima.getWorld().dropItemNaturally(vittima.getLocation(), testa);
    }
}
