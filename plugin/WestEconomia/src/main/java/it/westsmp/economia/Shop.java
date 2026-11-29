package it.westsmp.economia;

import it.westsmp.common.Cifre;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** /shop: categorie, acquisto e vendita. I prezzi sono nel config. */
final class Shop {

    private record Merce(Material materiale, double compra, double vendi) {
    }

    private static final int PER_PAGINA = 45;

    private final WestEconomia plugin;

    Shop(WestEconomia plugin) {
        this.plugin = plugin;
    }

    private List<Merce> merci(String categoria) {
        List<Merce> lista = new ArrayList<>();
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("shop." + categoria + ".oggetti");
        if (s == null) {
            return lista;
        }
        for (String chiave : s.getKeys(false)) {
            Material m = Material.matchMaterial(chiave);
            if (m == null) {
                plugin.getLogger().warning("Shop: materiale sconosciuto " + chiave);
                continue;
            }
            double compra = Math.max(0, s.getDouble(chiave + ".compra"));
            double vendi = Math.max(0, s.getDouble(chiave + ".vendi"));
            if (compra > 0 && vendi > compra) {
                // vendere a più di quanto si compra creerebbe soldi infiniti
                plugin.getLogger().warning("Shop: " + chiave + " si venderebbe a più del prezzo di acquisto");
                vendi = 0;
            }
            lista.add(new Merce(m, compra, vendi));
        }
        return lista;
    }

