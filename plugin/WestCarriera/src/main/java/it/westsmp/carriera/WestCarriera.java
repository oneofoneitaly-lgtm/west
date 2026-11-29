package it.westsmp.carriera;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Piazzati;
import it.westsmp.common.WestPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.util.List;

/** La carriera del cowboy: pass stagionale, titoli, abilità e voti. */
public final class WestCarriera extends WestPlugin implements Listener {

    private Abilita abilita;
    private Titoli titoli;
    private Pass pass;

    @Override
    protected void avvia() {
        abilita = new Abilita(this, Dati.apri(new File(getDataFolder(), "abilita.yml")));
        pass = new Pass(this, Dati.apri(new File(getDataFolder(), "pass.yml")));
        titoli = new Titoli(this, Dati.apri(new File(getDataFolder(), "titoli.yml")), abilita);
        Voti voti = new Voti(this, Dati.apri(new File(getDataFolder(), "voti.yml")));
        Collezioni collezioni = new Collezioni(this, Dati.apri(new File(getDataFolder(), "collezioni.yml")));
        comandoGiocatore("collezioni", (p, a) -> collezioni.apri(p), (s, a) -> List.of());
        for (Listener l : List.of(this, new Piazzati(this), abilita, titoli, voti, new Gui.Gestore(this))) {
            getServer().getPluginManager().registerEvents(l, this);
        }
        comando("pass", (s, a) -> {
            if (pass.comandoStaff(s, a)) {
                return;
            }
            if (s instanceof org.bukkit.entity.Player p) {
                pass.comando(p, a);
            } else {
                invia(s, "uso-pass-dai");
            }
        }, (s, a) -> a.length == 1 ? s.hasPermission("westcarriera.admin") ? List.of("livelli", "premium", "dai")
                : List.of("livelli", "premium") : a.length == 2 && a[0].equalsIgnoreCase("dai") ? null : List.of());
        comandoGiocatore("titoli", (p, a) -> titoli.apri(p, 0), (s, a) -> List.of());
        comandoGiocatore("abilita", abilita::comando, (s, a) -> a.length == 1 ? List.of("top")
                : a.length == 2 ? Abilita.NOMI : List.of());
        comando("vota", (s, a) -> voti.comando(s), (s, a) -> List.of());
        comando("votoricevuto", (s, a) -> {
            if (a.length >= 1 && voti.ricevi(a[0], a.length > 1 ? a[1] : "manuale")) {
                invia(s, "voto-registrato", val("giocatore", a[0]));
            } else {
                invia(s, "uso-votoricevuto");
            }
        }, (s, a) -> a.length == 1 ? null : List.of());
        comando("westcarriera", new it.westsmp.common.ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, () -> pass.leggiContatori(), 100L, 400L);
        getServer().getScheduler().runTaskTimer(this, titoli::controlla, 200L, 600L);
        getServer().getScheduler().runTaskTimer(this, pass::minuto, 1200L, 1200L);
        getServer().getScheduler().runTaskTimer(this, this::salva, 1200L, 1200L);
    }

    Pass pass() {
        return pass;
    }

    private void salva() {
        abilita.salva();
        pass.salva();
    }

    @Override
    protected void ricarica() {
        titoli.ricarica();
    }

    @Override
    public void onDisable() {
        if (titoli != null) {
            salva();
        }
        Gui.chiudiTutti();
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        pass.leggiContatori(event.getPlayer());
        pass.dimentica(event.getPlayer().getUniqueId());
        salva();
    }
}
