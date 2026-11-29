package it.westsmp.extra;

import it.westsmp.common.Oggetti;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** /bottiglia: mette i tuoi livelli in una bottiglia da conservare o regalare. */
final class Bottiglie implements Listener {

    private final WestExtra plugin;
    private final NamespacedKey chiave;

    Bottiglie(WestExtra plugin) {
        this.plugin = plugin;
        this.chiave = new NamespacedKey(plugin, "punti");
    }

    void comando(Player p, String[] args) {
        int livello = p.getLevel();
        int quanti = args.length != 1 ? -1 : args[0].equalsIgnoreCase("tutto") ? livello
                : it.westsmp.common.Cifre.intero(args[0], -1);
        if (p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff")
                || p.getGameMode() != GameMode.SURVIVAL) {
            plugin.invia(p, "non-qui");
            return;
        }
        if (quanti < 1) {
            plugin.invia(p, "bottiglia-uso");
            return;
        }
        if (quanti > livello) {
            plugin.invia(p, "bottiglia-pochi-livelli", WestExtra.val("livello", livello));
            return;
        }
        // si prende solo il valore dei livelli interi: la barra non si può duplicare
        long punti = Interesse.punti(livello) - Interesse.punti(livello - quanti);
        if (punti <= 0 || punti > Integer.MAX_VALUE) {
            plugin.invia(p, "bottiglia-uso");
            return;
        }
        if (plugin.getConfig().getBoolean("bottiglia.serve-bottiglia-vuota", true)
                && !p.getInventory().removeItem(new ItemStack(Material.GLASS_BOTTLE)).isEmpty()) {
            plugin.invia(p, "bottiglia-serve-vuota");
            return;
        }
        ItemStack bottiglia = Oggetti.crea(plugin, new ItemStack(Material.EXPERIENCE_BOTTLE),
                "<green><bold>Bottiglia di esperienza",
                List.of("<gray>Contiene <white>" + punti + " <gray>punti",
                        "<dark_gray>Riempita da " + p.getName(), " ", "<yellow>Clic destro per berla"));
        ItemMeta meta = bottiglia.getItemMeta();
        meta.getPersistentDataContainer().set(chiave, PersistentDataType.INTEGER, (int) punti);
        bottiglia.setItemMeta(meta);
        p.setLevel(livello - quanti);
        Oggetti.dai(p, bottiglia);
        p.saveData();
        plugin.invia(p, "bottiglia-riempita", WestExtra.val("livelli", quanti), WestExtra.val("punti", punti));
    }

    private int contenuto(ItemStack item) {
        if (item == null || item.getType() != Material.EXPERIENCE_BOTTLE || item.getItemMeta() == null) {
            return 0;
        }
        Integer punti = item.getItemMeta().getPersistentDataContainer().get(chiave, PersistentDataType.INTEGER);
        return punti == null ? 0 : punti;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void beve(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        int punti = contenuto(item);
        if (punti <= 0 || event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        // mai lanciata: si perderebbe il contenuto
        Player p = event.getPlayer();
        if (event.getClickedBlock() != null && event.getClickedBlock().getType().isInteractable()
                && !p.isSneaking()) {
            // casse, porte e banchi si aprono come sempre, la bottiglia resta in mano
            event.setUseItemInHand(Event.Result.DENY);
            return;
        }
        event.setCancelled(true);
        if (p.hasMetadata("westsmp_arena")) {
            plugin.invia(p, "non-qui");
            return;
        }
        item.setAmount(item.getAmount() - 1);
        p.giveExp(punti);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
        plugin.invia(p, "bottiglia-bevuta", WestExtra.val("punti", punti));
    }

    @EventHandler(ignoreCancelled = true)
    public void distributore(BlockDispenseEvent event) {
        if (contenuto(event.getItem()) > 0) {
            event.setCancelled(true);
        }
    }
}
