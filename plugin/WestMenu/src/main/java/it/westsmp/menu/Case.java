package it.westsmp.menu;

import it.westsmp.common.Font;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Sfondo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Il menu di /home: case salvate, libere e bloccate in base al rango. */
final class Case implements Listener {

    private static final Set<String> COMANDI = Set.of("home", "ehome", "homes", "ehomes");
    /** dove sta ogni casa nel disegno: 3 base, 2 VIP, 5 Infernal */
    private static final int[] DISEGNATE = {11, 13, 15, 30, 32, 45, 47, 49, 51, 53};
    private static final int PER_PAGINA = 45;

    private final WestMenu plugin;
    /** il config di Essentials viene riletto solo quando cambia */
    private long lettoIl = -1;
    private Map<String, Integer> multiple;

    Case(WestMenu plugin) {
        this.plugin = plugin;
    }

    /** Le case di un giocatore lette da Essentials. */
    private record Dati(Object utente, List<String> nomi, List<Posti.Gradino> gradini, int limite,
                        boolean limiteSicuro) {
    }

    private Map<String, Integer> multiple(Plugin essentials) {
        File file = new File(essentials.getDataFolder(), "config.yml");
        if (!file.isFile()) {
            return null;
        }
        if (file.lastModified() != lettoIl) {
            lettoIl = file.lastModified();
            ConfigurationSection s = YamlConfiguration.loadConfiguration(file)
                    .getConfigurationSection("sethome-multiple");
            multiple = null;
            if (s != null) {
                multiple = new LinkedHashMap<>();
                for (String gruppo : s.getKeys(false)) {
                    multiple.put(gruppo, s.getInt(gruppo));
                }
            }
        }
        return multiple;
    }

    private Dati leggi(Player p) {
        Plugin essentials = Luoghi.essentials(plugin);
        Object utente = essentials == null ? null : Luoghi.chiama(essentials, "getUser", Player.class, p);
        Object elenco = utente == null ? null : Luoghi.chiama(utente, "getHomes", null, null);
        if (!(elenco instanceof Collection<?> c)) {
            return null;
        }
        // nell'ordine di Essentials: le ultime salvate sono le prime a restare bloccate
        List<String> nomi = new ArrayList<>();
        c.forEach(o -> nomi.add(String.valueOf(o)));
        Map<String, Integer> letti = multiple(essentials);
        List<Posti.Gradino> gradini = Posti.gradini(letti != null ? letti
                : Map.of("default", 3, "vip", 5, "staff", 10));
        // se i limiti non si leggono non si blocca niente
        return new Dati(utente, nomi, gradini, Posti.limite(gradini, p::hasPermission), letti != null);
    }

    private boolean bloccata(Dati d, int indice) {
        return d.limiteSicuro() && indice >= d.limite()
                && plugin.getConfig().getBoolean("case.blocca-oltre-limite");
    }

    private String rango(Dati d, int numero) {
        Posti.Gradino g = Posti.per(d.gradini(), numero);
        if (g == null) {
            return "superiore";
        }
        String nome = plugin.getConfig().getString("case.nomi-gradini." + g.gruppo());
        return nome != null ? nome : g.gruppo().toUpperCase(Locale.ROOT);
    }

    // dopo combattimento, arene, staff e mondo risorse, che hanno priorità più basse
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void comando(PlayerCommandPreprocessEvent event) {
        String[] parti = event.getMessage().substring(1).trim().split("\\s+");
        String nome = parti[0].toLowerCase(Locale.ROOT);
        if (nome.startsWith("essentials:")) {
            nome = nome.substring("essentials:".length());
        }
        Player p = event.getPlayer();
        if (!COMANDI.contains(nome) || !p.hasPermission("essentials.home")) {
            return;
        }
        if (parti.length == 1) {
            if (plugin.getConfig().getBoolean("case.menu-su-home") && leggi(p) != null) {
                event.setCancelled(true);
                apri(p, 0);
            }
            return;
        }
        // /home NOME di una casa bloccata
        Dati d = leggi(p);
        if (d == null) {
            return;
        }
        for (int i = 0; i < d.nomi().size(); i++) {
            if (d.nomi().get(i).equalsIgnoreCase(parti[1]) && bloccata(d, i)) {
                event.setCancelled(true);
                plugin.invia(p, "casa-bloccata", WestMenu.val("rango", rango(d, i + 1)));
                return;
            }
        }
    }

