package it.westsmp.carriera;

import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import it.westsmp.common.Font;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Obiettivi che sbloccano titoli da mostrare in chat. */
final class Titoli implements Listener {

    private final WestCarriera plugin;
    private final Dati dati;
    private final Abilita abilita;
    /** letto dalla chat, che gira fuori dal thread principale */
    private final Map<UUID, String> mostrati = new ConcurrentHashMap<>();

    Titoli(WestCarriera plugin, Dati dati, Abilita abilita) {
        this.plugin = plugin;
        this.dati = dati;
        this.abilita = abilita;
        plugin.getServer().getOnlinePlayers().forEach(this::aggiorna);
    }

    private ConfigurationSection elenco() {
        return plugin.getConfig().getConfigurationSection("titoli");
    }

    private long valore(Player p, String tipo) {
        if (tipo.startsWith("contatore:")) {
            return Contatori.leggi(p, tipo.substring("contatore:".length()));
        }
        if (tipo.startsWith("abilita:")) {
            return abilita.livello(p, tipo.substring("abilita:".length()));
        }
        return switch (tipo) {
            case "uccisioni" -> p.getStatistic(Statistic.PLAYER_KILLS);
            case "mostri" -> p.getStatistic(Statistic.MOB_KILLS);
            case "pesci" -> p.getStatistic(Statistic.FISH_CAUGHT);
            case "ore" -> p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 72_000L;
            case "soldi" -> (long) Soldi.saldo(p);
            default -> 0;
        };
    }

    private List<String> sbloccati(UUID id) {
        return new ArrayList<>(dati.yml().getStringList(id + ".sbloccati"));
    }

    void controlla() {
        ConfigurationSection titoli = elenco();
        if (titoli == null) {
            return;
        }
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            List<String> miei = sbloccati(p.getUniqueId());
            boolean nuovi = false;
            for (String id : titoli.getKeys(false)) {
                long serve = titoli.getLong(id + ".serve");
                if (miei.contains(id) || serve <= 0 || valore(p, titoli.getString(id + ".tipo", "")) < serve) {
                    continue;
                }
                miei.add(id);
                nuovi = true;
                // prima si salva, poi si paga
                dati.yml().set(p.getUniqueId() + ".sbloccati", miei);
                dati.salva();
                Soldi.aggiungi(p, titoli.getDouble(id + ".soldi"));
                plugin.annuncia("titolo-sbloccato", WestCarriera.val("giocatore", p.getName()),
                        WestCarriera.val("titolo", titoli.getString(id + ".nome", id)));
            }
            if (nuovi) {
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
            }
        }
    }

    /** Ricorda la scritta da mettere davanti al nome in chat. */
    private void aggiorna(Player p) {
        String id = dati.yml().getString(p.getUniqueId() + ".scelto");
        ConfigurationSection titoli = elenco();
        if (id == null || titoli == null || !titoli.contains(id + ".nome")) {
            mostrati.remove(p.getUniqueId());
            return;
        }
        String nome = titoli.getString(id + ".nome", id);
        if (plugin.getConfig().getBoolean("piccole-maiuscole", true)) {
            nome = Font.piccolo(nome);
        }
        String colore = titoli.getString(id + ".colore", "6");
        mostrati.put(p.getUniqueId(), "§8[§" + colore.charAt(0) + nome.replace("%", "%%") + "§8] §r");
    }

    void ricarica() {
        plugin.getServer().getOnlinePlayers().forEach(this::aggiorna);
    }

    // MONITOR come WestClan: il plugin di formattazione della chat ha già finito
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent event) {
        String titolo = mostrati.get(event.getPlayer().getUniqueId());
        if (titolo != null) {
            event.setFormat(titolo + event.getFormat());
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        aggiorna(event.getPlayer());
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        mostrati.remove(event.getPlayer().getUniqueId());
    }

    void apri(Player p, int pagina) {
        ConfigurationSection titoli = elenco();
        if (titoli == null) {
            return;
        }
        List<String> tutti = new ArrayList<>(titoli.getKeys(false));
        int pagine = Math.max(1, (tutti.size() + 44) / 45);
        int mostra = Math.max(0, Math.min(pagina, pagine - 1));
        Gui gui = new Gui(6, plugin.testo("<gold><bold>Titoli"));
        List<String> miei = sbloccati(p.getUniqueId());
        String scelto = dati.yml().getString(p.getUniqueId() + ".scelto");
        for (int i = 0; i < 45 && mostra * 45 + i < tutti.size(); i++) {
            String id = tutti.get(mostra * 45 + i);
            boolean mio = miei.contains(id);
            long serve = titoli.getLong(id + ".serve");
            long ho = Math.min(serve, valore(p, titoli.getString(id + ".tipo", "")));
            Material icona = id.equals(scelto) ? Material.EMERALD : mio ? Material.NAME_TAG : Material.GRAY_DYE;
            String stato = id.equals(scelto) ? "<green>In uso" : mio ? "<yellow>▸ Clicca per usarlo"
                    : "<red>Progresso: <white>" + ho + "<gray>/<white>" + serve;
            gui.metti(i, Oggetti.crea(plugin, icona,
                    (mio ? "<gold>" : "<gray>") + titoli.getString(id + ".nome", id),
                    "<gray>" + titoli.getString(id + ".descrizione", ""),
                    "<gray>Premio: <gold>" + Cifre.soldi(titoli.getDouble(id + ".soldi")), " ", stato),
                    clic -> {
                        if (sbloccati(clic.giocatore().getUniqueId()).contains(id)) {
                            scegli(clic.giocatore(), id);
                            apri(clic.giocatore(), mostra);
                        }
                    });
        }
        gui.metti(49, Oggetti.crea(plugin, Material.BARRIER, "<red>Nessun titolo",
                "<gray>Togli il titolo dalla chat"), clic -> {
            scegli(clic.giocatore(), null);
            apri(clic.giocatore(), mostra);
        });
        if (mostra > 0) {
            gui.metti(45, Oggetti.crea(plugin, Material.ARROW, "<yellow>Pagina precedente"),
                    clic -> apri(clic.giocatore(), mostra - 1));
        }
        if (mostra < pagine - 1) {
            gui.metti(53, Oggetti.crea(plugin, Material.ARROW, "<yellow>Pagina successiva"),
                    clic -> apri(clic.giocatore(), mostra + 1));
        }
        gui.apri(p);
    }

    private void scegli(Player p, String id) {
        dati.yml().set(p.getUniqueId() + ".scelto", id);
        dati.salva();
        aggiorna(p);
        plugin.invia(p, id == null ? "titolo-tolto" : "titolo-scelto", WestCarriera.val("titolo",
                id == null ? "" : plugin.getConfig().getString("titoli." + id + ".nome", id)));
    }
}
