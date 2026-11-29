package it.westsmp.extra;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Clic destro a mani vuote su scale e lastroni per sedersi; /siediti per sedersi per terra. */
final class Sedie implements Listener {

    private final WestExtra plugin;
    /** giocatore -> il sedile invisibile su cui è seduto */
    private final Map<UUID, ArmorStand> sedili = new HashMap<>();

    Sedie(WestExtra plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void clic(PlayerInteractEvent event) {
        Player p = event.getPlayer();
        Block b = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || b == null
                || !plugin.getConfig().getBoolean("sedie.clic-su-scale", true) || p.isSneaking()
                || p.getInventory().getItemInMainHand().getType() != Material.AIR || !adatto(b)
                || b.getRelative(0, 1, 0).getType().isSolid()
                || p.getLocation().distanceSquared(b.getLocation().add(0.5, 0.5, 0.5)) > 9) {
            return;
        }
        if (puo(p) && !occupato(b)) {
            siedi(p, b.getLocation().add(0.5, 0.5, 0.5));
        }
    }

    /** Scale diritte (non a testa in giù) e mezzi blocchi poggiati in basso. */
    private static boolean adatto(Block b) {
        if (b.getBlockData() instanceof Stairs scala) {
            return scala.getHalf() == Bisected.Half.BOTTOM;
        }
        return b.getBlockData() instanceof Slab lastra && lastra.getType() == Slab.Type.BOTTOM;
    }

    private boolean occupato(Block b) {
        return sedili.values().stream().anyMatch(s -> s.getLocation().getBlock().equals(b));
    }

    private boolean puo(Player p) {
        return p.hasPermission("westextra.usa") && !p.isInsideVehicle() && !p.hasMetadata("westsmp_arena")
                && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.CREATIVE);
    }

    void siedi(Player p) {
        Location qui = p.getLocation();
        if (!puo(p) || !qui.clone().add(0, -0.2, 0).getBlock().getType().isSolid()) {
            plugin.invia(p, "non-puoi-sederti");
            return;
        }
        siedi(p, qui);
    }

    private void siedi(Player p, Location dove) {
        Location posto = dove.clone();
        posto.setYaw(p.getLocation().getYaw());
        ArmorStand sedile = p.getWorld().spawn(posto, ArmorStand.class, s -> {
            s.setPersistent(false);
            s.setVisible(false);
            s.setMarker(true);
            s.setGravity(false);
        });
        if (sedile.addPassenger(p)) {
            sedili.put(p.getUniqueId(), sedile);
        } else {
            sedile.remove();
        }
    }

    @EventHandler
    public void alzato(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player p)) {
            return;
        }
        Entity sedile = sedili.get(p.getUniqueId());
        if (sedile == null || !sedile.equals(event.getDismounted())) {
            return;
        }
        sedili.remove(p.getUniqueId());
        Location su = sedile.getLocation().add(0, 0.55, 0);
        // al tick dopo: ci si rimette in piedi sopra al sedile, non dentro al blocco
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            sedile.remove();
            if (p.isOnline() && !p.isInsideVehicle() && p.getWorld().equals(su.getWorld())
                    && p.getLocation().distanceSquared(su) < 4) {
                su.setYaw(p.getLocation().getYaw());
                su.setPitch(p.getLocation().getPitch());
                p.teleport(su);
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        sedili.values().removeIf(s -> {
            if (!s.getLocation().getBlock().equals(event.getBlock())) {
                return false;
            }
            s.remove();
            return true;
        });
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        ArmorStand sedile = sedili.remove(event.getPlayer().getUniqueId());
        if (sedile != null) {
            sedile.remove();
        }
    }

    void spegni() {
        sedili.values().forEach(Entity::remove);
        sedili.clear();
    }
}
