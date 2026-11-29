package it.westsmp.arene;

import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import it.westsmp.common.Orari;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Torneo di duelli a eliminazione, automatico a orari fissi o aperto dallo staff. */
final class Torneo {

    private final WestArene plugin;
    private final Sessioni sessioni;
    private final Duelli duelli;
    private final Set<UUID> iscritti = new LinkedHashSet<>();
    private final Map<UUID, String> nomi = new HashMap<>();
    /** secondi di attesa per le sfide con un giocatore occupato */
    private final Map<Tabellone.Coppia<UUID>, Integer> attese = new HashMap<>();
    /** maggiore di zero mentre le iscrizioni sono aperte */
    private int iscrizioni;
    private Tabellone<UUID> tabellone;
    /** il secondo classificato: chi perde la finale */
    private UUID secondo;
    private int pausa;
    private LocalDateTime prossimo;

    Torneo(WestArene plugin, Sessioni sessioni, Duelli duelli) {
        this.plugin = plugin;
        this.sessioni = sessioni;
        this.duelli = duelli;
        programma();
    }

    private LocalDateTime adesso() {
        return LocalDateTime.now(Orari.fuso(plugin.getConfig().getString("torneo.fuso", "Europe/Rome")));
    }

    void programma() {
        List<String> orari = plugin.getConfig().isSet("torneo.orari")
                ? plugin.getConfig().getStringList("torneo.orari") : List.of("20:30");
        prossimo = plugin.getConfig().getBoolean("torneo.automatico", true)
                ? Orari.prossimo(adesso(), orari) : null;
    }

    private int minimo() {
        return Math.max(2, plugin.getConfig().getInt("torneo.minimo-giocatori", 4));
    }

