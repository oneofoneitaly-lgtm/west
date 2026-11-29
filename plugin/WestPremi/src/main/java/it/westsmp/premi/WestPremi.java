package it.westsmp.premi;

import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Piazzati;
import it.westsmp.common.Sfondo;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Premio giornaliero, missioni, premi per il tempo giocato e zona AFK. */
public final class WestPremi extends WestPlugin {

    Dati dati;
    private boolean daSalvare;
    private Missioni missioni;
    /** secondi passati nella zona AFK */
    private final Map<UUID, Integer> afk = new HashMap<>();

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "premi.yml"));
        missioni = new Missioni(this);
        getServer().getPluginManager().registerEvents(missioni, this);
        getServer().getPluginManager().registerEvents(new Piazzati(this), this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("daily", (p, a) -> giornaliero(p), (s, a) -> List.of());
        comandoGiocatore("missioni", (p, a) -> missioni.apri(p), (s, a) -> List.of());
        comandoGiocatore("premi", (p, a) -> premi(p), (s, a) -> List.of());
        comando("afkzona", this::zona,
                (s, a) -> a.length == 1 ? List.of("imposta", "rimuovi") : List.of());
        comando("westpremi", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, this::ogniMinuto, 1200L, 1200L);
        getServer().getScheduler().runTaskTimer(this, this::controllaAfk, 20L, 20L);
    }

    @Override
    public void onDisable() {
        if (dati != null) {
            salva();
        }
        Gui.chiudiTutti();
    }

    void modificato() {
        daSalvare = true;
    }

    boolean salva() {
        boolean riuscito = dati.salva();
        if (riuscito) {
            daSalvare = false;
        }
        return riuscito;
    }

    private void ogniMinuto() {
        for (Player p : getServer().getOnlinePlayers()) {
            if (!afk.containsKey(p.getUniqueId())) {
                missioni.avanza(p, "minuti", "", 1);
            }
            premiTempo(p);
        }
        if (daSalvare) {
            salva();
        }
    }

    // ---------------- premio giornaliero ----------------

    // ---------------- menu dei premi ----------------

    private void premi(Player p) {
        Gui gui = Sfondo.menu(this, Sfondo.PREMI);
        Sfondo.area(gui, 0, 0, 5, 3, Sfondo.invisibile(this, "<gold><bold>Premio giornaliero",
                List.of("<gray>Un regalo ogni giorno", " ", "<yellow>Clicca per aprire")),
                clic -> giornaliero(clic.giocatore()));
        scelta(gui, 5, 0, 4, 3, "<light_purple><bold>Casse", "<gray>Le chiavi e dove aprirle", "casse");
        scelta(gui, 0, 3, 5, 2, "<aqua><bold>Kit", "<gray>I kit che puoi ritirare", "kit");
        scelta(gui, 5, 3, 4, 2, "<yellow><bold>VIP", "<gray>I ranghi e cosa danno", "vip");
        indietro(gui, "<yellow>Torna al pass", clic -> clic.giocatore().performCommand("pass"));
        gui.apri(p);
    }

    /** Un pulsante grande che esegue un comando di un altro plugin. */
    private void scelta(Gui gui, int colonna, int riga, int larghezza, int altezza, String nome,
                        String descrizione, String comando) {
        Sfondo.area(gui, colonna, riga, larghezza, altezza,
                Sfondo.invisibile(this, nome, List.of(descrizione, " ", "<yellow>Clicca per aprire")), clic -> {
                    clic.giocatore().closeInventory();
                    clic.giocatore().performCommand(comando);
                });
    }

    /** Il tasto "indietro" disegnato in basso al centro. */
    private void indietro(Gui gui, String nome, Consumer<Gui.Clic> azione) {
        Sfondo.area(gui, 3, 5, 3, 1, Sfondo.invisibile(this, nome, List.of()), azione);
    }

    // ---------------- premio giornaliero ----------------

    private void giornaliero(Player p) {
        List<String> giorni = giorni();
        if (giorni.isEmpty()) {
            return;
        }
        Gui gui = Sfondo.menu(this, Sfondo.GIORNALIERO);
        String base = p.getUniqueId() + ".daily.";
        String ultimo = dati.yml().getString(base + "ultimo");
        LocalDate oggi = LocalDate.now();
        boolean ritirato = oggi.toString().equals(ultimo);
        int serie = ritirato ? dati.yml().getInt(base + "serie")
                : Calendario.nuovaSerie(ultimo, dati.yml().getInt(base + "serie"), oggi);
        int posizione = Math.floorMod(serie - 1, giorni.size());
        for (int i = 0; i < Math.min(7, giorni.size()); i++) {
            String config = "giornaliero.giorni." + giorni.get(i) + ".";
            boolean preso = i < posizione || (i == posizione && ritirato);
            boolean disponibile = i == posizione && !ritirato;
            String nome = "<yellow><bold>Giorno " + (i + 1);
            List<String> righe = List.of("<gray>Premio: " + getConfig().getString(config + "premio", "-"), " ",
                    preso ? "<green>Ritirato" : disponibile ? "<yellow>Clicca per ritirare" : "<red>Non ancora");
            // la scheda disegnata nella pack: tre slot in colonna, l'icona in mezzo
            Consumer<Gui.Clic> azione = disponibile ? clic -> ritira(clic.giocatore()) : null;
            Sfondo.area(gui, 1 + i, 1, 1, 3, Sfondo.invisibile(this, nome, righe), azione);
            var voce = Sfondo.icona(this, preso ? "icona_spunta"
                    : disponibile ? "icona_regalo" : "icona_regalo_chiuso", nome, righe);
            if (azione != null) {
                gui.metti(19 + i, voce, azione);
            } else {
                gui.metti(19 + i, voce);
            }
        }
        int fila = Math.max(0, ritirato ? serie : serie - 1);
        ItemStack fiamma = Sfondo.icona(this, "icona_fiamma", "<gold><bold>Giorni di fila: " + fila,
                List.of("<gray>Se salti un giorno si ricomincia"));
        // il numero sull'icona è la serie
        fiamma.setAmount(Math.max(1, Math.min(64, fila)));
        gui.metti(40, fiamma);
        indietro(gui, "<yellow>Torna ai premi", clic -> premi(clic.giocatore()));
        gui.apri(p);
    }

    private List<String> giorni() {
        ConfigurationSection s = getConfig().getConfigurationSection("giornaliero.giorni");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    private void ritira(Player p) {
        List<String> giorni = giorni();
        String base = p.getUniqueId() + ".daily.";
        String ultimo = dati.yml().getString(base + "ultimo");
        LocalDate oggi = LocalDate.now();
        if (oggi.toString().equals(ultimo) || giorni.isEmpty()) {
            invia(p, "gia-ritirato");
            return;
        }
        int prima = dati.yml().getInt(base + "serie");
        int serie = Calendario.nuovaSerie(ultimo, prima, oggi);
        dati.yml().set(base + "ultimo", oggi.toString());
        dati.yml().set(base + "serie", serie);
        // prima si salva, poi si consegna: niente doppi premi
        if (!salva()) {
            dati.yml().set(base + "ultimo", ultimo);
            dati.yml().set(base + "serie", prima);
            invia(p, "errore-salvataggio");
            return;
        }
        String giorno = giorni.get(Math.floorMod(serie - 1, giorni.size()));
        esegui(getConfig().getStringList("giornaliero.giorni." + giorno + ".comandi"), p.getName());
        invia(p, "giornaliero", val("serie", serie));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        giornaliero(p);
    }

    // ---------------- tempo giocato ----------------

    private void premiTempo(Player p) {
        ConfigurationSection s = getConfig().getConfigurationSection("tempo-giocato");
        if (s == null) {
            return;
        }
        long ore = p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 72000L;
        String percorso = p.getUniqueId() + ".tempo";
        for (String id : s.getKeys(false)) {
            List<String> presi = new ArrayList<>(dati.yml().getStringList(percorso));
            int richieste = s.getInt(id + ".ore");
            if (richieste <= 0 || ore < richieste || presi.contains(id)) {
                continue;
            }
            presi.add(id);
            dati.yml().set(percorso, presi);
            if (!salva()) {
                presi.remove(id);
                dati.yml().set(percorso, presi);
                return;
            }
            esegui(s.getStringList(id + ".comandi"), p.getName());
            annuncia("traguardo", val("giocatore", p.getName()), val("ore", richieste));
        }
    }

    // ---------------- zona AFK ----------------

    private void zona(CommandSender sender, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("imposta")) {
            int raggio = args.length > 1 ? Cifre.intero(args[1], 0) : 5;
            Location l = null;
            if (args.length == 6) {
                // /afkzona imposta RAGGIO MONDO X Y Z: usata anche da WestLobby
                World mondo = getServer().getWorld(args[2]);
                if (mondo != null) {
                    l = new Location(mondo, Cifre.intero(args[3], 0) + 0.5, Cifre.intero(args[4], 0),
                            Cifre.intero(args[5], 0) + 0.5);
                }
            } else if (sender instanceof Player p) {
                l = p.getLocation();
            }
            if (raggio < 1 || raggio > 100 || l == null) {
                invia(sender, "uso-zona");
                return;
            }
            dati.yml().set("zona.mondo", l.getWorld().getName());
            dati.yml().set("zona.x", l.getX());
            dati.yml().set("zona.y", l.getY());
            dati.yml().set("zona.z", l.getZ());
            dati.yml().set("zona.raggio", raggio);
            salva();
            invia(sender, "zona-impostata", val("raggio", raggio));
        } else if (args.length == 1 && args[0].equalsIgnoreCase("rimuovi")) {
            dati.yml().set("zona", null);
            salva();
            invia(sender, "zona-rimossa");
        } else {
            invia(sender, "uso-zona");
        }
    }

    private Location centro() {
        String nome = dati.yml().getString("zona.mondo");
        World mondo = nome == null ? null : getServer().getWorld(nome);
        return mondo == null ? null : new Location(mondo, dati.yml().getDouble("zona.x"),
                dati.yml().getDouble("zona.y"), dati.yml().getDouble("zona.z"));
    }

    private void controllaAfk() {
        Location centro = centro();
        int raggio = dati.yml().getInt("zona.raggio");
        int periodo = Math.max(1, getConfig().getInt("afk.ogni-minuti", 10)) * 60;
        for (Player p : getServer().getOnlinePlayers()) {
            boolean dentro = centro != null && p.getWorld().equals(centro.getWorld())
                    && p.getLocation().distanceSquared(centro) <= (double) raggio * raggio;
            if (!dentro) {
                afk.remove(p.getUniqueId());
                continue;
            }
            int secondi = afk.merge(p.getUniqueId(), 1, Integer::sum);
            if (secondi >= periodo) {
                afk.put(p.getUniqueId(), 0);
                esegui(getConfig().getStringList("afk.comandi"), p.getName());
                invia(p, "premio-afk");
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            } else {
                p.sendActionBar(messaggio("conto-afk", val("tempo", Cifre.durata((periodo - secondi) * 1000L))));
            }
        }
        afk.keySet().removeIf(id -> getServer().getPlayer(id) == null);
    }
}
