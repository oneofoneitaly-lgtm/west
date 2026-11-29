package it.westsmp.lobby;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * /fly per VIP e creator: vale solo nella lobby e allo spawn, mai nel mondo SMP.
 * Tocca solo il volo dato da questo comando, mai quello di creativa o staff.
 */
final class Volo implements Listener {

    private static final long PROTEZIONE_CADUTA = 20_000L;

    private final WestLobby plugin;
    /** rimane sul giocatore: dopo un crash il volo va tolto al rientro */
    private final NamespacedKey segno;
    private final Set<UUID> inVolo = new HashSet<>();
    private final Map<UUID, Long> paracadute = new HashMap<>();

    Volo(WestLobby plugin) {
        this.plugin = plugin;
        this.segno = new NamespacedKey(plugin, "volo");
    }

    private boolean zona(Location l) {
        World mondo = l.getWorld();
        return mondo.equals(plugin.lobby()) || mondo.hasMetadata("westsmp_hub");
    }

    private static boolean libero(Player p) {
        return p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR;
    }

    void comando(Player p) {
        UUID id = p.getUniqueId();
        if (libero(p) || p.hasMetadata("westsmp_staff")) {
            plugin.invia(p, "volo-gia-libero");
        } else if (inVolo.contains(id)) {
            spegni(p);
            plugin.invia(p, "volo-spento");
        } else if (!p.hasPermission("westlobby.volo") && !p.hasPermission("westlobby.volo.ovunque")) {
            plugin.invia(p, "volo-serve-rango");
        } else if (!p.hasPermission("westlobby.volo.ovunque") && !zona(p.getLocation())) {
            plugin.invia(p, "spawn-volo-solo");
        } else if (p.getAllowFlight()) {
            // dato da un altro comando: lo si spegne e basta
            p.setFlying(false);
            p.setAllowFlight(false);
            paracadute.put(id, System.currentTimeMillis() + PROTEZIONE_CADUTA);
            plugin.invia(p, "volo-spento");
        } else {
            inVolo.add(id);
            paracadute.remove(id);
            p.getPersistentDataContainer().set(segno, PersistentDataType.BYTE, (byte) 1);
            p.setAllowFlight(true);
            plugin.invia(p, "volo-acceso");
        }
    }

    private void dimentica(Player p) {
        inVolo.remove(p.getUniqueId());
        p.getPersistentDataContainer().remove(segno);
    }

    private void spegni(Player p) {
        dimentica(p);
        if (!libero(p)) {
            p.setFlying(false);
            p.setAllowFlight(false);
            // chi era in aria non deve morire per la caduta
            paracadute.put(p.getUniqueId(), System.currentTimeMillis() + PROTEZIONE_CADUTA);
            p.setFallDistance(0);
        }
    }

    /** Ogni quarto di secondo: chi esce dalla zona perde il volo. */
    void controlla() {
        for (UUID id : new ArrayList<>(inVolo)) {
            Player p = plugin.getServer().getPlayer(id);
            if (p == null) {
                inVolo.remove(id);
            } else if (p.hasMetadata("westsmp_staff")) {
                continue; // ci pensa la staff mode; si ricontrolla quando finisce
            } else if (libero(p) || !p.getAllowFlight()) {
                dimentica(p); // cambiata modalità, o volo già tolto da altri
            } else if (!p.hasPermission("westlobby.volo.ovunque") && !zona(p.getLocation())) {
                spegni(p);
                plugin.invia(p, "spawn-volo-uscito");
            }
        }
    }

    void spegniTutti() {
        for (UUID id : new ArrayList<>(inVolo)) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null && !p.hasMetadata("westsmp_staff")) {
                spegni(p);
            }
        }
        inVolo.clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void caduta(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player p) {
            Long fino = paracadute.remove(p.getUniqueId());
            if (fino != null && System.currentTimeMillis() < fino) {
                event.setCancelled(true);
            }
        }
    }

    /** Passando tra lobby e spawn il volo resta acceso. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void cambiaMondo(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        if (inVolo.contains(p.getUniqueId()) && zona(p.getLocation()) && !libero(p)
                && !p.hasMetadata("westsmp_staff")) {
            p.setAllowFlight(true);
        }
    }

    /** Niente volo nei combattimenti fra giocatori fuori dalla lobby. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void combatte(EntityDamageByEntityEvent event) {
        Entity causa = event.getDamager();
        if (causa instanceof Projectile colpo && colpo.getShooter() instanceof Player tiratore) {
            causa = tiratore;
        }
        if (!(causa instanceof Player attaccante) || !(event.getEntity() instanceof Player vittima)
                || attaccante.equals(vittima)) {
            return;
        }
        for (Player p : new Player[]{attaccante, vittima}) {
            if (inVolo.contains(p.getUniqueId()) && !p.hasMetadata("westsmp_staff")
                    && !p.hasPermission("westlobby.volo.ovunque")) {
                spegni(p);
                plugin.invia(p, "volo-combattimento");
            }
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        // dopo gli altri plugin, che al rientro potrebbero ridare il volo
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && !p.hasMetadata("westsmp_staff") && !inVolo.contains(p.getUniqueId())
                    && p.getPersistentDataContainer().has(segno, PersistentDataType.BYTE)) {
                spegni(p);
            }
        }, 5L);
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        if (inVolo.contains(p.getUniqueId()) && !p.hasMetadata("westsmp_staff")) {
            spegni(p);
        }
        paracadute.remove(p.getUniqueId());
    }

    @EventHandler
    public void muore(PlayerDeathEvent event) {
        Player p = event.getEntity();
        if (inVolo.contains(p.getUniqueId())) {
            spegni(p);
        }
        paracadute.remove(p.getUniqueId());
    }
}
