package it.westsmp.common;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Menu a inventario: ogni clic è annullato (niente oggetti spostati per sbaglio)
 * e passato all'azione del pulsante. Le azioni partono al tick successivo.
 */
public class Gui implements InventoryHolder {

    public record Clic(Player giocatore, ClickType tipo, int slot) {
    }

    private final Inventory inventario;
    private final Map<Integer, Consumer<Clic>> azioni = new HashMap<>();
    private BiConsumer<Player, Integer> proprio;
    private Consumer<Player> chiusura;

    public Gui(int righe, Component titolo) {
        this.inventario = Bukkit.createInventory(this, righe * 9, titolo);
    }

    @Override
    public Inventory getInventory() {
        return inventario;
    }

    public void metti(int slot, ItemStack item) {
        inventario.setItem(slot, item);
        azioni.remove(slot);
    }

    public void metti(int slot, ItemStack item, Consumer<Clic> azione) {
        inventario.setItem(slot, item);
        azioni.put(slot, azione);
    }

    public void svuota() {
        inventario.clear();
        azioni.clear();
    }

    /** Clic su uno slot dell'inventario del giocatore mentre il menu è aperto. */
    public void suInventarioProprio(BiConsumer<Player, Integer> azione) {
        this.proprio = azione;
    }

    public void allaChiusura(Consumer<Player> azione) {
        this.chiusura = azione;
    }

    public void apri(Player p) {
        p.openInventory(inventario);
    }

    public boolean aperta(Player p) {
        return p.getOpenInventory().getTopInventory().getHolder() == this;
    }

    public static ItemStack vuoto(WestPlugin plugin) {
        return Oggetti.crea(plugin, Material.GRAY_STAINED_GLASS_PANE, " ");
    }

    /** Chiude tutti i menu di questo plugin (da chiamare in onDisable). */
    public static void chiudiTutti() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Gui gui) {
                if (gui.chiusura != null) {
                    Consumer<Player> azione = gui.chiusura;
                    gui.chiusura = null;
                    azione.accept(p);
                }
                p.closeInventory();
            }
        }
    }

    /** Un solo ascoltatore per plugin. */
    public static final class Gestore implements Listener {

        private final Plugin plugin;

        public Gestore(Plugin plugin) {
            this.plugin = plugin;
        }

        @EventHandler
        public void clic(InventoryClickEvent event) {
            if (!(event.getView().getTopInventory().getHolder() instanceof Gui gui)) {
                return;
            }
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player p)) {
                return;
            }
            ClickType tipo = event.getClick();
            int slot = event.getRawSlot();
            if (slot < 0 || tipo == ClickType.DOUBLE_CLICK) {
                return;
            }
            boolean sopra = slot < gui.inventario.getSize();
            Consumer<Clic> azione = sopra ? gui.azioni.get(slot) : null;
            int proprioSlot = event.getSlot();
            if (sopra ? azione == null : gui.proprio == null) {
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!p.isOnline() || !gui.aperta(p)) {
                    return;
                }
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.3f);
                if (sopra) {
                    // il pulsante potrebbe essere cambiato nel frattempo
                    if (gui.azioni.get(slot) == azione) {
                        azione.accept(new Clic(p, tipo, slot));
                    }
                } else {
                    gui.proprio.accept(p, proprioSlot);
                }
            });
        }

        @EventHandler
        public void trascina(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder() instanceof Gui) {
                event.setCancelled(true);
            }
        }

        @EventHandler
        public void chiudi(InventoryCloseEvent event) {
            if (event.getInventory().getHolder() instanceof Gui gui && gui.chiusura != null
                    && event.getPlayer() instanceof Player p) {
                gui.chiusura.accept(p);
            }
        }
    }
}
