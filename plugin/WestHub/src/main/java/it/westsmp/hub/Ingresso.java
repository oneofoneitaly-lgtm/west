package it.westsmp.hub;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * L'ingresso nel server (si arriva in lobby, si fa il login, si sceglie la modalità),
 * il comando /lobby e il passaggio verso l'SMP.
 */
final class Ingresso implements Listener {

    /** dopo il login il menu si apre da solo appena la pack è caricata */
    private static final class Attesa {
        private final long entrato = System.currentTimeMillis();
        private long pronto;
    }

    private final WestHub plugin;
    private final Accesso accesso;
    private final Map<UUID, Attesa> daAprire = new HashMap<>();
    private final Set<UUID> caricano = new HashSet<>();
    private final Set<UUID> morti = new HashSet<>();
    private final Map<UUID, BukkitTask> viaggi = new HashMap<>();
    private final Map<UUID, Long> portale = new HashMap<>();

    Ingresso(WestHub plugin, Accesso accesso) {
        this.plugin = plugin;
        this.accesso = accesso;
    }

    // ---------------- andare in lobby ----------------

    /** /lobby: subito se si è allo spawn, altrimenti dopo qualche secondo da fermi. */
    void comando(Player p) {
        if (plugin.hub() == null) {
            plugin.invia(p, "non-pronta");
            return;
        }
        int secondi = Math.max(0, plugin.getConfig().getInt("attesa-secondi", 3));
        World qui = p.getWorld();
        if (secondi == 0 || plugin.inHub(qui) || qui.hasMetadata(WestHub.SPAWN)
                || p.hasPermission("westhub.subito")) {
            inLobby(p);
            return;
        }
        if (viaggi.containsKey(p.getUniqueId())) {
            return;
        }
        plugin.invia(p, "attesa", WestHub.val("secondi", secondi));
        viaggi.put(p.getUniqueId(), plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            viaggi.remove(p.getUniqueId());
            if (p.isOnline() && !p.isDead()) {
                inLobby(p);
            }
        }, secondi * 20L));
    }

    void inLobby(Player p) {
        Location arrivo = plugin.arrivo();
        if (arrivo == null) {
            return;
        }
        p.leaveVehicle();
        if (p.teleport(arrivo)) {
            p.setFallDistance(0);
            // non deve rientrare subito nel portale
            portale.put(p.getUniqueId(), System.currentTimeMillis() + 2000L);
        }
    }

    // ---------------- scegliere l'SMP ----------------

    /** Porta nello spawn dell'SMP: serve aver fatto il login. */
    void smp(Player p) {
        if (!accesso.autenticato(p)) {
            plugin.invia(p, "serve-login");
            return;
        }
        daAprire.remove(p.getUniqueId());
        p.closeInventory();
        String comando = plugin.getConfig().getString("smp.comando", "spawn");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
        if (!p.performCommand(comando)) {
            plugin.invia(p, "smp-non-disponibile");
        }
    }

    // ---------------- entrata nel server ----------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (!plugin.getConfig().getBoolean("entra-in-lobby", true)) {
            return;
        }
        // dopo gli altri plugin (staff mode, arene, mondo risorse) che rimettono a posto il giocatore
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) {
                return;
            }
            if (p.isDead()) {
                morti.add(p.getUniqueId());
                return;
            }
            accogli(p);
        }, 3L);
    }

    private void accogli(Player p) {
        if (plugin.hub() == null) {
            return;
        }
        inLobby(p);
        if (plugin.getConfig().getBoolean("apri-menu-dopo-il-login", true)) {
            daAprire.put(p.getUniqueId(), new Attesa());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void rinasce(PlayerRespawnEvent event) {
        if (morti.remove(event.getPlayer().getUniqueId()) && plugin.arrivo() != null) {
            event.setRespawnLocation(plugin.arrivo());
        }
    }

    @EventHandler
    public void pack(PlayerResourcePackStatusEvent event) {
        UUID chi = event.getPlayer().getUniqueId();
        PlayerResourcePackStatusEvent.Status stato = event.getStatus();
        if (stato == PlayerResourcePackStatusEvent.Status.ACCEPTED
                || stato == PlayerResourcePackStatusEvent.Status.DOWNLOADED) {
            caricano.add(chi);
        } else {
            caricano.remove(chi);
        }
    }

    /** Ogni mezzo secondo: apre il menu a chi ha fatto il login. */
    void controlla() {
        long ora = System.currentTimeMillis();
        for (Iterator<Map.Entry<UUID, Attesa>> i = daAprire.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<UUID, Attesa> voce = i.next();
            Player p = plugin.getServer().getPlayer(voce.getKey());
            Attesa attesa = voce.getValue();
            if (p == null || !plugin.inHub(p.getWorld()) || ora - attesa.entrato > 300_000L) {
                i.remove();
                continue;
            }
            if (!accesso.autenticato(p) || caricano.contains(voce.getKey()) && ora - attesa.entrato < 30_000L) {
                attesa.pronto = 0;
                continue;
            }
            if (attesa.pronto == 0) {
                attesa.pronto = ora;
                continue;
            }
            if (ora - attesa.pronto < 1500L) {
                continue;
            }
            i.remove();
            // non si chiude un menu che il giocatore ha già aperto
            if (p.getOpenInventory().getTopInventory().getType() == InventoryType.CRAFTING) {
                plugin.invia(p, "benvenuto");
                plugin.menu().apri(p);
            }
        }
    }

    // ---------------- portale e cadute ----------------

    static boolean dentro(double[] zona, double x, double y, double z) {
        return x >= zona[0] && x < zona[3] && y >= zona[1] && y < zona[4] && z >= zona[2] && z < zona[5];
    }

    @EventHandler(ignoreCancelled = true)
    public void muove(PlayerMoveEvent event) {
        Player p = event.getPlayer();
        if (viaggi.containsKey(p.getUniqueId()) && event.hasChangedBlock()) {
            annulla(p);
        }
        Location a = event.getTo();
        if (!plugin.inHub(a.getWorld())) {
            return;
        }
        if (a.getY() < WestHub.QUOTA + Piazza.CADUTA && p.getGameMode() != GameMode.SPECTATOR) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && plugin.inHub(p.getWorld())) {
                    inLobby(p);
                }
            });
            return;
        }
        if (dentro(Piazza.PORTALE, a.getX(), a.getY() - WestHub.QUOTA, a.getZ())
                && System.currentTimeMillis() >= portale.getOrDefault(p.getUniqueId(), 0L)) {
            portale.put(p.getUniqueId(), System.currentTimeMillis() + 3000L);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && plugin.inHub(p.getWorld())) {
                    smp(p);
                }
            });
        }
    }

    // ---------------- comandi ----------------

    // per primo: gli altri plugin devono vedere il comando già annullato
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void comandi(PlayerCommandPreprocessEvent event) {
        Player p = event.getPlayer();
        if (!plugin.inHub(p.getWorld()) || p.hasPermission("westhub.comandi")
                || Comandi.permesso(event.getMessage(), plugin.getConfig().getStringList("comandi-permessi"))) {
            return;
        }
        event.setCancelled(true);
        plugin.invia(p, "comando-bloccato");
    }

    // ---------------- attesa di /lobby ----------------

    private void annulla(Player p) {
        BukkitTask viaggio = viaggi.remove(p.getUniqueId());
        if (viaggio != null) {
            viaggio.cancel();
            plugin.invia(p, "annullato");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) {
            annulla(p);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        UUID chi = event.getPlayer().getUniqueId();
        BukkitTask viaggio = viaggi.remove(chi);
        if (viaggio != null) {
            viaggio.cancel();
        }
        daAprire.remove(chi);
        caricano.remove(chi);
        morti.remove(chi);
        portale.remove(chi);
    }
}
