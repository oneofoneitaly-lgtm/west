package it.westsmp.arene;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Chi è dentro un'attività: entrata, uscita (si torna dov'era e com'era) e le
 * protezioni del mondo delle arene. Lì non si muore e non si perde niente.
 */
final class Sessioni implements Listener {

    /** Quello che un'attività deve sapere fare. */
    interface Gioco {
        /** Il colpo avrebbe ucciso il giocatore (è già stato annullato). */
        void sconfitto(Player p);

        /** Il giocatore se ne va: disconnessione, comando o teletrasporto esterno. */
        void abbandona(Player p);

        /** false = in questo momento non si fa male. */
        default boolean vulnerabile(Player p) {
            return true;
        }

        default boolean pvp(Player aggressore, Player vittima) {
            return false;
        }

        /** Può arrivare qui con una perla? */
        default boolean dentro(Player p, Location l) {
            return false;
        }
    }

    private record Prima(Gioco gioco, Location luogo, GameMode modo, double vita, int cibo, float saturazione,
                         boolean volo, Collection<PotionEffect> effetti) {
    }

    private final WestArene plugin;
    private final NamespacedKey rientro;
    private final Map<UUID, Prima> dentro = new HashMap<>();
    /** chi stiamo facendo uscire: il suo teletrasporto non è un abbandono */
    private final List<UUID> inUscita = new ArrayList<>();

    Sessioni(WestArene plugin) {
        this.plugin = plugin;
        this.rientro = new NamespacedKey(plugin, "rientro");
    }

    boolean occupato(Player p) {
        return dentro.containsKey(p.getUniqueId());
    }

    Gioco gioco(Player p) {
        Prima prima = dentro.get(p.getUniqueId());
        return prima == null ? null : prima.gioco();
    }

    /** Può cominciare un'attività adesso? */
    boolean disponibile(Player p) {
        GameMode modo = p.getGameMode();
        return p.isOnline() && !p.isDead() && !occupato(p) && !p.hasMetadata("westsmp_staff")
                && (modo == GameMode.SURVIVAL || modo == GameMode.ADVENTURE);
    }

    /** @return false se il teletrasporto è stato impedito (per esempio in combattimento) */
    boolean entra(Player p, Location dove, Gioco gioco) {
        if (!disponibile(p)) {
            return false;
        }
        p.closeInventory();
        p.leaveVehicle();
        Prima prima = new Prima(gioco, p.getLocation(), p.getGameMode(), p.getHealth(), p.getFoodLevel(),
                p.getSaturation(), p.getAllowFlight(), new ArrayList<>(p.getActivePotionEffects()));
        p.setMetadata("westsmp_arena", new FixedMetadataValue(plugin, true));
        if (!p.teleport(dove)) {
            p.removeMetadata("westsmp_arena", plugin);
            return false;
        }
        dentro.put(p.getUniqueId(), prima);
        // se il server si spegne all'improvviso, al rientro si sa dove riportarlo
        Location l = prima.luogo();
        p.getPersistentDataContainer().set(rientro, PersistentDataType.STRING, l.getWorld().getName() + ";"
                + l.getX() + ";" + l.getY() + ";" + l.getZ() + ";" + l.getYaw() + ";" + l.getPitch() + ";"
                + prima.modo().name());
        p.setGameMode(GameMode.ADVENTURE);
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setGliding(false);
        guarisci(p);
        return true;
    }

    /** Vita e fame piene, nessun effetto. */
    static void guarisci(Player p) {
        for (PotionEffect effetto : new ArrayList<>(p.getActivePotionEffects())) {
            p.removePotionEffect(effetto.getType());
        }
        p.setHealth(vitaMassima(p));
        p.setFoodLevel(20);
        p.setSaturation(8);
        p.setFireTicks(0);
        p.setFallDistance(0);
    }

    private static double vitaMassima(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20 : a.getValue();
    }

    private Prima ripristina(Player p) {
        Prima prima = dentro.get(p.getUniqueId());
        if (prima == null) {
            return null;
        }
        guarisci(p);
        p.setGameMode(prima.modo());
        p.setAllowFlight(prima.volo());
        p.setHealth(Math.max(1, Math.min(prima.vita(), vitaMassima(p))));
        p.setFoodLevel(prima.cibo());
        p.setSaturation(prima.saturazione());
        prima.effetti().forEach(p::addPotionEffect);
        return prima;
    }

    /** Uscita normale: si torna dov'era. */
    void esci(Player p) {
        if (!occupato(p)) {
            return;
        }
        inUscita.add(p.getUniqueId());
        try {
            p.leaveVehicle();
            Prima prima = ripristina(p);
            Location meta = prima.luogo().getWorld() == null || plugin.getServer()
                    .getWorld(prima.luogo().getWorld().getName()) == null
                    ? plugin.getServer().getWorlds().get(0).getSpawnLocation() : prima.luogo();
            if (p.teleport(meta)) {
                p.getPersistentDataContainer().remove(rientro);
            }
            p.setFallDistance(0);
        } finally {
            dentro.remove(p.getUniqueId());
            p.removeMetadata("westsmp_arena", plugin);
            inUscita.remove(p.getUniqueId());
        }
    }

    /** È già stato portato via da qualcun altro: si ripristina senza spostarlo. */
    private void libera(Player p) {
        ripristina(p);
        p.getPersistentDataContainer().remove(rientro);
        dentro.remove(p.getUniqueId());
        p.removeMetadata("westsmp_arena", plugin);
    }

