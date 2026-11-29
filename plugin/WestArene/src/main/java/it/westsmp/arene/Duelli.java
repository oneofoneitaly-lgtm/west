package it.westsmp.arene;

import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Duelli 1 contro 1: ognuno con il suo equipaggiamento, senza perdere niente. */
final class Duelli {

    private final class Duello implements Sessioni.Gioco {
        final int arena;
        final Player uno;
        final Player due;
        int conto = 5;
        int secondi;
        boolean finito;
        /** solo nei duelli di torneo: riceve il vincitore */
        Consumer<Player> esito;
        Player passa;

        Duello(int arena, Player uno, Player due) {
            this.arena = arena;
            this.uno = uno;
            this.due = due;
        }

        Player altro(Player p) {
            return p.equals(uno) ? due : uno;
        }

        @Override
        public boolean vulnerabile(Player p) {
            return !finito && conto <= 0;
        }

        @Override
        public boolean pvp(Player aggressore, Player vittima) {
            return !finito && conto <= 0;
        }

        @Override
        public boolean dentro(Player p, Location l) {
            Piante.Punto o = Piante.origineArena(arena);
            int r = Piante.ARENA_RAGGIO;
            return Math.abs(l.getX() - o.x()) <= r && Math.abs(l.getZ() - o.z()) <= r
                    && l.getY() >= o.y() - 0.5 && l.getY() <= o.y() + 6;
        }

        @Override
        public void sconfitto(Player p) {
            fine(this, altro(p));
        }

        @Override
        public void abbandona(Player p) {
            fine(this, altro(p));
        }

