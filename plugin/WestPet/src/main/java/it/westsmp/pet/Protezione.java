package it.westsmp.pet;

import it.westsmp.common.WestPlugin;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.bukkit.event.block.BlockShearEntityEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Pet e cavalli non sono animali veri: niente oggetti presi o lasciati, niente
 * guinzagli, cibo, cesoie, portali o trasformazioni.
 */
final class Protezione implements Listener {

    private final WestPlugin plugin;

    Protezione(WestPlugin plugin) {
        this.plugin = plugin;
    }

    private static boolean pet(Entity e) {
        return e != null && e.hasMetadata(Famigli.SEGNO);
    }

    private static boolean nostro(Entity e) {
        return e != null && (e.hasMetadata(Famigli.SEGNO) || e.hasMetadata(Cavalli.SEGNO));
    }

    private static boolean suo(Entity cavallo, Player p) {
        return cavallo.getMetadata(Cavalli.SEGNO).stream()
                .anyMatch(m -> m.asString().equals(p.getUniqueId().toString()));
    }

    private boolean clic(Player p, Entity e, EquipmentSlot mano) {
        if (pet(e)) {
            return true;
        }
        if (e == null || !e.hasMetadata(Cavalli.SEGNO)) {
            return false;
        }
        if (!suo(e, p)) {
            plugin.invia(p, "cavallo-non-tuo");
            return true;
        }
        // si sale solo a mani vuote: niente cibo, targhette, armature o cesoie
        ItemStack usato = mano == EquipmentSlot.OFF_HAND ? p.getInventory().getItemInOffHand()
                : p.getInventory().getItemInMainHand();
        if (!usato.getType().isAir()) {
            if (mano == EquipmentSlot.HAND && !p.isInsideVehicle()) {
                plugin.invia(p, "cavallo-mani-vuote");
            }
            return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void interagisce(PlayerInteractEntityEvent event) {
        if (clic(event.getPlayer(), event.getRightClicked(), event.getHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void interagisceQui(PlayerInteractAtEntityEvent event) {
        if (nostro(event.getRightClicked()) && !event.getRightClicked().hasMetadata(Cavalli.SEGNO)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (pet(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void bersaglio(EntityTargetEvent event) {
        if (pet(event.getEntity()) || pet(event.getTarget())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void guinzaglio(PlayerLeashEntityEvent event) {
        if (nostro(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void cesoie(PlayerShearEntityEvent event) {
        if (nostro(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void dispenserCesoie(BlockShearEntityEvent event) {
        if (nostro(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void dispenserArmatura(BlockDispenseArmorEvent event) {
        if (nostro(event.getTargetEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void raccoglie(EntityPickupItemEvent event) {
        if (nostro(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void lascia(EntityDropItemEvent event) {
        if (nostro(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void portale(EntityPortalEvent event) {
        if (nostro(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void trasforma(EntityTransformEvent event) {
        if (nostro(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void blocco(EntityChangeBlockEvent event) {
        if (pet(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    // i pet non premono pedane e fili
    @EventHandler(ignoreCancelled = true)
    public void pedane(EntityInteractEvent event) {
        if (pet(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void apre(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof Entity e && nostro(e)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void clicInventario(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Entity e && nostro(e)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void trascina(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Entity e && nostro(e)) {
            event.setCancelled(true);
        }
    }
}
