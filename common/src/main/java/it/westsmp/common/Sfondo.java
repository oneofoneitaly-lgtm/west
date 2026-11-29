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

    public static final String PASS = disegno(0);
    public static final String LIVELLI = disegno(1);
    public static final String GIORNALIERO = disegno(2);
    public static final String MISSIONI = disegno(3);
    public static final String PREMI = disegno(4);
    public static final String VIP = disegno(5);
    public static final String CASE = disegno(6);
    public static final String MODALITA = disegno(7);
    /** tutti i menu disegnati sono alti 6 righe */
    public static final int RIGHE = 6;

    private Sfondo() {
    }

    /**
     * Il disegno del menu numero n è fatto di quattro caratteri: due in alto, poi si torna
     * a capo (\uF8C1) e due sotto; \uF801 toglie il pixel che il gioco lascia fra i caratteri.
     */
    private static String disegno(int numero) {
        char c = (char) (0xE210 + numero * 4);
        return "" + c + '\uF801' + (char) (c + 1) + '\uF8C1' + (char) (c + 2) + '\uF801' + (char) (c + 3);
    }

    /** Un menu vuoto con lo sfondo scelto. */
    public static Gui menu(WestPlugin plugin, String disegno) {
        // \uF810 sposta il disegno a sinistra, fino al suo bordo
        return new Gui(RIGHE, plugin.testo("<white><font:westsmp:gui>\uF810" + disegno));
    }

    /** Un oggetto che mostra un'icona della resource pack, con nome e descrizione. */
    public static ItemStack icona(WestPlugin plugin, String modello, String nome, List<String> righe) {
        ItemStack item = Oggetti.crea(plugin, new ItemStack(Material.PAPER), nome, righe);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString("westsmp:" + modello));
        item.setItemMeta(meta);
        return item;
    }

    /** Un oggetto che non si vede: restano il nome e la descrizione passandoci sopra. */
    public static ItemStack invisibile(WestPlugin plugin, String nome, List<String> righe) {
        return icona(plugin, "vuoto", nome, righe);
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
