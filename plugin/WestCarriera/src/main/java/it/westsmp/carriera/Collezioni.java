package it.westsmp.carriera;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Set di oggetti da completare consegnandoli un po' alla volta. */
final class Collezioni {

    private final WestCarriera plugin;
    private final Dati dati;

    Collezioni(WestCarriera plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    /** Gli insiemi del config del server, o quelli di serie se il config è precedente. */
    private ConfigurationSection insiemi() {
        if (plugin.getConfig().isSet("collezioni.insiemi")) {
            return plugin.getConfig().getConfigurationSection("collezioni.insiemi");
        }
        return plugin.getConfig().getDefaults() == null ? null
                : plugin.getConfig().getDefaults().getConfigurationSection("collezioni.insiemi");
    }

    private Map<Material, Integer> richiesti(ConfigurationSection insieme) {
        Map<Material, Integer> lista = new LinkedHashMap<>();
        for (String voce : insieme.getStringList("oggetti")) {
            String[] p = voce.split(":");
            Material m = Material.matchMaterial(p[0].trim());
            int quanti = p.length > 1 ? it.westsmp.common.Cifre.intero(p[1], 0) : 1;
            if (m != null && quanti > 0) {
                lista.put(m, quanti);
            }
        }
        return lista;
    }

    private static String base(Player p, String id) {
        return "giocatori." + p.getUniqueId() + "." + id + ".";
    }

    private int consegnati(Player p, String id, Material m) {
        return dati.yml().getInt(base(p, id) + m.name());
    }

    private boolean completata(Player p, String id) {
        return dati.yml().getBoolean(base(p, id) + "completata");
    }

    void apri(Player p) {
        ConfigurationSection tutti = insiemi();
        Gui gui = new Gui(3, plugin.testo(plugin.getConfig().getString("collezioni.titolo",
                "<dark_gray>Collezioni")));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(plugin));
        }
        if (tutti != null) {
            List<String> ids = new ArrayList<>(tutti.getKeys(false));
            int[] posti = {11, 12, 13, 14, 15, 10, 16, 2, 3, 4, 5, 6, 20, 21, 22, 23, 24};
            for (int i = 0; i < Math.min(ids.size(), posti.length); i++) {
                String id = ids.get(i);
                ConfigurationSection s = tutti.getConfigurationSection(id);
                if (s == null) {
                    continue;
                }
                long fatti = 0;
                long totale = 0;
                for (Map.Entry<Material, Integer> e : richiesti(s).entrySet()) {
                    fatti += Math.min(e.getValue(), consegnati(p, id, e.getKey()));
                    totale += e.getValue();
                }
                Material icona = Material.matchMaterial(s.getString("icona", "CHEST"));
                List<String> righe = List.of(
                        completata(p, id) ? "<green>Completata!" : "<gray>Fatto: <white>"
                                + (totale == 0 ? 0 : fatti * 100 / totale) + "%",
                        "<gray>Premio: <gold>" + it.westsmp.common.Cifre.soldi(s.getDouble("premio.soldi"))
                                + " <gray>e chiavi",
                        " ", "<yellow>Clicca per vedere");
                gui.metti(posti[i], Oggetti.crea(plugin, new ItemStack(icona == null ? Material.CHEST : icona),
                        s.getString("nome", id), righe), clic -> dettaglio(clic.giocatore(), id));
            }
        }
        gui.apri(p);
    }

    private void dettaglio(Player p, String id) {
        ConfigurationSection tutti = insiemi();
        ConfigurationSection s = tutti == null ? null : tutti.getConfigurationSection(id);
        if (s == null) {
            return;
        }
        Gui gui = new Gui(3, plugin.testo(s.getString("nome", id)));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(plugin));
        }
        int slot = 9;
        for (Map.Entry<Material, Integer> e : richiesti(s).entrySet()) {
            if (slot >= 18) {
                break;
            }
            int fatti = Math.min(e.getValue(), consegnati(p, id, e.getKey()));
            boolean pieno = fatti >= e.getValue() || completata(p, id);
            ItemStack icona = new ItemStack(e.getKey());
            ItemMeta meta = icona.getItemMeta();
            List<Component> righe = new ArrayList<>();
            righe.add(Oggetti.dritto(plugin.testo(pieno ? "<green>Completo" : "<gray>Consegnati <white>" + fatti
                    + "/" + e.getValue())));
            if (!pieno) {
                righe.add(Oggetti.dritto(plugin.testo("<yellow>Clicca per consegnare")));
            }
            meta.lore(righe);
            meta.setEnchantmentGlintOverride(pieno);
            icona.setItemMeta(meta);
            gui.metti(slot++, icona, clic -> consegna(clic.giocatore(), id, e.getKey()));
        }
        gui.metti(22, Oggetti.crea(plugin, Material.HOPPER, "<green><bold>Consegna tutto",
                "<gray>Dà tutto quello che serve", "<gray>e che hai nell'inventario",
                "<red>Gli oggetti consegnati spariscono"), clic -> consegna(clic.giocatore(), id, null));
        gui.metti(18, Oggetti.crea(plugin, Material.ARROW, "<gray>Indietro"), clic -> apri(clic.giocatore()));
        gui.apri(p);
    }

    /** @param solo il materiale da consegnare, oppure null per tutti */
    private void consegna(Player p, String id, Material solo) {
        ConfigurationSection tutti = insiemi();
        ConfigurationSection s = tutti == null ? null : tutti.getConfigurationSection(id);
        if (s == null || completata(p, id)) {
            return;
        }
        if (p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff")
                || p.getGameMode() == org.bukkit.GameMode.CREATIVE) {
            plugin.invia(p, "collezione-non-qui");
            return;
        }
        Map<Material, Integer> richiesti = richiesti(s);
        ItemStack[] zaino = p.getInventory().getStorageContents();
        int totale = 0;
        for (Map.Entry<Material, Integer> e : richiesti.entrySet()) {
            Material m = e.getKey();
            if (solo != null && solo != m) {
                continue;
            }
            int mancano = e.getValue() - consegnati(p, id, m);
            for (ItemStack item : zaino) {
                // gli oggetti rinominati o speciali non si consegnano per sbaglio
                if (mancano <= 0) {
                    break;
                }
                if (item == null || item.getType() != m
                        || item.getItemMeta() != null && item.getItemMeta().hasDisplayName()) {
                    continue;
                }
                int n = Math.min(mancano, item.getAmount());
                item.setAmount(item.getAmount() - n);
                mancano -= n;
                totale += n;
                dati.yml().set(base(p, id) + m.name(), consegnati(p, id, m) + n);
            }
        }
        if (totale == 0) {
            plugin.invia(p, "collezione-niente");
            return;
        }
        boolean finita = !richiesti.isEmpty() && richiesti.entrySet().stream()
                .allMatch(e -> consegnati(p, id, e.getKey()) >= e.getValue());
        if (finita) {
            dati.yml().set(base(p, id) + "completata", true);
        }
        p.getInventory().setStorageContents(zaino);
        dati.salva();
        plugin.invia(p, "collezione-consegnati", WestCarriera.val("quanti", totale));
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        if (finita) {
            plugin.premia("collezioni.insiemi." + id + ".premio", p);
            plugin.annuncia("collezione-completata", WestCarriera.val("giocatore", p.getName()),
                    Placeholder.component("collezione", plugin.testo(s.getString("nome", id))));
        }
        dettaglio(p, id);
    }
}
