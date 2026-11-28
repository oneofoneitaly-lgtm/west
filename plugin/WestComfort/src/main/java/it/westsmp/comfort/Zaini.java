package it.westsmp.comfort;

import it.westsmp.common.Dati;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * /zaino: un inventario in più per ogni giocatore. Esiste una sola copia in
 * memoria (anche se lo staff la guarda) e viene salvata a ogni chiusura.
 */
final class Zaini implements Listener {

    private static final class Zaino implements InventoryHolder {
        private final UUID proprietario;
        private final Dati dati;
        private Inventory inventario;

        private Zaino(UUID proprietario, Dati dati) {
            this.proprietario = proprietario;
            this.dati = dati;
        }

        @Override
        public Inventory getInventory() {
            return inventario;
        }
    }

    private final WestComfort plugin;
    private final Map<UUID, Zaino> aperti = new HashMap<>();

    Zaini(WestComfort plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin,
                () -> aperti.values().forEach(this::salvaConGiocatori), 600L, 600L);
    }

    private int righe(Player p) {
        for (int n = 6; n > 1; n--) {
            if (p.hasPermission("westzaino.righe." + n)) {
                return n;
            }
        }
        return Math.max(1, Math.min(6, plugin.getConfig().getInt("zaino.righe-base", 1)));
    }

    void comando(Player p, String[] args) {
        if (args.length == 0) {
            apri(p, p.getUniqueId(), p.getName(), righe(p));
            return;
        }
        if (!p.hasPermission("westzaino.altri")) {
            plugin.invia(p, "senza-permesso");
            return;
        }
        OfflinePlayer altro = plugin.getServer().getOfflinePlayerIfCached(args[0]);
        if (altro == null) {
            plugin.invia(p, "giocatore-non-trovato");
            return;
        }
        apri(p, altro.getUniqueId(), args[0], 1);
    }

    private void apri(Player chi, UUID proprietario, String nome, int righe) {
        Zaino z = aperti.get(proprietario);
        if (z == null) {
            try {
                z = carica(proprietario, nome, righe);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "Zaino illeggibile: " + proprietario, e);
                plugin.invia(chi, "zaino-errore");
                return;
            }
            aperti.put(proprietario, z);
        }
        chi.openInventory(z.inventario);
        chi.playSound(chi.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 1f);
    }

    private Zaino carica(UUID proprietario, String nome, int righe) {
        Dati dati = Dati.apri(new File(plugin.getDataFolder(), "zaini/" + proprietario + ".yml"));
        Map<Integer, ItemStack> oggetti = new HashMap<>();
        ConfigurationSection s = dati.yml().getConfigurationSection("oggetti");
        if (s != null) {
            for (String chiave : s.getKeys(false)) {
                ItemStack item = s.getItemStack(chiave);
                if (item == null) {
                    throw new IllegalStateException("Oggetto illeggibile nella casella " + chiave);
                }
                int slot = Integer.parseInt(chiave);
                oggetti.put(slot, item);
                // se il rango è calato, gli oggetti già dentro restano raggiungibili
                righe = Math.max(righe, slot / 9 + 1);
            }
        }
        Zaino z = new Zaino(proprietario, dati);
        z.inventario = plugin.getServer().createInventory(z, Math.min(6, righe) * 9,
                plugin.testo("<#c8864a><bold>Zaino di <nome>", WestComfort.val("nome", nome)));
        oggetti.forEach(z.inventario::setItem);
        return z;
    }

    private void salva(Zaino z) {
        z.dati.yml().set("oggetti", null);
        ItemStack[] contenuto = z.inventario.getContents();
        for (int i = 0; i < contenuto.length; i++) {
            if (contenuto[i] != null && contenuto[i].getType() != Material.AIR) {
                z.dati.yml().set("oggetti." + i, contenuto[i]);
            }
        }
        if (!z.dati.salva()) {
            plugin.getLogger().severe("Impossibile salvare lo zaino di " + z.proprietario);
        }
    }

    /** Zaino e inventario di chi lo sta usando vanno salvati insieme. */
    private void salvaConGiocatori(Zaino z) {
        salva(z);
        z.inventario.getViewers().forEach(v -> {
            if (v instanceof Player p) {
                p.saveData();
            }
        });
    }

    @EventHandler
    public void chiude(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof Zaino z)) {
            return;
        }
        salva(z);
        // il salvataggio del giocatore va di pari passo con quello dello zaino
        if (event.getPlayer() instanceof Player p) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline()) {
                    p.saveData();
                }
                if (z.inventario.getViewers().isEmpty() && aperti.get(z.proprietario) == z) {
                    salva(z);
                    aperti.remove(z.proprietario);
                }
            });
        }
    }

    void chiudiTutti() {
        for (Zaino z : new ArrayList<>(aperti.values())) {
            new ArrayList<>(z.inventario.getViewers()).forEach(v -> v.closeInventory());
            salva(z);
        }
        aperti.clear();
    }
}
