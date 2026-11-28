package it.westsmp.kit;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * I kit: quelli a tempo per chi ha il rango (/kit) e quelli che si vincono
 * nelle casse. Un kit vinto che non ci sta nell'inventario resta da parte.
 */
public final class WestKit extends WestPlugin implements Listener {

    private Dati dati;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "kit.yml"));
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comando("kit", this::comandoKit, (sender, a) -> {
            if (a.length == 1) {
                List<String> proposte = new ArrayList<>(tipi());
                proposte.add("vedi");
                if (sender.hasPermission("westkit.admin")) {
                    proposte.add("dai");
                }
                return proposte;
            }
            if (a.length == 2 && a[0].equalsIgnoreCase("dai")) {
                return null;
            }
            boolean serveKit = a.length == 2 && a[0].equalsIgnoreCase("vedi")
                    || a.length == 3 && a[0].equalsIgnoreCase("dai");
            return serveKit ? tipi() : List.of();
        });
        comando("westkit", (sender, a) -> {
            if (a.length == 1 && a[0].equalsIgnoreCase("reload")) {
                ricaricaTutto();
                sender.sendMessage(testo("<prefisso><green>Configurazione ricaricata!"));
            } else {
                sender.sendMessage(testo("<prefisso><gray>Usa: <white>/westkit reload"));
            }
        }, (s, a) -> a.length == 1 ? List.of("reload") : List.of());
    }

    @Override
    public void onDisable() {
        Gui.chiudiTutti();
    }

    // ---------------- i kit del config ----------------

    private List<String> tipi() {
        ConfigurationSection s = getConfig().getConfigurationSection("kit");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    private String nome(String id) {
        return getConfig().getString("kit." + id + ".nome", id);
    }

    private int ogniOre(String id) {
        return getConfig().getInt("kit." + id + ".ogni-ore", 0);
    }

    private Material icona(String id) {
        Material m = Material.matchMaterial(getConfig().getString("kit." + id + ".icona", "CHEST"));
        return m == null ? Material.CHEST : m;
    }

    private boolean permesso(Player p, String id) {
        return p.hasPermission(getConfig().getString("kit." + id + ".permesso", "westkit." + id));
    }

    private TagResolver segnapostoKit(String id) {
        return Placeholder.component("kit", testo(nome(id)));
    }

    private List<ItemStack> oggetti(String id) {
        List<ItemStack> lista = new ArrayList<>();
        for (String riga : getConfig().getStringList("kit." + id + ".oggetti")) {
            Voce voce = Voce.leggi(riga);
            Material materiale = voce == null ? null : Material.matchMaterial(voce.materiale());
            if (materiale == null) {
                getLogger().warning("Riga non valida nel kit " + id + ": " + riga);
                continue;
            }
            int rimasti = voce.quantita();
            while (rimasti > 0) {
                int pila = Math.min(rimasti, materiale.getMaxStackSize());
                ItemStack item = new ItemStack(materiale, pila);
                voce.incantesimi().forEach((chiave, livello) -> {
                    Enchantment incantesimo = RegistryAccess.registryAccess()
                            .getRegistry(RegistryKey.ENCHANTMENT).get(NamespacedKey.minecraft(chiave));
                    if (incantesimo == null) {
                        getLogger().warning("Incantesimo sconosciuto nel kit " + id + ": " + chiave);
                    } else {
                        item.addUnsafeEnchantment(incantesimo, livello);
                    }
                });
                lista.add(item);
                rimasti -= pila;
            }
        }
        return lista;
    }

    // ---------------- ritiro e consegna ----------------

    private int daParte(OfflinePlayer p, String id) {
        return dati.yml().getInt("deposito." + p.getUniqueId() + "." + id, 0);
    }

    private long attesa(Player p, String id) {
        long ultimo = dati.yml().getLong("usi." + p.getUniqueId() + "." + id, 0L);
        return Voce.attesa(ultimo, ogniOre(id), System.currentTimeMillis());
    }

    private static boolean ciSta(Player p, int pile) {
        int liberi = 0;
        for (ItemStack item : p.getInventory().getStorageContents()) {
            if (item == null || item.getType() == Material.AIR) {
                liberi++;
            }
        }
        // un kit più grande dell'inventario si può prendere solo a inventario vuoto
        return liberi >= Math.min(pile, 36);
    }

    private void consegna(Player p, List<ItemStack> oggetti) {
        oggetti.forEach(item -> Oggetti.dai(p, item));
        p.saveData();
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.5f);
    }

    /** Il giocatore prende un kit: prima quelli messi da parte, poi quello a tempo. */
    private void ritira(Player p, String id) {
        if (!tipi().contains(id)) {
            invia(p, "kit-sconosciuto", val("tipi", String.join(", ", tipi())));
            return;
        }
        if (p.isDead()) {
            return;
        }
        int salvati = daParte(p, id);
        if (salvati <= 0) {
            if (ogniOre(id) <= 0) {
                invia(p, "solo-casse", segnapostoKit(id));
                return;
            }
            if (!permesso(p, id)) {
                invia(p, "serve-rango", segnapostoKit(id));
                return;
            }
            long manca = attesa(p, id);
            if (manca > 0) {
                invia(p, "attesa", segnapostoKit(id), val("tempo", Cifre.durata(manca)));
                return;
            }
        }
        List<ItemStack> lista = oggetti(id);
        if (lista.isEmpty()) {
            return;
        }
        if (!ciSta(p, lista.size())) {
            invia(p, "inventario-pieno", val("posti", Math.min(lista.size(), 36)));
            return;
        }
        // prima si salva, poi si consegna: così un crash non regala kit doppi
        String chiave = (salvati > 0 ? "deposito." : "usi.") + p.getUniqueId() + "." + id;
        Object prima = dati.yml().get(chiave);
        // niente operatore ternario: mescolando int, long e null Java darebbe errore
        if (salvati <= 0) {
            dati.yml().set(chiave, System.currentTimeMillis());
        } else if (salvati > 1) {
            dati.yml().set(chiave, salvati - 1);
        } else {
            dati.yml().set(chiave, null);
        }
        if (!dati.salva()) {
            dati.yml().set(chiave, prima);
            invia(p, "errore-salvataggio");
            return;
        }
        consegna(p, lista);
        invia(p, "ritirato", segnapostoKit(id));
    }

    /** Kit regalato da una cassa o dallo staff. */
    private void regala(CommandSender sender, String destinatario, String id) {
        if (!tipi().contains(id)) {
            invia(sender, "kit-sconosciuto", val("tipi", String.join(", ", tipi())));
            return;
        }
        Player online = getServer().getPlayerExact(destinatario);
        OfflinePlayer chi = online != null ? online : getServer().getOfflinePlayerIfCached(destinatario);
        if (chi == null) {
            invia(sender, "giocatore-non-trovato");
            return;
        }
        List<ItemStack> lista = oggetti(id);
        if (online != null && !online.isDead() && !lista.isEmpty() && ciSta(online, lista.size())) {
            consegna(online, lista);
            invia(online, "ricevuto", segnapostoKit(id));
        } else {
            String chiave = "deposito." + chi.getUniqueId() + "." + id;
            dati.yml().set(chiave, daParte(chi, id) + 1);
            if (!dati.salva()) {
                getLogger().severe("Kit " + id + " per " + destinatario + " non salvato!");
            }
            if (online != null) {
                invia(online, "messo-da-parte", segnapostoKit(id));
            }
        }
        if (sender instanceof Player) {
            invia(sender, "regalato", segnapostoKit(id), val("giocatore", destinatario));
        }
    }

    private void comandoKit(CommandSender sender, String[] args) {
        String primo = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (primo.equals("dai")) {
            if (!sender.hasPermission("westkit.admin")) {
                invia(sender, "non-permesso");
            } else if (args.length != 3) {
                invia(sender, "uso-dai");
            } else {
                regala(sender, args[1], args[2].toLowerCase(Locale.ROOT));
            }
            return;
        }
        if (!(sender instanceof Player p)) {
            invia(sender, "uso-dai");
            return;
        }
        if (args.length == 0) {
            elenco(p);
        } else if (primo.equals("vedi") && args.length == 2 && tipi().contains(args[1].toLowerCase(Locale.ROOT))) {
            contenuto(p, args[1].toLowerCase(Locale.ROOT));
        } else if (args.length == 1) {
            ritira(p, primo);
        } else {
            invia(p, "uso-kit");
        }
    }

    // ---------------- menu ----------------

    private void elenco(Player p) {
        Gui gui = new Gui(6, testo("<gold><bold>Kit WestSMP"));
        for (int i = 0; i < 54; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        List<String> aTempo = tipi().stream().filter(id -> ogniOre(id) > 0).toList();
        List<String> daCasse = tipi().stream().filter(id -> ogniOre(id) <= 0).toList();
        gui.metti(4, Oggetti.crea(this, Material.CLOCK, "<yellow><bold>Kit a tempo",
                "<gray>Per VIP, Westside e Infernal"));
        pulsanti(gui, p, aTempo, 9);
        gui.metti(31, Oggetti.crea(this, Material.TRIPWIRE_HOOK, "<light_purple><bold>Kit delle casse",
                "<gray>Dal più semplice al più forte"));
        pulsanti(gui, p, daCasse, 36);
        gui.apri(p);
    }

    /** Dispone i kit centrati, al massimo 7 per riga a partire dalla riga data. */
    private void pulsanti(Gui gui, Player p, List<String> lista, int inizio) {
        int perRiga = lista.size() > 7 ? (lista.size() + 1) / 2 : lista.size();
        perRiga = Math.min(7, perRiga);
        for (int i = 0; i < Math.min(lista.size(), perRiga * 2); i++) {
            int riga = i / perRiga;
            int inRiga = Math.min(perRiga, lista.size() - riga * perRiga);
            // pochi kit: uno sì e uno no, più leggibili
            int colonna = inRiga <= 4 ? 5 - inRiga + (i % perRiga) * 2 : (9 - inRiga) / 2 + i % perRiga;
            pulsante(gui, p, lista.get(i), inizio + riga * 9 + colonna);
        }
    }

    private void pulsante(Gui gui, Player p, String id, int slot) {
        int ore = ogniOre(id);
        int salvati = daParte(p, id);
        List<String> righe = new ArrayList<>();
        boolean prendibile = salvati > 0;
        if (salvati > 0) {
            righe.add("<green>Da ritirare: <white>" + salvati);
        }
        if (ore > 0) {
            righe.add("<gray>Ogni <white>" + ore + " ore");
            if (!permesso(p, id)) {
                righe.add("<red>Non hai questo rango");
            } else if (attesa(p, id) > 0) {
                righe.add("<red>Disponibile tra <white>" + Cifre.durata(attesa(p, id)));
            } else {
                righe.add("<green>Disponibile ora!");
                prendibile = true;
            }
        } else {
            righe.add("<gray>Si vince nelle casse");
        }
        righe.add(" ");
        if (prendibile) {
            righe.add("<yellow>▸ Clicca per ritirare");
            righe.add("<gray>▸ Tasto destro: cosa contiene");
        } else {
            righe.add("<yellow>▸ Clicca per vedere cosa contiene");
        }
        boolean ritirabile = prendibile;
        ItemStack bottone = Oggetti.crea(this, new ItemStack(icona(id)), nome(id), righe);
        gui.metti(slot, bottone, clic -> {
            if (ritirabile && !clic.tipo().isRightClick()) {
                ritira(clic.giocatore(), id);
                elenco(clic.giocatore());
            } else {
                contenuto(clic.giocatore(), id);
            }
        });
    }

    private void contenuto(Player p, String id) {
        Gui gui = new Gui(6, testo(nome(id)));
        List<ItemStack> lista = oggetti(id);
        for (int i = 0; i < Math.min(45, lista.size()); i++) {
            gui.metti(i, lista.get(i));
        }
        gui.metti(49, Oggetti.crea(this, Material.ARROW, "<yellow>◂ Tutti i kit"),
                clic -> elenco(clic.giocatore()));
        gui.apri(p);
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        getServer().getScheduler().runTaskLater(this, () -> {
            ConfigurationSection s = dati.yml().getConfigurationSection("deposito." + p.getUniqueId());
            if (p.isOnline() && s != null && !s.getKeys(false).isEmpty()) {
                invia(p, "ricordo-deposito");
            }
        }, 60L);
    }
}
