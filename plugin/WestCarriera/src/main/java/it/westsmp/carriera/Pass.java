package it.westsmp.carriera;

import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Sfondo;
import it.westsmp.common.Soldi;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Il pass stagionale: esperienza giocando, premi gratis e premium. */
final class Pass {

    private static final List<String> CONTATORI = List.of("boss", "duelli", "corse", "miniere", "parkour",
            "tesori", "pesca", "voti", "affari");
    private static final int PER_PAGINA = 9;
    private static final int NUMERI_DISEGNATI = 60;

    private final WestCarriera plugin;
    private final Dati dati;
    private final Map<UUID, Location> ultimo = new HashMap<>();
    private final Map<UUID, Integer> minuti = new HashMap<>();
    private boolean modificato;

    Pass(WestCarriera plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
        if (!dati.yml().contains("stagione.inizio")) {
            dati.yml().set("stagione.inizio", System.currentTimeMillis());
            dati.yml().set("stagione.numero", 1);
            dati.salva();
        }
    }

    private long durata() {
        return Math.max(1, plugin.getConfig().getInt("pass.durata-giorni", 60)) * 86_400_000L;
    }

    private int massimo() {
        return Math.max(1, plugin.getConfig().getInt("pass.livelli", 30));
    }

    private int perLivello() {
        return Math.max(1, plugin.getConfig().getInt("pass.esperienza-per-livello", 1000));
    }

    private static String base(UUID id) {
        return "giocatori." + id;
    }

    private int stagione() {
        return dati.yml().getInt("stagione.numero", 1);
    }

    /** Se la stagione è scaduta se ne apre una nuova: tutti ripartono da zero. */
    private void controllaStagione() {
        long inizio = dati.yml().getLong("stagione.inizio");
        long passate = Progressi.stagioniPassate(System.currentTimeMillis(), inizio, durata());
        if (passate <= 0) {
            return;
        }
        dati.yml().set("stagione.inizio", inizio + passate * durata());
        dati.yml().set("stagione.numero", stagione() + (int) passate);
        dati.yml().set("giocatori", null);
        dati.salva();
        plugin.annuncia("pass-nuova-stagione", WestCarriera.val("numero", stagione()));
    }

    private void esperienza(Player p, long quanta) {
        String base = base(p.getUniqueId());
        String oggi = LocalDate.now().toString();
        long gia = oggi.equals(dati.yml().getString(base + ".giorno")) ? dati.yml().getLong(base + ".oggi") : 0;
        long data = Progressi.concedibile(quanta, gia, plugin.getConfig().getLong("pass.massimo-giornaliero", 3000));
        if (data <= 0) {
            return;
        }
        long prima = dati.yml().getLong(base + ".esperienza");
        dati.yml().set(base + ".esperienza", prima + data);
        dati.yml().set(base + ".giorno", oggi);
        dati.yml().set(base + ".oggi", gia + data);
        modificato = true;
        int livello = Progressi.livelloPass(prima + data, perLivello(), massimo());
        if (livello > Progressi.livelloPass(prima, perLivello(), massimo())) {
            salva();
            plugin.invia(p, "pass-livello", WestCarriera.val("livello", livello));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        }
    }

    /** Piccole azioni di gioco: minerale, mostro, pesce. */
    void azione(Player p, String quale) {
        if (p.getGameMode() == GameMode.SURVIVAL) {
            esperienza(p, plugin.getConfig().getLong("pass.esperienza." + quale));
        }
    }

