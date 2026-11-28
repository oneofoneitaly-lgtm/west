package it.westsmp.staff;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Gui;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** Strumenti dello staff: staff mode, controlli, segnalazioni e punizioni. */
public final class WestStaff extends WestPlugin {

    private Modalita modalita;

    @Override
    protected void avvia() {
        modalita = new Modalita(this);
        Controllo controllo = new Controllo(this);
        Punizioni punizioni = new Punizioni(this);
        Segnalazioni segnalazioni = new Segnalazioni(this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        getServer().getPluginManager().registerEvents(modalita, this);
        getServer().getPluginManager().registerEvents(controllo, this);
        getServer().getPluginManager().registerEvents(punizioni, this);

        Suggerimenti niente = (s, a) -> List.of();
        Suggerimenti giocatori = (s, a) -> a.length == 1 ? null : List.of();
        comandoGiocatore("staff", (p, a) -> modalita.cambia(p), niente);
        comando("sc", (s, a) -> {
            if (a.length == 0) {
                invia(s, "uso-chat");
            } else {
                avvisaStaff("chat", val("giocatore", s.getName()), val("testo", String.join(" ", a)));
            }
        }, niente);
        comando("blocca", controllo::blocca, giocatori);
        comandoGiocatore("controlla", controllo::controlla,
                (s, a) -> a.length == 1 ? null : a.length == 2 ? List.of("ender") : List.of());
        comandoGiocatore("segnala", segnalazioni::segnala, giocatori);
        comandoGiocatore("segnalazioni", (p, a) -> segnalazioni.apri(p), niente);
        comandoGiocatore("punisci", punizioni::menu, giocatori);
        comando("avvisa", punizioni::avvisa, giocatori);
        comando("storico", punizioni::storico, giocatori);
        comando("smuta", punizioni::smuta, giocatori);
        comando("perdona", punizioni::perdona, niente);
        comando("weststaff", new ComandoReload(this));
    }

    @Override
    public void onDisable() {
        if (modalita != null) {
            modalita.disattivaTutti();
        }
        Gui.chiudiTutti();
    }

    /** Messaggio a tutto lo staff e in console. */
    void avvisaStaff(String chiave, TagResolver... segnaposto) {
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.hasPermission("weststaff.chat")) {
                invia(p, chiave, segnaposto);
            }
        }
        invia(getServer().getConsoleSender(), chiave, segnaposto);
    }

    /** Il numero più alto tra i permessi weststaff.livello.N (0 = non è staff). */
    static int livello(Player p) {
        for (int n = 9; n >= 1; n--) {
            if (p.hasPermission("weststaff.livello." + n)) {
                return n;
            }
        }
        return 0;
    }

    /** "/minecraft:msg Mario ciao" diventa "msg". */
    static String nomeComando(String riga) {
        String nome = riga.substring(1).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        int duePunti = nome.indexOf(':');
        return duePunti < 0 ? nome : nome.substring(duePunti + 1);
    }
}