    void chiudiTutto() {
        for (UUID id : new ArrayList<>(dentro.keySet())) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) {
                esci(p);
            }
        }
    }

    private boolean arene(World mondo) {
        return mondo.getName().equals(WestArene.MONDO);
    }

    private boolean fermato(Player p) {
        return arene(p.getWorld())
                && !(p.getGameMode() == GameMode.CREATIVE && p.hasPermission("westarene.admin"));
    }

    // ---------------- vita e combattimento ----------------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) {
            return;
        }
        Gioco g = gioco(p);
        if (g == null) {
            return;
        }
        if (!g.vulnerabile(p)) {
            event.setCancelled(true);
        } else if (p.getHealth() - event.getFinalDamage() <= 0) {
            // niente morte: nessun oggetto perso e nessuna tomba
            event.setCancelled(true);
            g.sconfitto(p);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void colpo(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player vittima) || !arene(vittima.getWorld())) {
            return;
        }
        Player aggressore = null;
        if (event.getDamager() instanceof Player diretto) {
            aggressore = diretto;
        } else if (event.getDamager() instanceof Projectile proiettile
                && proiettile.getShooter() instanceof Player tiratore) {
            aggressore = tiratore;
        }
        if (aggressore == null || aggressore.equals(vittima)) {
            return;
        }
        Gioco g = gioco(vittima);
        if (g == null || g != gioco(aggressore) || !g.pvp(aggressore, vittima)) {
            event.setCancelled(true);
        }
    }

    // se proprio muore (un altro plugin, un comando) non perde nulla
    @EventHandler(priority = EventPriority.LOWEST)
    public void morte(PlayerDeathEvent event) {
        Player p = event.getEntity();
        if (!occupato(p)) {
            return;
        }
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && occupato(p)) {
                p.spigot().respawn();
                gioco(p).abbandona(p);
                esci(p);
            }
        });
    }

    // ---------------- entrate, uscite, teletrasporti ----------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void controllaTeletrasporto(PlayerTeleportEvent event) {
        Player p = event.getPlayer();
        Location a = event.getTo();
        Gioco g = gioco(p);
        PlayerTeleportEvent.TeleportCause causa = event.getCause();
        if (arene(a.getWorld())) {
            if (causa == PlayerTeleportEvent.TeleportCause.ENDER_PEARL
                    || causa == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT) {
                if (g == null || !g.dentro(p, a)) {
                    event.setCancelled(true);
                }
            } else if (!p.hasMetadata("westsmp_arena") && !p.hasPermission("westarene.admin")) {
                event.setCancelled(true);
                plugin.invia(p, "vietato");
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void uscito(PlayerTeleportEvent event) {
        Player p = event.getPlayer();
        if (!occupato(p) || inUscita.contains(p.getUniqueId()) || arene(event.getTo().getWorld())
                || !arene(event.getFrom().getWorld())) {
            return;
        }
        Gioco g = gioco(p);
        g.abbandona(p);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && gioco(p) == g && !arene(p.getWorld())) {
                libera(p);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOW)
    public void esce(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        Gioco g = gioco(p);
        if (g != null) {
            g.abbandona(p);
            esci(p);
        }
    }

    // prima di WestHub, che porta il giocatore in lobby poco dopo l'entrata
    @EventHandler(priority = EventPriority.LOW)
    public void entraServer(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        String salvato = p.getPersistentDataContainer().get(rientro, PersistentDataType.STRING);
        if (salvato == null && !arene(p.getWorld())) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || occupato(p)) {
                return;
            }
            Location meta = plugin.getServer().getWorlds().get(0).getSpawnLocation();
            if (salvato != null) {
                String[] v = salvato.split(";");
                World mondo = v.length == 7 ? plugin.getServer().getWorld(v[0]) : null;
                if (mondo != null) {
                    meta = new Location(mondo, Double.parseDouble(v[1]), Double.parseDouble(v[2]),
                            Double.parseDouble(v[3]), Float.parseFloat(v[4]), Float.parseFloat(v[5]));
                }
                if (v.length == 7) {
                    p.setGameMode(GameMode.valueOf(v[6]));
                }
                p.getPersistentDataContainer().remove(rientro);
            }
            if (arene(p.getWorld()) && !p.hasPermission("westarene.admin")) {
                p.teleport(meta);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void comandi(PlayerCommandPreprocessEvent event) {
        if (!occupato(event.getPlayer())) {
            return;
        }
        String nome = event.getMessage().substring(1).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        nome = nome.substring(nome.indexOf(':') + 1);
        // per uscire dalle attività nuove servono sempre, anche con un config vecchio
        if (!nome.equals("torneo") && !nome.equals("dungeon")
                && !plugin.getConfig().getStringList("comandi-permessi").contains(nome)) {
            event.setCancelled(true);
            plugin.invia(event.getPlayer(), "comando-bloccato");
        }
    }

    // ---------------- protezioni del mondo ----------------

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
    public void consuma(PlayerItemDamageEvent e) {
        if (arene(e.getPlayer().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void usa(PlayerInteractEvent e) {
        if (!fermato(e.getPlayer()) || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) {
            return;
        }
        if (e.getClickedBlock().getState() instanceof Container) {
            e.setUseInteractedBlock(Event.Result.DENY);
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
    public void plana(EntityToggleGlideEvent e) {
        Entity chi = e.getEntity();
        if (e.isGliding() && arene(chi.getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void fame(FoodLevelChangeEvent e) {
        if (arene(e.getEntity().getWorld())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void nasce(CreatureSpawnEvent e) {
        if (arene(e.getEntity().getWorld())
                && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM
                && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.COMMAND) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void esplosione(EntityExplodeEvent e) {
        if (arene(e.getEntity().getWorld())) {
            e.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void esplosioneBlocco(BlockExplodeEvent e) {
        if (arene(e.getBlock().getWorld())) {
            e.blockList().clear();
        }
    }
}
