package it.westsmp.hub;

import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

/**
 * Nella lobby d'ingresso non si tocca niente, non ci si fa male e non si usano oggetti:
 * l'inventario è quello dell'SMP e deve tornare identico. Costruisce solo chi ha
 * westhub.costruisci ed è in creativa.
 */
final class Protezione implements Listener {

    private final WestHub plugin;

    Protezione(WestHub plugin) {
        this.plugin = plugin;
    }

    private boolean fermato(Player p) {
        return plugin.inHub(p.getWorld())
                && !(p.getGameMode() == GameMode.CREATIVE && p.hasPermission("westhub.costruisci"));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void rompe(BlockBreakEvent e) {
        if (fermato(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void piazza(BlockPlaceEvent e) {
        if (fermato(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void versa(PlayerBucketEmptyEvent e) {
        if (fermato(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void riempie(PlayerBucketFillEvent e) {
        if (fermato(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    // per ultimo, così nessun altro plugin riabilita l'oggetto in mano
    @EventHandler(priority = EventPriority.HIGHEST)
    public void usa(PlayerInteractEvent e) {
        if (fermato(e.getPlayer())) {
            e.setUseItemInHand(Event.Result.DENY);
            e.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void tocca(PlayerInteractEntityEvent e) {
        if (fermato(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void lancia(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player p && fermato(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void lascia(PlayerDropItemEvent e) {
        if (fermato(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void raccoglie(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && fermato(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void scambia(PlayerSwapHandItemsEvent e) {
        // niente scorciatoie dei menu dell'SMP
        if (fermato(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void posa(EntityPlaceEvent e) {
        Player p = e.getPlayer();
        if (p != null && fermato(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void danno(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && plugin.inHub(p.getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void fame(FoodLevelChangeEvent e) {
        Entity chi = e.getEntity();
        if (plugin.inHub(chi.getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void nasce(CreatureSpawnEvent e) {
        CreatureSpawnEvent.SpawnReason motivo = e.getSpawnReason();
        if (plugin.inHub(e.getEntity().getWorld()) && motivo != CreatureSpawnEvent.SpawnReason.CUSTOM
                && motivo != CreatureSpawnEvent.SpawnReason.COMMAND) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void pioggia(WeatherChangeEvent e) {
        if (e.toWeatherState() && plugin.inHub(e.getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void scorre(BlockFromToEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void brucia(BlockBurnEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void cresce(BlockGrowEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void espande(BlockSpreadEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void svanisce(BlockFadeEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void foglie(LeavesDecayEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void modifica(EntityChangeBlockEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void esplosione(EntityExplodeEvent e) {
        if (plugin.inHub(e.getEntity().getWorld())) {
            e.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void esplosioneBlocco(BlockExplodeEvent e) {
        if (plugin.inHub(e.getBlock().getWorld())) {
            e.blockList().clear();
        }
    }
}
