package it.westsmp.hub;

import it.westsmp.common.Gui;
import it.westsmp.common.Sfondo;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Il menu disegnato per scegliere la modalità. */
final class Menu {

    private final WestHub plugin;

    Menu(WestHub plugin) {
        this.plugin = plugin;
    }

    void apri(Player p) {
        Gui gui = Sfondo.menu(plugin, Sfondo.MODALITA);
        List<String> righe = new ArrayList<>();
        for (String riga : plugin.getConfig().getStringList("smp.descrizione")) {
            righe.add(riga.replace("<online>", String.valueOf(plugin.giocatoriSmp())));
        }
        ItemStack carta = Sfondo.invisibile(plugin, plugin.getConfig().getString("smp.nome", "SMP"), righe);
        // la carta dell'SMP: le cinque colonne al centro
        Sfondo.area(gui, 2, 0, 5, Sfondo.RIGHE, carta, clic -> plugin.ingresso().smp(clic.giocatore()));
        gui.apri(p);
    }
}
