package it.westsmp.lobby;

import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

/**
 * La lobby non si può modificare e lì non ci si fa male. Costruisce solo chi ha
 * westlobby.costruisci ed è in creativa.
 */
final class Protezione implements Listener {

    private final WestLobby plugin;

    Protezione(WestLobby plugin) {
        this.plugin = plugin;
    }

    private boolean lobby(World mondo) {
        return mondo.equals(plugin.lobby());
    }

    private boolean fermato(Player p) {
        return lobby(p.getWorld())
                && !(p.getGameMode() == GameMode.CREATIVE && p.hasPermission("westlobby.costruisci"));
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

    // per ultimo: prima devono poter reagire casse, menu e strumenti dello staff
    @EventHandler(priority = EventPriority.HIGHEST)
    public void usa(PlayerInteractEvent e) {
        if (!fermato(e.getPlayer())) {
            return;
        }
        if (e.getAction() == Action.PHYSICAL) {
            e.setCancelled(true);
            return;
        }
        // niente perle, barche, uova...; le chiavi delle casse le gestisce WestCasse
        e.setUseItemInHand(Event.Result.DENY);
        Block b = e.getClickedBlock();
        if (b != null && e.getAction() == Action.RIGHT_CLICK_BLOCK && chiuso(b)) {
            e.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    private static boolean chiuso(Block b) {
        String nome = b.getType().name();
        return b.getState() instanceof Container || nome.contains("TRAPDOOR") || nome.contains("CAMPFIRE")
                || nome.contains("FENCE_GATE") || nome.contains("POT") || nome.contains("CAULDRON");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void lascia(PlayerDropItemEvent e) {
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
        if (e.getEntity() instanceof Player p && lobby(p.getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void fame(FoodLevelChangeEvent e) {
        Entity chi = e.getEntity();
        if (lobby(chi.getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void nasce(CreatureSpawnEvent e) {
        CreatureSpawnEvent.SpawnReason motivo = e.getSpawnReason();
        if (lobby(e.getEntity().getWorld()) && motivo != CreatureSpawnEvent.SpawnReason.CUSTOM
                && motivo != CreatureSpawnEvent.SpawnReason.COMMAND) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void pioggia(WeatherChangeEvent e) {
        if (e.toWeatherState() && lobby(e.getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void scorre(BlockFromToEvent e) {
        if (lobby(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void brucia(BlockBurnEvent e) {
        if (lobby(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void cresce(BlockGrowEvent e) {
        if (lobby(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void espande(BlockSpreadEvent e) {
        if (lobby(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void svanisce(BlockFadeEvent e) {
        if (lobby(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void modifica(EntityChangeBlockEvent e) {
        if (lobby(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void esplosione(EntityExplodeEvent e) {
        if (lobby(e.getEntity().getWorld())) {
            e.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void esplosioneBlocco(BlockExplodeEvent e) {
        if (lobby(e.getBlock().getWorld())) {
            e.blockList().clear();
        }
    }
}
