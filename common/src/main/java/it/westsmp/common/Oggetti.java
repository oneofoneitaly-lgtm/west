package it.westsmp.common;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Creazione e consegna di oggetti. */
public final class Oggetti {

    private Oggetti() {
    }

    public static ItemStack crea(WestPlugin plugin, Material materiale, String nome, String... descrizione) {
        return crea(plugin, new ItemStack(materiale), nome, List.of(descrizione));
    }

    /** Dà nome e descrizione (testi MiniMessage) a una copia dell'oggetto. */
    public static ItemStack crea(WestPlugin plugin, ItemStack base, String nome, List<String> descrizione) {
        ItemStack item = base.clone();
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(dritto(plugin.testo(nome)));
        List<Component> righe = new ArrayList<>();
        for (String riga : descrizione) {
            righe.add(dritto(plugin.testo(riga)));
        }
        meta.lore(righe);
        item.setItemMeta(meta);
        return item;
    }

    public static Component dritto(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Mette l'oggetto nell'inventario; quello che non ci sta cade ai piedi del giocatore. */
    public static void dai(Player p, ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return;
        }
        // un giocatore morto perderebbe l'inventario: si lascia a terra
        if (p.isDead()) {
            p.getWorld().dropItemNaturally(p.getLocation(), item.clone());
            return;
        }
        for (ItemStack resto : p.getInventory().addItem(item.clone()).values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), resto);
        }
    }

    public static boolean haPosto(Player p) {
        return p.getInventory().firstEmpty() >= 0;
    }
}
