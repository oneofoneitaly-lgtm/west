package it.westsmp.extra;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.WestPlugin;

import java.io.File;
import java.util.List;

/** Banca, posti a sedere, teste, vita dei mostri, bottiglie di esperienza e booster. */
public final class WestExtra extends WestPlugin {

    private Banca banca;
    private Sedie sedie;
    private Danni danni;
    private Booster booster;
    private Riavvii riavvii;

    @Override
    protected void avvia() {
        banca = new Banca(this, Dati.apri(new File(getDataFolder(), "banca.yml")));
        sedie = new Sedie(this);
        danni = new Danni(this);
        booster = new Booster(this, Dati.apri(new File(getDataFolder(), "booster.yml")));
        Bottiglie bottiglie = new Bottiglie(this);
        for (var ascoltatore : List.of(sedie, danni, booster, bottiglie, new Teste(this))) {
            getServer().getPluginManager().registerEvents(ascoltatore, this);
        }
        comandoGiocatore("banca", banca::comando, (s, a) -> a.length == 1
                ? List.of("deposita", "preleva", "saldo") : a.length == 2 ? List.of("tutto") : List.of());
        comandoGiocatore("siediti", (p, a) -> sedie.siedi(p), (s, a) -> List.of());
        comandoGiocatore("danni", (p, a) -> danni.cambia(p), (s, a) -> List.of());
        comandoGiocatore("bottiglia", bottiglie::comando, (s, a) -> a.length == 1 ? List.of("tutto") : List.of());
        comando("booster", booster::comando, (s, a) -> a.length == 1 ? List.of("compra") : List.of());
        riavvii = new Riavvii(this);
        comando("riavvio", riavvii::comando, (s, a) -> a.length == 1 && s.hasPermission("westextra.admin")
                ? List.of("5", "10", "30", "annulla") : List.of());
        getServer().getScheduler().runTaskTimer(this, riavvii::tic, 20L, 20L);
        comando("westextra", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, booster::aggiorna, 20L, 20L);
    }

    @Override
    protected void ricarica() {
        booster.aggiorna();
    }

    @Override
    public void onDisable() {
        if (riavvii != null) {
            riavvii.chiudi();
        }
        if (sedie != null) {
            sedie.spegni();
        }
        if (danni != null) {
            danni.spegni();
        }
        if (booster != null) {
            booster.spegni();
        }
    }
}
