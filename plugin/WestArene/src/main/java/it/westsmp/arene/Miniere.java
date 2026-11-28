package it.westsmp.arene;

import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.CaveSpider;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Spider;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Il dungeon: quattro stanze di mostri e un capo, da soli o in gruppo. */
final class Miniere implements Listener {

    private static final String SEGNO = "westsmp_miniera";
    private static final int MAX_GRUPPO = 4;

    private final class Spedizione implements Sessioni.Gioco {
        final int numero;
        final Set<Player> squadra = new LinkedHashSet<>();
        final List<LivingEntity> mostri = new ArrayList<>();
        /** secondi prima di entrare */
        int attesa;
        /** stanza più avanti già popolata (0 = nessuna) */
        int stanza;
        int secondi;
        boolean iniziata;
        boolean finita;

        Spedizione(int numero) {
            this.numero = numero;
        }

        @Override
        public void sconfitto(Player p) {
            squadra.remove(p);
            plugin.invia(p, "miniere-caduto");
            // al tick dopo: siamo ancora dentro l'evento del danno
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (sessioni.gioco(p) == this) {
                    sessioni.esci(p);
                }
                controllaVuota(this);
            });
        }

        @Override
        public boolean vulnerabile(Player p) {
            return squadra.contains(p) && !finita;
        }

        @Override
        public void abbandona(Player p) {
            squadra.remove(p);
            plugin.getServer().getScheduler().runTask(plugin, () -> controllaVuota(this));
        }
    }

    private final WestArene plugin;
    private final Sessioni sessioni;
    private final Dati dati;
    private final Spedizione[] spedizioni = new Spedizione[Piante.MINIERE];

    Miniere(WestArene plugin, Sessioni sessioni, Dati dati) {
        this.plugin = plugin;
        this.sessioni = sessioni;
        this.dati = dati;
    }

    void comando(Player p, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("esci")) {
            for (Spedizione s : spedizioni) {
                if (s != null && s.squadra.remove(p)) {
                    if (sessioni.gioco(p) == s) {
                        sessioni.esci(p);
                    }
                    plugin.invia(p, "miniere-uscito");
                    controllaVuota(s);
                    return;
                }
            }
            plugin.invia(p, "non-in-gioco");
            return;
        }
        if (!sessioni.disponibile(p) || plugin.mondo() == null) {
            plugin.invia(p, "non-disponibile");
            return;
        }
        for (Spedizione s : spedizioni) {
            if (s != null && s.squadra.contains(p)) {
                plugin.invia(p, "gia-in-attesa", WestArene.val("secondi", s.attesa));
                return;
            }
        }
        long manca = dati.yml().getLong("miniere.pausa." + p.getUniqueId()) - System.currentTimeMillis();
        if (manca > 0 && !p.hasPermission("westarene.admin")) {
            plugin.invia(p, "miniere-pausa", WestArene.val("tempo", Cifre.durata(manca)));
            return;
        }
        // prima chi sta già radunando una squadra
        for (Spedizione s : spedizioni) {
            if (s != null && !s.iniziata && s.squadra.size() < MAX_GRUPPO) {
                s.squadra.add(p);
                s.squadra.forEach(c -> plugin.invia(c, "miniere-unito", WestArene.val("giocatore", p.getName()),
                        WestArene.val("secondi", s.attesa)));
                return;
            }
        }
        for (int i = 0; i < spedizioni.length; i++) {
            if (spedizioni[i] == null) {
                Spedizione s = new Spedizione(i);
                s.attesa = Math.max(5, plugin.getConfig().getInt("miniere.attesa-secondi", 20));
                s.squadra.add(p);
                spedizioni[i] = s;
                plugin.annuncia("miniere-annuncio", WestArene.val("giocatore", p.getName()),
                        WestArene.val("secondi", s.attesa));
                return;
            }
        }
        plugin.invia(p, "miniere-piene");
    }

    void secondo() {
        for (Spedizione s : spedizioni) {
            if (s == null) {
                continue;
            }
            if (!s.iniziata) {
                if (--s.attesa <= 0) {
                    inizia(s);
                }
            } else if (!s.finita) {
                avanza(s);
            }
        }
    }

    private void inizia(Spedizione s) {
        World mondo = plugin.mondo();
        s.iniziata = true;
        s.squadra.removeIf(p -> !p.isOnline() || !sessioni.disponibile(p));
        if (mondo == null || s.squadra.isEmpty()) {
            spedizioni[s.numero] = null;
            return;
        }
        prenota(s.numero, true);
        for (int k = 1; k < Piante.STANZE - 1; k++) {
            cancello(s.numero, k, false);
        }
        Location ingresso = plugin.posto(Piante.origineMiniera(s.numero), Piante.INGRESSO);
        long pausa = Math.max(0, plugin.getConfig().getInt("miniere.pausa-minuti", 60)) * 60_000L;
        for (Player p : new ArrayList<>(s.squadra)) {
            if (sessioni.entra(p, ingresso, s)) {
                // la pausa parte subito: uscire e rientrare non serve
                dati.yml().set("miniere.pausa." + p.getUniqueId(), System.currentTimeMillis() + pausa);
                plugin.invia(p, "miniere-inizio");
            } else {
                s.squadra.remove(p);
                plugin.invia(p, "non-disponibile");
            }
        }
        dati.salva();
        controllaVuota(s);
    }

    private void avanza(Spedizione s) {
        int massimo = Math.max(2, plugin.getConfig().getInt("miniere.durata-massima-minuti", 10)) * 60;
        if (++s.secondi >= massimo) {
            s.squadra.forEach(p -> plugin.invia(p, "miniere-tempo-scaduto"));
            chiudi(s);
            return;
        }
        s.mostri.removeIf(m -> m.isDead() || !m.isValid());
        if (s.stanza >= 1 && s.mostri.isEmpty()) {
            if (s.stanza == Piante.STANZE - 1) {
                vittoria(s);
                return;
            }
            if (!aperto(s)) {
                cancello(s.numero, s.stanza, true);
                s.squadra.forEach(p -> {
                    plugin.invia(p, "miniere-cancello");
                    p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 1f, 0.6f);
                });
            }
        }
        // la stanza successiva si sveglia quando qualcuno ci entra
        int prossima = s.stanza + 1;
        int soglia = Piante.origineMiniera(s.numero).x() + prossima * Piante.PASSO + 1;
        if (prossima < Piante.STANZE && s.mostri.isEmpty()
                && s.squadra.stream().anyMatch(p -> p.getLocation().getX() >= soglia + 0.3)) {
            s.stanza = prossima;
            popola(s);
        }
        s.squadra.forEach(p -> p.sendActionBar(plugin.messaggio("miniere-barra",
                WestArene.val("stanza", s.stanza), WestArene.val("stanze", Piante.STANZE - 1),
                WestArene.val("mostri", s.mostri.size()))));
    }

    private boolean aperto(Spedizione s) {
        Piante.Punto o = Piante.origineMiniera(s.numero);
        Piante.Punto b = Piante.cancello(s.stanza).get(0);
        return plugin.mondo().getBlockAt(o.x() + b.x(), o.y() + b.y(), o.z() + b.z()).getType().isAir();
    }

    private void cancello(int numero, int k, boolean apri) {
        Piante.Punto o = Piante.origineMiniera(numero);
        for (Piante.Punto b : Piante.cancello(k)) {
            plugin.mondo().getBlockAt(o.x() + b.x(), o.y() + b.y(), o.z() + b.z()).setBlockData(
                    plugin.getServer().createBlockData(apri ? "minecraft:air"
                            : "minecraft:iron_bars[north=true,south=true]"), false);
        }
    }

    private void popola(Spedizione s) {
        int gruppo = Math.max(1, s.squadra.size());
        List<Class<? extends Mob>> tipi = new ArrayList<>();
        switch (s.stanza) {
            case 1 -> aggiungi(tipi, Zombie.class, 2 + gruppo);
            case 2 -> {
                aggiungi(tipi, Skeleton.class, 1 + gruppo);
                aggiungi(tipi, Spider.class, 2);
            }
            case 3 -> {
                aggiungi(tipi, Husk.class, 1 + gruppo);
                aggiungi(tipi, CaveSpider.class, 2);
                aggiungi(tipi, Skeleton.class, 2);
            }
            default -> {
                tipi.add(WitherSkeleton.class);
                aggiungi(tipi, Zombie.class, gruppo);
            }
        }
        List<Piante.Posto> posti = Piante.mostri(s.stanza);
        Piante.Punto o = Piante.origineMiniera(s.numero);
        for (int i = 0; i < tipi.size(); i++) {
            boolean capo = tipi.get(i) == WitherSkeleton.class;
            Mob mostro = plugin.mondo().spawn(plugin.posto(o, posti.get(i % posti.size())), tipi.get(i), m -> {
                m.setPersistent(false);
                m.setRemoveWhenFarAway(false);
                m.setCanPickupItems(false);
                m.setMetadata(SEGNO, new FixedMetadataValue(plugin, true));
                if (capo) {
                    double vita = Math.min(500, 80 + 60.0 * gruppo);
                    AttributeInstance a = m.getAttribute(Attribute.MAX_HEALTH);
                    if (a != null) {
                        a.setBaseValue(vita);
                        m.setHealth(vita);
                    }
                    m.customName(plugin.testo(plugin.getConfig().getString("miniere.nome-capo", "Capo Minatore")));
                    m.setCustomNameVisible(true);
                }
            });
            s.mostri.add(mostro);
        }
        s.squadra.forEach(p -> plugin.invia(p, s.stanza == Piante.STANZE - 1 ? "miniere-capo" : "miniere-ondata",
                WestArene.val("stanza", s.stanza)));
    }

    private static void aggiungi(List<Class<? extends Mob>> tipi, Class<? extends Mob> tipo, int quanti) {
        for (int i = 0; i < quanti; i++) {
            tipi.add(tipo);
        }
    }

    private void vittoria(Spedizione s) {
        s.finita = true;
        String nomi = String.join(", ", s.squadra.stream().map(Player::getName).toList());
        plugin.annuncia("miniere-vittoria", WestArene.val("giocatori", nomi),
                WestArene.val("tempo", String.format(Locale.ROOT, "%d:%02d", s.secondi / 60, s.secondi % 60)));
        for (Player p : s.squadra) {
            Contatori.aggiungi(p, "miniere", 1);
            plugin.premia("miniere.premio", p);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> chiudi(s), 200L);
    }

    private void controllaVuota(Spedizione s) {
        if (s.squadra.isEmpty()) {
            chiudi(s);
        }
    }

    private void chiudi(Spedizione s) {
        if (spedizioni[s.numero] != s) {
            return;
        }
        s.finita = true;
        spedizioni[s.numero] = null;
        for (Player p : new ArrayList<>(s.squadra)) {
            if (sessioni.gioco(p) == s) {
                sessioni.esci(p);
            }
        }
        s.squadra.clear();
        s.mostri.forEach(LivingEntity::remove);
        s.mostri.clear();
        if (s.iniziata && plugin.mondo() != null) {
            prenota(s.numero, false);
        }
    }

    void ferma() {
        for (Spedizione s : spedizioni) {
            if (s != null) {
                chiudi(s);
            }
        }
    }

    private void prenota(int numero, boolean si) {
        Piante.Punto o = Piante.origineMiniera(numero);
        World mondo = plugin.mondo();
        for (int cx = o.x() >> 4; cx <= (o.x() + Piante.STANZE * Piante.PASSO) >> 4; cx++) {
            for (int cz = (o.z() - 10) >> 4; cz <= (o.z() + 10) >> 4; cz++) {
                if (si) {
                    mondo.addPluginChunkTicket(cx, cz, plugin);
                } else {
                    mondo.removePluginChunkTicket(cx, cz, plugin);
                }
            }
        }
    }

    // niente bottino dai mostri: il premio è alla fine
    @EventHandler
    public void muore(EntityDeathEvent event) {
        if (event.getEntity().hasMetadata(SEGNO)) {
            event.getDrops().clear();
            event.setDroppedExp(5);
        }
    }
}
