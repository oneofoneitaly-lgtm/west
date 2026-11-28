package it.westsmp.frontiera;

import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** La gara di pesca: vince il pesce più lungo. */
final class Pesca implements Listener {

    private record Preda(String giocatore, int taglia, long quando) {
    }

    private final WestFrontiera plugin;
    private final Map<UUID, Preda> migliori = new HashMap<>();
    private BossBar barra;
    private int manca;
    private int durata;
    private long prossima;

    Pesca(WestFrontiera plugin) {
        this.plugin = plugin;
        programma();
    }

    private void programma() {
        prossima = System.currentTimeMillis()
                + Math.max(15, plugin.getConfig().getInt("pesca.ogni-minuti", 120)) * 60_000L;
    }

    void tic() {
        if (barra == null) {
            if (System.currentTimeMillis() >= prossima) {
                if (plugin.getServer().getOnlinePlayers().size()
                        >= plugin.getConfig().getInt("pesca.minimo-giocatori", 2)) {
                    inizia();
                } else {
                    programma();
                }
            }
            return;
        }
        if (--manca <= 0) {
            fine();
            return;
        }
        barra.progress(Math.max(0f, Math.min(1f, (float) manca / durata)));
        barra.name(titolo());
    }

    private net.kyori.adventure.text.Component titolo() {
        Preda prima = classifica().stream().findFirst().orElse(null);
        return plugin.messaggio(prima == null ? "pesca-barra-vuota" : "pesca-barra",
                WestFrontiera.val("tempo", String.format(Locale.ROOT, "%d:%02d", manca / 60, manca % 60)),
                WestFrontiera.val("giocatore", prima == null ? "" : prima.giocatore()),
                WestFrontiera.val("taglia", prima == null ? 0 : prima.taglia()));
    }

    private void inizia() {
        migliori.clear();
        durata = Math.max(1, plugin.getConfig().getInt("pesca.durata-minuti", 5)) * 60;
        manca = durata;
        barra = BossBar.bossBar(titolo(), 1f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        plugin.getServer().getOnlinePlayers().forEach(p -> p.showBossBar(barra));
        plugin.annuncia("pesca-inizio", WestFrontiera.val("minuti", durata / 60));
    }

    /** A parità di lunghezza vince chi ha pescato prima. */
    private List<Preda> classifica() {
        List<Preda> lista = new ArrayList<>(migliori.values());
        lista.sort((a, b) -> a.taglia() != b.taglia() ? Integer.compare(b.taglia(), a.taglia())
                : Long.compare(a.quando(), b.quando()));
        return lista;
    }

    private void togliBarra() {
        if (barra != null) {
            plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(barra));
            barra = null;
        }
    }

    private void fine() {
        togliBarra();
        programma();
        List<Preda> lista = classifica();
        if (lista.isEmpty()) {
            plugin.annuncia("pesca-nessuno");
            return;
        }
        plugin.annuncia("pesca-fine");
        boolean vera = lista.size() >= 2;
        for (int i = 0; i < lista.size() && i < 3; i++) {
            Preda preda = lista.get(i);
            plugin.annuncia("pesca-posto", WestFrontiera.val("posto", i + 1),
                    WestFrontiera.val("giocatore", preda.giocatore()), WestFrontiera.val("taglia", preda.taglia()));
        }
        for (Map.Entry<UUID, Preda> voce : migliori.entrySet()) {
            Player p = plugin.getServer().getPlayer(voce.getKey());
            if (p == null) {
                continue;
            }
            int posto = lista.indexOf(voce.getValue()) + 1;
            // senza avversari c'è solo il premio di partecipazione
            if (vera && posto <= 3) {
                plugin.premia("pesca.premi." + posto, p);
                if (posto == 1) {
                    Contatori.aggiungi(p, "pesca", 1);
                }
            } else {
                plugin.premia("pesca.premi.partecipazione", p);
            }
        }
        migliori.clear();
    }

    void ferma() {
        togliBarra();
        migliori.clear();
    }

    void comando(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!azione.isEmpty() && sender.hasPermission("westfrontiera.admin")) {
            if (azione.equals("avvia") && barra == null) {
                inizia();
            } else if (azione.equals("ferma") && barra != null) {
                ferma();
                programma();
                plugin.annuncia("pesca-annullata");
            } else {
                plugin.invia(sender, "uso-pesca");
            }
        } else if (barra == null) {
            plugin.invia(sender, "pesca-prossima",
                    WestFrontiera.val("tempo", Cifre.durata(Math.max(60_000L, prossima - System.currentTimeMillis()))));
        } else {
            sender.sendMessage(titolo());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pescato(PlayerFishEvent event) {
        if (barra == null || event.getState() != PlayerFishEvent.State.CAUGHT_FISH
                || !(event.getCaught() instanceof Item preso)) {
            return;
        }
        String tipo = preso.getItemStack().getType().name();
        if (!tipo.equals("COD") && !tipo.equals("SALMON") && !tipo.equals("TROPICAL_FISH")
                && !tipo.equals("PUFFERFISH")) {
            return;
        }
        Player p = event.getPlayer();
        int taglia = Calcoli.taglia(tipo, ThreadLocalRandom.current().nextDouble());
        Preda prima = migliori.get(p.getUniqueId());
        plugin.invia(p, "pesca-preso", WestFrontiera.val("taglia", taglia));
        if (prima != null && prima.taglia() >= taglia) {
            return;
        }
        Preda testa = classifica().stream().findFirst().orElse(null);
        migliori.put(p.getUniqueId(), new Preda(p.getName(), taglia, System.currentTimeMillis()));
        if (testa == null || taglia > testa.taglia()) {
            plugin.annuncia("pesca-nuovo-primo", WestFrontiera.val("giocatore", p.getName()),
                    WestFrontiera.val("taglia", taglia));
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        if (barra != null) {
            event.getPlayer().showBossBar(barra);
        }
    }
}
