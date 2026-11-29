package it.westsmp.common;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.function.Consumer;

/**
 * Menu disegnati dal resource pack: lo sfondo è un carattere nel titolo e sopra
 * i pulsanti grandi ci sono oggetti invisibili che si possono cliccare.
 * I disegni si fanno in strumenti/genera_pack.py.
 */
public final class Sfondo {

    public static final String PASS = "";
    public static final String LIVELLI = "";
    public static final String GIORNALIERO = "";
    public static final String MISSIONI = "";
    public static final String PREMI = "";
    public static final String VIP = "";
    /** tutti i menu disegnati sono alti 6 righe */
    public static final int RIGHE = 6;

    private Sfondo() {
    }

    /** Un menu vuoto con lo sfondo scelto. */
    public static Gui menu(WestPlugin plugin, String disegno) {
        //  sposta il disegno a sinistra, fino al bordo del menu
        return new Gui(RIGHE, plugin.testo("<white><font:westsmp:gui>" + disegno));
    }

    /** Un oggetto che non si vede: restano il nome e la descrizione passandoci sopra. */
    public static ItemStack invisibile(WestPlugin plugin, String nome, List<String> righe) {
        ItemStack item = Oggetti.crea(plugin, new ItemStack(Material.PAPER), nome, righe);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString("westsmp:vuoto"));
        item.setItemMeta(meta);
        return item;
    }

    /** Rende cliccabile un rettangolo di slot (colonna 0-8, riga 0-5). */
    public static void area(Gui gui, int colonna, int riga, int larghezza, int altezza, ItemStack item,
                            Consumer<Gui.Clic> azione) {
        for (int r = riga; r < riga + altezza; r++) {
            for (int c = colonna; c < colonna + larghezza; c++) {
                int slot = r * 9 + c;
                if (azione == null) {
                    gui.metti(slot, item);
                } else {
                    gui.metti(slot, item, azione);
                }
            }
        }
    }
}
