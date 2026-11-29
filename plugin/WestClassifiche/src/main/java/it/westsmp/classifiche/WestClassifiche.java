package it.westsmp.classifiche;

import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Ologrammi;
import it.westsmp.common.Soldi;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Classifiche di soldi, uccisioni, morti e ore, anche come ologrammi. */
public final class WestClassifiche extends WestPlugin implements Listener {

    private static final List<String> TIPI = List.of("soldi", "uccisioni", "morti", "tempo");

    private final Map<String, TextDisplay> ologrammi = new HashMap<>();
    private Dati dati;
    private int minuti;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "classifiche.yml"));
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("classifica", (p, a) -> {
            String tipo = a.length > 0 ? a[0].toLowerCase(java.util.Locale.ROOT) : "soldi";
            apri(p, TIPI.contains(tipo) ? tipo : "soldi");
        }, (s, a) -> a.length == 1 ? TIPI : List.of());
        comando("ologramma", this::ologramma, (s, a) -> {
            if (a.length == 1) {
                return List.of("crea", "rimuovi");
            }
            return a.length == 2 && a[0].equalsIgnoreCase("crea") ? TIPI : List.of();
        });
        comando("westclassifiche", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, this::ogniMinuto, 100L, 1200L);
        getServer().getScheduler().runTaskTimer(this, this::disegnaOlogrammi, 200L, 200L);
    }

    @Override
    public void onDisable() {
        if (dati != null) {
            getServer().getOnlinePlayers().forEach(this::registra);
            dati.salva();
        }
        ologrammi.values().forEach(TextDisplay::remove);
        ologrammi.clear();
        Gui.chiudiTutti();
    }

    @Override
    protected void ricarica() {
        aggiornaTesti();
    }

    private void registra(Player p) {
        String base = "giocatori." + p.getUniqueId() + ".";
        dati.yml().set(base + "nome", p.getName());
        dati.yml().set(base + "uccisioni", p.getStatistic(Statistic.PLAYER_KILLS));
        dati.yml().set(base + "morti", p.getStatistic(Statistic.DEATHS));
        dati.yml().set(base + "tempo", p.getStatistic(Statistic.PLAY_ONE_MINUTE));
        if (Soldi.disponibile()) {
            dati.yml().set(base + "soldi", Soldi.saldo(p));
        }
    }

    private void ogniMinuto() {
        getServer().getOnlinePlayers().forEach(this::registra);
        // i saldi di chi è offline cambiano di rado: si rileggono ogni 10 minuti
        ConfigurationSection s = dati.yml().getConfigurationSection("giocatori");
        if (minuti++ % 10 == 0 && s != null && Soldi.disponibile()) {
            for (String id : s.getKeys(false)) {
                dati.yml().set("giocatori." + id + ".soldi",
                        Soldi.saldo(getServer().getOfflinePlayer(UUID.fromString(id))));
            }
        }
        dati.salva();
        aggiornaTesti();
    }

    private List<Graduatoria> classifica(String tipo, int quante) {
        List<Graduatoria> tutte = new ArrayList<>();
        ConfigurationSection s = dati.yml().getConfigurationSection("giocatori");
        if (s != null) {
            List<String> nascosti = getConfig().getStringList("nascosti");
            for (String id : s.getKeys(false)) {
                String nome = s.getString(id + ".nome", "?");
                if (nascosti.stream().noneMatch(nome::equalsIgnoreCase)) {
                    tutte.add(new Graduatoria(nome, s.getDouble(id + "." + tipo)));
                }
            }
        }
        return Graduatoria.migliori(tutte, quante);
    }

    private String formato(String tipo, double valore) {
        return switch (tipo) {
            case "soldi" -> Cifre.soldi(Math.floor(valore));
            case "tempo" -> Cifre.durata((long) valore * 50L);
            default -> String.valueOf((long) valore);
        };
    }

    private String titolo(String tipo) {
        return getConfig().getString("titoli." + tipo, tipo);
    }

    private void apri(Player p, String tipo) {
        registra(p);
        Gui gui = new Gui(4, testo("<bold>" + titolo(tipo)));
        for (int i = 0; i < 36; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        List<Graduatoria> lista = classifica(tipo, 10);
        int[] posti = {4, 12, 14, 19, 20, 21, 22, 23, 24, 25};
        for (int i = 0; i < lista.size(); i++) {
            Graduatoria g = lista.get(i);
            ItemStack testa = Oggetti.crea(this, Material.PLAYER_HEAD,
                    "<gold><bold>#" + (i + 1) + " <white>" + g.nome(), "<yellow>" + formato(tipo, g.valore()));
            if (testa.getItemMeta() instanceof SkullMeta meta) {
                meta.setOwningPlayer(getServer().getOfflinePlayerIfCached(g.nome()));
                testa.setItemMeta(meta);
            }
            gui.metti(posti[i], testa);
        }
        Material[] icone = {Material.GOLD_INGOT, Material.IRON_SWORD, Material.SKELETON_SKULL, Material.CLOCK};
        for (int i = 0; i < TIPI.size(); i++) {
            String altro = TIPI.get(i);
            gui.metti(28 + i * 2, Oggetti.crea(this, icone[i], "<bold>" + titolo(altro), "<yellow>Clicca per aprire"),
                    clic -> apri(clic.giocatore(), altro));
        }
        gui.apri(p);
    }

    private Component testoOlogramma(String tipo) {
        Component risultato = testo("<bold>" + titolo(tipo));
        List<Graduatoria> lista = classifica(tipo, 10);
        for (int i = 0; i < lista.size(); i++) {
            Graduatoria g = lista.get(i);
            risultato = risultato.append(Component.newline()).append(testo(
                    "<reset><gold>" + (i + 1) + ". <white><nome> <dark_gray>- <yellow>" + formato(tipo, g.valore()),
                    val("nome", g.nome())));
        }
        return risultato;
    }

    private void aggiornaTesti() {
        ologrammi.forEach((id, display) -> {
            String tipo = dati.yml().getString("ologrammi." + id + ".tipo");
            if (tipo != null && display.isValid()) {
                display.text(testoOlogramma(tipo));
            }
        });
    }

    private Location posizione(String id) {
        String base = "ologrammi." + id + ".";
        String nome = dati.yml().getString(base + "mondo");
        World mondo = nome == null ? null : getServer().getWorld(nome);
        return mondo == null ? null : new Location(mondo, dati.yml().getDouble(base + "x"),
                dati.yml().getDouble(base + "y"), dati.yml().getDouble(base + "z"),
                (float) dati.yml().getDouble(base + "yaw"), 0f);
    }

    private void disegnaOlogrammi() {
        ConfigurationSection s = dati.yml().getConfigurationSection("ologrammi");
        if (s == null) {
            return;
        }
        for (String id : s.getKeys(false)) {
            TextDisplay vecchio = ologrammi.get(id);
            if (vecchio != null && vecchio.isValid()) {
                continue;
            }
            Location l = posizione(id);
            if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                continue;
            }
            String tipo = s.getString(id + ".tipo", "soldi");
            ologrammi.put(id, Ologrammi.crea(l, (float) getConfig().getDouble("grandezza-ologrammi", 1.0),
                    testoOlogramma(tipo)));
        }
    }

    private void crea(String id, String tipo, Location l) {
        String base = "ologrammi." + id + ".";
        dati.yml().set(base + "tipo", tipo);
        dati.yml().set(base + "mondo", l.getWorld().getName());
        dati.yml().set(base + "x", l.getX());
        dati.yml().set(base + "y", l.getY());
        dati.yml().set(base + "z", l.getZ());
        dati.yml().set(base + "yaw", (double) l.getYaw());
        dati.salva();
        TextDisplay vecchio = ologrammi.remove(id);
        if (vecchio != null) {
            vecchio.remove();
        }
        disegnaOlogrammi();
    }

    private void ologramma(CommandSender sender, String[] args) {
        // /ologramma crea TIPO MONDO X Y Z [YAW]: usata anche da WestLobby
        if (args.length == 2 && args[0].equalsIgnoreCase("pulisci") && !(sender instanceof Player)) {
            ConfigurationSection s = dati.yml().getConfigurationSection("ologrammi");
            if (s != null) {
                for (String id : new ArrayList<>(s.getKeys(false))) {
                    if (args[1].equals(dati.yml().getString("ologrammi." + id + ".mondo"))) {
                        dati.yml().set("ologrammi." + id, null);
                        TextDisplay display = ologrammi.remove(id);
                        if (display != null) {
                            display.remove();
                        }
                    }
                }
                dati.salva();
            }
        } else if ((args.length == 6 || args.length == 7) && args[0].equalsIgnoreCase("crea")
                && TIPI.contains(args[1])) {
            World mondo = getServer().getWorld(args[2]);
            try {
                Location punto = new Location(mondo, Double.parseDouble(args[3]),
                        Double.parseDouble(args[4]), Double.parseDouble(args[5]),
                        args.length == 7 ? Float.parseFloat(args[6]) : 0f, 0f);
                if (mondo != null) {
                    // stesso nome per lo stesso punto: rifarlo non crea doppioni
                    crea("f_" + args[1] + "_" + args[2], args[1], punto);
                    invia(sender, "ologramma-creato");
                    return;
                }
            } catch (NumberFormatException e) {
                // coordinate scritte male: si mostra l'uso
            }
            invia(sender, "uso-ologramma");
        } else if (!(sender instanceof Player p)) {
            invia(sender, "uso-ologramma");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("crea") && TIPI.contains(args[1])) {
            // la scritta resta girata verso chi la crea
            Location qui = p.getLocation().add(0, 1, 0);
            qui.setYaw(qui.getYaw() + 180f);
            crea("o" + System.currentTimeMillis(), args[1], qui);
            invia(p, "ologramma-creato");
        } else if (args.length == 1 && args[0].equalsIgnoreCase("rimuovi")) {
            ConfigurationSection s = dati.yml().getConfigurationSection("ologrammi");
            if (s != null) {
                for (String id : s.getKeys(false)) {
                    Location l = posizione(id);
                    if (l != null && l.getWorld().equals(p.getWorld())
                            && l.distanceSquared(p.getLocation()) <= 25) {
                        TextDisplay display = ologrammi.remove(id);
                        if (display != null) {
                            display.remove();
                        }
                        dati.yml().set("ologrammi." + id, null);
                        dati.salva();
                        invia(p, "ologramma-rimosso");
                        return;
                    }
                }
            }
            invia(p, "nessun-ologramma");
        } else {
            invia(p, "uso-ologramma");
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        registra(event.getPlayer());
    }
}
