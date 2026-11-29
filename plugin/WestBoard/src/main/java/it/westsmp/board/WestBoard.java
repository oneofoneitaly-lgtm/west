package it.westsmp.board;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Font;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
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
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WestBoard extends WestPlugin implements Listener, TabExecutor {

    private final Map<UUID, Scoreboard> schede = new HashMap<>();
    private NamespacedKey chiaveNascosta;
    private BukkitTask aggiornamento;
    /** La riga sotto il nome di ogni giocatore, calcolata una volta per giro e usata da tutte le schede. */
    private final Map<UUID, Component> sottoNome = new HashMap<>();
    /** staff -> colore del nome; letto anche dal thread della chat */
    private final Map<UUID, ColoriStaff.Staff> staff = new ConcurrentHashMap<>();
    /** segno per WestCosmetici: il colore dello staff vince su quello scelto */
    private static final String SEGNO_STAFF = "westsmp_staffcolore";

    @Override
    protected void avvia() {
        aggiornaTesti();
        chiaveNascosta = new NamespacedKey(this, "nascosta");
        getServer().getPluginManager().registerEvents(this, this);
        comando("sb", this);
        comando("westboard", new ComandoReload(this));
        programma();
    }

    @Override
    protected void ricarica() {
        aggiornaTesti();
        getServer().getOnlinePlayers().forEach(this::rimuovi);
        programma();
    }

    /**
     * Aggiorna le scritte rimaste dalle versioni precedenti, senza toccare il resto del
     * config: "Rank" al posto di "Rango" e niente logo nella lobby.
     */
    private void aggiornaTesti() {
        boolean cambiato = false;
        for (String chiave : new String[]{"scoreboard.righe", "lobby.scoreboard.righe"}) {
            if (getConfig().isSet(chiave)) {
                List<String> prima = getConfig().getStringList(chiave);
                List<String> dopo = Aggiorna.righe(prima, chiave.startsWith("lobby."));
                if (!dopo.equals(prima)) {
                    getConfig().set(chiave, dopo);
                    cambiato = true;
                }
            }
        }
        if (getConfig().isSet("lobby.scoreboard.titolo")
                && Aggiorna.LOGO_PICCOLO.equals(getConfig().getString("lobby.scoreboard.titolo"))) {
            getConfig().set("lobby.scoreboard.titolo", null);
            cambiato = true;
        }
        if (getConfig().isSet("lobby.tablist.intestazione")
                && getConfig().getStringList("lobby.tablist.intestazione").contains(Aggiorna.LOGO)) {
            // torna quella del plugin, senza logo
            getConfig().set("lobby.tablist.intestazione", null);
            cambiato = true;
        }
        if (cambiato) {
            saveConfig();
        }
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
        aggiornamento = getServer().getScheduler().runTaskTimer(this, () -> {
            sottoNome.clear();
            // prima i colori di tutti: le schede di ognuno li usano per gli altri
            getServer().getOnlinePlayers().forEach(this::aggiornaStaff);
            getServer().getOnlinePlayers().forEach(this::aggiorna);
        }, 10L, ogni);
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        getServer().getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) {
                aggiornaStaff(p);
                aggiorna(p);
            }
        }, 5L);
    }

    /** Passando tra lobby e SMP la scheda e la tab cambiano subito. */
    @EventHandler
    public void cambiaMondo(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        getServer().getScheduler().runTask(this, () -> {
            if (p.isOnline()) {
                sottoNome.clear();
                aggiorna(p);
                getServer().getOnlinePlayers().forEach(this::elencoTab);
            }
        });
    }

    /** La lobby d'ingresso di WestHub. */
    private static boolean inLobby(Player p) {
        return p.getWorld().hasMetadata("westsmp_hub");
    }

    /** "lobby." davanti alle impostazioni di scheda e tab, per chi è nella lobby. */
    private static String zona(Player p) {
        return inLobby(p) ? "lobby." : "";
    }

    /** Nella tab si vede solo chi è nella stessa zona: lobby da una parte, SMP dall'altra. */
    private void elencoTab(Player chiGuarda) {
        boolean separata = getConfig().getBoolean("tablist.attiva", true)
                && getConfig().getBoolean("lobby.tab-separata", true);
        for (Player altro : getServer().getOnlinePlayers()) {
            // chi è nascosto (vanish) non si tocca
            if (altro.equals(chiGuarda) || !chiGuarda.canSee(altro)) {
                continue;
            }
            boolean mostra = !separata || inLobby(chiGuarda) == inLobby(altro);
            if (mostra != chiGuarda.isListed(altro)) {
                if (mostra) {
                    chiGuarda.listPlayer(altro);
                } else {
                    chiGuarda.unlistPlayer(altro);
                }
            }
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        schede.remove(event.getPlayer().getUniqueId());
        sottoNome.remove(event.getPlayer().getUniqueId());
        togliStaff(event.getPlayer());
        for (Scoreboard scheda : schede.values()) {
            Objective sotto = scheda.getObjective("west_sotto");
            if (sotto != null) {
                sotto.getScore(event.getPlayer().getName()).resetScore();
            }
            Team squadra = scheda.getEntryTeam(event.getPlayer().getName());
            if (squadra != null) {
                squadra.unregister();
            }
        }
    }

    private boolean nascosta(Player p) {
        return p.getPersistentDataContainer().has(chiaveNascosta, PersistentDataType.BYTE);
    }

    private void rimuovi(Player p) {
        togliStaff(p);
        if (schede.remove(p.getUniqueId()) != null) {
            p.setScoreboard(getServer().getScoreboardManager().getMainScoreboard());
        }
        p.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        p.playerListName(null);
        for (Player altro : getServer().getOnlinePlayers()) {
            if (!altro.equals(p) && p.canSee(altro) && !p.isListed(altro)) {
                p.listPlayer(altro);
            }
        }
    }

    private TagResolver[] segnaposto(Player p) {
        Component rango = rango(p);
        String soldi = getServer().getPluginManager().isPluginEnabled("Vault") ? Soldi.saldo(p) : null;
        Location l = p.getLocation();
        return new TagResolver[]{
                val("giocatore", p.getName()),
                Placeholder.component("rango", rango),
                val("online", getServer().getOnlinePlayers().stream().filter(p::canSee).count()),
                val("lobby", getServer().getOnlinePlayers().stream().filter(p::canSee)
                        .filter(WestBoard::inLobby).count()),
                val("smp", getServer().getOnlinePlayers().stream().filter(p::canSee)
                        .filter(o -> !inLobby(o)).count()),
                val("versione", getServer().getMinecraftVersion()),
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

    /** Colore del nome scelto nei cosmetici (WestCosmetici), oppure null. */
    private static NamedTextColor colore(Player p) {
        String nome = metadato(p, "westsmp_colore");
        return nome == null ? null : NamedTextColor.NAMES.value(nome);
    }

    /** Ricorda se chi gioca ha una taghetta dello staff, e di che colore va il suo nome. */
    private void aggiornaStaff(Player p) {
        ColoriStaff.Staff trovato = null;
        if (getConfig().getBoolean("colori-staff.attivi", true)
                && getServer().getPluginManager().isPluginEnabled("LuckPerms")) {
            trovato = ColoriStaff.daPrefisso(Ranghi.prefisso(p.getUniqueId()));
        }
        if (trovato == null) {
            togliStaff(p);
            return;
        }
        String base = "colori-staff." + trovato.gruppo() + ".";
        String nome = getConfig().getString(base + "nome", trovato.nome());
        String testa = getConfig().getString(base + "testa", trovato.testa());
        staff.put(p.getUniqueId(), new ColoriStaff.Staff(trovato.gruppo(), trovato.simbolo(),
                ColoriStaff.esadecimale(nome) ? nome : trovato.nome(),
                NamedTextColor.NAMES.value(testa) != null ? testa : trovato.testa()));
        if (!p.hasMetadata(SEGNO_STAFF)) {
            p.setMetadata(SEGNO_STAFF, new FixedMetadataValue(this, true));
        }
    }

    private void togliStaff(Player p) {
        staff.remove(p.getUniqueId());
        p.removeMetadata(SEGNO_STAFF, this);
    }

    /** Colora il nome dello staff nel formato preparato da LPC. */
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent event) {
        ColoriStaff.Staff s = staff.get(event.getPlayer().getUniqueId());
        if (s != null) {
            event.setFormat(ColoriStaff.colora(event.getFormat(), event.getPlayer().getName(), s.nome()));
        }
    }

    /** Tag del clan (WestClan), da mettere dopo il nome. */
    private static Component clan(Player p) {
        String tag = metadato(p, "westsmp_clan");
        return tag == null || inLobby(p) ? Component.empty()
                : Component.text(" [" + tag + "]", NamedTextColor.GRAY);
    }

    private static String metadato(Player p, String chiave) {
        return p.hasMetadata(chiave) ? p.getMetadata(chiave).get(0).asString() : null;
    }

    private Component nomeInTab(Player p, TagResolver[] valori) {
        ColoriStaff.Staff suo = staff.get(p.getUniqueId());
        TextColor colore = suo != null ? TextColor.fromHexString(suo.nome()) : colore(p);
        TagResolver[] suoi = valori.clone();
        if (colore != null) {
            // <giocatore> è il primo segnaposto
            suoi[0] = Placeholder.component("giocatore", Component.text(p.getName(), colore));
        }
        return testo(getConfig().getString("tablist.formato-nome", "<rango><giocatore>"), suoi)
                .append(clan(p));
    }

    private void aggiorna(Player p) {
        TagResolver[] valori = segnaposto(p);

        if (getConfig().getBoolean("tablist.attiva", true)) {
            p.sendPlayerListHeaderAndFooter(
                    Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(),
                            righe(zona(p) + "tablist.intestazione", valori)),
                    Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(),
                            righe(zona(p) + "tablist.piede", valori)));
            p.playerListName(nomeInTab(p, valori));
        }
        elencoTab(p);

        // Ogni giocatore ha la sua scheda: serve anche per le taghette sopra la testa
        Scoreboard scheda = schede.get(p.getUniqueId());
        if (scheda == null) {
            scheda = getServer().getScoreboardManager().getNewScoreboard();
            schede.put(p.getUniqueId(), scheda);
        }
        if (p.getScoreboard() != scheda) {
            p.setScoreboard(scheda);
        }
        aggiornaTaghette(p, scheda);
        aggiornaSotto(p, scheda);

        Objective obiettivo = scheda.getObjective("west");
        if (!getConfig().getBoolean("scoreboard.attiva", true) || nascosta(p)) {
            if (obiettivo != null) {
                obiettivo.unregister();
            }
            return;
        }
        Component titolo = testo(getConfig().getString(zona(p) + "scoreboard.titolo"), valori);
        if (obiettivo == null) {
            obiettivo = scheda.registerNewObjective("west", Criteria.DUMMY, titolo);
            obiettivo.setDisplaySlot(DisplaySlot.SIDEBAR);
            obiettivo.numberFormat(NumberFormat.blank());
        } else if (!titolo.equals(obiettivo.displayName())) {
            obiettivo.displayName(titolo);
        }
        List<Component> righe = righe(zona(p) + "scoreboard.righe", valori);
        int totale = Math.min(15, righe.size());
        for (int i = 0; i < totale; i++) {
            Score punteggio = obiettivo.getScore("riga" + i);
            punteggio.setScore(totale - i);
            punteggio.customName(righe.get(i));
        }
        // le righe in più della scheda di prima (quella dell'SMP è più lunga della lobby)
        for (int i = totale; i < 15; i++) {
            Score avanzo = obiettivo.getScore("riga" + i);
            if (avanzo.isScoreSet()) {
                avanzo.resetScore();
            }
        }
    }

    /** Le statistiche sotto il nome: le pagine del config si alternano ogni pochi secondi. */
    private void aggiornaSotto(Player chiGuarda, Scoreboard scheda) {
        Objective sotto = scheda.getObjective("west_sotto");
        List<String> pagine = getConfig().getStringList("sotto-il-nome.pagine");
        // le statistiche sono dell'SMP: in lobby di norma resta solo la targhetta
        if (!getConfig().getBoolean("sotto-il-nome.attiva", true) || pagine.isEmpty()
                || inLobby(chiGuarda) && !getConfig().getBoolean("lobby.sotto-il-nome", false)) {
            if (sotto != null) {
                sotto.unregister();
            }
            return;
        }
        if (sotto == null) {
            sotto = scheda.registerNewObjective("west_sotto", Criteria.DUMMY, Component.empty());
            sotto.setDisplaySlot(DisplaySlot.BELOW_NAME);
        }
        long durata = Math.max(1, getConfig().getInt("sotto-il-nome.secondi", 7)) * 1000L;
        // l'orologio è uno solo: tutti cambiano pagina nello stesso momento
        String pagina = pagine.get((int) (System.currentTimeMillis() / durata % pagine.size()));
        for (Player altro : getServer().getOnlinePlayers()) {
            Component riga = sottoNome.computeIfAbsent(altro.getUniqueId(), id -> rigaSotto(altro, pagina));
            Score punteggio = sotto.getScore(altro.getName());
            punteggio.setScore(0);
            punteggio.numberFormat(NumberFormat.fixed(riga));
        }
    }

    private Component rigaSotto(Player p, String pagina) {
        // sotto il nome serve la cifra corta (6M$): la sidebar usa quella estesa
        String soldi = it.westsmp.common.Soldi.disponibile()
                ? Formato.corto(it.westsmp.common.Soldi.saldo(p)) + "$"
                : getConfig().getString("messaggi.nessun-soldo", "-");
        String clan = metadato(p, "westsmp_clan");
        return scritta(pagina,
                val("vita", Formato.vita(p.getHealth())),
                val("soldi", soldi),
                val("ore", Formato.ore(p.getStatistic(Statistic.PLAY_ONE_MINUTE))),
                val("uccisioni", Formato.corto(p.getStatistic(Statistic.PLAYER_KILLS))),
                val("morti", Formato.corto(p.getStatistic(Statistic.DEATHS))),
                val("clan", clan != null ? "[" + clan + "]" : getConfig().getString("sotto-il-nome.nessun-clan", "[N/A]")));
    }

    /** Una squadra per giocatore: il nome della squadra decide l'ordine nella tab. */
    private void aggiornaTaghette(Player chiGuarda, Scoreboard scheda) {
        if (!getConfig().getBoolean("taghette-sopra-la-testa", true)) {
            return;
        }
        boolean luckPerms = getServer().getPluginManager().isPluginEnabled("LuckPerms");
        for (Player altro : getServer().getOnlinePlayers()) {
            int peso = luckPerms ? Ranghi.peso(altro.getUniqueId()) : 0;
            String nomeSquadra = Formato.squadra(peso, altro.getName());
            Team squadra = scheda.getEntryTeam(altro.getName());
            if (squadra != null && !squadra.getName().equals(nomeSquadra)) {
                squadra.unregister();
                squadra = null;
            }
            if (squadra == null) {
                squadra = scheda.getTeam(nomeSquadra);
                if (squadra == null) {
                    squadra = scheda.registerNewTeam(nomeSquadra);
                }
                squadra.addEntry(altro.getName());
            }
            Component taghetta = rango(altro);
            if (!taghetta.equals(squadra.prefix())) {
                squadra.prefix(taghetta);
            }
            // in lobby i clan non si vedono
            Component tagClan = inLobby(chiGuarda) ? Component.empty() : clan(altro);
            if (!tagClan.equals(squadra.suffix())) {
                squadra.suffix(tagClan);
            }
            ColoriStaff.Staff suo = staff.get(altro.getUniqueId());
            NamedTextColor colore = suo != null ? NamedTextColor.NAMES.value(suo.testa()) : colore(altro);
            if (!Objects.equals(colore, squadra.hasColor() ? squadra.color() : null)) {
                squadra.color(colore);
            }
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