    /** Dà esperienza per boss battuti, duelli vinti e le altre attività. */
    void leggiContatori() {
        controllaStagione();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            leggiContatori(p);
        }
    }

    void leggiContatori(Player p) {
        for (String nome : CONTATORI) {
            String chiave = base(p.getUniqueId()) + ".contatori." + nome;
            long adesso = Contatori.leggi(p, nome);
            // la prima volta si parte da qui: il passato non conta
            boolean nuovo = !dati.yml().contains(chiave);
            long prima = dati.yml().getLong(chiave);
            if (nuovo || adesso != prima) {
                dati.yml().set(chiave, adesso);
                modificato = true;
            }
            if (!nuovo && adesso > prima) {
                esperienza(p, (adesso - prima) * plugin.getConfig().getLong("pass.esperienza." + nome));
            }
        }
    }

    /** Ogni minuto: chi si muove accumula tempo di gioco, chi sta fermo no. */
    void minuto() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Location qui = p.getLocation();
            Location prima = ultimo.put(p.getUniqueId(), qui);
            if (prima == null || prima.getWorld().equals(qui.getWorld()) && prima.distanceSquared(qui) < 25) {
                continue;
            }
            if (minuti.merge(p.getUniqueId(), 1, Integer::sum) >= 5) {
                minuti.remove(p.getUniqueId());
                esperienza(p, plugin.getConfig().getLong("pass.esperienza.tempo", 50));
            }
        }
    }

    void dimentica(UUID id) {
        ultimo.remove(id);
        minuti.remove(id);
    }

    void salva() {
        if (modificato && dati.salva()) {
            modificato = false;
        }
    }

    private boolean premium(Player p) {
        return p.hasPermission("westpass.premium")
                || dati.yml().getBoolean(base(p.getUniqueId()) + ".premium");
    }

    void comando(Player p, String[] args) {
        controllaStagione();
        if (args.length > 0 && args[0].equalsIgnoreCase("premium")) {
            compra(p, args.length > 1 && args[1].equalsIgnoreCase("si"));
            return;
        }
        leggiContatori(p);
        if (args.length > 0 && args[0].equalsIgnoreCase("livelli")) {
            livelli(p);
        } else {
            principale(p);
        }
    }

    private int livelloDi(Player p) {
        return Progressi.livelloPass(dati.yml().getLong(base(p.getUniqueId()) + ".esperienza"),
                perLivello(), massimo());
    }

    /** I livelli, aperti sulla pagina di quello raggiunto. */
    private void livelli(Player p) {
        apri(p, Math.max(0, Math.min(livelloDi(p), massimo() - 1)) / PER_PAGINA);
    }

    /** La prima pagina del pass: i pulsanti grandi disegnati nella resource pack. */
    private void principale(Player p) {
        Gui gui = Sfondo.menu(plugin, Sfondo.PASS);
        List<String> stato = stato(p);
        List<String> pass = new ArrayList<>(stato);
        pass.add(" ");
        pass.add("<yellow>Clicca per vedere i livelli");
        Sfondo.area(gui, 0, 0, 4, 4, Sfondo.invisibile(plugin, "<gold><bold>Pass del West", pass),
                clic -> livelli(clic.giocatore()));
        double prezzo = plugin.getConfig().getDouble("pass.prezzo-premium", 100000);
        List<String> premium = premium(p) ? List.of("<green>Premium attivo in questa stagione")
                : prezzo <= 0 ? List.of("<gray>Incluso nei ranghi VIP", " ", "<yellow>Clicca per vedere i VIP")
                : List.of("<gray>Premi extra a ogni livello", "<gray>Costa <gold>" + Cifre.soldi(prezzo)
                        + " <gray>oppure è incluso nel VIP", " ", "<yellow>Clicca per comprarlo");
        Sfondo.area(gui, 0, 4, 4, 2, Sfondo.invisibile(plugin, "<green><bold>Premium", premium), clic -> {
            Player chi = clic.giocatore();
            chi.closeInventory();
            if (!premium(chi) && prezzo <= 0) {
                chi.performCommand("vip");
            } else {
                compra(chi, false);
            }
        });
        Sfondo.area(gui, 4, 0, 5, 3, Sfondo.invisibile(plugin, "<light_purple><bold>Missioni",
                List.of("<gray>Obiettivi di oggi e della settimana", " ", "<yellow>Clicca per aprire")),
                clic -> clic.giocatore().performCommand("missioni"));
        Sfondo.area(gui, 4, 3, 5, 3, Sfondo.invisibile(plugin, "<gold><bold>Premi",
                List.of("<gray>Premio giornaliero, casse e kit", " ", "<yellow>Clicca per aprire")),
                clic -> clic.giocatore().performCommand("premi"));
        gui.apri(p);
    }

    private List<String> stato(Player p) {
        long xp = dati.yml().getLong(base(p.getUniqueId()) + ".esperienza");
        int livello = livelloDi(p);
        long fine = dati.yml().getLong("stagione.inizio") + durata();
        return List.of("<gray>Stagione <white>" + stagione(),
                "<gray>Livello <white>" + livello + "<gray>/" + massimo(),
                livello >= massimo() ? "<green>Pass completato!"
                        : "<gray>Prossimo: <white>" + xp % perLivello() + "<gray>/<white>" + perLivello(),
                "<gray>Finisce fra <white>" + Cifre.durata(fine - System.currentTimeMillis()));
    }

    /** Staff: /pass dai NOME regala il premium della stagione in corso. */
    boolean comandoStaff(CommandSender sender, String[] args) {
        if (args.length == 0 || !args[0].equalsIgnoreCase("dai") || !sender.hasPermission("westcarriera.admin")) {
            return false;
        }
        Player online = args.length == 2 ? plugin.getServer().getPlayerExact(args[1]) : null;
        OfflinePlayer chi = online != null ? online
                : args.length == 2 ? plugin.getServer().getOfflinePlayerIfCached(args[1]) : null;
        if (chi == null) {
            plugin.invia(sender, "uso-pass-dai");
            return true;
        }
        dati.yml().set(base(chi.getUniqueId()) + ".premium", true);
        modificato = true;
        salva();
        plugin.invia(sender, "pass-dato", WestCarriera.val("giocatore", args[1]));
        if (online != null) {
            plugin.invia(online, "pass-premium-attivo");
        }
        return true;
    }

    private void compra(Player p, boolean conferma) {
        double prezzo = plugin.getConfig().getDouble("pass.prezzo-premium", 100000);
        if (premium(p)) {
            plugin.invia(p, "pass-gia-premium");
        } else if (prezzo <= 0) {
            plugin.invia(p, "pass-non-in-vendita");
        } else if (!conferma) {
            plugin.invia(p, "pass-conferma", WestCarriera.val("prezzo", Cifre.soldi(prezzo)));
        } else if (!Soldi.togli(p, prezzo)) {
            plugin.invia(p, "soldi-insufficienti", WestCarriera.val("prezzo", Cifre.soldi(prezzo)));
        } else {
            dati.yml().set(base(p.getUniqueId()) + ".premium", true);
            modificato = true;
            salva();
            p.saveData();
            plugin.invia(p, "pass-premium-attivo");
        }
    }

    private void apri(Player p, int pagina) {
        String base = base(p.getUniqueId());
        int livello = livelloDi(p);
        int pagine = (massimo() + PER_PAGINA - 1) / PER_PAGINA;
        int mostra = Math.max(0, Math.min(pagina, pagine - 1));
        Gui gui = Sfondo.menu(plugin, Sfondo.LIVELLI);
        List<String> info = new ArrayList<>(stato(p));
        info.add(" ");
        info.add(premium(p) ? "<light_purple>Premium attivo" : "<gray>Premium: <white>/pass premium");
        gui.metti(4, Sfondo.icona(plugin, "icona_stella",
                "<gold><bold>Pagina " + (mostra + 1) + "/" + pagine, info));
        List<Integer> gratis = dati.yml().getIntegerList(base + ".presi-gratis");
        List<Integer> pagati = dati.yml().getIntegerList(base + ".presi-premium");
        for (int i = 0; i < PER_PAGINA; i++) {
            int n = mostra * PER_PAGINA + i + 1;
            if (n > massimo()) {
                break;
            }
            String nome = (n <= livello ? "<green>" : "<gray>") + "Livello " + n;
            // la pack ha il numero disegnato fino al livello 60
            gui.metti(9 + i, n <= NUMERI_DISEGNATI
                    ? Sfondo.icona(plugin, "livello_" + n + (n <= livello ? "_si" : "_no"), nome, List.of())
                    : Oggetti.crea(plugin, n <= livello ? Material.LIME_STAINED_GLASS_PANE
                            : Material.GRAY_STAINED_GLASS_PANE, nome));
            casella(gui, 18 + i, p, n, livello, "gratis", gratis.contains(n), true, mostra);
            casella(gui, 36 + i, p, n, livello, "premium", pagati.contains(n), premium(p), mostra);
        }
        if (mostra > 0) {
            gui.metti(45, Sfondo.icona(plugin, "icona_prima", "<yellow>Pagina precedente", List.of()),
                    clic -> apri(clic.giocatore(), mostra - 1));
        }
        Sfondo.area(gui, 3, 5, 3, 1, Sfondo.invisibile(plugin, "<yellow><bold>Indietro", List.of()),
                clic -> principale(clic.giocatore()));
        if (mostra < pagine - 1) {
            gui.metti(53, Sfondo.icona(plugin, "icona_avanti", "<yellow>Pagina successiva", List.of()),
                    clic -> apri(clic.giocatore(), mostra + 1));
        }
        gui.apri(p);
    }

    private void casella(Gui gui, int slot, Player p, int n, int livello, String fila, boolean preso,
                         boolean permesso, int pagina) {
        String premio = "pass.premi." + n + "." + fila;
        String nome = plugin.getConfig().getString(premio + ".nome");
        if (nome == null) {
            return;
        }
        boolean su = fila.equals("premium");
        String icona = preso ? "icona_spunta" : !permesso ? "icona_lucchetto"
                : n > livello ? "icona_regalo_chiuso" : su ? "icona_regalo_premium" : "icona_regalo";
        String stato = preso ? "<green>Già ritirato" : !permesso ? "<red>Serve il premium"
                : n > livello ? "<red>Livello non raggiunto" : "<yellow>Clicca per ritirare";
        gui.metti(slot, Sfondo.icona(plugin, icona, (su ? "<light_purple>Premium " : "<gold>Gratis ") + n,
                List.of("<white>" + nome, " ", stato)), clic -> ritira(clic.giocatore(), n, fila, pagina));
    }

    private void ritira(Player p, int n, String fila, int pagina) {
        controllaStagione();
        String base = base(p.getUniqueId());
        List<Integer> presi = new ArrayList<>(dati.yml().getIntegerList(base + ".presi-" + fila));
        int livello = Progressi.livelloPass(dati.yml().getLong(base + ".esperienza"), perLivello(), massimo());
        String premio = "pass.premi." + n + "." + fila.toLowerCase(Locale.ROOT);
        if (n > livello || presi.contains(n) || fila.equals("premium") && !premium(p)) {
            return;
        }
        if (!plugin.getConfig().getStringList(premio + ".comandi").isEmpty() && !Oggetti.haPosto(p)) {
            plugin.invia(p, "inventario-pieno");
            return;
        }
        // prima si segna e si salva, poi si consegna
        presi.add(n);
        dati.yml().set(base + ".presi-" + fila, presi);
        if (!dati.salva()) {
            return;
        }
        modificato = false;
        plugin.premia(premio, p);
        p.saveData();
        plugin.invia(p, "pass-ritirato", WestCarriera.val("premio",
                plugin.getConfig().getString(premio + ".nome", "")));
        apri(p, pagina);
    }
}
