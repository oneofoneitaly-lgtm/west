package it.westsmp.economia;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * /ah: vendite tra giocatori. Tutto passa dal file aste.yml, che viene salvato
 * prima di consegnare oggetti, così niente può essere comprato due volte.
 */
final class Aste implements Listener {

    private record Annuncio(String id, UUID venditore, String nome, ItemStack oggetto, double prezzo, long scade) {
    }

    private static final int PER_PAGINA = 45;

    private final WestEconomia plugin;
    private final Dati dati;

    Aste(WestEconomia plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "aste.yml"));
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::scadenze, 100L, 20L * 60L);
    }

    private List<Annuncio> annunci() {
        List<Annuncio> lista = new ArrayList<>();
        ConfigurationSection s = dati.yml().getConfigurationSection("annunci");
        if (s == null) {
            return lista;
        }
        for (String id : s.getKeys(false)) {
            Annuncio a = annuncio(id);
            if (a != null) {
                lista.add(a);
            }
        }
        lista.sort(Comparator.comparingLong(Annuncio::scade).reversed());
        return lista;
    }

    private Annuncio annuncio(String id) {
        ConfigurationSection s = dati.yml().getConfigurationSection("annunci." + id);
        if (s == null) {
            return null;
        }
        ItemStack oggetto = s.getItemStack("oggetto");
        if (oggetto == null) {
            return null;
        }
        return new Annuncio(id, UUID.fromString(s.getString("venditore", "")), s.getString("nome", "?"),
                oggetto, s.getDouble("prezzo"), s.getLong("scade"));
    }

    private void scrivi(Annuncio a) {
        String base = "annunci." + a.id() + ".";
        dati.yml().set(base + "venditore", a.venditore().toString());
        dati.yml().set(base + "nome", a.nome());
        dati.yml().set(base + "oggetto", a.oggetto());
        dati.yml().set(base + "prezzo", a.prezzo());
        dati.yml().set(base + "scade", a.scade());
    }

    private List<ItemStack> daRitirare(UUID id) {
        List<ItemStack> lista = new ArrayList<>();
        for (Object o : dati.yml().getList("ritiro." + id, List.of())) {
            if (o instanceof ItemStack item) {
                lista.add(item);
            }
        }
        return lista;
    }

    private void mettiDaRitirare(UUID id, List<ItemStack> lista) {
        dati.yml().set("ritiro." + id, lista.isEmpty() ? null : lista);
    }

    /** Sposta un annuncio tra gli oggetti da ritirare del venditore. */
    private boolean ritiraAnnuncio(Annuncio a) {
        List<ItemStack> prima = daRitirare(a.venditore());
        List<ItemStack> dopo = new ArrayList<>(prima);
        dopo.add(a.oggetto());
        dati.yml().set("annunci." + a.id(), null);
        mettiDaRitirare(a.venditore(), dopo);
        if (dati.salva()) {
            return true;
        }
        scrivi(a);
        mettiDaRitirare(a.venditore(), prima);
        return false;
    }

    private void scadenze() {
        long adesso = System.currentTimeMillis();
        for (Annuncio a : annunci()) {
            if (a.scade() <= adesso && ritiraAnnuncio(a)) {
                Player p = plugin.getServer().getPlayer(a.venditore());
                if (p != null) {
                    plugin.invia(p, "asta-scaduta");
                }
            }
        }
    }

    void comando(Player p, String[] args) {
        if (!Soldi.disponibile()) {
            plugin.invia(p, "senza-economia");
            return;
        }
        if (args.length == 0) {
            elenco(p, 0, false);
        } else if (args[0].equalsIgnoreCase("vendi") && args.length == 2) {
            vendi(p, Cifre.leggi(args[1]));
        } else if (args[0].equalsIgnoreCase("ritira")) {
            ritira(p);
        } else if (args[0].equalsIgnoreCase("miei")) {
            elenco(p, 0, true);
        } else {
            plugin.invia(p, "asta-uso");
        }
    }

    private int limite(Player p) {
        int limite = plugin.getConfig().getInt("aste.annunci-per-giocatore", 5);
        for (int n : new int[]{10, 15, 20, 30}) {
            if (n > limite && p.hasPermission("westaste.limite." + n)) {
                limite = n;
            }
        }
        return limite;
    }

    private void vendi(Player p, double prezzo) {
        double massimo = plugin.getConfig().getDouble("aste.prezzo-massimo", 1_000_000_000);
        if (prezzo <= 0 || prezzo > massimo) {
            plugin.invia(p, "prezzo-non-valido");
            return;
        }
        ItemStack mano = p.getInventory().getItemInMainHand();
        if (mano.getType() == Material.AIR) {
            plugin.invia(p, "mano-vuota");
            return;
        }
        long miei = annunci().stream().filter(a -> a.venditore().equals(p.getUniqueId())).count();
        if (miei >= limite(p)) {
            plugin.invia(p, "asta-limite", WestEconomia.val("limite", limite(p)));
            return;
        }
        long durata = Math.max(1, plugin.getConfig().getInt("aste.durata-ore", 48)) * 3_600_000L;
        Annuncio a = new Annuncio(UUID.randomUUID().toString(), p.getUniqueId(), p.getName(), mano.clone(),
                prezzo, System.currentTimeMillis() + durata);
        p.getInventory().setItemInMainHand(null);
        scrivi(a);
        if (!dati.salva()) {
            dati.yml().set("annunci." + a.id(), null);
            Oggetti.dai(p, a.oggetto());
            plugin.invia(p, "errore-salvataggio");
            return;
        }
        // l'inventario va salvato insieme al file delle aste (niente copie dopo un crash)
        p.saveData();
        plugin.annuncia("asta-nuova", WestEconomia.val("giocatore", p.getName()),
                WestEconomia.val("quantita", a.oggetto().getAmount()),
                WestEconomia.val("oggetto", Cifre.nome(a.oggetto().getType().name())),
                WestEconomia.val("prezzo", Cifre.soldi(prezzo)));
    }

    private void elenco(Player p, int pagina, boolean soloMiei) {
        Gui gui = new Gui(6, plugin.testo(soloMiei ? "<gold><bold>I tuoi annunci" : "<gold><bold>Aste WestSMP"));
        List<Annuncio> lista = annunci();
        if (soloMiei) {
            lista.removeIf(a -> !a.venditore().equals(p.getUniqueId()));
        }
        int ultima = Math.max(0, (lista.size() - 1) / PER_PAGINA);
        int corrente = Math.max(0, Math.min(pagina, ultima));
        for (int i = 0; i < PER_PAGINA && corrente * PER_PAGINA + i < lista.size(); i++) {
            Annuncio a = lista.get(corrente * PER_PAGINA + i);
            boolean mio = a.venditore().equals(p.getUniqueId());
            List<net.kyori.adventure.text.Component> righe = new ArrayList<>();
            if (a.oggetto().getItemMeta() != null && a.oggetto().getItemMeta().lore() != null) {
                righe.addAll(a.oggetto().getItemMeta().lore());
            }
            righe.add(Oggetti.dritto(plugin.testo("<dark_gray>─────────────")));
            righe.add(Oggetti.dritto(plugin.testo("<gray>Prezzo: <gold>" + Cifre.soldi(a.prezzo()))));
            righe.add(Oggetti.dritto(plugin.testo("<gray>Venditore: <white><nome>",
                    WestEconomia.val("nome", a.nome()))));
            righe.add(Oggetti.dritto(plugin.testo("<gray>Scade tra: <white>"
                    + Cifre.durata(a.scade() - System.currentTimeMillis()))));
            righe.add(Oggetti.dritto(plugin.testo(mio ? "<red>Clicca per ritirare" : "<yellow>Clicca per comprare")));
            ItemStack mostra = a.oggetto().clone();
            var meta = mostra.getItemMeta();
            if (meta != null) {
                meta.lore(righe);
                mostra.setItemMeta(meta);
            }
            gui.metti(i, mostra, clic -> {
                if (mio) {
                    Annuncio ancora = annuncio(a.id());
                    if (ancora != null && ritiraAnnuncio(ancora)) {
                        ritira(clic.giocatore());
                    }
                    elenco(clic.giocatore(), corrente, soloMiei);
                } else {
                    conferma(clic.giocatore(), a.id());
                }
            });
        }
        if (corrente > 0) {
            gui.metti(45, Oggetti.crea(plugin, Material.ARROW, "<yellow>◂ Pagina precedente"),
                    clic -> elenco(clic.giocatore(), corrente - 1, soloMiei));
        }
        if (corrente < ultima) {
            gui.metti(53, Oggetti.crea(plugin, Material.ARROW, "<yellow>Pagina successiva"),
                    clic -> elenco(clic.giocatore(), corrente + 1, soloMiei));
        }
        gui.metti(48, Oggetti.crea(plugin, Material.WRITABLE_BOOK,
                soloMiei ? "<yellow><bold>Tutte le aste" : "<yellow><bold>I tuoi annunci"),
                clic -> elenco(clic.giocatore(), 0, !soloMiei));
        gui.metti(49, Oggetti.crea(plugin, Material.GOLD_INGOT, "<gold><bold>Come vendere",
                "<gray>Prendi l'oggetto in mano e scrivi", "<white>/ah vendi PREZZO"));
        gui.metti(50, Oggetti.crea(plugin, Material.CHEST, "<green><bold>Da ritirare",
                "<gray>Oggetti: <white>" + daRitirare(p.getUniqueId()).size(), "<yellow>Clicca per aprire"),
                clic -> {
                    ritira(clic.giocatore());
                    elenco(clic.giocatore(), corrente, soloMiei);
                });
        gui.apri(p);
    }

    private void conferma(Player p, String id) {
        Annuncio a = annuncio(id);
        if (a == null) {
            plugin.invia(p, "asta-non-disponibile");
            elenco(p, 0, false);
            return;
        }
        Gui gui = new Gui(3, plugin.testo("<gold><bold>Confermi l'acquisto?"));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(plugin));
        }
        gui.metti(11, Oggetti.crea(plugin, Material.LIME_CONCRETE, "<green><bold>Compra",
                "<gray>Paghi <gold>" + Cifre.soldi(a.prezzo())), clic -> compra(clic.giocatore(), id));
        gui.metti(13, a.oggetto().clone());
        gui.metti(15, Oggetti.crea(plugin, Material.RED_CONCRETE, "<red><bold>Annulla"),
                clic -> elenco(clic.giocatore(), 0, false));
        gui.apri(p);
    }

    private void compra(Player p, String id) {
        p.closeInventory();
        Annuncio a = annuncio(id);
        if (a == null || a.scade() <= System.currentTimeMillis() || a.venditore().equals(p.getUniqueId())) {
            plugin.invia(p, "asta-non-disponibile");
            return;
        }
        if (!Oggetti.haPosto(p)) {
            plugin.invia(p, "inventario-pieno");
            return;
        }
        if (!Soldi.togli(p, a.prezzo())) {
            plugin.invia(p, "soldi-insufficienti", WestEconomia.val("prezzo", Cifre.soldi(a.prezzo())));
            return;
        }
        dati.yml().set("annunci." + id, null);
        if (!dati.salva()) {
            scrivi(a);
            Soldi.aggiungi(p, a.prezzo());
            plugin.invia(p, "errore-salvataggio");
            return;
        }
        Oggetti.dai(p, a.oggetto());
        p.saveData();
        double tassa = Math.max(0, Math.min(100, plugin.getConfig().getDouble("aste.tassa-percentuale")));
        double incasso = Math.round(a.prezzo() * (100 - tassa)) / 100.0;
        Soldi.aggiungi(plugin.getServer().getOfflinePlayer(a.venditore()), incasso);
        plugin.invia(p, "asta-comprata", WestEconomia.val("prezzo", Cifre.soldi(a.prezzo())),
                WestEconomia.val("giocatore", a.nome()));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.5f);
        Player venditore = plugin.getServer().getPlayer(a.venditore());
        if (venditore != null) {
            plugin.invia(venditore, "asta-venduta", WestEconomia.val("giocatore", p.getName()),
                    WestEconomia.val("prezzo", Cifre.soldi(incasso)));
        } else {
            String chiave = "incassi." + a.venditore();
            dati.yml().set(chiave, dati.yml().getDouble(chiave) + incasso);
            dati.salva();
        }
    }

    private void ritira(Player p) {
        List<ItemStack> lista = daRitirare(p.getUniqueId());
        if (lista.isEmpty()) {
            plugin.invia(p, "niente-da-ritirare");
            return;
        }
        List<ItemStack> presi = new ArrayList<>();
        int posti = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (s == null || s.getType() == Material.AIR) {
                posti++;
            }
        }
        List<ItemStack> restano = new ArrayList<>(lista);
        while (!restano.isEmpty() && presi.size() < posti) {
            presi.add(restano.remove(0));
        }
        if (presi.isEmpty()) {
            plugin.invia(p, "inventario-pieno");
            return;
        }
        mettiDaRitirare(p.getUniqueId(), restano);
        if (!dati.salva()) {
            mettiDaRitirare(p.getUniqueId(), lista);
            plugin.invia(p, "errore-salvataggio");
            return;
        }
        presi.forEach(item -> Oggetti.dai(p, item));
        p.saveData();
        plugin.invia(p, "ritirati", WestEconomia.val("quantita", presi.size()),
                WestEconomia.val("restano", restano.size()));
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) {
                return;
            }
            String chiave = "incassi." + p.getUniqueId();
            double incassi = dati.yml().getDouble(chiave);
            if (incassi > 0) {
                plugin.invia(p, "incassi-offline", WestEconomia.val("prezzo", Cifre.soldi(incassi)));
                dati.yml().set(chiave, null);
                dati.salva();
            }
            if (!daRitirare(p.getUniqueId()).isEmpty()) {
                plugin.invia(p, "promemoria-ritiro");
            }
        }, 60L);
    }
}
