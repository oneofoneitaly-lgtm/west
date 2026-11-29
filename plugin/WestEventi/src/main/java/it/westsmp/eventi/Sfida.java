package it.westsmp.eventi;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Orari;
import it.westsmp.common.Piazzati;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Item;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** La sfida settimanale: un obiettivo di tutto il server, premio a chi ha aiutato. */
final class Sfida implements Listener {

    private final WestEventi plugin;
    private final Dati dati;
    private boolean daSalvare;

    Sfida(WestEventi plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "sfida.yml"));
        controllaSettimana();
    }

    private LocalDateTime adesso() {
        return LocalDateTime.now(Orari.fuso(plugin.getConfig().getString("sfida.fuso", "Europe/Rome")));
    }

    private boolean attiva() {
        return plugin.getConfig().getBoolean("sfida.attiva", true);
    }

    /** Gli obiettivi del config del server, o quelli di serie se non ci sono. */
    private ConfigurationSection obiettivi() {
        return plugin.sezione("sfida.obiettivi");
    }

    private ConfigurationSection corrente() {
        ConfigurationSection tutti = obiettivi();
        String id = dati.yml().getString("obiettivo", "");
        return tutti == null ? null : tutti.getConfigurationSection(id);
    }

    /** Ogni lunedì si riparte con l'obiettivo successivo. */
    void controllaSettimana() {
        ConfigurationSection tutti = obiettivi();
        if (!attiva() || tutti == null || tutti.getKeys(false).isEmpty()) {
            return;
        }
        LocalDateTime ora = adesso();
        String chiave = Settimana.chiave(ora.toLocalDate());
        if (chiave.equals(dati.yml().getString("settimana")) && corrente() != null) {
            return;
        }
        List<String> ids = new ArrayList<>(tutti.getKeys(false));
        dati.yml().set("settimana", chiave);
        dati.yml().set("obiettivo", ids.get(Settimana.turno(ora.toLocalDate(), ids.size())));
        dati.yml().set("progresso", 0);
        dati.yml().set("completata", false);
        dati.yml().set("contributi", null);
        dati.salva();
        if (!plugin.getServer().getOnlinePlayers().isEmpty()) {
            annunciaNuova();
        }
    }

    private void annunciaNuova() {
        ConfigurationSection o = corrente();
        if (o != null) {
            plugin.annuncia("sfida-nuova", WestEventi.val("nome", o.getString("nome", "?")),
                    WestEventi.val("obiettivo", o.getInt("obiettivo", 1000)));
        }
    }

    void minuto() {
        controllaSettimana();
        if (daSalvare) {
            daSalvare = false;
            dati.salva();
        }
    }

    void chiudi() {
        if (daSalvare) {
            dati.salva();
        }
    }

    private void conta(Player p, String tipo) {
        ConfigurationSection o = corrente();
        if (!attiva() || o == null || dati.yml().getBoolean("completata")
                || !tipo.equals(o.getString("tipo")) || p.hasMetadata("westsmp_arena")
                || p.getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        int obiettivo = Math.max(1, o.getInt("obiettivo", 1000));
        int prima = dati.yml().getInt("progresso");
        int ora = prima + 1;
        dati.yml().set("progresso", ora);
        String mio = "contributi." + p.getUniqueId();
        dati.yml().set(mio, dati.yml().getInt(mio) + 1);
        daSalvare = true;
        if (ora >= obiettivo) {
            completa(o);
            return;
        }
        // un annuncio a ogni quarto di strada
        long quarto = ora * 4L / obiettivo;
        if (quarto > prima * 4L / obiettivo) {
            plugin.annuncia("sfida-avanza", WestEventi.val("nome", o.getString("nome", "?")),
                    WestEventi.val("percento", quarto * 25));
        }
    }

    private void completa(ConfigurationSection o) {
        dati.yml().set("completata", true);
        int minimo = Math.max(1, o.getInt("minimo", 20));
        ConfigurationSection contributi = dati.yml().getConfigurationSection("contributi");
        int premiati = 0;
        if (contributi != null) {
            for (String id : contributi.getKeys(false)) {
                if (contributi.getInt(id) >= minimo) {
                    dati.yml().set("da-premiare." + id, dati.yml().getInt("da-premiare." + id) + 1);
                    premiati++;
                }
            }
        }
        dati.salva();
        daSalvare = false;
        plugin.annuncia("sfida-completata", WestEventi.val("nome", o.getString("nome", "?")),
                WestEventi.val("premiati", premiati), WestEventi.val("minimo", minimo));
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
            consegna(p);
        }
    }

    /** Dà i premi in attesa. */
    private void consegna(Player p) {
        String chiave = "da-premiare." + p.getUniqueId();
        int quanti = dati.yml().getInt(chiave);
        if (quanti <= 0 || !p.isOnline()) {
            return;
        }
        // prima si segna consegnato, poi si dà: così non si ripete
        dati.yml().set(chiave, null);
        if (!dati.salva()) {
            dati.yml().set(chiave, quanti);
            return;
        }
        for (int i = 0; i < quanti; i++) {
            plugin.premia("sfida.premio", p);
        }
        plugin.invia(p, "sfida-premio");
    }

    void comando(Player p) {
        ConfigurationSection o = corrente();
        if (!attiva() || o == null) {
            plugin.invia(p, "sfida-nessuna");
            return;
        }
        int obiettivo = Math.max(1, o.getInt("obiettivo", 1000));
        int progresso = Math.min(obiettivo, dati.yml().getInt("progresso"));
        int mio = dati.yml().getInt("contributi." + p.getUniqueId());
        plugin.invia(p, "sfida-titolo", WestEventi.val("nome", o.getString("nome", "?")));
        int pieni = (int) (progresso * 20L / obiettivo);
        plugin.invia(p, "sfida-progresso", WestEventi.val("pieni", "|".repeat(pieni)),
                WestEventi.val("vuoti", "|".repeat(20 - pieni)), WestEventi.val("fatti", progresso),
                WestEventi.val("obiettivo", obiettivo), WestEventi.val("percento", progresso * 100L / obiettivo));
        plugin.invia(p, "sfida-contributo", WestEventi.val("mio", mio),
                WestEventi.val("minimo", Math.max(1, o.getInt("minimo", 20))));
        plugin.invia(p, dati.yml().getBoolean("completata") ? "sfida-fatta" : "sfida-tempo",
                WestEventi.val("tempo", Cifre.durata(Settimana.millisecondiAllaFine(adesso()))),
                WestEventi.val("premio", Cifre.soldi(plugin.getConfig().getDouble("sfida.premio.soldi"))));
    }

    // ---------------- cosa conta ----------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void scava(BlockBreakEvent event) {
        Block b = event.getBlock();
        String tipo = b.getType().name();
        if (tipo.endsWith("_ORE") || tipo.equals("ANCIENT_DEBRIS")) {
            if (!Piazzati.piazzato(b)) {
                conta(event.getPlayer(), "minerali");
            }
        } else if ((tipo.equals("WHEAT") || tipo.equals("CARROTS") || tipo.equals("POTATOES")
                || tipo.equals("BEETROOTS") || tipo.equals("NETHER_WART"))
                && b.getBlockData() instanceof Ageable a && a.getAge() == a.getMaximumAge()) {
            conta(event.getPlayer(), "raccolto");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void uccide(EntityDeathEvent event) {
        Player p = event.getEntity().getKiller();
        // i mostri degli spawner non contano
        if (p != null && event.getEntity() instanceof Monster
                && event.getEntity().getEntitySpawnReason() != CreatureSpawnEvent.SpawnReason.SPAWNER) {
            conta(p, "mostri");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pesca(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item preso) {
            switch (preso.getItemStack().getType().name()) {
                case "COD", "SALMON", "TROPICAL_FISH", "PUFFERFISH" -> conta(event.getPlayer(), "pesci");
                default -> {
                }
            }
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) {
                consegna(p);
            }
        }, 100L);
    }
}
