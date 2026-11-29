package it.westsmp.risorse;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Il mondo risorse: si scava senza rovinare il mondo principale, e ogni tanto si rinnova. */
public final class WestRisorse extends WestPlugin implements Listener {

    private static final int[] PREAVVISI = {30, 10, 5, 1};

    private Dati dati;
    private NamespacedKey segno;
    private World mondo;
    private EventoEnd end;
    private final Map<UUID, BukkitTask> attese = new HashMap<>();
    private final Map<UUID, Long> pause = new HashMap<>();
    private long ultimoMinuto = Long.MAX_VALUE;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "risorse.yml"));
        segno = new NamespacedKey(this, "mondo");
        getServer().getPluginManager().registerEvents(this, this);
        comando("risorse", this::risorse, (s, a) -> a.length == 1
                ? s.hasPermission("westrisorse.admin") ? List.of("info", "reset") : List.of("info") : List.of());
        comando("westrisorse", new it.westsmp.common.ComandoReload(this));
        end = new EventoEnd(this);
        getServer().getPluginManager().registerEvents(end, this);
        comando("end", end::comando, (s, a) -> a.length == 1
                ? s.hasPermission("westrisorse.admin") ? List.of("info", "avvia", "chiudi") : List.of("info")
                : List.of());
        getServer().getScheduler().runTaskTimer(this, end::tic, 100L, 100L);
        // i mondi si possono creare solo a server avviato
        getServer().getScheduler().runTask(this, () -> {
            if (!dati.yml().contains("numero")) {
                dati.yml().set("numero", 1);
                dati.yml().set("creato", System.currentTimeMillis());
                dati.salva();
            }
            mondo = crea(numero());
            pulisci();
            end.riprendi();
        });
        getServer().getScheduler().runTaskTimer(this, this::tic, 100L, 100L);
    }

    @Override
    public void onDisable() {
        if (end != null) {
            end.salva();
        }
        attese.values().forEach(BukkitTask::cancel);
        attese.clear();
    }

    private int numero() {
        return dati.yml().getInt("numero", 1);
    }

    private long fineCiclo() {
        return dati.yml().getLong("creato") + Math.max(1, getConfig().getInt("ogni-giorni", 7)) * 86_400_000L;
    }

    @Override
    protected void ricarica() {
        end.programma();
    }

    World principale() {
        World scelto = getServer().getWorld(getConfig().getString("mondo-principale", "world"));
        return scelto != null ? scelto : getServer().getWorlds().get(0);
    }

    private int lato() {
        return Math.max(500, getConfig().getInt("bordo", 3000));
    }

    private World crea(int numero) {
        World nuovo = new WorldCreator(Cartelle.PREFISSO + numero).createWorld();
        if (nuovo == null) {
            getLogger().severe("Impossibile creare il mondo risorse " + numero);
            return null;
        }
        nuovo.getWorldBorder().setCenter(0, 0);
        nuovo.getWorldBorder().setSize(lato());
        nuovo.setDifficulty(principale().getDifficulty());
        return nuovo;
    }

    private void tic() {
        if (mondo == null) {
            return;
        }
        long manca = fineCiclo() - System.currentTimeMillis();
        if (manca <= 0) {
            rinnova();
            return;
        }
        long minuti = (manca + 59_999L) / 60_000L;
        for (int avviso : PREAVVISI) {
            // una volta sola, quando si scende sotto la soglia
            if (minuti <= avviso && ultimoMinuto > avviso && ultimoMinuto != Long.MAX_VALUE) {
                annuncia("risorse-preavviso", val("minuti", minuti));
                break;
            }
        }
        ultimoMinuto = minuti;
    }

    /** Fuori tutti, mondo nuovo, e quello vecchio si cancella. */
    private void rinnova() {
        World vecchio = mondo;
        World nuovo = crea(numero() + 1);
        if (nuovo == null) {
            // si riprova fra un'ora, senza perdere il mondo attuale
            dati.yml().set("creato", dati.yml().getLong("creato") + 3_600_000L);
            dati.salva();
            return;
        }
        mondo = nuovo;
        dati.yml().set("numero", numero() + 1);
        dati.yml().set("creato", System.currentTimeMillis());
        dati.salva();
        ultimoMinuto = Long.MAX_VALUE;
        annuncia("risorse-rinnovato");
        scarica(vecchio, 0);
    }

    private void evacua(Player p) {
        evacua(p, "risorse-evacuato");
    }

    void evacua(Player p, String messaggio) {
        if (p.isDead()) {
            p.spigot().respawn();
        }
        p.leaveVehicle();
        Location spawn = principale().getSpawnLocation().add(0.5, 0, 0.5);
        if (p.teleport(spawn)) {
            p.setFallDistance(0f);
            p.getPersistentDataContainer().remove(segno);
            invia(p, messaggio);
        }
    }

    private void scarica(World vecchio, int tentativo) {
        for (Player p : vecchio.getPlayers()) {
            evacua(p);
        }
        if (vecchio.getPlayers().isEmpty() && getServer().unloadWorld(vecchio, false)) {
            pulisci();
        } else if (tentativo < 20) {
            getServer().getScheduler().runTaskLater(this, () -> scarica(vecchio, tentativo + 1), 100L);
        } else {
            // resterà fino al prossimo riavvio, poi viene cancellato
            getLogger().warning("Non riesco a chiudere il mondo " + vecchio.getName());
        }
    }

    /** Cancella le cartelle dei mondi risorse vecchi e già chiusi. */
    private void pulisci() {
        pulisci(Cartelle.PREFISSO, numero());
    }

    void pulisci(String prefisso, int corrente) {
        File[] cartelle = getServer().getWorldContainer().listFiles(File::isDirectory);
        if (cartelle == null) {
            return;
        }
        for (File cartella : cartelle) {
            String nome = cartella.getName();
            if (!Cartelle.cancellabile(prefisso, nome, corrente) || getServer().getWorld(nome) != null) {
                continue;
            }
            getServer().getScheduler().runTaskAsynchronously(this, () -> {
                try {
                    Cartelle.cancella(cartella.toPath());
                    getLogger().info("Cancellato il vecchio mondo " + nome);
                } catch (IOException e) {
                    getLogger().warning("Non riesco a cancellare " + nome + ": " + e.getMessage());
                }
            });
        }
    }

    private boolean risorse(World w) {
        return Cartelle.numero(w.getName()) >= 0;
    }

    private void risorse(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (azione.equals("reset") && sender.hasPermission("westrisorse.admin")) {
            if (args.length != 2 || !args[1].equalsIgnoreCase("si") || mondo == null) {
                invia(sender, "risorse-conferma");
            } else {
                rinnova();
            }
        } else if (azione.equals("info")) {
            invia(sender, "risorse-info", val("tempo", Cifre.durata(fineCiclo() - System.currentTimeMillis())),
                    val("lato", lato()));
        } else if (!(sender instanceof Player p)) {
            invia(sender, "risorse-conferma");
        } else {
            parti(p);
        }
    }

    private void parti(Player p) {
        long pausa = pause.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis();
        if (mondo == null || p.hasMetadata("westsmp_arena")) {
            invia(p, "risorse-non-pronte");
        } else if (pausa > 0 && !p.hasPermission("westrisorse.admin")) {
            invia(p, "risorse-pausa", val("tempo", Cifre.durata(pausa)));
        } else if (!attese.containsKey(p.getUniqueId())) {
            int secondi = Math.max(0, getConfig().getInt("attesa-secondi", 3));
            invia(p, "risorse-attesa", val("secondi", secondi));
            attese.put(p.getUniqueId(), getServer().getScheduler().runTaskLater(this,
                    () -> cerca(p, mondo, 15), secondi * 20L));
        }
    }

    /** Cerca un punto asciutto a caso; "attese" resta occupato finché non finisce. */
    private void cerca(Player p, World dove, int tentativi) {
        if (!p.isOnline() || dove != mondo || tentativi <= 0) {
            if (attese.remove(p.getUniqueId()) != null && p.isOnline()) {
                invia(p, "risorse-nessun-posto");
            }
            return;
        }
        int raggio = lato() / 2 - 50;
        int x = ThreadLocalRandom.current().nextInt(-raggio, raggio + 1);
        int z = ThreadLocalRandom.current().nextInt(-raggio, raggio + 1);
        dove.getChunkAtAsync(x >> 4, z >> 4).whenComplete((chunk, errore) ->
                getServer().getScheduler().runTask(this, () -> {
                    // annullato mentre si cercava
                    if (!attese.containsKey(p.getUniqueId())) {
                        return;
                    }
                    Block cima = errore == null && dove == mondo ? dove.getHighestBlockAt(x, z) : null;
                    if (cima == null || !cima.getType().isSolid() || cima.getType() == Material.CACTUS
                            || cima.getType() == Material.MAGMA_BLOCK) {
                        cerca(p, dove, tentativi - 1);
                        return;
                    }
                    attese.remove(p.getUniqueId());
                    Location arrivo = new Location(dove, x + 0.5, cima.getY() + 1, z + 0.5,
                            p.getLocation().getYaw(), 0f);
                    if (p.teleport(arrivo)) {
                        p.setFallDistance(0f);
                        pause.put(p.getUniqueId(), System.currentTimeMillis()
                                + Math.max(0, getConfig().getInt("pausa-secondi", 60)) * 1000L);
                        p.playSound(arrivo, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1f);
                        invia(p, "risorse-arrivato",
                                val("tempo", Cifre.durata(fineCiclo() - System.currentTimeMillis())));
                    }
                }));
    }

    private void annulla(Player p) {
        BukkitTask attesa = attese.remove(p.getUniqueId());
        if (attesa != null) {
            attesa.cancel();
            invia(p, "risorse-annullato");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void muove(PlayerMoveEvent event) {
        if (attese.containsKey(event.getPlayer().getUniqueId()) && event.hasChangedBlock()) {
            annulla(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colpito(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) {
            annulla(p);
        }
    }

    // niente case o warp in un mondo che sparirà
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void comandoScritto(PlayerCommandPreprocessEvent event) {
        Player p = event.getPlayer();
        if (!risorse(p.getWorld()) && !end.evento(p.getWorld())) {
            return;
        }
        String comando = event.getMessage().substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        comando = comando.substring(comando.indexOf(':') + 1);
        if (getConfig().getStringList("comandi-vietati").contains(comando)) {
            event.setCancelled(true);
            invia(p, end.evento(p.getWorld()) ? "end-comando-vietato" : "risorse-comando-vietato");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void portale(PlayerPortalEvent event) {
        if (risorse(event.getFrom().getWorld())) {
            event.setCancelled(true);
            invia(event.getPlayer(), "risorse-niente-portali");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void portaleEntita(EntityPortalEvent event) {
        if (risorse(event.getFrom().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        BukkitTask attesa = attese.remove(p.getUniqueId());
        if (attesa != null) {
            attesa.cancel();
        }
        if (risorse(p.getWorld()) || end.evento(p.getWorld())) {
            p.getPersistentDataContainer().set(segno, PersistentDataType.STRING, p.getWorld().getName());
        } else {
            p.getPersistentDataContainer().remove(segno);
        }
    }

    // chi era uscito in un mondo ormai cancellato torna allo spawn, non sottoterra
    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        String era = p.getPersistentDataContainer().get(segno, PersistentDataType.STRING);
        if (era == null) {
            return;
        }
        getServer().getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline()) {
                return;
            }
            if (Cartelle.numeroEnd(era) >= 0) {
                // l'End a cui apparteneva è chiuso se non è più caricato
                if (getServer().getWorld(era) == null) {
                    evacua(p, "end-evacuato");
                }
            } else if (mondo == null || !era.equals(mondo.getName())) {
                evacua(p);
            }
        }, 10L);
    }
}