    void apri(Player p, int pagina) {
        Dati d = leggi(p);
        if (d == null) {
            plugin.invia(p, "senza-essentials");
            return;
        }
        int caselle = Posti.caselle(d.gradini(), d.limite(), d.nomi().size());
        // lo sfondo vale solo con i gradini di serie di Essentials
        boolean disegno = d.gradini().stream().map(Posti.Gradino::quante).toList().equals(List.of(3, 5, 10));
        int prima = disegno ? DISEGNATE.length : PER_PAGINA;
        int pagine = 1 + Math.max(0, caselle - prima + PER_PAGINA - 1) / PER_PAGINA;
        int n = Math.max(0, Math.min(pagina, pagine - 1));
        boolean sfondo = disegno && n == 0;
        Gui gui = sfondo ? Sfondo.menu(plugin, Sfondo.CASE)
                : new Gui(6, plugin.testo("<dark_gray>Le tue case"));
        int da = n == 0 ? 0 : prima + (n - 1) * PER_PAGINA;
        int quante = Math.min(caselle - da, n == 0 ? prima : PER_PAGINA);
        for (int i = 0; i < quante; i++) {
            casella(gui, sfondo ? DISEGNATE[i] : i, p, d, da + i);
        }
        informazioni(gui, sfondo ? 4 : 49, d);
        if (d.limite() != Posti.ILLIMITATE && Posti.per(d.gradini(), d.limite() + 1) != null) {
            gui.metti(sfondo ? 26 : 47, Sfondo.icona(plugin, "icona_stella", "<gold><bold>Sblocca più case",
                    List.of("<gray>Con il rango <white>" + rango(d, d.limite() + 1), " ",
                            "<yellow>Clicca per vedere i VIP")), clic -> negozio(clic.giocatore()));
        }
        if (n > 0) {
            gui.metti(45, Sfondo.icona(plugin, "icona_prima", "<gray>Pagina precedente", List.of()),
                    clic -> apri(clic.giocatore(), n - 1));
        }
        if (n < pagine - 1) {
            gui.metti(sfondo ? 44 : 53, Sfondo.icona(plugin, "icona_avanti", "<gray>Altre case", List.of()),
                    clic -> apri(clic.giocatore(), n + 1));
        }
        gui.apri(p);
        p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.5f, 1.4f);
    }

    private void informazioni(Gui gui, int slot, Dati d) {
        String totale = d.limite() == Posti.ILLIMITATE ? "senza limite" : String.valueOf(d.limite());
        int libere = d.limite() == Posti.ILLIMITATE ? -1 : Math.max(0, d.limite() - d.nomi().size());
        List<String> righe = new ArrayList<>();
        righe.add("<gray>Salvate: <white>" + d.nomi().size());
        righe.add("<gray>A tua disposizione: <white>" + totale);
        if (libere >= 0) {
            righe.add("<gray>Ancora libere: <green>" + libere);
        }
        righe.add(" ");
        for (Posti.Gradino g : d.gradini()) {
            righe.add((d.limite() >= g.quante() ? "<green>" : "<dark_gray>") + rango(d, g.quante()) + ": "
                    + g.quante() + " case");
        }
        gui.metti(slot, Sfondo.icona(plugin, "icona_casa", "<gold><bold>Le tue case", righe));
    }

    /** Un oggetto con il nome della casa scritto così com'è, senza interpretarlo. */
    private ItemStack voce(String icona, String nome, NamedTextColor colore, List<String> righe) {
        ItemStack item = Sfondo.icona(plugin, icona, " ", righe);
        ItemMeta meta = item.getItemMeta();
        String scritto = plugin.getConfig().getBoolean("piccole-maiuscole", true) ? Font.piccolo(nome) : nome;
        meta.displayName(Oggetti.dritto(Component.text(scritto, colore)));
        item.setItemMeta(meta);
        return item;
    }

    private void casella(Gui gui, int slot, Player p, Dati d, int indice) {
        if (indice >= d.nomi().size()) {
            if (indice < d.limite()) {
                gui.metti(slot, Sfondo.icona(plugin, "icona_casa_libera", "<green><bold>Casa libera",
                        List.of("<gray>Salva qui il punto dove sei", " ", "<yellow>Clicca per salvare",
                                "<gray>Con un nome tuo: <white>/sethome NOME")), clic -> salva(clic.giocatore()));
            } else {
                String serve = rango(d, indice + 1);
                gui.metti(slot, Sfondo.icona(plugin, "icona_lucchetto", "<red><bold>Casa bloccata",
                        List.of("<gray>Serve il rango <white>" + serve, " ", "<yellow>Clicca per vedere i VIP")),
                        clic -> {
                            plugin.invia(clic.giocatore(), "casa-posto-bloccato", WestMenu.val("rango", serve));
                            negozio(clic.giocatore());
                        });
            }
            return;
        }
        String nome = d.nomi().get(indice);
        Object luogo = Luoghi.chiama(d.utente(), "getHome", String.class, nome);
        String icona = "icona_casa";
        List<String> righe = new ArrayList<>();
        if (luogo instanceof Location l && l.getWorld() != null) {
            World.Environment tipo = l.getWorld().getEnvironment();
            String mondo = "Mondo";
            if (tipo == World.Environment.NETHER) {
                icona = "icona_casa_nether";
                mondo = "Nether";
            } else if (tipo == World.Environment.THE_END) {
                icona = "icona_casa_end";
                mondo = "End";
            }
            righe.add("<gray>" + mondo + ": <white>" + (int) Math.floor(l.getX()) + ", "
                    + (int) Math.floor(l.getY()) + ", " + (int) Math.floor(l.getZ()));
        }
        boolean chiusa = bloccata(d, indice);
        righe.add(" ");
        if (chiusa) {
            righe.add("<red>Bloccata: serve il rango <white>" + rango(d, indice + 1));
        } else {
            righe.add("<yellow>Clic: vai a casa");
        }
        righe.add("<red>Clic destro: elimina");
        gui.metti(slot, voce(chiusa ? "icona_casa_chiusa" : icona, nome,
                chiusa ? NamedTextColor.RED : NamedTextColor.GOLD, righe), clic -> {
            if (clic.tipo().isRightClick()) {
                conferma(clic.giocatore(), nome);
            } else if (chiusa) {
                plugin.invia(clic.giocatore(), "casa-bloccata", WestMenu.val("rango", rango(d, indice + 1)));
            } else {
                clic.giocatore().closeInventory();
                // come se lo scrivesse lui: valgono combattimento, attese e permessi
                plugin.esegui(clic.giocatore(), "home " + nome);
            }
        });
    }

    private void negozio(Player p) {
        p.closeInventory();
        plugin.esegui(p, plugin.getConfig().getString("case.comando-negozio", "vip"));
    }

    private void salva(Player p) {
        if (plugin.getConfig().getStringList("case.mondi-senza-case").contains(p.getWorld().getName())) {
            plugin.invia(p, "casa-non-qui");
            return;
        }
        // si ricontrolla adesso: il menu potrebbe essere vecchio
        Dati d = leggi(p);
        if (d == null || d.nomi().size() >= d.limite()) {
            return;
        }
        p.closeInventory();
        plugin.esegui(p, "sethome " + Posti.nomeNuovo(d.nomi()));
        riapri(p);
    }

    private void conferma(Player p, String nome) {
        Gui gui = new Gui(3, plugin.testo("<dark_gray>Eliminare la casa?"));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(plugin));
        }
        gui.metti(11, Sfondo.icona(plugin, "icona_spunta", "<red><bold>Sì, elimina",
                List.of("<gray>Non si può annullare")), clic -> {
            clic.giocatore().closeInventory();
            plugin.esegui(clic.giocatore(), "delhome " + nome);
            riapri(clic.giocatore());
        });
        gui.metti(13, voce("icona_casa", nome, NamedTextColor.GOLD, List.of()));
        gui.metti(15, Sfondo.icona(plugin, "icona_prima", "<green><bold>No, tienila", List.of()),
                clic -> apri(clic.giocatore(), 0));
        gui.apri(p);
    }

    private void riapri(Player p) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) {
                apri(p, 0);
            }
        }, 2L);
    }
}
