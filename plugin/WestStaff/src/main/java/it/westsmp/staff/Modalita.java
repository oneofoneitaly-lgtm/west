package it.westsmp.staff;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Staff mode con vanish. L'inventario viene salvato su file prima di essere
 * svuotato, così torna anche dopo un crash del server.
 */
final class Modalita implements Listener {

    private final WestStaff plugin;
    private final Dati dati;
    private final NamespacedKey attrezzo;
    private final Set<UUID> attivi = new HashSet<>();
    private final Set<UUID> invisibili = new HashSet<>();

    Modalita(WestStaff plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "staffmode.yml"));
        this.attrezzo = new NamespacedKey(plugin, "attrezzo");
    }

    void cambia(Player p) {
        if (attivi.contains(p.getUniqueId())) {
            esci(p, true);
        } else {
            entra(p);
        }
    }

    private void entra(Player p) {
        String base = "salvati." + p.getUniqueId();
        if (dati.yml().getConfigurationSection(base) != null) {
            ripristina(p, false);
        }
        p.closeInventory();
        List<ItemStack> contenuto = new ArrayList<>();
        for (ItemStack item : p.getInventory().getContents()) {
            contenuto.add(item == null ? new ItemStack(Material.AIR) : item.clone());
        }
        Location l = p.getLocation();
        dati.yml().set(base + ".inventario", contenuto);
        dati.yml().set(base + ".modo", p.getGameMode().name());
        dati.yml().set(base + ".volo", p.getAllowFlight());
        dati.yml().set(base + ".invulnerabile", p.isInvulnerable());
        dati.yml().set(base + ".mondo", l.getWorld().getName());
        dati.yml().set(base + ".x", l.getX());
        dati.yml().set(base + ".y", l.getY());
        dati.yml().set(base + ".z", l.getZ());
        if (!dati.salva()) {
            dati.yml().set(base, null);
            plugin.invia(p, "errore-salvataggio");
            return;
        }
        attivi.add(p.getUniqueId());
        p.setMetadata("westsmp_staff", new FixedMetadataValue(plugin, true));
        p.getInventory().clear();
        p.setGameMode(GameMode.SURVIVAL);
        p.setAllowFlight(true);
        p.setInvulnerable(true);
        dai(p, 0, "casuale", Material.COMPASS, "<aqua><bold>Giocatore casuale");
        dai(p, 1, "blocca", Material.PACKED_ICE, "<blue><bold>Blocca <gray>(clic su un giocatore)");
        dai(p, 2, "controlla", Material.CHEST, "<gold><bold>Controlla inventario <gray>(clic su un giocatore)");
        dai(p, 3, "punisci", Material.IRON_AXE, "<red><bold>Punisci <gray>(clic su un giocatore)");
        dai(p, 4, "segnalazioni", Material.WRITABLE_BOOK, "<yellow><bold>Segnalazioni");
        dai(p, 7, "vanish", Material.LIME_DYE, "<green><bold>Vanish");
        dai(p, 8, "esci", Material.BARRIER, "<red><bold>Esci dalla staff mode");
        invisibile(p, true);
        plugin.invia(p, "staff-acceso");
    }

    private void dai(Player p, int slot, String id, Material materiale, String nome) {
        ItemStack item = Oggetti.crea(plugin, materiale, nome);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(attrezzo, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        p.getInventory().setItem(slot, item);
    }

    private String id(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(attrezzo, PersistentDataType.STRING);
    }

    private void esci(Player p, boolean avvisa) {
        p.closeInventory();
        // eventuali oggetti ricevuti in staff mode (premi, /give) non vanno persi
        List<ItemStack> ricevuti = new ArrayList<>();
        for (ItemStack item : p.getInventory().getContents()) {
            if (item != null && item.getType() != Material.AIR && id(item) == null) {
                ricevuti.add(item.clone());
            }
        }
        attivi.remove(p.getUniqueId());
        p.removeMetadata("westsmp_staff", plugin);
        invisibile(p, false);
        if (ripristina(p, true)) {
            ricevuti.forEach(i -> Oggetti.dai(p, i));
        }
        if (avvisa) {
            plugin.invia(p, "staff-spento");
        }
    }

    private boolean ripristina(Player p, boolean teletrasporta) {
        String base = "salvati." + p.getUniqueId();
        List<?> salvato = dati.yml().getList(base + ".inventario");
        if (salvato == null) {
            return false;
        }
        ItemStack[] contenuto = new ItemStack[p.getInventory().getContents().length];
        for (int i = 0; i < Math.min(contenuto.length, salvato.size()); i++) {
            contenuto[i] = salvato.get(i) instanceof ItemStack item && item.getType() != Material.AIR
                    ? item : null;
        }
        p.getInventory().setContents(contenuto);
        String modo = dati.yml().getString(base + ".modo", "SURVIVAL");
        p.setGameMode(GameMode.valueOf(modo));
        boolean volo = dati.yml().getBoolean(base + ".volo", false);
        p.setAllowFlight(volo || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR);
        p.setInvulnerable(dati.yml().getBoolean(base + ".invulnerabile", false));
        p.setFallDistance(0);
        String nome = dati.yml().getString(base + ".mondo");
        World mondo = nome == null ? null : plugin.getServer().getWorld(nome);
        if (teletrasporta && mondo != null) {
            Location l = p.getLocation();
            p.teleport(new Location(mondo, dati.yml().getDouble(base + ".x"), dati.yml().getDouble(base + ".y"),
                    dati.yml().getDouble(base + ".z"), l.getYaw(), l.getPitch()));
        }
        p.saveData();
        dati.yml().set(base, null);
        if (!dati.salva()) {
            plugin.getLogger().severe("staffmode.yml non salvato dopo il ripristino di " + p.getName());
        }
        return true;
    }

    private void invisibile(Player staff, boolean si) {
        if (si) {
            invisibili.add(staff.getUniqueId());
            staff.setMetadata("westsmp_vanish", new FixedMetadataValue(plugin, true));
        } else {
            invisibili.remove(staff.getUniqueId());
            staff.removeMetadata("westsmp_vanish", plugin);
        }
        for (Player altro : plugin.getServer().getOnlinePlayers()) {
            if (altro.equals(staff)) {
                continue;
            }
            if (si && !altro.hasPermission("weststaff.vedi")) {
                altro.hidePlayer(plugin, staff);
            } else {
                altro.showPlayer(plugin, staff);
            }
        }
    }

    void disattivaTutti() {
        for (UUID id : new ArrayList<>(attivi)) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) {
                esci(p, false);
            }
        }
    }

    private boolean in(Player p) {
        return attivi.contains(p.getUniqueId());
    }

    private void usa(Player p, String strumento, Player bersaglio) {
        switch (strumento) {
            case "esci" -> esci(p, true);
            case "vanish" -> {
                boolean si = !invisibili.contains(p.getUniqueId());
                invisibile(p, si);
                plugin.invia(p, si ? "vanish-acceso" : "vanish-spento");
            }
            case "segnalazioni" -> p.performCommand("segnalazioni");
            case "casuale" -> {
                List<Player> altri = new ArrayList<>(plugin.getServer().getOnlinePlayers());
                altri.removeIf(a -> a.equals(p) || in(a));
                if (altri.isEmpty()) {
                    plugin.invia(p, "nessun-giocatore");
                } else {
                    p.teleportAsync(altri.get(ThreadLocalRandom.current().nextInt(altri.size())).getLocation());
                }
            }
            case "blocca", "controlla", "punisci" -> {
                // il controllo dei permessi lo fa il comando
                if (bersaglio != null) {
                    p.performCommand(strumento + " " + bersaglio.getName());
                }
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void clic(PlayerInteractEvent event) {
        if (!in(event.getPlayer())) {
            return;
        }
        event.setCancelled(true);
        String strumento = id(event.getItem());
        boolean destro = event.getAction().isRightClick();
        if (strumento != null && destro && event.getHand() == EquipmentSlot.HAND) {
            Player p = event.getPlayer();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (in(p)) {
                    usa(p, strumento, null);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void clicGiocatore(PlayerInteractEntityEvent event) {
        Player p = event.getPlayer();
        if (!in(p)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        String strumento = id(p.getInventory().getItemInMainHand());
        if (strumento != null) {
            Player bersaglio = event.getRightClicked() instanceof Player t ? t : null;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (in(p)) {
                    usa(p, strumento, bersaglio);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void rompe(BlockBreakEvent e) {
        if (in(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void piazza(BlockPlaceEvent e) {
        if (in(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void lascia(PlayerDropItemEvent e) {
        if (in(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void raccoglie(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && (in(p) || invisibili.contains(p.getUniqueId()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void consuma(PlayerItemConsumeEvent e) {
        if (in(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void scambiaMani(PlayerSwapHandItemsEvent e) {
        if (in(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void inventario(InventoryClickEvent e) {
        // i menu (Gui) restano utilizzabili: li annulla già il loro gestore
        if (e.getWhoClicked() instanceof Player p && in(p)
                && !(e.getView().getTopInventory().getHolder() instanceof Gui)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void trascina(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && in(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void attacca(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && in(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void mostri(EntityTargetEvent e) {
        if (e.getTarget() instanceof Player p && (in(p) || invisibili.contains(p.getUniqueId()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void muore(PlayerDeathEvent e) {
        if (in(e.getEntity())) {
            e.setKeepInventory(true);
            e.setKeepLevel(true);
            e.getDrops().clear();
            e.setDroppedExp(0);
        }
    }

    /** Comandi che sposterebbero oggetti dentro o fuori l'inventario da staff. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void comando(PlayerCommandPreprocessEvent e) {
        if (in(e.getPlayer()) && plugin.getConfig().getStringList("comandi-vietati-in-staff")
                .contains(WestStaff.nomeComando(e.getMessage()))) {
            e.setCancelled(true);
            plugin.invia(e.getPlayer(), "vietato-in-staff");
        }
    }

    @EventHandler
    public void entraServer(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        // il server si era fermato con la staff mode accesa
        if (ripristina(p, true)) {
            plugin.invia(p, "ripristinato");
        }
        for (UUID id : invisibili) {
            Player staff = plugin.getServer().getPlayer(id);
            if (staff != null && !p.hasPermission("weststaff.vedi")) {
                p.hidePlayer(plugin, staff);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void esceServer(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        if (invisibili.contains(p.getUniqueId())) {
            event.quitMessage(null);
        }
        if (in(p)) {
            esci(p, false);
        }
    }
}