    private List<String> categorie() {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("shop");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    /** Prezzo di vendita di un materiale (0 = non si può vendere). */
    double prezzoVendita(Material materiale) {
        for (String categoria : categorie()) {
            for (Merce m : merci(categoria)) {
                if (m.materiale() == materiale) {
                    return m.vendi();
                }
            }
        }
        return 0;
    }

    void apri(Player p) {
        if (!Soldi.disponibile()) {
            plugin.invia(p, "senza-economia");
            return;
        }
        Gui gui = new Gui(3, plugin.testo("<gold><bold>Shop WestSMP"));
        ItemStack vetro = Gui.vuoto(plugin);
        for (int i = 0; i < 27; i++) {
            gui.metti(i, vetro);
        }
        int[] posti = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        int i = 0;
        for (String categoria : categorie()) {
            if (i >= posti.length) {
                break;
            }
            String base = "shop." + categoria + ".";
            Material icona = Material.matchMaterial(plugin.getConfig().getString(base + "icona", "CHEST"));
            gui.metti(posti[i++], Oggetti.crea(plugin, icona == null ? Material.CHEST : icona,
                    plugin.getConfig().getString(base + "nome", categoria), "<yellow>Clicca per aprire"),
                    clic -> categoria(clic.giocatore(), categoria, 0));
        }
        gui.metti(4, saldo(p));
        gui.apri(p);
    }

    private ItemStack saldo(Player p) {
        return Oggetti.crea(plugin, Material.GOLD_INGOT, "<gold><bold>I tuoi soldi",
                "<yellow>" + Cifre.soldi(Soldi.saldo(p)));
    }

    private void categoria(Player p, String categoria, int pagina) {
        Gui gui = new Gui(6, plugin.testo(plugin.getConfig().getString("shop." + categoria + ".nome", categoria)));
        disegna(gui, p, categoria, pagina);
        gui.apri(p);
    }

    private void disegna(Gui gui, Player p, String categoria, int pagina) {
        gui.svuota();
        List<Merce> lista = merci(categoria);
        for (int i = 0; i < PER_PAGINA; i++) {
            int indice = pagina * PER_PAGINA + i;
            if (indice >= lista.size()) {
                break;
            }
            Merce m = lista.get(indice);
            List<String> righe = new ArrayList<>();
            if (m.compra() > 0) {
                righe.add("<gray>Compra: <green>" + Cifre.soldi(m.compra()));
            }
            if (m.vendi() > 0) {
                righe.add("<gray>Vendi: <gold>" + Cifre.soldi(m.vendi()));
            }
            righe.add(" ");
            if (m.compra() > 0) {
                righe.add("<yellow>Sinistro <gray>compra 1 <dark_gray>(Shift: uno stack)");
            }
            if (m.vendi() > 0) {
                righe.add("<yellow>Destro <gray>vendi 1 <dark_gray>(Shift: tutti)");
            }
            gui.metti(i, Oggetti.crea(plugin, new ItemStack(m.materiale()),
                    "<white>" + Cifre.nome(m.materiale().name()), righe), clic -> {
                if (clic.tipo().isLeftClick() && m.compra() > 0) {
                    compra(clic.giocatore(), m, clic.tipo().isShiftClick() ? m.materiale().getMaxStackSize() : 1);
                } else if (clic.tipo().isRightClick() && m.vendi() > 0) {
                    vendi(clic.giocatore(), m, clic.tipo().isShiftClick() ? Integer.MAX_VALUE : 1);
                }
                gui.getInventory().setItem(49, saldo(clic.giocatore()));
            });
        }
        if (pagina > 0) {
            gui.metti(45, Oggetti.crea(plugin, Material.ARROW, "<yellow>◂ Pagina precedente"),
                    clic -> disegna(gui, clic.giocatore(), categoria, pagina - 1));
        }
        if ((pagina + 1) * PER_PAGINA < lista.size()) {
            gui.metti(53, Oggetti.crea(plugin, Material.ARROW, "<yellow>Pagina successiva"),
                    clic -> disegna(gui, clic.giocatore(), categoria, pagina + 1));
        }
        gui.metti(48, Oggetti.crea(plugin, Material.BARRIER, "<red>Torna alle categorie"),
                clic -> apri(clic.giocatore()));
        gui.metti(49, saldo(p));
    }

    private void compra(Player p, Merce m, int richiesti) {
        int posto = 0;
        ItemStack modello = new ItemStack(m.materiale());
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (s == null || s.getType() == Material.AIR) {
                posto += modello.getMaxStackSize();
            } else if (s.isSimilar(modello)) {
                posto += Math.max(0, s.getMaxStackSize() - s.getAmount());
            }
        }
        int quanti = Math.min(richiesti, posto);
        if (quanti <= 0) {
            plugin.invia(p, "inventario-pieno");
            return;
        }
        double totale = m.compra() * quanti;
        if (!Soldi.togli(p, totale)) {
            plugin.invia(p, "soldi-insufficienti", WestEconomia.val("prezzo", Cifre.soldi(totale)));
            return;
        }
        int rimasti = quanti;
        while (rimasti > 0) {
            int blocco = Math.min(rimasti, modello.getMaxStackSize());
            Oggetti.dai(p, new ItemStack(m.materiale(), blocco));
            rimasti -= blocco;
        }
        plugin.invia(p, "comprato", WestEconomia.val("quantita", quanti),
                WestEconomia.val("oggetto", Cifre.nome(m.materiale().name())),
                WestEconomia.val("prezzo", Cifre.soldi(totale)));
    }

    private void vendi(Player p, Merce m, int massimo) {
        ItemStack[] contenuto = p.getInventory().getStorageContents();
        ItemStack[] prima = new ItemStack[contenuto.length];
        int venduti = 0;
        for (int i = 0; i < contenuto.length; i++) {
            ItemStack s = contenuto[i];
            prima[i] = s == null ? null : s.clone();
            // solo oggetti semplici: mai quelli incantati o rinominati
            if (s == null || s.getType() != m.materiale() || s.hasItemMeta() || venduti >= massimo) {
                continue;
            }
            int presi = Math.min(s.getAmount(), massimo - venduti);
            venduti += presi;
            if (presi == s.getAmount()) {
                contenuto[i] = null;
            } else {
                s.setAmount(s.getAmount() - presi);
            }
        }
        if (venduti == 0) {
            plugin.invia(p, "niente-da-vendere");
            return;
        }
        p.getInventory().setStorageContents(contenuto);
        double totale = m.vendi() * venduti;
        if (!Soldi.aggiungi(p, totale)) {
            p.getInventory().setStorageContents(prima);
            plugin.invia(p, "senza-economia");
            return;
        }
        plugin.invia(p, "venduto", WestEconomia.val("quantita", venduti),
                WestEconomia.val("prezzo", Cifre.soldi(totale)));
    }
}
