package it.westsmp.arsenale;

import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Piazzati;
import it.westsmp.common.WestPlugin;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

/** Incantesimi del West e armi leggendarie. */
public final class WestArsenale extends WestPlugin implements Listener {

    private Armi armi;
    private Incanti incanti;

    @Override
    protected void avvia() {
        armi = new Armi(this);
        incanti = new Incanti(this, armi);
        for (Listener l : List.of(this, armi, incanti, new Gui.Gestore(this), new Piazzati(this))) {
            getServer().getPluginManager().registerEvents(l, this);
        }
        comandoGiocatore("armi", (p, a) -> armi.menu(p), (s, a) -> List.of());
        comandoGiocatore("incanti", (p, a) -> incanti.menu(p), (s, a) -> List.of());
        comando("westarsenale", this::amministra, (s, a) -> a.length == 1 ? List.of("reload", "dai")
                : a.length == 2 ? null : a.length == 3 ? Armi.ID : List.of());
        getServer().getScheduler().runTaskTimer(this, incanti::addosso, 40L, 40L);
    }

    @Override
    public void onDisable() {
        Gui.chiudiTutti();
    }

    private void amministra(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            ricaricaTutto();
            invia(sender, "ricaricato");
            return;
        }
        Player p = args.length == 3 && args[0].equalsIgnoreCase("dai") ? getServer().getPlayerExact(args[1]) : null;
        String arma = args.length == 3 ? args[2].toLowerCase(Locale.ROOT) : "";
        if (p == null || !Armi.ID.contains(arma)) {
            invia(sender, "uso-admin");
            return;
        }
        Oggetti.dai(p, armi.crea(arma));
        invia(sender, "data", val("giocatore", p.getName()), val("arma", arma));
    }

    /** Le armi non si possono consumare nelle ricette. */
    @EventHandler
    public void ricetta(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (armi.quale(item) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }
}
