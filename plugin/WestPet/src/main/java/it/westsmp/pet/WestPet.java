package it.westsmp.pet;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.WestPlugin;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.io.File;
import java.util.List;

/** Pet che seguono il padrone e cavallo personale. */
public final class WestPet extends WestPlugin {

    private Famigli famigli;
    private Cavalli cavalli;

    @Override
    protected void avvia() {
        Dati dati = Dati.apri(new File(getDataFolder(), "pet.yml"));
        famigli = new Famigli(this, dati);
        cavalli = new Cavalli(this, dati);
        for (Listener l : List.of(famigli, cavalli, new Protezione(this), new Gui.Gestore(this))) {
            getServer().getPluginManager().registerEvents(l, this);
        }
        comandoGiocatore("pet", famigli::comando, (s, a) -> a.length == 1 ? List.of("nome", "via") : List.of());
        comandoGiocatore("cavallo", cavalli::comando, (s, a) -> a.length == 1 ? List.of("menu", "via") : List.of());
        comando("westpet", new it.westsmp.common.ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, famigli::segui, 20L, 10L);
        getServer().getScheduler().runTaskTimer(this, cavalli::controlla, 20L, 20L);
    }

    @Override
    protected void ricarica() {
        famigli.togliTutti();
    }

    @Override
    public void onDisable() {
        if (famigli != null) {
            famigli.togliTutti();
            cavalli.togliTutti();
        }
        Gui.chiudiTutti();
    }

    /** "Sei sicuro?" prima di spendere soldi. */
    void conferma(Player p, String cosa, double prezzo, Runnable si) {
        Gui gui = new Gui(3, testo("<dark_green><bold>Confermi l'acquisto?"));
        gui.metti(11, Oggetti.crea(this, Material.LIME_STAINED_GLASS_PANE, "<green><bold>Compra",
                "<gray>" + cosa, "<gray>Prezzo: <gold>" + Cifre.soldi(prezzo)), clic -> {
            clic.giocatore().closeInventory();
            si.run();
        });
        gui.metti(15, Oggetti.crea(this, Material.RED_STAINED_GLASS_PANE, "<red><bold>Annulla"),
                clic -> clic.giocatore().closeInventory());
        gui.apri(p);
    }
}
