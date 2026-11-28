package it.westsmp.staff;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Blocco dei giocatori e controllo di inventario ed ender chest. */
final class Controllo implements Listener {

    private record Vista(UUID bersaglio, Inventory inventario) {
    }

    private final WestStaff plugin;
    private final Set<UUID> bloccati = new HashSet<>();
    private final Map<UUID, Vista> viste = new HashMap<>();

    Controllo(WestStaff plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (UUID id : bloccati) {
                Player p = plugin.getServer().getPlayer(id);
                if (p != null) {
                    p.sendActionBar(plugin.messaggio("sei-bloccato-barra"));
                }
            }
        }, 20L, 30L);
    }

    void blocca(org.bukkit.command.CommandSender sender, String[] args) {
        Player p = args.length == 1 ? plugin.getServer().getPlayerExact(args[0]) : null;
        if (p == null) {
            plugin.invia(sender, "uso-blocca");
            return;
        }
        if (bloccati.remove(p.getUniqueId())) {
            plugin.invia(p, "sbloccato");
            plugin.avvisaStaff("registro-sblocco", WestStaff.val("staff", sender.getName()),
                    WestStaff.val("giocatore", p.getName()));
            return;
        }
        if (p.hasPermission("weststaff.immune") || (sender instanceof Player s
                && !Tipo.livelloSufficiente(WestStaff.livello(s), WestStaff.livello(p)))) {
            plugin.invia(sender, "non-puoi-punire");
            return;
        }
        bloccati.add(p.getUniqueId());
        p.closeInventory();
        plugin.invia(p, "bloccato");
        plugin.avvisaStaff("registro-blocco", WestStaff.val("staff", sender.getName()),
                WestStaff.val("giocatore", p.getName()));
    }

    void controlla(Player staff, String[] args) {
        Player p = args.length >= 1 ? plugin.getServer().getPlayerExact(args[0]) : null;
        if (p == null || p.equals(staff)) {
            plugin.invia(staff, "uso-controlla");
            return;
        }
        Inventory inventario = args.length > 1 && args[1].equalsIgnoreCase("ender")
                ? p.getEnderChest() : p.getInventory();
        staff.openInventory(inventario);
        viste.put(staff.getUniqueId(), new Vista(p.getUniqueId(), inventario));
    }

    private boolean solaLettura(Player staff, Inventory sopra) {
        Vista v = viste.get(staff.getUniqueId());
        return v != null && v.inventario().equals(sopra)
                && (!staff.hasPermission("weststaff.controlla.modifica") || staff.hasMetadata("westsmp_staff"));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void clic(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && (bloccati.contains(p.getUniqueId())
                || solaLettura(p, e.getView().getTopInventory()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void trascina(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && (bloccati.contains(p.getUniqueId())
                || solaLettura(p, e.getView().getTopInventory()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void chiude(InventoryCloseEvent e) {
        Vista v = viste.get(e.getPlayer().getUniqueId());
        if (v != null && v.inventario().equals(e.getInventory())) {
            viste.remove(e.getPlayer().getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void muove(PlayerMoveEvent e) {
        if (bloccati.contains(e.getPlayer().getUniqueId()) && e.hasChangedPosition()) {
            // si può girare la testa, non spostarsi
            var fermo = e.getFrom().clone();
            fermo.setYaw(e.getTo().getYaw());
            fermo.setPitch(e.getTo().getPitch());
            e.setTo(fermo);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void comando(PlayerCommandPreprocessEvent e) {
        String nome = WestStaff.nomeComando(e.getMessage());
        if (bloccati.contains(e.getPlayer().getUniqueId())
                && !plugin.getConfig().getStringList("comandi-permessi-da-bloccati").contains(nome)) {
            e.setCancelled(true);
            plugin.invia(e.getPlayer(), "bloccato");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void usa(PlayerInteractEvent e) {
        if (bloccati.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void rompe(BlockBreakEvent e) {
        if (bloccati.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void piazza(BlockPlaceEvent e) {
        if (bloccati.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void lascia(PlayerDropItemEvent e) {
        if (bloccati.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void danno(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && bloccati.contains(p.getUniqueId())) {
            e.setCancelled(true);
        }
        if (e instanceof EntityDamageByEntityEvent colpo && colpo.getDamager() instanceof Player autore
                && bloccati.contains(autore.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        viste.remove(id);
        // chi stava guardando il suo inventario viene chiuso
        for (var voce : new ArrayList<>(viste.entrySet())) {
            if (voce.getValue().bersaglio().equals(id)) {
                Player staff = plugin.getServer().getPlayer(voce.getKey());
                viste.remove(voce.getKey());
                if (staff != null) {
                    staff.closeInventory();
                }
            }
        }
        if (bloccati.remove(id)) {
            plugin.avvisaStaff("uscito-bloccato", WestStaff.val("giocatore", e.getPlayer().getName()));
        }
    }
}
