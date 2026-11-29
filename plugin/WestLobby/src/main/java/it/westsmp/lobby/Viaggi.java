package it.westsmp.lobby;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** /spawn, il portale (porta nel mondo SMP, dove eri rimasto) e le cadute dallo spawn. */
final class Viaggi implements Listener {

    private final WestLobby plugin;
    /** dove si trovava il giocatore nell'SMP prima di venire in lobby */
    private final NamespacedKey ritorno;
    private final Map<UUID, BukkitTask> attese = new HashMap<>();
    private final Map<UUID, Long> portale = new HashMap<>();

    Viaggi(WestLobby plugin) {
        this.plugin = plugin;
        this.ritorno = new NamespacedKey(plugin, "ritorno");
    }

    void comando(Player p) {
        World lobby = plugin.lobby();
        if (lobby == null) {
            plugin.invia(p, "spawn-non-pronto");
            return;
        }
        int secondi = Math.max(0, plugin.getConfig().getInt("attesa-secondi", 3));
        // dalla lobby d'ingresso si arriva subito
        if (secondi == 0 || p.getWorld().equals(lobby) || p.getWorld().hasMetadata("westsmp_hub")
                || p.hasPermission("westlobby.subito")) {
            inLobby(p);
            return;
        }
        if (attese.containsKey(p.getUniqueId())) {
            return;
        }
        plugin.invia(p, "spawn-attesa", WestLobby.val("secondi", secondi));
        attese.put(p.getUniqueId(), plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            attese.remove(p.getUniqueId());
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

    private void annulla(Player p) {
        BukkitTask attesa = attese.remove(p.getUniqueId());
        if (attesa != null) {
            attesa.cancel();
            plugin.invia(p, "annullato");
        }
    }

    // ---------------- ritorno nell'SMP ----------------

    private Location leggi(Player p) {
        String testo = p.getPersistentDataContainer().get(ritorno, PersistentDataType.STRING);
        if (testo == null) {
            return null;
        }
        String[] v = testo.split(";");
        World mondo = v.length == 7 ? plugin.getServer().getWorld(v[0]) : null;
        if (mondo == null) {
            return null;
        }
        return new Location(mondo, Double.parseDouble(v[1]), Double.parseDouble(v[2]),
                Double.parseDouble(v[3]), Float.parseFloat(v[4]), Float.parseFloat(v[5]));
    }

    private float caduta(Player p) {
        String testo = p.getPersistentDataContainer().get(ritorno, PersistentDataType.STRING);
        return testo == null ? 0 : Float.parseFloat(testo.substring(testo.lastIndexOf(';') + 1));
    }

    /** Il mondo SMP con il suo Nether e il suo End: risorse, arene e altri mondi non contano. */
    private boolean mondoSmp(World mondo) {
        World gioco = plugin.gioco();
        if (mondo == null || gioco == null) {
            return false;
        }
        String nome = mondo.getName();
        return mondo.equals(gioco) || nome.equals(gioco.getName() + "_nether")
                || nome.equals(gioco.getName() + "_the_end");
    }

    private static boolean spazio(Location l) {
        Block piedi = l.getBlock();
        Block testa = piedi.getRelative(0, 1, 0);
        return piedi.isPassable() && testa.isPassable()
                && piedi.getType() != Material.LAVA && testa.getType() != Material.LAVA;
    }

    /** Il punto stesso o appena sopra; altrimenti la cima della colonna. */
    private static Location sicuro(Location l) {
        for (int su = 0; su <= 3; su++) {
            Location prova = l.clone().add(0, su, 0);
            if (spazio(prova)) {
                return prova;
            }
        }
        if (l.getWorld().getEnvironment() == World.Environment.NETHER) {
            return null; // la cima del Nether è il tetto di bedrock
        }
        Block cima = l.getWorld().getHighestBlockAt(l.getBlockX(), l.getBlockZ());
        if (cima.getType() == Material.LAVA) {
            return null;
        }
        return new Location(l.getWorld(), l.getBlockX() + 0.5, cima.getY() + 1, l.getBlockZ() + 0.5,
                l.getYaw(), l.getPitch());
    }

    private void nelGioco(Player p) {
        World gioco = plugin.gioco();
        if (gioco == null) {
            plugin.invia(p, "mondo-mancante");
            return;
        }
        Location salvato = leggi(p);
        if (salvato != null && !mondoSmp(salvato.getWorld())) {
            salvato = null;
        }
        float caduta = salvato == null ? 0 : caduta(p);
        Location meta = salvato;
        if (meta == null) {
            Location letto = p.getRespawnLocation();
            meta = letto != null && mondoSmp(letto.getWorld()) ? letto
                    : gioco.getSpawnLocation().add(0.5, 0, 0.5);
        }
        Location scelta = meta;
        scelta.getWorld().getChunkAtAsync(scelta.getBlockX() >> 4, scelta.getBlockZ() >> 4)
                .thenAccept(chunk -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!p.isOnline() || !p.getWorld().equals(plugin.lobby())) {
                        return;
                    }
                    Location arrivo = sicuro(scelta);
                    if (arrivo == null) {
                        arrivo = sicuro(gioco.getSpawnLocation().add(0.5, 0, 0.5));
                    }
                    if (arrivo != null && p.teleport(arrivo)) {
                        p.setFallDistance(arrivo.getWorld().equals(scelta.getWorld()) ? caduta : 0);
                        p.getPersistentDataContainer().remove(ritorno);
                        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1f);
                        plugin.invia(p, "spawn-bentornato");
                    }
                }));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teletrasporto(PlayerTeleportEvent event) {
        World lobby = plugin.lobby();
        Location da = event.getFrom();
        World verso = event.getTo().getWorld();
        // si ricorda solo il punto lasciato nell'SMP: da arene e mondo risorse resta quello di prima
        if (lobby == null || !verso.equals(lobby) && !verso.hasMetadata("westsmp_hub")
                || !mondoSmp(da.getWorld())) {
            return;
        }
        event.getPlayer().getPersistentDataContainer().set(ritorno, PersistentDataType.STRING,
                da.getWorld().getName() + ";" + da.getX() + ";" + da.getY() + ";" + da.getZ() + ";"
                        + da.getYaw() + ";" + da.getPitch() + ";" + event.getPlayer().getFallDistance());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        // con la lobby d'ingresso (WestHub) si arriva là
        if (!plugin.getConfig().getBoolean("entra-in-lobby", true)
                || plugin.getServer().getPluginManager().isPluginEnabled("WestHub")) {
            return;
        }
        // dopo gli altri plugin (Essentials, ripristino della staff mode)
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && !p.isDead()) {
                inLobby(p);
            }
        }, 2L);
    }

    @EventHandler(ignoreCancelled = true)
    public void muove(PlayerMoveEvent event) {
        Player p = event.getPlayer();
        Location a = event.getTo();
        if (attese.containsKey(p.getUniqueId()) && event.hasChangedBlock()) {
            annulla(p);
        }
        World lobby = plugin.lobby();
        if (lobby == null || !a.getWorld().equals(lobby)) {
            return;
        }
        if (a.getY() < Vuoto.QUOTA + plugin.disegno().caduta() && p.getGameMode() != GameMode.SPECTATOR) {
            // caduto fuori dallo spawn
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && p.getWorld().equals(lobby)) {
                    inLobby(p);
                }
            });
            return;
        }
        double[] z = plugin.disegno().portale();
        double y = a.getY() - Vuoto.QUOTA;
        if (a.getX() >= z[0] && a.getX() < z[3] && y >= z[1] && y < z[4] && a.getZ() >= z[2] && a.getZ() < z[5]
                && System.currentTimeMillis() >= portale.getOrDefault(p.getUniqueId(), 0L)) {
            portale.put(p.getUniqueId(), System.currentTimeMillis() + 3000L);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && p.getWorld().equals(lobby)) {
                    nelGioco(p);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) {
            annulla(p);
        }
    }

    @EventHandler
    public void muore(PlayerDeathEvent event) {
        // dopo la morte non si torna sul luogo dove si era
        event.getEntity().getPersistentDataContainer().remove(ritorno);
        BukkitTask attesa = attese.remove(event.getEntity().getUniqueId());
        if (attesa != null) {
            attesa.cancel();
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        BukkitTask attesa = attese.remove(event.getPlayer().getUniqueId());
        if (attesa != null) {
            attesa.cancel();
        }
        portale.remove(event.getPlayer().getUniqueId());
    }
}