    void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (azione) {
            case "", "entra" -> entra(p);
            case "esci" -> {
                if (!iscritti.remove(p.getUniqueId())) {
                    plugin.invia(p, "non-in-gioco");
                    return;
                }
                if (tabellone != null) {
                    // vale come resa: la sfida in corso si chiude, quelle dopo saltano
                    nomi.remove(p.getUniqueId());
                    duelli.arrenditi(p);
                }
                plugin.invia(p, "torneo-uscito");
            }
            case "stato" -> stato(p);
            case "apri" -> {
                if (!p.hasPermission("westarene.admin")) {
                    plugin.invia(p, "torneo-solo-staff");
                } else if (iscrizioni > 0 || tabellone != null) {
                    plugin.invia(p, "torneo-gia");
                } else {
                    apri();
                }
            }
            case "annulla" -> {
                if (!p.hasPermission("westarene.admin")) {
                    plugin.invia(p, "torneo-solo-staff");
                } else if (iscrizioni > 0 || tabellone != null) {
                    chiudi();
                    plugin.annuncia("torneo-annullato");
                } else {
                    stato(p);
                }
            }
            default -> plugin.invia(p, "torneo-uso");
        }
    }

    private void entra(Player p) {
        if (iscrizioni <= 0) {
            stato(p);
        } else if (iscritti.contains(p.getUniqueId())) {
            plugin.invia(p, "gia-in-attesa", WestArene.val("secondi", iscrizioni));
        } else if (p.hasMetadata("westsmp_staff")) {
            plugin.invia(p, "non-disponibile");
        } else if (iscritti.size() >= Math.max(minimo(), plugin.getConfig().getInt("torneo.massimo-giocatori", 16))) {
            plugin.invia(p, "torneo-pieno");
        } else {
            iscritti.add(p.getUniqueId());
            nomi.put(p.getUniqueId(), p.getName());
            plugin.annuncia("torneo-iscritto", WestArene.val("giocatore", p.getName()),
                    WestArene.val("quanti", iscritti.size()), WestArene.val("secondi", iscrizioni));
        }
    }

    private void stato(Player p) {
        if (iscrizioni > 0) {
            plugin.invia(p, "gia-in-attesa", WestArene.val("secondi", iscrizioni));
        } else if (tabellone != null) {
            plugin.invia(p, "torneo-in-corso", WestArene.val("turno", tabellone.turno()));
        } else if (prossimo != null) {
            plugin.invia(p, "torneo-prossimo", WestArene.val("quando",
                    prossimo.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))));
        } else {
            plugin.invia(p, "torneo-chiuso");
        }
    }

    private void apri() {
        iscritti.clear();
        nomi.clear();
        iscrizioni = Math.max(20, plugin.getConfig().getInt("torneo.iscrizioni-secondi", 120));
        plugin.annuncia("torneo-aperto", WestArene.val("secondi", iscrizioni), WestArene.val("minimo", minimo()),
                WestArene.val("premio", Cifre.soldi(plugin.getConfig().getDouble("torneo.premio.soldi", 5000))));
        plugin.getServer().getOnlinePlayers().forEach(p -> p.playSound(p.getLocation(),
                Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 0.6f));
    }

    private void chiudi() {
        iscrizioni = 0;
        tabellone = null;
        secondo = null;
        iscritti.clear();
        attese.clear();
    }

    private String nome(UUID id) {
        return nomi.getOrDefault(id, "?");
    }

    /** Una volta al secondo. */
    void tic() {
        if (prossimo != null && !adesso().isBefore(prossimo)) {
            if (iscrizioni <= 0 && tabellone == null && plugin.mondo() != null
                    && plugin.getServer().getOnlinePlayers().size() >= minimo()) {
                apri();
            }
            programma();
        }
        if (iscrizioni > 0) {
            if (--iscrizioni == 0) {
                parti();
            } else if (iscrizioni == 60 || iscrizioni == 30 || iscrizioni == 10) {
                plugin.annuncia("torneo-manca", WestArene.val("secondi", iscrizioni));
            }
        } else if (tabellone != null) {
            avanti();
        }
    }

    private void parti() {
        iscritti.removeIf(id -> plugin.getServer().getPlayer(id) == null);
        if (iscritti.size() < minimo() || plugin.mondo() == null) {
            plugin.annuncia("torneo-pochi", WestArene.val("minimo", minimo()));
            chiudi();
            return;
        }
        List<UUID> mescolati = new ArrayList<>(iscritti);
        Collections.shuffle(mescolati);
        tabellone = new Tabellone<>(mescolati);
        pausa = 5;
        plugin.annuncia("torneo-inizio", WestArene.val("quanti", mescolati.size()));
    }

    /** Chi si è ritirato o si è scollegato è fuori. */
    private Player presente(UUID id) {
        return nomi.containsKey(id) ? plugin.getServer().getPlayer(id) : null;
    }

    private void avanti() {
        if (pausa > 0) {
            pausa--;
            return;
        }
        Tabellone<UUID> t = tabellone;
        for (int n = t.quanteInCoda(); n > 0; n--) {
            Tabellone.Coppia<UUID> c = t.prendi();
            if (c == null) {
                break;
            }
            Player a = presente(c.uno());
            Player b = presente(c.due());
            if (a == null || b == null) {
                UUID passa = a != null ? c.uno() : b != null ? c.due() : null;
                if (passa != null) {
                    plugin.annuncia("torneo-assente", WestArene.val("giocatore", nome(passa)));
                }
                esito(t, c, passa);
                continue;
            }
            boolean finale = t.inGara() == 2;
            if (sessioni.disponibile(a) && sessioni.disponibile(b) && duelli.avviaTorneo(a, b,
                    vincitore -> esito(t, c, vincitore.getUniqueId()))) {
                attese.remove(c);
                plugin.annuncia(finale ? "torneo-finale" : "torneo-sfida", WestArene.val("uno", a.getName()),
                        WestArene.val("due", b.getName()));
                continue;
            }
            // arene piene: si aspetta senza penalità. Giocatore occupato: ha un minuto
            boolean aLibero = sessioni.disponibile(a);
            boolean bLibero = sessioni.disponibile(b);
            if (aLibero && bLibero && !duelli.arenaLibera()) {
                t.rimanda(c);
                continue;
            }
            int secondi = attese.merge(c, 1, Integer::sum);
            if (secondi == 1 || secondi == 30) {
                a.sendMessage(plugin.messaggio("torneo-preparati"));
                b.sendMessage(plugin.messaggio("torneo-preparati"));
            }
            if (secondi >= 60) {
                attese.remove(c);
                UUID passa = aLibero && !bLibero ? c.uno() : bLibero && !aLibero ? c.due()
                        : !aLibero ? null : ThreadLocalRandom.current().nextBoolean() ? c.uno() : c.due();
                if (passa != null) {
                    plugin.annuncia("torneo-assente", WestArene.val("giocatore", nome(passa)));
                }
                esito(t, c, passa);
            } else {
                t.rimanda(c);
            }
        }
        if (tabellone != t) {
            return;
        }
        if (t.finito()) {
            premia(t.campione());
        } else if (t.avanza()) {
            pausa = 5;
            plugin.annuncia("torneo-turno", WestArene.val("turno", t.turno()),
                    WestArene.val("quanti", t.inGara()));
        }
    }

    private void esito(Tabellone<UUID> t, Tabellone.Coppia<UUID> c, UUID vincitore) {
        // un duello di un torneo annullato non conta più
        if (tabellone != t) {
            return;
        }
        if (t.inGara() == 2 && vincitore != null) {
            secondo = vincitore.equals(c.uno()) ? c.due() : c.uno();
        }
        t.finita(c, vincitore);
    }

    private void premia(UUID campione) {
        Player p = campione == null ? null : plugin.getServer().getPlayer(campione);
        if (p == null) {
            plugin.annuncia("torneo-senza-vincitore");
        } else {
            plugin.annuncia("torneo-vincitore", WestArene.val("giocatore", p.getName()));
            Contatori.aggiungi(p, "tornei", 1);
            plugin.premia("torneo.premio", p);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            Player altro = secondo == null ? null : plugin.getServer().getPlayer(secondo);
            if (altro != null && !altro.equals(p)) {
                plugin.premia("torneo.premio-secondo", altro);
                plugin.invia(altro, "torneo-secondo");
            }
        }
        chiudi();
    }

    void ferma() {
        chiudi();
    }
}
