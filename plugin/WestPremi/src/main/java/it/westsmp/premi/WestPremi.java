package it.westsmp.premi;

import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Piazzati;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    private void giornaliero(Player p) {
        List<String> giorni = giorni();
        if (giorni.isEmpty()) {
            return;
        }
        Gui gui = new Gui(3, testo("<gold><bold>Premio giornaliero"));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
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
            Material icona = Material.matchMaterial(getConfig().getString(config + "icona", "CHEST"));
            Material mostrata = preso ? Material.LIME_STAINED_GLASS_PANE
                    : icona == null ? Material.CHEST : icona;
            var voce = Oggetti.crea(this, mostrata, "<yellow><bold>Giorno " + (i + 1),
                    "<gray>Premio: " + getConfig().getString(config + "premio", "-"), " ",
                    preso ? "<green>✔ Ritirato" : disponibile ? "<yellow>▸ Clicca per ritirare" : "<red>Non ancora");
            if (disponibile) {
                gui.metti(10 + i, voce, clic -> ritira(clic.giocatore()));
            } else {
                gui.metti(10 + i, voce);
            }
        }
        gui.metti(22, Oggetti.crea(this, Material.BLAZE_POWDER, "<gold><bold>Giorni di fila: " + (ritirato ? serie : serie - 1),
                "<gray>Se salti un giorno si ricomincia"));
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
