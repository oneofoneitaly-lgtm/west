package it.westsmp.economia;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Gui;
import it.westsmp.common.WestPlugin;

/** Shop, aste, vendita rapida e scambi di WestSMP. */
public final class WestEconomia extends WestPlugin {

    private Vendita vendita;
    private Scambi scambi;

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        Shop shop = new Shop(this);
        vendita = new Vendita(this, shop);
        Aste aste = new Aste(this);
        scambi = new Scambi(this);

        getServer().getPluginManager().registerEvents(vendita, this);
        getServer().getPluginManager().registerEvents(aste, this);
        getServer().getPluginManager().registerEvents(scambi, this);

        comandoGiocatore("shop", (p, a) -> shop.apri(p), (s, a) -> java.util.List.of());
        comandoGiocatore("vendi", vendita::comando,
                (s, a) -> a.length == 1 ? java.util.List.of("mano") : java.util.List.of());
        comandoGiocatore("ah", aste::comando,
                (s, a) -> a.length == 1 ? java.util.List.of("vendi", "ritira", "miei") : java.util.List.of());
        comandoGiocatore("scambia", scambi::comando, (s, a) -> null);
        comando("westeconomia", new ComandoReload(this));
    }

    @Override
    public void onDisable() {
        // gli oggetti nei menu aperti tornano ai proprietari
        if (vendita != null) {
            vendita.chiudiTutti();
        }
        if (scambi != null) {
            scambi.annullaTutti();
        }
        Gui.chiudiTutti();
    }
}
