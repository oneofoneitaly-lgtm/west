package it.westsmp.extra;

import it.westsmp.common.Cifre;
import it.westsmp.common.Orari;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Riavvii con conto alla rovescia. Il server viene spento dopo aver lasciato il
 * file "riavvia.flag": gli script di avvio lo vedono e lo fanno ripartire.
 */
final class Riavvii {

    private final WestExtra plugin;
    private final long acceso = System.currentTimeMillis();
    /** momento del riavvio in millisecondi, 0 = nessun conto in corso */
    private long quando;
    private long totale;
    private long precedente;
    private BossBar barra;
    /** il riavvio a orario in corso, e quello annullato dallo staff */
    private LocalDateTime programmato;
    private LocalDateTime saltato;
    private boolean spegnendo;

    Riavvii(WestExtra plugin) {
        this.plugin = plugin;
    }

    private LocalDateTime adesso() {
        return LocalDateTime.now(Orari.fuso(plugin.getConfig().getString("riavvii.fuso", "Europe/Rome")));
    }

    private LocalDateTime prossimo() {
        if (!plugin.getConfig().getBoolean("riavvii.attivi", false)) {
            return null;
        }
        List<String> orari = plugin.getConfig().isSet("riavvii.orari")
                ? plugin.getConfig().getStringList("riavvii.orari") : List.of("06:00");
        LocalDateTime t = Orari.prossimo(adesso(), orari);
        // quello annullato si salta
        return t != null && t.equals(saltato) ? Orari.prossimo(t, orari) : t;
    }

    void comando(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        boolean staff = sender.hasPermission("westextra.admin");
        if (azione.isEmpty() || !staff) {
            LocalDateTime t = prossimo();
            if (quando > 0) {
                plugin.invia(sender, "riavvio-fra", WestExtra.val("tempo",
                        Cifre.durata(quando - System.currentTimeMillis())));
            } else if (t != null) {
                plugin.invia(sender, "riavvio-prossimo", WestExtra.val("quando",
                        t.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))));
            } else {
                plugin.invia(sender, "riavvio-nessuno");
            }
        } else if (azione.equals("annulla")) {
            if (quando == 0 || spegnendo) {
                plugin.invia(sender, "riavvio-nessuno");
            } else {
                // quello a orario annullato non deve ripartire da solo
                if (programmato != null) {
                    saltato = programmato;
                }
                togli();
                plugin.annuncia("riavvio-annullato");
            }
        } else {
            int minuti = Cifre.intero(azione, -1);
            if (minuti < 0 || minuti > 1440 || spegnendo) {
                plugin.invia(sender, "riavvio-uso");
            } else {
                togli();
                // /riavvio 0 lascia comunque dieci secondi
                avvia(Math.max(10, minuti * 60L));
            }
        }
    }

    private void avvia(long secondi) {
        totale = secondi * 1000;
        quando = System.currentTimeMillis() + totale;
        precedente = secondi + 1;
        barra = BossBar.bossBar(plugin.messaggio("riavvio-barra", WestExtra.val("tempo", Cifre.durata(totale))), 1f,
                BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        annuncia(secondi);
        precedente = secondi;
    }

    private void togli() {
        quando = 0;
        programmato = null;
        if (barra != null) {
            plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(barra));
            barra = null;
        }
    }

    private void annuncia(long secondi) {
        plugin.annuncia("riavvio-fra", WestExtra.val("tempo", Cifre.durata(secondi * 1000)));
    }

    /** Una volta al secondo. */
    void tic() {
        if (spegnendo) {
            return;
        }
        if (quando == 0) {
            LocalDateTime t = prossimo();
            // appena acceso non si riavvia di nuovo per un orario a pochi minuti
            if (t != null && System.currentTimeMillis() - acceso > 600_000L) {
                long mancano = Duration.between(adesso(), t).toSeconds();
                long preavviso = Math.max(1, plugin.getConfig().getInt("riavvii.preavviso-minuti", 10)) * 60L;
                if (mancano > 0 && mancano <= preavviso) {
                    avvia(mancano);
                    programmato = t;
                }
            }
            return;
        }
        long resta = Math.max(0, (quando - System.currentTimeMillis() + 999) / 1000);
        if (resta <= 0) {
            spegni();
            return;
        }
        barra.progress((float) Math.max(0, Math.min(1, resta * 1000.0 / totale)));
        barra.name(plugin.messaggio("riavvio-barra", WestExtra.val("tempo", Cifre.durata(resta * 1000))));
        plugin.getServer().getOnlinePlayers().forEach(p -> p.showBossBar(barra));
        int soglia = Conto.soglia(precedente, resta);
        precedente = resta;
        if (soglia > 10) {
            annuncia(soglia);
        }
        if (resta <= 10) {
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                p.showTitle(Title.title(plugin.messaggio("riavvio-titolo", WestExtra.val("secondi", resta)),
                        plugin.messaggio("riavvio-sottotitolo"),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(200))));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
            }
        }
    }

    private void spegni() {
        spegnendo = true;
        togli();
        try {
            // nella cartella da cui è partito il server, dove stanno gli script
            File segno = new File("riavvia.flag");
            if (!segno.exists() && !segno.createNewFile()) {
                plugin.getLogger().warning("Non riesco a creare riavvia.flag");
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Non riesco a creare riavvia.flag: " + e.getMessage());
        }
        // espulsi prima dello spegnimento: ogni plugin chiude le loro attività con calma
        for (Player p : List.copyOf(plugin.getServer().getOnlinePlayers())) {
            p.kick(plugin.messaggio("riavvio-espulso"));
        }
        plugin.getServer().savePlayers();
        for (World w : plugin.getServer().getWorlds()) {
            w.save();
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> plugin.getServer().shutdown(), 40L);
    }

    void chiudi() {
        togli();
    }
}
