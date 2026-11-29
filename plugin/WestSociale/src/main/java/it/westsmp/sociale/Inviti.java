package it.westsmp.sociale;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.net.InetSocketAddress;
import java.util.UUID;

/**
 * Inviti: il nuovo arrivato scrive chi l'ha portato; il premio va a tutti e due
 * quando il nuovo ha giocato abbastanza.
 */
final class Inviti {

    private final WestSociale plugin;
    private final Dati dati;

    Inviti(WestSociale plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private static int minutiGiocati(Player p) {
        // il gioco conta in tick: 1200 al minuto
        return p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200;
    }

    private int minutiRichiesti() {
        return Math.max(1, (int) Math.round(plugin.getConfig().getDouble("inviti.ore-richieste", 3) * 60));
    }

    private static String indirizzo(Player p) {
        InetSocketAddress a = p.getAddress();
        return a == null || a.getAddress() == null ? null : a.getAddress().getHostAddress();
    }

    private boolean stessaConnessione(Player a, Player b) {
        if (plugin.getConfig().getBoolean("inviti.stesso-ip", false)) {
            return false;
        }
        String x = indirizzo(a);
        return x != null && x.equals(indirizzo(b));
    }

    void comando(Player p, String[] args) {
        if (args.length != 1) {
            plugin.invia(p, "invito-uso");
            return;
        }
        int limite = Math.max(1, plugin.getConfig().getInt("inviti.massimo-minuti-nuovo", 120));
        Player amico = plugin.getServer().getPlayerExact(args[0]);
        String mio = "invitati." + p.getUniqueId();
        if (dati.yml().contains(mio)) {
            plugin.invia(p, "invito-gia");
        } else if (minutiGiocati(p) >= limite) {
            plugin.invia(p, "invito-troppo-tardi", WestSociale.val("tempo", Cifre.durata(limite * 60_000L)));
        } else if (amico == null || !p.canSee(amico)) {
            plugin.invia(p, "invito-non-online");
        } else if (amico.equals(p) || stessaConnessione(p, amico)) {
            plugin.invia(p, "invito-non-valido");
        } else if (minutiGiocati(amico) <= minutiGiocati(p)
                || p.getUniqueId().toString().equals(dati.yml().getString("invitati." + amico.getUniqueId() + ".da"))) {
            // chi invita deve essere sul server da più tempo
            plugin.invia(p, "invito-non-valido");
        } else if (portati(amico.getUniqueId()) >= Math.max(1, plugin.getConfig().getInt("inviti.massimo", 20))) {
            plugin.invia(p, "invito-limite");
        } else {
            dati.yml().set(mio + ".nome", p.getName());
            dati.yml().set(mio + ".da", amico.getUniqueId().toString());
            dati.yml().set(mio + ".pagato", false);
            dati.salva();
            plugin.invia(p, "invito-registrato", WestSociale.val("giocatore", amico.getName()),
                    WestSociale.val("tempo", Cifre.durata(minutiRichiesti() * 60_000L)));
            plugin.invia(amico, "invito-ricevuto", WestSociale.val("giocatore", p.getName()),
                    WestSociale.val("tempo", Cifre.durata(minutiRichiesti() * 60_000L)));
        }
    }

    private int portati(UUID chi) {
        ConfigurationSection tutti = dati.yml().getConfigurationSection("invitati");
        int n = 0;
        if (tutti != null) {
            for (String id : tutti.getKeys(false)) {
                if (chi.toString().equals(tutti.getString(id + ".da"))) {
                    n++;
                }
            }
        }
        return n;
    }

    void elenco(Player p) {
        ConfigurationSection tutti = dati.yml().getConfigurationSection("invitati");
        plugin.invia(p, "inviti-titolo", WestSociale.val("quanti", portati(p.getUniqueId())));
        if (tutti != null) {
            for (String id : tutti.getKeys(false)) {
                if (p.getUniqueId().toString().equals(tutti.getString(id + ".da"))) {
                    plugin.invia(p, tutti.getBoolean(id + ".pagato") ? "inviti-riga-premiato" : "inviti-riga-attesa",
                            WestSociale.val("giocatore", tutti.getString(id + ".nome", "?")));
                }
            }
        }
        plugin.invia(p, "inviti-spiega", WestSociale.val("tempo", Cifre.durata(minutiRichiesti() * 60_000L)));
    }

    /** Una volta al minuto: chi ha raggiunto le ore fa scattare i premi. */
    void minuto() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            String mio = "invitati." + p.getUniqueId();
            if (!dati.yml().contains(mio) || dati.yml().getBoolean(mio + ".pagato")
                    || minutiGiocati(p) < minutiRichiesti()) {
                continue;
            }
            String da = dati.yml().getString(mio + ".da", "");
            // prima si segna, poi si paga: così non si ripete
            dati.yml().set(mio + ".pagato", true);
            dati.yml().set("da-premiare." + da, dati.yml().getInt("da-premiare." + da) + 1);
            if (!dati.salva()) {
                continue;
            }
            plugin.premia("inviti.premio-nuovo", p);
            plugin.invia(p, "invito-premio-nuovo");
        }
        plugin.getServer().getOnlinePlayers().forEach(this::consegna);
    }

    /** I premi di chi ha invitato, anche se era scollegato. */
    private void consegna(Player p) {
        String chiave = "da-premiare." + p.getUniqueId();
        int quanti = dati.yml().getInt(chiave);
        if (quanti <= 0) {
            return;
        }
        dati.yml().set(chiave, null);
        if (!dati.salva()) {
            dati.yml().set(chiave, quanti);
            return;
        }
        for (int i = 0; i < quanti; i++) {
            plugin.premia("inviti.premio-chi-invita", p);
            plugin.invia(p, "invito-premio");
        }
    }
}
