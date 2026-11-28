package it.westsmp.carriera;

import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;

import java.util.regex.Pattern;

/** Premi per i voti (con NuVotifier) e vote party. */
final class Voti implements Listener {

    private static final Pattern NOME = Pattern.compile("[A-Za-z0-9_.]{3,17}");

    private final WestCarriera plugin;
    private final Dati dati;

    Voti(WestCarriera plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
        collega();
    }

    /** Si aggancia a NuVotifier, se c'è, senza avere la sua libreria. */
    private void collega() {
        // NuVotifier si chiama "Votifier"; alcune sue versioni aggiornate hanno un altro nome
        Plugin votifier = null;
        for (String nome : new String[]{"Votifier", "NuVotifier", "azuvotifier"}) {
            if (votifier == null) {
                votifier = plugin.getServer().getPluginManager().getPlugin(nome);
            }
        }
        if (votifier == null) {
            plugin.getLogger().info("NuVotifier non trovato: i voti arrivano solo con /votoricevuto");
            return;
        }
        try {
            Class<? extends Event> tipo = Class.forName("com.vexsoftware.votifier.model.VotifierEvent", true,
                    votifier.getClass().getClassLoader()).asSubclass(Event.class);
            plugin.getServer().getPluginManager().registerEvent(tipo, this, EventPriority.NORMAL,
                    (ascoltatore, evento) -> {
                        if (!tipo.isInstance(evento)) {
                            return;
                        }
                        try {
                            Object voto = tipo.getMethod("getVote").invoke(evento);
                            String nome = (String) voto.getClass().getMethod("getUsername").invoke(voto);
                            String sito = (String) voto.getClass().getMethod("getServiceName").invoke(voto);
                            plugin.getServer().getScheduler().runTask(plugin, () -> ricevi(nome, sito));
                        } catch (ReflectiveOperationException e) {
                            plugin.getLogger().warning("Voto non letto: " + e);
                        }
                    }, plugin);
            plugin.getLogger().info("Collegato a NuVotifier");
        } catch (ClassNotFoundException e) {
            plugin.getLogger().warning("NuVotifier presente ma non riconosciuto: " + e.getMessage());
        }
    }

    /** Un voto arrivato da un sito. Chi non è mai entrato nel server non conta. */
    boolean ricevi(String nome, String sito) {
        if (nome == null || !NOME.matcher(nome).matches()) {
            return false;
        }
        Player online = plugin.getServer().getPlayerExact(nome);
        OfflinePlayer chi = online != null ? online : plugin.getServer().getOfflinePlayerIfCached(nome);
        if (chi == null) {
            plugin.getLogger().info("Voto ignorato: " + nome + " non è mai entrato");
            return false;
        }
        String sitoPulito = sito == null ? "?" : sito.length() > 32 ? sito.substring(0, 32) : sito;
        int soglia = Math.max(1, plugin.getConfig().getInt("voti.festa.voti", 20));
        int conta = dati.yml().getInt("festa") + 1;
        boolean festa = conta >= soglia;
        dati.yml().set("festa", festa ? 0 : conta);
        if (online == null) {
            String chiave = "attesa." + chi.getUniqueId();
            dati.yml().set(chiave, Math.min(30, dati.yml().getInt(chiave) + 1));
        }
        dati.salva();
        plugin.annuncia("voto-annuncio", WestCarriera.val("giocatore", nome),
                WestCarriera.val("sito", sitoPulito));
        if (online != null) {
            premia(online, 1);
        }
        if (festa) {
            plugin.annuncia("voto-festa");
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                plugin.premia("voti.festa.premio", p);
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }
        return true;
    }

    private void premia(Player p, int quanti) {
        for (int i = 0; i < quanti; i++) {
            plugin.premia("voti.premio", p);
            Contatori.aggiungi(p, "voti", 1);
        }
        p.saveData();
        plugin.invia(p, "voto-grazie", WestCarriera.val("quanti", quanti));
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        // con calma, quando il giocatore è davvero dentro
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            String chiave = "attesa." + p.getUniqueId();
            int quanti = dati.yml().getInt(chiave);
            if (quanti <= 0 || !p.isOnline()) {
                return;
            }
            dati.yml().set(chiave, null);
            if (dati.salva()) {
                premia(p, quanti);
            }
        }, 100L);
    }

    void comando(CommandSender sender) {
        plugin.invia(sender, "voto-titolo");
        for (Component riga : plugin.righe("voti.siti")) {
            sender.sendMessage(riga);
        }
        int soglia = Math.max(1, plugin.getConfig().getInt("voti.festa.voti", 20));
        plugin.invia(sender, "voto-progresso", WestCarriera.val("voti", dati.yml().getInt("festa")),
                WestCarriera.val("soglia", soglia));
    }
}