        void tic() {
            if (finito) {
                return;
            }
            if (conto > 0) {
                conto--;
                for (Player p : List.of(uno, due)) {
                    p.showTitle(plugin.titolo(conto == 0 ? "titolo-via" : "titolo-conto", "",
                            WestArene.val("secondi", conto)));
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, conto == 0 ? 2f : 1f);
                }
                return;
            }
            int massimo = Math.max(30, plugin.getConfig().getInt("duelli.durata-massima-secondi", 300));
            if (++secondi >= massimo) {
                fine(this, null);
            }
        }
    }

    private final WestArene plugin;
    private final Sessioni sessioni;
    private final Dati dati;
    private final Duello[] arene = new Duello[Piante.ARENE];
    /** sfidato -> (sfidante -> scadenza) */
    private final Map<UUID, Map<UUID, Long>> sfide = new HashMap<>();
    /** coppia -> ultimo duello premiato */
    private final Map<String, Long> premiati = new HashMap<>();

    Duelli(WestArene plugin, Sessioni sessioni, Dati dati) {
        this.plugin = plugin;
        this.sessioni = sessioni;
        this.dati = dati;
    }

    void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (azione) {
            case "accetta" -> accetta(p, args.length > 1 ? args[1] : null);
            case "rifiuta" -> {
                sfide.remove(p.getUniqueId());
                plugin.invia(p, "duello-rifiutato");
            }
            case "classifica" -> classifica(p);
            case "esci" -> {
                if (sessioni.gioco(p) instanceof Duello d) {
                    fine(d, d.altro(p));
                } else {
                    plugin.invia(p, "non-in-gioco");
                }
            }
            case "" -> plugin.invia(p, "duello-uso");
            default -> sfida(p, args[0]);
        }
    }

    private void sfida(Player p, String nome) {
        Player altro = plugin.getServer().getPlayerExact(nome);
        if (altro == null || !p.canSee(altro) || altro.hasMetadata("westsmp_vanish")) {
            plugin.invia(p, "giocatore-non-trovato");
            return;
        }
        if (altro.equals(p) || !sessioni.disponibile(p) || !sessioni.disponibile(altro)) {
            plugin.invia(p, "non-disponibile");
            return;
        }
        Map<UUID, Long> ricevute = sfide.computeIfAbsent(altro.getUniqueId(), id -> new HashMap<>());
        long adesso = System.currentTimeMillis();
        if (ricevute.getOrDefault(p.getUniqueId(), 0L) > adesso) {
            plugin.invia(p, "gia-sfidato");
            return;
        }
        ricevute.put(p.getUniqueId(), adesso + 30_000L);
        plugin.invia(p, "sfida-inviata", WestArene.val("giocatore", altro.getName()));
        plugin.invia(altro, "sfida-ricevuta", WestArene.val("giocatore", p.getName()));
    }

    private void accetta(Player p, String nome) {
        Map<UUID, Long> ricevute = sfide.getOrDefault(p.getUniqueId(), Map.of());
        long adesso = System.currentTimeMillis();
        Player sfidante = null;
        for (Map.Entry<UUID, Long> voce : ricevute.entrySet()) {
            Player candidato = plugin.getServer().getPlayer(voce.getKey());
            if (candidato != null && voce.getValue() > adesso
                    && (nome == null || candidato.getName().equalsIgnoreCase(nome))) {
                sfidante = candidato;
            }
        }
        if (sfidante == null) {
            plugin.invia(p, "nessuna-sfida");
            return;
        }
        if (!sessioni.disponibile(p) || !sessioni.disponibile(sfidante)) {
            plugin.invia(p, "non-disponibile");
            return;
        }
        if (plugin.mondo() == null) {
            plugin.invia(p, "non-pronto");
            return;
        }
        if (!arenaLibera()) {
            plugin.invia(p, "arene-piene");
            return;
        }
        sfide.remove(p.getUniqueId());
        if (inizia(sfidante, p) == null) {
            plugin.invia(p, "non-disponibile");
            plugin.invia(sfidante, "non-disponibile");
        }
    }

    private int libera() {
        for (int i = 0; i < arene.length; i++) {
            if (arene[i] == null) {
                return i;
            }
        }
        return -1;
    }

    boolean arenaLibera() {
        return libera() >= 0;
    }

    /** Porta i due nella prima arena libera; null se non è possibile. */
    private Duello inizia(Player uno, Player due) {
        int numero = libera();
        if (numero < 0 || plugin.mondo() == null) {
            return null;
        }
        Duello d = new Duello(numero, uno, due);
        Piante.Punto o = Piante.origineArena(numero);
        if (!sessioni.entra(uno, plugin.posto(o, Piante.DUELLO_UNO), d)) {
            return null;
        }
        if (!sessioni.entra(due, plugin.posto(o, Piante.DUELLO_DUE), d)) {
            sessioni.esci(uno);
            return null;
        }
        arene[numero] = d;
        for (Player chi : List.of(uno, due)) {
            chi.setMetadata("westsmp_duello", new FixedMetadataValue(plugin, true));
        }
        return d;
    }

    /** Un duello del torneo: c'è sempre un vincitore, comunicato quando l'arena è di nuovo libera. */
    boolean avviaTorneo(Player uno, Player due, Consumer<Player> esito) {
        Duello d = inizia(uno, due);
        if (d == null) {
            return false;
        }
        d.esito = esito;
        return true;
    }

    /** Chi si ritira dal torneo perde il duello di torneo che sta facendo. */
    void arrenditi(Player p) {
        if (sessioni.gioco(p) instanceof Duello d && d.esito != null) {
            fine(d, d.altro(p));
        }
    }

    void tic() {
        for (Duello d : arene) {
            if (d != null) {
                d.tic();
            }
        }
    }

    /** @param vincitore null = pareggio */
    private void fine(Duello d, Player vincitore) {
        if (d.finito) {
            return;
        }
        d.finito = true;
        d.uno.removeMetadata("westsmp_duello", plugin);
        d.due.removeMetadata("westsmp_duello", plugin);
        if (vincitore == null && d.esito != null) {
            // nel torneo il pareggio va a chi ha più vita, e a sorte se è uguale
            double a = d.uno.getHealth();
            double b = d.due.getHealth();
            vincitore = a > b || a == b && ThreadLocalRandom.current().nextBoolean() ? d.uno : d.due;
        }
        d.passa = vincitore;
        if (vincitore == null) {
            plugin.invia(d.uno, "duello-pari");
            plugin.invia(d.due, "duello-pari");
        } else {
            Player perdente = d.altro(vincitore);
            plugin.invia(vincitore, "duello-vinto", WestArene.val("giocatore", perdente.getName()));
            plugin.invia(perdente, "duello-perso", WestArene.val("giocatore", vincitore.getName()));
            // contano solo i duelli veri: chi si arrende subito non regala vittorie
            if (d.secondi >= 15 && d.esito == null) {
                registra(vincitore, perdente);
            }
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> libera(d), 60L);
    }

    private void libera(Duello d) {
        for (Player p : List.of(d.uno, d.due)) {
            if (sessioni.gioco(p) == d) {
                sessioni.esci(p);
            }
        }
        if (arene[d.arena] == d) {
            arene[d.arena] = null;
            if (d.esito != null) {
                d.esito.accept(d.passa);
            }
        }
    }

    private void registra(Player vincitore, Player perdente) {
        String v = "duelli." + vincitore.getUniqueId();
        String s = "duelli." + perdente.getUniqueId();
        dati.yml().set(v + ".nome", vincitore.getName());
        dati.yml().set(v + ".vinti", dati.yml().getInt(v + ".vinti") + 1);
        dati.yml().set(s + ".nome", perdente.getName());
        dati.yml().set(s + ".persi", dati.yml().getInt(s + ".persi") + 1);
        dati.salva();
        // il premio vale una volta ogni mezz'ora per la stessa coppia
        String a = vincitore.getUniqueId().toString();
        String b = perdente.getUniqueId().toString();
        String coppia = a.compareTo(b) < 0 ? a + b : b + a;
        long adesso = System.currentTimeMillis();
        if (adesso - premiati.getOrDefault(coppia, 0L) >= 30 * 60_000L) {
            premiati.put(coppia, adesso);
            Contatori.aggiungi(vincitore, "duelli", 1);
            plugin.premia("duelli.premio", vincitore);
        }
    }

    private void classifica(Player p) {
        ConfigurationSection tutti = dati.yml().getConfigurationSection("duelli");
        List<String> ids = tutti == null ? new ArrayList<>() : new ArrayList<>(tutti.getKeys(false));
        ids.sort(Comparator.comparingInt((String id) -> tutti.getInt(id + ".vinti")).reversed());
        plugin.invia(p, "classifica-duelli");
        int posto = 0;
        for (String id : ids.subList(0, Math.min(10, ids.size()))) {
            plugin.invia(p, "classifica-duelli-riga", WestArene.val("posto", ++posto),
                    WestArene.val("giocatore", tutti.getString(id + ".nome", "?")),
                    WestArene.val("vinti", tutti.getInt(id + ".vinti")),
                    WestArene.val("persi", tutti.getInt(id + ".persi")));
        }
        if (ids.isEmpty()) {
            plugin.invia(p, "classifica-vuota");
        }
    }
}
