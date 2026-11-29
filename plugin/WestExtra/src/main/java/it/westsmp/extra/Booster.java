package it.westsmp.extra;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Soldi;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/** /booster: esperienza doppia per tutto il server, comprata con i soldi di gioco. */
final class Booster implements Listener {

    private final WestExtra plugin;
    private final Dati dati;
    private BossBar barra;

    Booster(WestExtra plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private long resta() {
        return Math.max(0, dati.yml().getLong("fine") - System.currentTimeMillis());
    }

    private long durata() {
        return Math.max(1, plugin.getConfig().getInt("booster.minuti", 30)) * 60_000L;
    }

    void comando(CommandSender sender, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("avvia") && sender.hasPermission("westextra.admin")) {
            int minuti = Cifre.intero(args[1], 0);
            if (minuti > 0 && minuti <= 1440 && allunga(minuti * 60_000L)) {
                plugin.annuncia("booster-avviato", WestExtra.val("giocatore", "Lo staff"),
                        WestExtra.val("tempo", Cifre.durata(resta())));
            } else {
                plugin.invia(sender, "booster-uso");
            }
            return;
        }
        double prezzo = plugin.getConfig().getDouble("booster.prezzo", 50000);
        if (args.length > 0 && args[0].equalsIgnoreCase("compra") && sender instanceof Player p) {
            long massimo = Math.max(1, plugin.getConfig().getInt("booster.minuti-massimi", 180)) * 60_000L;
            if (resta() + durata() > massimo) {
                plugin.invia(p, "booster-pieno");
            } else if (args.length < 2 || !args[1].equalsIgnoreCase("si")) {
                plugin.invia(p, "booster-conferma", WestExtra.val("prezzo", Cifre.soldi(prezzo)),
                        WestExtra.val("tempo", Cifre.durata(durata())));
            } else if (!Soldi.togli(p, prezzo)) {
                plugin.invia(p, "soldi-insufficienti");
            } else if (!allunga(durata())) {
                Soldi.aggiungi(p, prezzo);
                plugin.invia(p, "errore-salvataggio");
            } else {
                plugin.annuncia("booster-avviato", WestExtra.val("giocatore", p.getName()),
                        WestExtra.val("tempo", Cifre.durata(resta())));
                plugin.getServer().getOnlinePlayers().forEach(
                        a -> a.playSound(a.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 0.8f));
            }
            return;
        }
        plugin.invia(sender, resta() > 0 ? "booster-attivo" : "booster-spento",
                WestExtra.val("tempo", Cifre.durata(resta())), WestExtra.val("prezzo", Cifre.soldi(prezzo)));
    }

    private boolean allunga(long quanto) {
        long prima = dati.yml().getLong("fine");
        long totale = resta() + quanto;
        dati.yml().set("fine", System.currentTimeMillis() + totale);
        dati.yml().set("totale", totale);
        if (!dati.salva()) {
            dati.yml().set("fine", prima);
            return false;
        }
        aggiorna();
        return true;
    }

    /** Ogni secondo: la barra in alto si accorcia e sparisce alla fine. */
    void aggiorna() {
        long resta = resta();
        if (resta <= 0) {
            if (barra != null) {
                spegni();
                plugin.annuncia("booster-finito");
            }
            return;
        }
        float quanta = (float) Math.max(0, Math.min(1,
                (double) resta / Math.max(1, dati.yml().getLong("totale", resta))));
        var titolo = plugin.messaggio("booster-barra", WestExtra.val("tempo", Cifre.durata(resta)));
        if (barra == null) {
            barra = BossBar.bossBar(titolo, quanta, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        } else {
            barra.name(titolo);
            barra.progress(quanta);
        }
        plugin.getServer().getOnlinePlayers().forEach(p -> p.showBossBar(barra));
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        if (barra != null) {
            event.getPlayer().showBossBar(barra);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void esperienza(PlayerExpChangeEvent event) {
        // solo le sfere raccolte, e non quelle lasciate morendo: niente giochetti per moltiplicarle
        if (event.getSource() instanceof ExperienceOrb sfera
                && sfera.getSpawnReason() != ExperienceOrb.SpawnReason.PLAYER_DEATH
                && resta() > 0 && event.getAmount() > 0) {
            event.setAmount(event.getAmount() * 2);
        }
    }

    void spegni() {
        if (barra != null) {
            plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(barra));
            barra = null;
        }
    }
}
