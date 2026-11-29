package it.westsmp.staff;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.io.File;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Avvisi, espulsioni, muti, ban e il loro storico. */
@SuppressWarnings("deprecation")
final class Punizioni implements Listener {

    private static final Set<String> COMANDI_MUTI = Set.of("msg", "tell", "w", "m", "t", "whisper", "pm",
            "emsg", "r", "reply", "er", "me", "action", "mail", "email", "helpop", "amsg", "cc", "say", "mostra");

    private final WestStaff plugin;
    private final Dati dati;
    /** giocatore -> fine del muto; letto anche dal thread della chat */
    private final Map<UUID, Long> muti = new ConcurrentHashMap<>();

    Punizioni(WestStaff plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "punizioni.yml"));
        var s = dati.yml().getConfigurationSection("muti");
        if (s != null) {
            s.getKeys(false).forEach(id -> muti.put(UUID.fromString(id), s.getLong(id)));
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::scadenze, 20L, 100L);
    }

    private void scadenze() {
        long adesso = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> voce : muti.entrySet()) {
            if (voce.getValue() <= adesso) {
                togliMuto(voce.getKey());
                Player p = plugin.getServer().getPlayer(voce.getKey());
                if (p != null) {
                    plugin.invia(p, "muto-finito");
                }
            }
        }
    }

    private void togliMuto(UUID id) {
        muti.remove(id);
        dati.yml().set("muti." + id, null);
        dati.salva();
        Player p = plugin.getServer().getPlayer(id);
        if (p != null) {
            p.removeMetadata("westsmp_muto", plugin);
        }
    }

    /** Livello staff: per chi è offline vale l'ultimo visto. */
    private int livello(OfflinePlayer o) {
        Player p = o.getPlayer();
        return p != null ? WestStaff.livello(p) : dati.yml().getInt("livelli." + o.getUniqueId());
    }

    private OfflinePlayer trova(CommandSender sender, String nome) {
        OfflinePlayer o = plugin.getServer().getPlayerExact(nome);
        if (o == null) {
            o = plugin.getServer().getOfflinePlayerIfCached(nome);
        }
        if (o == null) {
            plugin.invia(sender, "giocatore-non-trovato");
        }
        return o;
    }

    private boolean puoPunire(CommandSender sender, OfflinePlayer bersaglio, Tipo tipo) {
        if (!sender.hasPermission("weststaff.punisci." + tipo.famiglia)) {
            plugin.invia(sender, "senza-permesso");
            return false;
        }
        if (sender instanceof Player p) {
            Player online = bersaglio.getPlayer();
            if (p.getUniqueId().equals(bersaglio.getUniqueId())
                    || (online != null && online.hasPermission("weststaff.immune"))
                    || !Tipo.livelloSufficiente(WestStaff.livello(p), livello(bersaglio))) {
                plugin.invia(sender, "non-puoi-punire");
                return false;
            }
        }
        return true;
    }

    void menu(Player p, String[] args) {
        if (args.length == 0) {
            plugin.invia(p, "uso-punisci");
            return;
        }
        OfflinePlayer bersaglio = trova(p, args[0]);
        if (bersaglio == null) {
            return;
        }
        String motivo = args.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length))
                : "Violazione delle regole";
        String nome = bersaglio.getName() == null ? args[0] : bersaglio.getName();
        Gui gui = new Gui(3, plugin.testo("<red><bold>Punisci <nome>", WestStaff.val("nome", nome)));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(plugin));
        }
        gui.metti(4, Oggetti.crea(plugin, Material.BOOK, "<yellow><bold>" + nome,
                "<gray>Punizioni passate: <white>" + storicoDi(bersaglio.getUniqueId()).size()));
        int[] posti = {10, 11, 12, 13, 14, 15, 16, 22};
        Tipo[] tipi = Tipo.values();
        for (int i = 0; i < tipi.length; i++) {
            Tipo tipo = tipi[i];
            if (!p.hasPermission("weststaff.punisci." + tipo.famiglia)) {
                continue;
            }
            gui.metti(posti[i], Oggetti.crea(plugin, tipo.icona, "<red><bold>" + tipo.nome,
                    "<yellow>Clicca per aprire"), clic -> {
                clic.giocatore().closeInventory();
                applica(clic.giocatore(), bersaglio, nome, tipo, motivo);
            });
        }
        gui.apri(p);
    }

    private void applica(CommandSender staff, OfflinePlayer bersaglio, String nome, Tipo tipo, String motivo) {
        if (!puoPunire(staff, bersaglio, tipo)) {
            return;
        }
        Player online = bersaglio.getPlayer();
        if (tipo == Tipo.ESPULSIONE && online == null) {
            plugin.invia(staff, "giocatore-non-trovato");
            return;
        }
        UUID id = bersaglio.getUniqueId();
        List<String> storico = storicoDi(id);
        storico.add(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.ITALY))
                + " - " + tipo.nome + " da " + staff.getName() + ": " + motivo);
        dati.yml().set("storico." + id, storico);
        if (tipo.muto()) {
            long fine = System.currentTimeMillis() + tipo.durata.toMillis();
            muti.put(id, fine);
            dati.yml().set("muti." + id, fine);
        }
        dati.salva();

        var testi = new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[]{
                WestStaff.val("staff", staff.getName()), WestStaff.val("giocatore", nome),
                WestStaff.val("tipo", tipo.nome), WestStaff.val("motivo", motivo)};
        if (tipo.ban()) {
            bersaglio.ban(motivo, (Duration) tipo.durata, staff.getName());
            if (online != null && online.isOnline()) {
                online.kick(plugin.messaggio("schermata-ban", testi));
            }
        } else if (tipo == Tipo.ESPULSIONE) {
            online.kick(plugin.messaggio("schermata-espulso", testi));
        } else if (online != null) {
            if (tipo.muto()) {
                online.setMetadata("westsmp_muto", new FixedMetadataValue(plugin, true));
            }
            plugin.invia(online, "punito", testi);
        }
        plugin.avvisaStaff("registro", testi);
        if (tipo.ban() && plugin.getConfig().getBoolean("annuncia-ban", true)) {
            plugin.annuncia("annuncio-ban", testi);
        }
    }

    void avvisa(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.invia(sender, "uso-avvisa");
            return;
        }
        OfflinePlayer o = trova(sender, args[0]);
        if (o != null) {
            applica(sender, o, args[0], Tipo.AVVISO,
                    String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
        }
    }

    private List<String> storicoDi(UUID id) {
        return new ArrayList<>(dati.yml().getStringList("storico." + id));
    }

    void storico(CommandSender sender, String[] args) {
        if (args.length != 1) {
            plugin.invia(sender, "uso-storico");
            return;
        }
        OfflinePlayer o = trova(sender, args[0]);
        if (o == null) {
            return;
        }
        List<String> storico = storicoDi(o.getUniqueId());
        plugin.invia(sender, "storico-titolo", WestStaff.val("giocatore", args[0]),
                WestStaff.val("numero", storico.size()));
        for (int i = Math.max(0, storico.size() - 15); i < storico.size(); i++) {
            plugin.invia(sender, "storico-riga", WestStaff.val("riga", storico.get(i)));
        }
    }

    void smuta(CommandSender sender, String[] args) {
        if (args.length != 1) {
            plugin.invia(sender, "uso-smuta");
            return;
        }
        OfflinePlayer o = trova(sender, args[0]);
        if (o == null) {
            return;
        }
        if (!muti.containsKey(o.getUniqueId())) {
            plugin.invia(sender, "non-muto");
            return;
        }
        togliMuto(o.getUniqueId());
        plugin.invia(sender, "smutato", WestStaff.val("giocatore", args[0]));
        Player p = o.getPlayer();
        if (p != null) {
            plugin.invia(p, "muto-finito");
        }
    }

    void perdona(CommandSender sender, String[] args) {
        if (args.length != 1 || !args[0].matches("[A-Za-z0-9_.]{1,17}")) {
            plugin.invia(sender, "uso-perdona");
            return;
        }
        plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "minecraft:pardon " + args[0]);
        plugin.invia(sender, "perdonato", WestStaff.val("giocatore", args[0]));
    }

    private boolean muto(Player p) {
        Long fine = muti.get(p.getUniqueId());
        return fine != null && fine > System.currentTimeMillis();
    }

    private String rimasto(Player p) {
        return Cifre.durata(muti.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent event) {
        if (muto(event.getPlayer())) {
            event.setCancelled(true);
            plugin.invia(event.getPlayer(), "sei-muto", WestStaff.val("tempo", rimasto(event.getPlayer())));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void comando(PlayerCommandPreprocessEvent event) {
        if (muto(event.getPlayer()) && COMANDI_MUTI.contains(WestStaff.nomeComando(event.getMessage()))) {
            event.setCancelled(true);
            plugin.invia(event.getPlayer(), "sei-muto", WestStaff.val("tempo", rimasto(event.getPlayer())));
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (muto(p)) {
            p.setMetadata("westsmp_muto", new FixedMetadataValue(plugin, true));
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        String chiave = "livelli." + p.getUniqueId();
        int livello = WestStaff.livello(p);
        if (dati.yml().getInt(chiave) != livello) {
            dati.yml().set(chiave, livello == 0 ? null : livello);
            dati.salva();
        }
    }
}
