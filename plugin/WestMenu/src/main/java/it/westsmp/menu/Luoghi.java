package it.westsmp.menu;

import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** I warp di Essentials come icone, letti senza dipendere dalle sue librerie. */
final class Luoghi {

    private static final int PER_PAGINA = 45;

    private final WestMenu plugin;

    Luoghi(WestMenu plugin) {
        this.plugin = plugin;
    }

    static Object chiama(Object su, String metodo, Class<?> tipo, Object valore) {
        try {
            return tipo == null ? su.getClass().getMethod(metodo).invoke(su)
                    : su.getClass().getMethod(metodo, tipo).invoke(su, valore);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    static Plugin essentials(WestMenu plugin) {
        Plugin e = plugin.getServer().getPluginManager().getPlugin("Essentials");
        return e != null && e.isEnabled() ? e : null;
    }

    private static List<String> nomi(Object elenco) {
        List<String> lista = new ArrayList<>();
        if (elenco instanceof Collection<?> c) {
            for (Object o : c) {
                lista.add(String.valueOf(o));
            }
        }
        lista.sort(String.CASE_INSENSITIVE_ORDER);
        return lista;
    }

    void apriWarp(Player p, int pagina) {
        Plugin ess = essentials(plugin);
        Object warps = ess == null ? null : chiama(ess, "getWarps", null, null);
        Object elenco = warps == null ? null : chiama(warps, "getList", null, null);
        if (elenco == null) {
            plugin.invia(p, "senza-essentials");
            return;
        }
        List<String> lista = nomi(elenco);
        if (lista.isEmpty()) {
            plugin.invia(p, "nessun-warp");
            return;
        }
        mostra(p, pagina, lista, nome -> chiama(warps, "getWarp", String.class, nome));
    }

    private Material icona(String nome, Object luogo, Material altrimenti) {
        String scelta = plugin.getConfig().getString("luoghi.icone." + nome.toLowerCase(Locale.ROOT));
        Material m = scelta == null ? null : Material.matchMaterial(scelta);
        if (m != null) {
            return m;
        }
        // altrimenti l'icona dice in che mondo si trova
        if (luogo instanceof Location l && l.getWorld() != null) {
            World.Environment tipo = l.getWorld().getEnvironment();
            if (tipo == World.Environment.NETHER) {
                return Material.NETHERRACK;
            }
            if (tipo == World.Environment.THE_END) {
                return Material.END_STONE;
            }
        }
        return altrimenti;
    }

    private void mostra(Player p, int pagina, List<String> nomi, Function<String, Object> luogo) {
        int pagine = (nomi.size() + PER_PAGINA - 1) / PER_PAGINA;
        int n = Math.max(0, Math.min(pagina, pagine - 1));
        int inPagina = Math.min(PER_PAGINA, nomi.size() - n * PER_PAGINA);
        int righe = pagine > 1 ? 6 : Math.max(1, (inPagina + 8) / 9);
        Gui gui = new Gui(righe, plugin.testo(plugin.getConfig().getString("luoghi.titolo-warp",
                "<dark_gray>Warp")));
        for (int i = 0; i < inPagina; i++) {
            String nome = nomi.get(n * PER_PAGINA + i);
            Object dove = luogo.apply(nome);
            ItemStack item = new ItemStack(icona(nome, dove, Material.ENDER_PEARL));
            ItemMeta meta = item.getItemMeta();
            meta.displayName(Oggetti.dritto(Component.text(nome, NamedTextColor.GOLD)));
            List<Component> descrizione = new ArrayList<>();
            descrizione.add(Oggetti.dritto(plugin.testo("<yellow>Clicca per andarci")));
            meta.lore(descrizione);
            item.setItemMeta(meta);
            gui.metti(i, item, clic -> {
                clic.giocatore().closeInventory();
                // come se lo scrivesse lui: valgono blocchi in combattimento, permessi e attese
                plugin.esegui(clic.giocatore(), "warp " + nome);
            });
        }
        if (pagine > 1) {
            if (n > 0) {
                gui.metti(45, Oggetti.crea(plugin, Material.ARROW, "<gray>Pagina precedente"),
                        clic -> apriWarp(clic.giocatore(), n - 1));
            }
            if (n < pagine - 1) {
                gui.metti(53, Oggetti.crea(plugin, Material.ARROW, "<gray>Pagina successiva"),
                        clic -> apriWarp(clic.giocatore(), n + 1));
            }
        }
        gui.apri(p);
    }
}
