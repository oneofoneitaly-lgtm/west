package it.westsmp.rtp;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.WestPlugin;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class WestRTP extends WestPlugin implements Listener, TabExecutor {

    private static final Set<Material> PERICOLOSI = Set.of(
            Material.LAVA, Material.WATER, Material.MAGMA_BLOCK, Material.CACTUS, Material.FIRE,
            Material.SOUL_FIRE, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.SWEET_BERRY_BUSH,
            Material.POWDER_SNOW, Material.POINTED_DRIPSTONE, Material.WITHER_ROSE, Material.BEDROCK);

    /** Una richiesta in corso. Confrontando l'oggetto si scartano le richieste annullate. */
    private static final class Richiesta {
        private Location partenza;
        private boolean inAttesa = true;
    }

    private final Map<UUID, Richiesta> richieste = new HashMap<>();
    private final Map<UUID, Long> prossimoUso = new HashMap<>();

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(this, this);
        comando("rtp", this);
        comando("westrtp", new ComandoReload(this));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            invia(sender, "solo-giocatori");
            return true;
        }
        World qui = p.getWorld();
        // dalla lobby si parte subito per il mondo SMP
        boolean daLobby = getConfig().getStringList("dalla-lobby").contains(qui.getName());
        World meta = daLobby ? smp() : qui;
        if (meta == null) {
            invia(p, "mondo-mancante");
            return true;
        }
        if (!daLobby && !permesso(qui)) {
            invia(p, "mondo-vietato");
            return true;
        }
        if (richieste.containsKey(p.getUniqueId())) {
            invia(p, "gia-in-corso");
            return true;
        }
        boolean libero = p.hasPermission("westrtp.bypass");
        long manca = prossimoUso.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis();
        if (!libero && manca > 0) {
            invia(p, "cooldown", val("secondi", manca / 1000 + 1));
            return true;
        }

        Richiesta richiesta = new Richiesta();
        richiesta.partenza = p.getLocation();
        richieste.put(p.getUniqueId(), richiesta);
        // in lobby non si combatte: niente attesa
        int attesa = libero || daLobby ? 0 : Math.max(0, getConfig().getInt("attesa-secondi", 5));
        richiesta.inAttesa = attesa > 0;
        if (attesa > 0) {
            invia(p, "attesa", val("secondi", attesa));
        }

        new BukkitRunnable() {
            private int restano = attesa;

            @Override
            public void run() {
                if (richieste.get(p.getUniqueId()) != richiesta) {
                    cancel();
                    return;
                }
                if (restano <= 0) {
                    cancel();
                    richiesta.inAttesa = false;
                    invia(p, "ricerca");
                    cerca(p, richiesta, meta, getConfig().getInt("tentativi", 20));
                    return;
                }
                p.sendActionBar(messaggio("conto", val("secondi", restano)));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1f);
                restano--;
            }
        }.runTaskTimer(this, 0L, 20L);
        return true;
    }

    /** Il mondo principale del server, quelli del config e i mondi risorse. */
    private boolean permesso(World mondo) {
        String nome = mondo.getName();
        return mondo.equals(getServer().getWorlds().get(0))
                || getConfig().getStringList("mondi").contains(nome)
                || getConfig().getStringList("mondi-che-iniziano-con").stream().anyMatch(nome::startsWith);
    }

    /** Dove porta /rtp usato in lobby; se il nome nel config non esiste, il mondo principale. */
    private World smp() {
        World mondo = getServer().getWorld(getConfig().getString("mondo-smp", "world"));
        return mondo != null ? mondo : getServer().getWorlds().get(0);
    }

    private void cerca(Player p, Richiesta richiesta, World mondo, int tentativi) {
        if (richieste.get(p.getUniqueId()) != richiesta) {
            return;
        }
        // chi nel frattempo ha cambiato mondo non viene più spostato
        if (!p.isOnline() || !p.getWorld().equals(richiesta.partenza.getWorld())) {
            richieste.remove(p.getUniqueId());
            return;
        }
        if (tentativi <= 0) {
            richieste.remove(p.getUniqueId());
            invia(p, "fallito");
            return;
        }
        int min = Math.max(0, getConfig().getInt("raggio-minimo", 500));
        int max = Math.max(min + 1, getConfig().getInt("raggio-massimo", 5000));
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        double angolo = caso.nextDouble(Math.PI * 2);
        double distanza = caso.nextDouble(min, max);
        int x = getConfig().getInt("centro-x") + (int) Math.round(Math.cos(angolo) * distanza);
        int z = getConfig().getInt("centro-z") + (int) Math.round(Math.sin(angolo) * distanza);

        if (!mondo.getWorldBorder().isInside(new Location(mondo, x + 0.5, 64, z + 0.5))) {
            // Fuori dal bordo: nuovo tentativo al tick dopo
            getServer().getScheduler().runTask(this, () -> cerca(p, richiesta, mondo, tentativi - 1));
            return;
        }

        mondo.getChunkAtAsync(x >> 4, z >> 4).whenComplete((chunk, errore) ->
                getServer().getScheduler().runTask(this, () -> {
                    if (richieste.get(p.getUniqueId()) != richiesta) {
                        return;
                    }
                    Location arrivo = errore == null ? posizioneSicura(mondo, x, z) : null;
                    if (arrivo == null) {
                        cerca(p, richiesta, mondo, tentativi - 1);
                        return;
                    }
                    teletrasporta(p, arrivo);
                }));
    }

    private void teletrasporta(Player p, Location arrivo) {
        richieste.remove(p.getUniqueId());
        if (!p.isOnline() || p.isDead()) {
            return;
        }
        arrivo.setYaw(p.getLocation().getYaw());
        arrivo.setPitch(p.getLocation().getPitch());
        p.teleportAsync(arrivo).thenAccept(riuscito -> {
            if (!riuscito) {
                return;
            }
            prossimoUso.put(p.getUniqueId(),
                    System.currentTimeMillis() + getConfig().getInt("cooldown-secondi", 120) * 1000L);
            p.setFallDistance(0f);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
            invia(p, "riuscito", val("x", arrivo.getBlockX()), val("y", arrivo.getBlockY()),
                    val("z", arrivo.getBlockZ()));
        });
    }

    private Location posizioneSicura(World mondo, int x, int z) {
        if (mondo.getEnvironment() == World.Environment.NETHER) {
            // Nel Nether si cerca dall'alto verso il basso, sotto il tetto di bedrock
            for (int y = 110; y > 32; y--) {
                Block suolo = mondo.getBlockAt(x, y, z);
                if (sicuro(suolo)) {
                    return new Location(mondo, x + 0.5, y + 1, z + 0.5);
                }
            }
            return null;
        }
        Block suolo = mondo.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        return sicuro(suolo) ? new Location(mondo, x + 0.5, suolo.getY() + 1, z + 0.5) : null;
    }

    private boolean sicuro(Block suolo) {
        if (!suolo.getType().isSolid() || PERICOLOSI.contains(suolo.getType())) {
            return false;
        }
        for (int i = 1; i <= 2; i++) {
            Block sopra = suolo.getRelative(0, i, 0);
            if (!sopra.isPassable() || sopra.isLiquid() || PERICOLOSI.contains(sopra.getType())) {
                return false;
            }
        }
        return true;
    }

    private void annulla(Player p) {
        if (richieste.remove(p.getUniqueId()) != null) {
            invia(p, "annullato");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void movimento(PlayerMoveEvent event) {
        Richiesta r = richieste.get(event.getPlayer().getUniqueId());
        if (r == null || !r.inAttesa) {
            return;
        }
        Location a = event.getTo();
        if (a.getWorld() != r.partenza.getWorld() || a.distanceSquared(r.partenza) > 0.6) {
            annulla(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) {
            annulla(p);
        }
    }

    @EventHandler
    public void morte(PlayerDeathEvent event) {
        richieste.remove(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        richieste.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
