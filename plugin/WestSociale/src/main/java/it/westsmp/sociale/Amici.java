package it.westsmp.sociale;

import it.westsmp.common.Dati;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /amico: richieste, lista e avvisi quando un amico entra o esce. */
final class Amici {

    private static final long SCADENZA = 120_000L;

    private final WestSociale plugin;
    private final Dati dati;
    /** chi riceve -> (chi ha chiesto -> scadenza) */
    private final Map<UUID, Map<UUID, Long>> richieste = new HashMap<>();

    Amici(WestSociale plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private List<String> lista(UUID id) {
        return new ArrayList<>(dati.yml().getStringList("amici." + id));
    }

    boolean sono(UUID uno, UUID due) {
        return lista(uno).contains(due.toString());
    }

    private String nome(UUID id) {
        return dati.yml().getString("nomi." + id, "?");
    }

    void comando(Player p, String[] args) {
        String azione = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "lista";
        if (azione.equals("lista")) {
            elenco(p);
            return;
        }
        if (args.length != 2) {
            plugin.invia(p, "amico-uso");
            return;
        }
        switch (azione) {
            case "aggiungi", "accetta" -> {
                Player altro = plugin.getServer().getPlayerExact(args[1]);
                if (altro == null || !p.canSee(altro)) {
                    plugin.invia(p, "non-connesso", WestSociale.val("giocatore", args[1]));
                } else if (azione.equals("accetta")) {
                    accetta(p, altro);
                } else {
                    chiedi(p, altro);
                }
            }
            case "rimuovi" -> rimuovi(p, args[1]);
            default -> plugin.invia(p, "amico-uso");
        }
    }

    void chiedi(Player p, Player altro) {
        UUID id = p.getUniqueId();
        UUID suo = altro.getUniqueId();
        if (id.equals(suo)) {
            plugin.invia(p, "amico-te-stesso");
        } else if (sono(id, suo)) {
            plugin.invia(p, "amico-gia", WestSociale.val("giocatore", altro.getName()));
        } else if (pieno(id)) {
            plugin.invia(p, "amici-pieni");
        } else if (valida(id, suo)) {
            // l'altro l'aveva già chiesto: si diventa amici subito
            accetta(p, altro);
        } else if (valida(suo, id)) {
            plugin.invia(p, "amico-gia-chiesto", WestSociale.val("giocatore", altro.getName()));
        } else {
            richieste.computeIfAbsent(suo, k -> new HashMap<>()).put(id, System.currentTimeMillis() + SCADENZA);
            plugin.invia(p, "amico-chiesto", WestSociale.val("giocatore", altro.getName()));
            plugin.invia(altro, "amico-richiesta", WestSociale.val("giocatore", p.getName()));
        }
    }

    /** Vero se "da" ha mandato a "a" una richiesta ancora valida. */
    private boolean valida(UUID a, UUID da) {
        Long fine = richieste.getOrDefault(a, Map.of()).get(da);
        return fine != null && fine > System.currentTimeMillis();
    }

    private boolean pieno(UUID id) {
        return lista(id).size() >= plugin.getConfig().getInt("amici.massimi", 30);
    }

    private void accetta(Player p, Player altro) {
        UUID id = p.getUniqueId();
        UUID suo = altro.getUniqueId();
        if (!valida(id, suo)) {
            plugin.invia(p, "amico-nessuna-richiesta", WestSociale.val("giocatore", altro.getName()));
            return;
        }
        if (pieno(id) || pieno(suo)) {
            plugin.invia(p, "amici-pieni");
            return;
        }
        richieste.get(id).remove(suo);
        collega(id, suo);
        collega(suo, id);
        dati.yml().set("nomi." + id, p.getName());
        dati.yml().set("nomi." + suo, altro.getName());
        dati.salva();
        plugin.invia(p, "amico-nuovo", WestSociale.val("giocatore", altro.getName()));
        plugin.invia(altro, "amico-nuovo", WestSociale.val("giocatore", p.getName()));
    }

    private void collega(UUID uno, UUID due) {
        List<String> amici = lista(uno);
        if (!amici.contains(due.toString())) {
            amici.add(due.toString());
        }
        dati.yml().set("amici." + uno, amici);
    }

    private void rimuovi(Player p, String chi) {
        UUID id = p.getUniqueId();
        for (String altro : lista(id)) {
            UUID suo = UUID.fromString(altro);
            if (nome(suo).equalsIgnoreCase(chi)) {
                List<String> mia = lista(id);
                mia.remove(altro);
                dati.yml().set("amici." + id, mia);
                List<String> sua = lista(suo);
                sua.remove(id.toString());
                dati.yml().set("amici." + suo, sua);
                dati.salva();
                plugin.invia(p, "amico-rimosso", WestSociale.val("giocatore", nome(suo)));
                return;
            }
        }
        plugin.invia(p, "amico-non-in-lista", WestSociale.val("giocatore", chi));
    }

    private void elenco(Player p) {
        List<String> amici = lista(p.getUniqueId());
        if (amici.isEmpty()) {
            plugin.invia(p, "amici-vuoti");
            return;
        }
        plugin.invia(p, "amici-titolo", WestSociale.val("numero", amici.size()));
        for (String testo : amici) {
            UUID id = UUID.fromString(testo);
            Player altro = plugin.getServer().getPlayer(id);
            boolean dentro = altro != null && p.canSee(altro);
            plugin.invia(p, dentro ? "amico-online" : "amico-offline", WestSociale.val("giocatore", nome(id)),
                    WestSociale.val("mondo", dentro ? altro.getWorld().getName() : ""));
        }
    }

    void entrato(Player p) {
        UUID id = p.getUniqueId();
        // se ha cambiato nome, la lista degli altri si aggiorna
        if (dati.yml().contains("nomi." + id) && !nome(id).equals(p.getName())) {
            dati.yml().set("nomi." + id, p.getName());
            dati.salva();
        }
        avvisa(p, "amico-entrato");
    }

    void uscito(Player p) {
        richieste.remove(p.getUniqueId());
        avvisa(p, "amico-uscito");
    }

    private void avvisa(Player p, String messaggio) {
        if (p.hasMetadata("westsmp_vanish")) {
            return;
        }
        for (String testo : lista(p.getUniqueId())) {
            OfflinePlayer amico = plugin.getServer().getOfflinePlayer(UUID.fromString(testo));
            Player online = amico.getPlayer();
            if (online != null) {
                plugin.invia(online, messaggio, WestSociale.val("giocatore", p.getName()));
            }
        }
    }
}
