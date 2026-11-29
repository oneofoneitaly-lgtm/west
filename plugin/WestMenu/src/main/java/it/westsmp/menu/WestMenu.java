package it.westsmp.menu;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WestMenu extends WestPlugin implements Listener, TabExecutor {

    /** Identifica il nostro inventario e ricorda il comando di ogni slot. */
    private static final class Menu implements InventoryHolder {
        private final Map<Integer, String> comandi = new HashMap<>();
        private Inventory inventario;

        @Override
        public Inventory getInventory() {
            return inventario;
        }
    }

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(this, this);
        comando("menu", this);
        comando("westmenu", new ComandoReload(this));
        Luoghi luoghi = new Luoghi(this);
        getServer().getPluginManager().registerEvents(new it.westsmp.common.Gui.Gestore(this), this);
        Case case_ = new Case(this);
        getServer().getPluginManager().registerEvents(case_, this);
        comandoGiocatore("case", (p, a) -> case_.apri(p, 0), (s, a) -> List.of());
        comandoGiocatore("luoghi", (p, a) -> luoghi.apriWarp(p, 0), (s, a) -> List.of());
    }

    @Override
    public void onDisable() {
        it.westsmp.common.Gui.chiudiTutti();
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                p.closeInventory();
            }
        }
    }

    private void apri(Player p) {
        int righe = Math.max(1, Math.min(6, getConfig().getInt("righe", 5)));
        Menu menu = new Menu();
        Inventory inv = getServer().createInventory(menu, righe * 9, testo(getConfig().getString("titolo")));
        menu.inventario = inv;

        Material sfondo = Material.matchMaterial(getConfig().getString("riempitivo", ""));
        if (sfondo != null) {
            ItemStack vetro = oggetto(sfondo, Component.empty(), List.of());
            for (int i = 0; i < inv.getSize(); i++) {
                inv.setItem(i, vetro);
            }
        }

        ConfigurationSection sezione = getConfig().getConfigurationSection("oggetti");
        if (sezione != null) {
            for (String chiave : sezione.getKeys(false)) {
                ConfigurationSection voce = sezione.getConfigurationSection(chiave);
                if (voce == null) {
                    continue;
                }
                int slot = voce.getInt("slot", -1);
                Material materiale = Material.matchMaterial(voce.getString("materiale", "STONE"));
                if (slot < 0 || slot >= inv.getSize() || materiale == null) {
                    getLogger().warning("Voce del menu non valida: " + chiave);
                    continue;
                }
                List<Component> descrizione = new ArrayList<>();
                for (String riga : voce.getStringList("descrizione")) {
                    descrizione.add(senzaCorsivo(testo(riga)));
                }
                inv.setItem(slot, oggetto(materiale,
                        senzaCorsivo(testo(voce.getString("nome", chiave))), descrizione));
                String comando = voce.getString("comando");
                if (comando != null && !comando.isBlank()) {
                    menu.comandi.put(slot, comando);
                }
            }
        }
        p.openInventory(inv);
        p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.6f, 1.3f);
    }

    private static Component senzaCorsivo(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static ItemStack oggetto(Material materiale, Component nome, List<Component> descrizione) {
        ItemStack item = new ItemStack(materiale);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(nome);
        meta.lore(descrizione);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void clic(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) {
            return;
        }
        event.setCancelled(true);
        HumanEntity chi = event.getWhoClicked();
        String comando = menu.comandi.get(event.getRawSlot());
        if (!(chi instanceof Player p) || comando == null) {
            return;
        }
        // La chiusura e il comando avvengono al tick dopo, fuori dall'evento di clic
        getServer().getScheduler().runTask(this, () -> {
            if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != menu) {
                return;
            }
            p.closeInventory();
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
            esegui(p, comando);
        });
    }

    /** Esegue il comando passando dall'evento, così WestCombat può bloccarlo in combattimento. */
    void esegui(Player p, String comando) {
        PlayerCommandPreprocessEvent controllo = new PlayerCommandPreprocessEvent(p, "/" + comando);
        getServer().getPluginManager().callEvent(controllo);
        if (!controllo.isCancelled()) {
            p.performCommand(controllo.getMessage().substring(1));
        }
    }

    @EventHandler
    public void trascina(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void scambia(PlayerSwapHandItemsEvent event) {
        if (event.getPlayer().isSneaking() && getConfig().getBoolean("apri-con-shift-f", true)) {
            event.setCancelled(true);
            apri(event.getPlayer());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player p) {
            apri(p);
        } else {
            invia(sender, "solo-giocatori");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
