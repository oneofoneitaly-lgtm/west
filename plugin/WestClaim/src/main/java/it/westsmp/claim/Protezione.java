package it.westsmp.claim;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Ravager;
import org.bukkit.entity.Silverfish;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.Wither;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Tutto ciò che non si può fare nel terreno di un altro. */
final class Protezione implements Listener {

    /** Blocchi che chiunque può usare anche in un claim altrui. */
    private static final Set<String> LIBERI = Set.of("CRAFTING_TABLE", "ENDER_CHEST");

    private final WestClaim plugin;
    private final Map<UUID, Long> ultimoAvviso = new HashMap<>();

    Protezione(WestClaim plugin) {
        this.plugin = plugin;
    }

    private boolean vietato(Player p, Claim c) {
        if (plugin.puo(p, c)) {
            return false;
        }
        long adesso = System.currentTimeMillis();
        if (adesso - ultimoAvviso.getOrDefault(p.getUniqueId(), 0L) > 1500) {
            ultimoAvviso.put(p.getUniqueId(), adesso);
            p.sendActionBar(plugin.messaggio("protetto", WestClaim.val("giocatore", c.nome)));
        }
        return true;
    }

    /** true se qualcosa partito da "origine" non deve toccare "arrivo". */
    private boolean attraversaConfine(Claim origine, Claim arrivo) {
        return arrivo != null
                && (origine == null || !Objects.equals(origine.proprietario, arrivo.proprietario));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void rompe(BlockBreakEvent e) {
        if (vietato(e.getPlayer(), plugin.claim(e.getBlock()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void piazza(BlockPlaceEvent e) {
        if (vietato(e.getPlayer(), plugin.claim(e.getBlock()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void usa(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null) {
            return;
        }
        Player p = e.getPlayer();
        ItemStack inMano = e.getItem();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && inMano != null
                && inMano.getType() == Material.GOLDEN_SHOVEL) {
            e.setCancelled(true);
            if (e.getHand() == EquipmentSlot.HAND) {
                plugin.seleziona(p, b);
            }
            return;
        }
        Claim c = plugin.claim(b);
        if (c == null || plugin.puo(p, c)) {
            return;
        }
        if (e.getAction() == Action.PHYSICAL) { // campi calpestati, piastre a pressione
            e.setCancelled(true);
        } else if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            boolean avvisa = false;
            if (!LIBERI.contains(b.getType().name()) && b.getType().isInteractable()) {
                e.setUseInteractedBlock(Event.Result.DENY);
                avvisa = true;
            }
            if (inMano != null && modifica(inMano.getType().name())) {
                e.setUseItemInHand(Event.Result.DENY);
                avvisa = true;
            }
            if (avvisa) {
                vietato(p, c);
            }
        } else if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            // per esempio spegnere il fuoco
            Block sopra = b.getRelative(e.getBlockFace());
            if (sopra.getType() == Material.FIRE) {
                e.setCancelled(true);
            }
        }
    }

    /** Oggetti che cambiano il terreno quando si usano su un blocco. */
    private static boolean modifica(String n) {
        return n.endsWith("_BUCKET") || n.equals("BUCKET") || n.endsWith("_SPAWN_EGG") || n.endsWith("_BOAT")
                || n.endsWith("_RAFT") || n.endsWith("MINECART") || n.endsWith("_HOE") || n.endsWith("_SHOVEL")
                || n.endsWith("_AXE") || n.endsWith("_DYE") || n.endsWith("INK_SAC")
                || Set.of("FLINT_AND_STEEL", "FIRE_CHARGE", "BONE_MEAL", "ARMOR_STAND", "END_CRYSTAL",
                "ITEM_FRAME", "GLOW_ITEM_FRAME", "PAINTING", "SHEARS", "HONEYCOMB", "BRUSH", "POTION",
                "GLASS_BOTTLE").contains(n);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void secchioVuota(PlayerBucketEmptyEvent e) {
        if (vietato(e.getPlayer(), plugin.claim(e.getBlock()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void secchioRiempie(PlayerBucketFillEvent e) {
        if (vietato(e.getPlayer(), plugin.claim(e.getBlock()))) {
            e.setCancelled(true);
        }
    }

    private static boolean protetto(Entity e) {
        return e instanceof Hanging || e instanceof ArmorStand || e instanceof Animals
                || e instanceof AbstractVillager || e instanceof Vehicle;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void usaEntita(PlayerInteractEntityEvent e) {
        Entity bersaglio = e.getRightClicked();
        // i cavalli e le barche degli altri restano protetti; i giocatori e le tombe no
        if (protetto(bersaglio) && vietato(e.getPlayer(), plugin.claim(bersaglio.getLocation()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void armatura(PlayerArmorStandManipulateEvent e) {
        if (vietato(e.getPlayer(), plugin.claim(e.getRightClicked().getLocation()))) {
            e.setCancelled(true);
        }
    }

    private static Player autore(Entity e) {
        if (e instanceof Player p) {
            return p;
        }
        if (e instanceof Projectile proiettile && proiettile.getShooter() instanceof Player p) {
            return p;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void colpisce(EntityDamageByEntityEvent e) {
        Player p = autore(e.getDamager());
        // veicoli e giocatori sono gestiti altrove
        if (p != null && protetto(e.getEntity()) && vietato(p, plugin.claim(e.getEntity().getLocation()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void veicolo(VehicleDamageEvent e) {
        Player p = autore(e.getAttacker());
        if (p != null && vietato(p, plugin.claim(e.getVehicle().getLocation()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void quadroRotto(HangingBreakEvent e) {
        Claim c = plugin.claim(e.getEntity().getLocation());
        if (c == null) {
            return;
        }
        if (e instanceof HangingBreakByEntityEvent daEntita) {
            Player p = autore(daEntita.getRemover());
            if (p == null || vietato(p, c)) {
                e.setCancelled(true);
            }
        } else if (e.getCause() == HangingBreakEvent.RemoveCause.EXPLOSION) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void quadroMesso(HangingPlaceEvent e) {
        Player p = e.getPlayer();
        if (p != null && vietato(p, plugin.claim(e.getEntity().getLocation()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void esplosione(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.claim(b) != null);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void esplosioneBlocco(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.claim(b) != null);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void cambia(EntityChangeBlockEvent e) {
        Claim c = plugin.claim(e.getBlock());
        if (c == null) {
            return;
        }
        Entity chi = e.getEntity();
        Player p = autore(chi);
        if (chi instanceof Enderman || chi instanceof Wither || chi instanceof Ravager
                || chi instanceof Silverfish || (p != null && !plugin.puo(p, c))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void brucia(BlockBurnEvent e) {
        if (plugin.claim(e.getBlock()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void incendia(BlockIgniteEvent e) {
        Claim c = plugin.claim(e.getBlock());
        if (c == null) {
            return;
        }
        Player p = e.getPlayer();
        if (p != null ? !plugin.puo(p, c) : e.getCause() != BlockIgniteEvent.IgniteCause.LIGHTNING) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void liquido(BlockFromToEvent e) {
        if (attraversaConfine(plugin.claim(e.getBlock()), plugin.claim(e.getToBlock()))) {
            e.setCancelled(true);
        }
    }

    private boolean pistone(Block pistone, List<Block> blocchi, BlockFace direzione) {
        Claim origine = plugin.claim(pistone);
        if (attraversaConfine(origine, plugin.claim(pistone.getRelative(direzione)))) {
            return true;
        }
        for (Block b : blocchi) {
            if (attraversaConfine(origine, plugin.claim(b))
                    || attraversaConfine(origine, plugin.claim(b.getRelative(direzione)))
                    || attraversaConfine(origine, plugin.claim(b.getRelative(direzione.getOppositeFace())))) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void spinge(BlockPistonExtendEvent e) {
        if (pistone(e.getBlock(), e.getBlocks(), e.getDirection())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void tira(BlockPistonRetractEvent e) {
        Claim origine = plugin.claim(e.getBlock());
        for (Block b : e.getBlocks()) {
            if (attraversaConfine(origine, plugin.claim(b))) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void distributore(BlockDispenseEvent e) {
        if (e.getBlock().getBlockData() instanceof Directional d
                && attraversaConfine(plugin.claim(e.getBlock()),
                plugin.claim(e.getBlock().getRelative(d.getFacing())))) {
            e.setCancelled(true);
        }
    }

    /** Tramogge fuori dal claim che rubano dalle casse dentro. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void tramoggia(InventoryMoveItemEvent e) {
        if (e.getSource().getLocation() == null || e.getDestination().getLocation() == null) {
            return;
        }
        Claim da = plugin.claim(e.getSource().getLocation());
        Claim a = plugin.claim(e.getDestination().getLocation());
        if (attraversaConfine(a, da) || attraversaConfine(da, a)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void cresce(StructureGrowEvent e) {
        Claim origine = plugin.claim(e.getLocation());
        e.getBlocks().removeIf((BlockState s) -> attraversaConfine(origine, plugin.claim(s.getBlock())));
    }
}
