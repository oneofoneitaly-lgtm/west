package it.westsmp.hub;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

/**
 * Il personaggio dell'SMP al centro della piazza: un clic e si entra. Non viene salvato
 * nel mondo, il plugin lo rimette quando serve.
 */
final class Npc implements Listener {

    /** posizione sopra il blocco d'oro, girato verso chi arriva */
    private static final double X = 0.5;
    private static final double Y = 1;
    private static final double Z = 0.5;

    private final WestHub plugin;
    private final NamespacedKey segno;
    private Villager presente;
    private long ultimoClic;

    Npc(WestHub plugin) {
        this.plugin = plugin;
        this.segno = new NamespacedKey(plugin, "npc");
    }

    void cura() {
        if (plugin.hub() == null || !plugin.getConfig().getBoolean("npc", true)
                || !plugin.hub().isChunkLoaded(0, 0)) {
            return;
        }
        Location l = new Location(plugin.hub(), X, WestHub.QUOTA + Y, Z, 0f, 0f);
        if (presente != null && presente.isValid()) {
            if (presente.getLocation().distanceSquared(l) > 0.25) {
                presente.teleport(l);
            }
            return;
        }
        presente = plugin.hub().spawn(l, Villager.class, v -> {
            v.setPersistent(false);
            v.setAI(false);
            v.setSilent(true);
            v.setCollidable(false);
            v.setRemoveWhenFarAway(false);
            v.setAdult();
            v.setVillagerType(Villager.Type.DESERT);
            v.setProfession(Villager.Profession.WEAPONSMITH);
            // con esperienza il mestiere non si perde
            v.setVillagerExperience(1);
            v.setCustomNameVisible(false);
            v.setRotation(0f, 0f);
            v.getPersistentDataContainer().set(segno, PersistentDataType.BYTE, (byte) 1);
        });
    }

    void togli() {
        if (presente != null) {
            presente.remove();
            presente = null;
        }
    }

    private boolean suo(Entity entita) {
        return entita.getPersistentDataContainer().has(segno, PersistentDataType.BYTE);
    }

    private void usa(Player p) {
        long adesso = System.currentTimeMillis();
        if (adesso - ultimoClic < 150 || !plugin.inHub(p.getWorld())) {
            return;
        }
        ultimoClic = adesso;
        // al tick dopo: il clic sul personaggio deve essere già concluso
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && plugin.inHub(p.getWorld())) {
                plugin.ingresso().smp(p);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void clic(PlayerInteractEntityEvent event) {
        if (!suo(event.getRightClicked())) {
            return;
        }
        // niente schermata di scambio
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            usa(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void colpito(EntityDamageEvent event) {
        if (!suo(event.getEntity())) {
            return;
        }
        event.setCancelled(true);
        // vale anche il clic sinistro
        if (event instanceof EntityDamageByEntityEvent colpo && colpo.getDamager() instanceof Player p) {
            usa(p);
        }
    }
}
