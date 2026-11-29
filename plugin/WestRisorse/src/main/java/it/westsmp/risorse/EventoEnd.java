package it.westsmp.risorse;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Orari;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * L'evento End: a un orario fisso si apre un End nuovo di zecca con il drago;
 * alla chiusura tutti tornano allo spawn e quel mondo viene cancellato.
 */
final class EventoEnd implements Listener {

    private static final int[] PREAVVISI = {30, 10, 5, 1};

    private final WestRisorse plugin;
    private final Dati dati;
    private World mondo;
    private LocalDateTime prossimo;
    private long ultimoMinuto = Long.MAX_VALUE;
    /** secondi con giocatori dentro e nessun drago */
    private int senzaDrago;

    EventoEnd(WestRisorse plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "end.yml"));
        programma();
    }

    private LocalDateTime adesso() {
        return LocalDateTime.now(Orari.fuso(plugin.getConfig().getString("end.fuso", "Europe/Rome")));
    }

    private boolean attivo() {
        return plugin.getConfig().getBoolean("end.attivo", true);
    }

    void programma() {
        List<String> orari = plugin.getConfig().isSet("end.orari")
                ? plugin.getConfig().getStringList("end.orari") : List.of("sabato 18:00");
        prossimo = attivo() ? Orari.prossimo(adesso(), orari) : null;
    }

    private boolean aperto() {
        return dati.yml().getBoolean("aperto");
    }

    private int numero() {
        return dati.yml().getInt("numero");
    }

    private long fine() {
        return dati.yml().getLong("fine");
    }

    /** Al primo giro dopo l'avvio: riprende l'evento in corso o cancella gli End vecchi. */
    void riprendi() {
        if (aperto()) {
            if (System.currentTimeMillis() < fine()) {
                mondo = crea(numero());
            }
            if (mondo == null) {
                dati.yml().set("aperto", false);
                dati.salva();
            }
        }
        pulisci();
    }

    private World crea(int n) {
        World nuovo = new WorldCreator(Cartelle.END + n).environment(World.Environment.THE_END).createWorld();
        if (nuovo == null) {
            plugin.getLogger().severe("Impossibile creare l'End dell'evento");
            return null;
        }
        nuovo.getWorldBorder().setCenter(0, 0);
        nuovo.getWorldBorder().setSize(Math.max(500, plugin.getConfig().getInt("end.bordo", 6000)));
        nuovo.setDifficulty(plugin.principale().getDifficulty());
        return nuovo;
    }

    private void pulisci() {
        // quello aperto si tiene; se è chiuso si può cancellare anche l'ultimo
        plugin.pulisci(Cartelle.END, aperto() ? numero() : numero() + 1);
    }

    boolean evento(World w) {
        return Cartelle.numeroEnd(w.getName()) >= 0;
    }

    private boolean apri(int minuti) {
        int n = numero() + 1;
        World nuovo = crea(n);
        if (nuovo == null) {
            return false;
        }
        mondo = nuovo;
        dati.yml().set("numero", n);
        dati.yml().set("aperto", true);
        dati.yml().set("fine", System.currentTimeMillis() + minuti * 60_000L);
        dati.yml().set("danni", null);
        dati.yml().set("ucciso", false);
        dati.salva();
        ultimoMinuto = Long.MAX_VALUE;
        senzaDrago = 0;
        plugin.annuncia("end-aperto", WestRisorse.val("tempo", Cifre.durata(minuti * 60_000L)));
        plugin.getServer().getOnlinePlayers().forEach(p -> p.playSound(p.getLocation(),
                Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1f));
        return true;
    }

    private void chiudi() {
        dati.yml().set("aperto", false);
        dati.salva();
        World vecchio = mondo;
        mondo = null;
        plugin.annuncia("end-chiuso");
        if (vecchio != null) {
            scarica(vecchio, 0);
        }
    }

    private void scarica(World vecchio, int tentativo) {
        for (Player p : vecchio.getPlayers()) {
            plugin.evacua(p, "end-evacuato");
        }
        if (vecchio.getPlayers().isEmpty() && plugin.getServer().unloadWorld(vecchio, false)) {
            pulisci();
        } else if (tentativo < 20) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> scarica(vecchio, tentativo + 1), 100L);
        } else {
            plugin.getLogger().warning("Non riesco a chiudere il mondo " + vecchio.getName());
        }
    }

    /** Ogni cinque secondi. */
    void tic() {
        if (prossimo != null && !adesso().isBefore(prossimo)) {
            if (!aperto()) {
                apri(Math.max(10, plugin.getConfig().getInt("end.durata-minuti", 120)));
            }
            programma();
        }
        if (!aperto() || mondo == null) {
            return;
        }
        long manca = fine() - System.currentTimeMillis();
        if (manca <= 0) {
            chiudi();
            return;
        }
        long minuti = (manca + 59_999L) / 60_000L;
        for (int avviso : PREAVVISI) {
            if (minuti <= avviso && ultimoMinuto > avviso && ultimoMinuto != Long.MAX_VALUE) {
                plugin.annuncia("end-preavviso", WestRisorse.val("minuti", minuti));
                break;
            }
        }
        ultimoMinuto = minuti;
        controllaDrago();
    }

    /** Di solito il drago lo crea il gioco; se non compare dopo un minuto lo si fa nascere. */
    private void controllaDrago() {
        if (dati.yml().getBoolean("ucciso") || mondo.getPlayers().isEmpty()
                || !mondo.getEntitiesByClass(EnderDragon.class).isEmpty()) {
            senzaDrago = 0;
            return;
        }
        senzaDrago += 5;
        if (senzaDrago >= 60) {
            senzaDrago = 0;
            mondo.spawn(new Location(mondo, 0.5, 90, 0.5), EnderDragon.class,
                    d -> d.setPhase(EnderDragon.Phase.CIRCLING));
        }
    }

    void comando(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        boolean staff = sender.hasPermission("westrisorse.admin");
        if (azione.equals("avvia") && staff) {
            int minuti = args.length > 1 ? Cifre.intero(args[1], 0)
                    : plugin.getConfig().getInt("end.durata-minuti", 120);
            if (aperto()) {
                plugin.invia(sender, "end-gia");
            } else if (!apri(Math.max(5, Math.min(1440, minuti)))) {
                plugin.invia(sender, "end-errore");
            }
        } else if (azione.equals("chiudi") && staff) {
            if (aperto()) {
                chiudi();
            } else {
                plugin.invia(sender, "end-nessuno");
            }
        } else if (azione.equals("info") || !(sender instanceof Player)) {
            stato(sender);
        } else {
            entra((Player) sender);
        }
    }

    private void stato(CommandSender sender) {
        if (aperto()) {
            plugin.invia(sender, "end-in-corso", WestRisorse.val("tempo",
                    Cifre.durata(fine() - System.currentTimeMillis())));
        } else if (prossimo != null) {
            plugin.invia(sender, "end-prossimo", WestRisorse.val("quando",
                    prossimo.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))));
        } else {
            plugin.invia(sender, "end-nessuno");
        }
    }

    private void entra(Player p) {
        if (!aperto() || mondo == null) {
            stato(p);
            return;
        }
        if (p.getWorld().equals(mondo)) {
            plugin.invia(p, "end-gia-dentro");
            return;
        }
        if (p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff")) {
            plugin.invia(p, "end-non-qui");
            return;
        }
        World dove = mondo;
        dove.getChunkAtAsync(100 >> 4, 0).whenComplete((chunk, errore) ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (errore != null || dove != mondo || !p.isOnline()) {
                        return;
                    }
                    piattaforma(dove);
                    if (p.teleport(new Location(dove, 100.5, 49, 0.5, 90f, 0f))) {
                        p.setFallDistance(0f);
                        plugin.invia(p, "end-arrivato", WestRisorse.val("tempo",
                                Cifre.durata(fine() - System.currentTimeMillis())));
                    }
                }));
    }

    /** La solita piattaforma di ossidiana dove si arriva nell'End. */
    private static void piattaforma(World w) {
        for (int x = 98; x <= 102; x++) {
            for (int z = -2; z <= 2; z++) {
                w.getBlockAt(x, 48, z).setType(Material.OBSIDIAN);
                for (int y = 49; y <= 51; y++) {
                    w.getBlockAt(x, y, z).setType(Material.AIR);
                }
            }
        }
    }

    // ---------------- il drago ----------------

    private static Entity intero(Entity e) {
        return e instanceof ComplexEntityPart parte ? parte.getParent() : e;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colpisce(EntityDamageByEntityEvent event) {
        Entity colpito = intero(event.getEntity());
        if (!(colpito instanceof EnderDragon drago) || !evento(drago.getWorld())) {
            return;
        }
        Player p = event.getDamager() instanceof Player diretto ? diretto
                : event.getDamager() instanceof Projectile freccia && freccia.getShooter() instanceof Player tiratore
                ? tiratore : null;
        if (p != null) {
            String chiave = "danni." + p.getUniqueId();
            dati.yml().set(chiave, dati.yml().getDouble(chiave)
                    + Math.min(drago.getHealth(), event.getFinalDamage()));
        }
    }

    @EventHandler
    public void muore(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon) || mondo == null
                || !event.getEntity().getWorld().equals(mondo) || dati.yml().getBoolean("ucciso")) {
            return;
        }
        dati.yml().set("ucciso", true);
        double minimo = plugin.getConfig().getDouble("end.danno-minimo", 20);
        var danni = dati.yml().getConfigurationSection("danni");
        UUID primo = null;
        double massimo = 0;
        List<UUID> premiati = new ArrayList<>();
        if (danni != null) {
            for (String id : danni.getKeys(false)) {
                double fatto = danni.getDouble(id);
                if (fatto >= minimo) {
                    premiati.add(UUID.fromString(id));
                    if (fatto > massimo) {
                        massimo = fatto;
                        primo = UUID.fromString(id);
                    }
                }
            }
        }
        for (UUID id : premiati) {
            dati.yml().set("da-premiare." + id + ".drago",
                    dati.yml().getInt("da-premiare." + id + ".drago") + 1);
        }
        if (primo != null) {
            dati.yml().set("da-premiare." + primo + ".primo",
                    dati.yml().getInt("da-premiare." + primo + ".primo") + 1);
        }
        dati.salva();
        String nome = primo == null ? "-" : plugin.getServer().getOfflinePlayer(primo).getName();
        plugin.annuncia("end-drago", WestRisorse.val("giocatore", nome == null ? "-" : nome),
                WestRisorse.val("premiati", premiati.size()));
        plugin.getServer().getOnlinePlayers().forEach(this::consegna);
    }

    private void consegna(Player p) {
        String base = "da-premiare." + p.getUniqueId();
        int drago = dati.yml().getInt(base + ".drago");
        int primo = dati.yml().getInt(base + ".primo");
        if (drago <= 0 && primo <= 0) {
            return;
        }
        // prima si segna consegnato, poi si dà
        dati.yml().set(base, null);
        if (!dati.salva()) {
            dati.yml().set(base + ".drago", drago);
            dati.yml().set(base + ".primo", primo);
            return;
        }
        for (int i = 0; i < drago; i++) {
            plugin.premia("end.premio", p);
        }
        for (int i = 0; i < primo; i++) {
            plugin.premia("end.premio-primo", p);
        }
        plugin.invia(p, "end-premio");
    }

    // ---------------- entrate e uscite ----------------

    /** Il portale al centro riporta allo spawn del mondo principale. */
    @EventHandler(priority = EventPriority.HIGH)
    public void portale(PlayerPortalEvent event) {
        if (!evento(event.getFrom().getWorld())) {
            return;
        }
        event.setCancelled(true);
        Player p = event.getPlayer();
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.END_PORTAL) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && evento(p.getWorld())) {
                    plugin.evacua(p, "end-uscito");
                }
            });
        }
    }

    @EventHandler
    public void entraServer(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) {
                consegna(p);
                if (aperto()) {
                    stato(p);
                }
            }
        }, 100L);
    }

    void salva() {
        if (aperto()) {
            dati.salva();
        }
    }
}
