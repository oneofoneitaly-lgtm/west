package it.westsmp.economia;

import it.westsmp.common.Cifre;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** /vendi: si mettono gli oggetti nel menu e alla chiusura vengono venduti. */
final class Vendita implements Listener {

    private static final class Cestino implements InventoryHolder {
        private Inventory inventario;

        @Override
        public Inventory getInventory() {
            return inventario;
        }
    }

    private final WestEconomia plugin;
    private final Shop shop;

    Vendita(WestEconomia plugin, Shop shop) {
        this.plugin = plugin;
        this.shop = shop;
    }

    void comando(Player p, String[] args) {
        if (!Soldi.disponibile()) {
            plugin.invia(p, "senza-economia");
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("mano")) {
            ItemStack mano = p.getInventory().getItemInMainHand();
            double prezzo = vale(mano);
            if (prezzo <= 0) {
                plugin.invia(p, "non-vendibile");
                return;
            }
            ItemStack copia = mano.clone();
            p.getInventory().setItemInMainHand(null);
            if (!Soldi.aggiungi(p, prezzo)) {
                p.getInventory().setItemInMainHand(copia);
                plugin.invia(p, "senza-economia");
                return;
            }
            p.saveData();
            plugin.invia(p, "venduto", WestEconomia.val("quantita", copia.getAmount()),
                    WestEconomia.val("prezzo", Cifre.soldi(prezzo)));
            return;
        }
        Cestino cestino = new Cestino();
        cestino.inventario = plugin.getServer().createInventory(cestino, 54,
                plugin.testo("<gold><bold>Vendi <dark_gray>(chiudi per incassare)"));
        p.openInventory(cestino.inventario);
    }

    private double vale(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || item.hasItemMeta()) {
            return 0;
        }
        return shop.prezzoVendita(item.getType()) * item.getAmount();
    }

    private void incassa(Player p, Inventory inventario) {
        List<ItemStack> venduti = new ArrayList<>();
        List<ItemStack> resi = new ArrayList<>();
        double totale = 0;
        int quanti = 0;
        for (ItemStack item : inventario.getContents()) {
            if (item == null || item.getType() == Material.AIR) {
                continue;
            }
            double prezzo = p.isDead() ? 0 : vale(item);
            if (prezzo > 0) {
                venduti.add(item.clone());
                totale += prezzo;
                quanti += item.getAmount();
            } else {
                resi.add(item.clone());
            }
        }
        inventario.clear();
        if (totale > 0 && !Soldi.aggiungi(p, totale)) {
            resi.addAll(venduti);
            totale = 0;
        }
        resi.forEach(item -> Oggetti.dai(p, item));
        if (totale > 0) {
            p.saveData();
            plugin.invia(p, "venduto", WestEconomia.val("quantita", quanti),
                    WestEconomia.val("prezzo", Cifre.soldi(totale)));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
        }
        if (!resi.isEmpty()) {
            plugin.invia(p, "restituiti");
        }
    }

    @EventHandler
    public void chiude(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Cestino && event.getPlayer() instanceof Player p) {
            incassa(p, event.getInventory());
        }
    }

    void chiudiTutti() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Inventory sopra = p.getOpenInventory().getTopInventory();
            if (sopra.getHolder() instanceof Cestino) {
                incassa(p, sopra);
                p.closeInventory();
            }
        }
    }
}
