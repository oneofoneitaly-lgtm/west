package it.westsmp.board;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Font;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Statistic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WestBoard extends WestPlugin implements Listener, TabExecutor {

    private final Map<UUID, Scoreboard> schede = new HashMap<>();
    private NamespacedKey chiaveNascosta;
    private BukkitTask aggiornamento;

    @Override
    protected void avvia() {
        chiaveNascosta = new NamespacedKey(this, "nascosta");
        getServer().getPluginManager().registerEvents(this, this);
        comando("sb", this);
        comando("westboard", new ComandoReload(this));
        programma();
    }

    @Override
    protected void ricarica() {
        getServer().getOnlinePlayers().forEach(this::rimuovi);
        programma();
    }

    @Override
    public void onDisable() {
        getServer().getOnlinePlayers().forEach(this::rimuovi);
    }

    private void programma() {
        if (aggiornamento != null) {
            aggiornamento.cancel();
        }
        long ogni = Math.max(5, getConfig().getInt("aggiorna-ogni-tick", 20));
        aggiornamento = getServer().getScheduler().runTaskTimer(this,
                () -> getServer().getOnlinePlayers().forEach(this::aggiorna), 10L, ogni);
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        getServer().getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) {
                aggiorna(p);
            }
        }, 5L);
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        schede.remove(event.getPlayer().getUniqueId());
    }

    private boolean nascosta(Player p) {
        return p.getPersistentDataContainer().has(chiaveNascosta, PersistentDataType.BYTE);
    }

    private void rimuovi(Player p) {
        if (schede.remove(p.getUniqueId()) != null) {
            p.setScoreboard(getServer().getScoreboardManager().getMainScoreboard());
        }
        p.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        p.playerListName(null);
    }

    private TagResolver[] segnaposto(Player p) {
        Component rango = rango(p);
        String soldi = getServer().getPluginManager().isPluginEnabled("Vault") ? Soldi.saldo(p) : null;
        Location l = p.getLocation();
        return new TagResolver[]{
                val("giocatore", p.getName()),
                Placeholder.component("rango", rango),
                val("online", getServer().getOnlinePlayers().stream().filter(p::canSee).count()),
                val("max", getServer().getMaxPlayers()),
                val("ping", p.getPing()),
                val("uccisioni", p.getStatistic(Statistic.PLAYER_KILLS)),
                val("morti", p.getStatistic(Statistic.DEATHS)),
                val("tempo", Formato.tempo(p.getStatistic(Statistic.PLAY_ONE_MINUTE))),
                val("soldi", soldi != null ? soldi : getConfig().getString("messaggi.nessun-soldo", "-")),
                val("x", l.getBlockX()),
                val("y", l.getBlockY()),
                val("z", l.getBlockZ())
        };
    }

    private Component rango(Player p) {
        if (getServer().getPluginManager().isPluginEnabled("LuckPerms")) {
            String prefisso = Ranghi.prefisso(p.getUniqueId());
            if (prefisso != null && !prefisso.isBlank()) {
                if (getConfig().getBoolean("piccole-maiuscole", true)) {
                    prefisso = Font.piccolo(prefisso);
                }
                return LegacyComponentSerializer.legacyAmpersand().deserialize(prefisso);
            }
        }
        return messaggio("nessun-rango").append(Component.space());
    }

    private void aggiorna(Player p) {
        TagResolver[] valori = segnaposto(p);

        if (getConfig().getBoolean("tablist.attiva", true)) {
            p.sendPlayerListHeaderAndFooter(
                    Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(),
                            righe("tablist.intestazione", valori)),
                    Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(),
                            righe("tablist.piede", valori)));
            p.playerListName(testo(getConfig().getString("tablist.formato-nome", "<rango><giocatore>"), valori));
        }

        if (!getConfig().getBoolean("scoreboard.attiva", true) || nascosta(p)) {
            if (schede.remove(p.getUniqueId()) != null) {
                p.setScoreboard(getServer().getScoreboardManager().getMainScoreboard());
            }
            return;
        }

        List<Component> righe = righe("scoreboard.righe", valori);
        int totale = Math.min(15, righe.size());
        Scoreboard scheda = schede.get(p.getUniqueId());
        if (scheda == null) {
            scheda = getServer().getScoreboardManager().getNewScoreboard();
            Objective nuovo = scheda.registerNewObjective("west", Criteria.DUMMY,
                    testo(getConfig().getString("scoreboard.titolo", "WestSMP")));
            nuovo.setDisplaySlot(DisplaySlot.SIDEBAR);
            nuovo.numberFormat(NumberFormat.blank());
            schede.put(p.getUniqueId(), scheda);
        }
        Objective obiettivo = scheda.getObjective("west");
        if (obiettivo == null) {
            return;
        }
        for (int i = 0; i < totale; i++) {
            Score punteggio = obiettivo.getScore("riga" + i);
            punteggio.setScore(totale - i);
            punteggio.customName(righe.get(i));
        }
        if (p.getScoreboard() != scheda) {
            p.setScoreboard(scheda);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            invia(sender, "solo-giocatori");
            return true;
        }
        if (nascosta(p)) {
            p.getPersistentDataContainer().remove(chiaveNascosta);
            invia(p, "attivata");
        } else {
            p.getPersistentDataContainer().set(chiaveNascosta, PersistentDataType.BYTE, (byte) 1);
            invia(p, "disattivata");
        }
        aggiorna(p);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
