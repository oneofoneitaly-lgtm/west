package it.westsmp.arene;

import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import it.westsmp.common.Soldi;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** La cripta: ondate di mostri senza fine, sempre più dure, con un capo ogni cinque. */
final class Dungeon implements Listener {

    private static final String SEGNO = "westsmp_cripta";
    private static final int MAX_GRUPPO = 4;

    private final class Discesa implements Sessioni.Gioco {
        final int numero;
        final Set<Player> squadra = new LinkedHashSet<>();
        final List<LivingEntity> mostri = new ArrayList<>();
        int attesa;
        /** ondata in corso; le precedenti sono superate */
        int ondata;
        /** secondi prima della prossima */
        int pausa = 5;
        int secondi;
        /** soldi guadagnati da ciascuno con le ondate superate */
        double bottino;
        boolean iniziata;
        boolean finita;

        Discesa(int numero) {
            this.numero = numero;
        }

        @Override
        public void sconfitto(Player p) {
            if (!squadra.remove(p)) {
                return;
            }
            plugin.invia(p, "cripta-caduto");
            incassa(p, this);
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
            if (!squadra.remove(p)) {
                return;
            }
            incassa(p, this);
            plugin.getServer().getScheduler().runTask(plugin, () -> controllaVuota(this));
        }

        @Override
        public boolean dentro(Player p, Location l) {
            Piante.Punto o = Piante.origineCripta(numero);
            int r = Piante.CRIPTA_RAGGIO;
            return Math.abs(l.getX() - o.x()) <= r && Math.abs(l.getZ() - o.z()) <= r
                    && l.getY() >= o.y() - 0.5 && l.getY() <= o.y() + 5;
        }
    }

    private final WestArene plugin;
    private final Sessioni sessioni;
    private final Dati dati;
    private final Discesa[] discese = new Discesa[Piante.CRIPTE];

    Dungeon(WestArene plugin, Sessioni sessioni, Dati dati) {
        this.plugin = plugin;
        this.sessioni = sessioni;
        this.dati = dati;
    }

    private Discesa di(Player p) {
        for (Discesa d : discese) {
            if (d != null && d.squadra.contains(p)) {
                return d;
            }
        }
        return null;
    }

    void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        Discesa mia = di(p);
        if (azione.equals("classifica")) {
            classifica(p);
            return;
        }
        if (azione.equals("esci")) {
            if (mia == null) {
                plugin.invia(p, "non-in-gioco");
                return;
            }
            mia.squadra.remove(p);
            incassa(p, mia);
            if (sessioni.gioco(p) == mia) {
                sessioni.esci(p);
            }
            plugin.invia(p, "cripta-uscito");
            controllaVuota(mia);
            return;
        }
        if (mia != null) {
            plugin.invia(p, "gia-in-attesa", WestArene.val("secondi", mia.attesa));
            return;
        }
        if (!sessioni.disponibile(p) || plugin.mondo() == null) {
            plugin.invia(p, "non-disponibile");
            return;
        }
        long manca = dati.yml().getLong("cripta.pausa." + p.getUniqueId()) - System.currentTimeMillis();
        if (manca > 0 && !p.hasPermission("westarene.admin")) {
            plugin.invia(p, "cripta-pausa", WestArene.val("tempo", Cifre.durata(manca)));
            return;
        }
        for (Discesa d : discese) {
            if (d != null && !d.iniziata && d.squadra.size() < MAX_GRUPPO) {
                d.squadra.add(p);
                d.squadra.forEach(c -> plugin.invia(c, "cripta-unito", WestArene.val("giocatore", p.getName()),
                        WestArene.val("secondi", d.attesa)));
                return;
            }
        }
        for (int i = 0; i < discese.length; i++) {
            if (discese[i] == null) {
                Discesa d = new Discesa(i);
                d.attesa = Math.max(5, plugin.getConfig().getInt("dungeon.attesa-secondi", 20));
                d.squadra.add(p);
                discese[i] = d;
                plugin.annuncia("cripta-annuncio", WestArene.val("giocatore", p.getName()),
                        WestArene.val("secondi", d.attesa));
                return;
            }
        }
        plugin.invia(p, "cripta-piena");
    }

    void secondo() {
        for (Discesa d : discese) {
            if (d == null) {
                continue;
            }
            if (!d.iniziata) {
                if (--d.attesa <= 0) {
                    inizia(d);
                }
            } else if (!d.finita) {
                avanza(d);
            }
        }
    }

    private void inizia(Discesa d) {
        World mondo = plugin.mondo();
        d.iniziata = true;
        d.squadra.removeIf(p -> !p.isOnline() || !sessioni.disponibile(p));
        if (mondo == null || d.squadra.isEmpty()) {
            discese[d.numero] = null;
            return;
        }
        prenota(d.numero, true);
        Location ingresso = plugin.posto(Piante.origineCripta(d.numero), Piante.CRIPTA_INGRESSO);
        long pausa = Math.max(0, plugin.getConfig().getInt("dungeon.pausa-minuti", 30)) * 60_000L;
        for (Player p : new ArrayList<>(d.squadra)) {
            if (sessioni.entra(p, ingresso, d)) {
                dati.yml().set("cripta.pausa." + p.getUniqueId(), System.currentTimeMillis() + pausa);
                plugin.invia(p, "cripta-inizio");
            } else {
                d.squadra.remove(p);
                plugin.invia(p, "non-disponibile");
            }
        }
        dati.salva();
        controllaVuota(d);
    }

    private void avanza(Discesa d) {
        int massimo = Math.max(5, plugin.getConfig().getInt("dungeon.durata-massima-minuti", 30)) * 60;
        if (++d.secondi >= massimo) {
            d.squadra.forEach(p -> plugin.invia(p, "cripta-tempo-scaduto"));
            chiudi(d);
            return;
        }
        d.mostri.removeIf(m -> m.isDead() || !m.isValid());
        if (d.mostri.isEmpty()) {
            if (d.pausa < 0) {
                superata(d);
            }
            if (d.pausa > 0) {
                int fra = d.pausa--;
                d.squadra.forEach(p -> p.sendActionBar(plugin.messaggio("cripta-barra-pausa",
                        WestArene.val("ondata", d.ondata + 1), WestArene.val("secondi", fra))));
                return;
            }
            d.ondata++;
            // -1: ondata in corso, da premiare quando finisce
            d.pausa = -1;
            popola(d);
            if (d.mostri.isEmpty()) {
                // un altro plugin ha impedito ai mostri di nascere: niente premi gratis
                d.squadra.forEach(p -> plugin.invia(p, "cripta-errore"));
                d.pausa = 0;
                d.ondata--;
                chiudi(d);
                return;
            }
        }
        // chi è rimasto senza bersaglio torna a cercare i giocatori
        List<Player> squadra = new ArrayList<>(d.squadra);
        for (LivingEntity m : d.mostri) {
            if (m instanceof Mob mob && mob.getTarget() == null && !squadra.isEmpty()) {
                mob.setTarget(squadra.get(ThreadLocalRandom.current().nextInt(squadra.size())));
            }
        }
        if (d.secondi % 30 == 0) {
            // un mostro incastrato non deve bloccare la discesa
            for (LivingEntity m : d.mostri) {
                if (!d.dentro(null, m.getLocation())) {
                    m.teleport(plugin.posto(Piante.origineCripta(d.numero), Piante.CRIPTA_MOSTRI.get(0)));
                }
            }
        }
        d.squadra.forEach(p -> p.sendActionBar(plugin.messaggio("cripta-barra", WestArene.val("ondata", d.ondata),
                WestArene.val("mostri", d.mostri.size()), WestArene.val("bottino", Cifre.soldi(d.bottino)))));
    }

    private void superata(Discesa d) {
        double premio = Ondate.premio(d.ondata, plugin.getConfig().getDouble("dungeon.soldi-per-ondata", 80),
                plugin.getConfig().getDouble("dungeon.soldi-in-piu", 20));
        d.bottino += premio;
        d.pausa = Math.max(3, plugin.getConfig().getInt("dungeon.pausa-fra-ondate-secondi", 8));
        boolean capo = Ondate.capo(d.ondata);
        for (Player p : d.squadra) {
            plugin.invia(p, "cripta-superata", WestArene.val("ondata", d.ondata),
                    WestArene.val("premio", Cifre.soldi(premio)));
            p.setFoodLevel(20);
            if (capo) {
                Sessioni.guarisci(p);
                String percorso = d.ondata % 10 == 0 ? "dungeon.premio-decima" : "dungeon.premio-capo";
                plugin.premia(percorso, p);
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }
            registra(p, d.ondata);
        }
        dati.salva();
        if (capo) {
            plugin.annuncia("cripta-capo-battuto", WestArene.val("giocatori",
                    String.join(", ", d.squadra.stream().map(Player::getName).toList())),
                    WestArene.val("ondata", d.ondata));
        }
    }

    private void registra(Player p, int ondata) {
        Contatori.aggiungi(p, "cripta", 1);
        String base = "cripta.record." + p.getUniqueId();
        if (ondata > dati.yml().getInt(base + ".ondata")) {
            dati.yml().set(base + ".nome", p.getName());
            dati.yml().set(base + ".ondata", ondata);
        }
    }

    private void popola(Discesa d) {
        int gruppo = Math.max(1, d.squadra.size());
        List<String> tipi = Ondate.tipi(d.ondata);
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        int quanti = Ondate.quanti(d.ondata, gruppo);
        for (int i = 0; i < quanti; i++) {
            // il tipo appena sbloccato compare sicuramente
            String tipo = i == 0 ? tipi.get(tipi.size() - 1) : tipi.get(caso.nextInt(tipi.size()));
            genera(d, tipo, i, false, gruppo);
        }
        if (Ondate.capo(d.ondata)) {
            genera(d, Ondate.tipoCapo(d.ondata), 0, true, gruppo);
        }
        d.mostri.removeIf(m -> !m.isValid());
        d.squadra.forEach(p -> {
            plugin.invia(p, Ondate.capo(d.ondata) ? "cripta-capo" : "cripta-ondata",
                    WestArene.val("ondata", d.ondata));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 0.5f);
        });
    }

    private void genera(Discesa d, String nome, int i, boolean capo, int gruppo) {
        Class<?> classe = EntityType.valueOf(nome).getEntityClass();
        if (classe == null || !Mob.class.isAssignableFrom(classe)) {
            return;
        }
        Piante.Posto posto = Piante.CRIPTA_MOSTRI.get((i + d.ondata) % Piante.CRIPTA_MOSTRI.size());
        Mob mostro = plugin.mondo().spawn(plugin.posto(Piante.origineCripta(d.numero), posto),
                classe.asSubclass(Mob.class), m -> {
                    m.setPersistent(false);
                    m.setRemoveWhenFarAway(false);
                    m.setCanPickupItems(false);
                    m.setMetadata(SEGNO, new FixedMetadataValue(plugin, true));
                    if (m instanceof Zombie z) {
                        z.setAdult();
                    }
                    AttributeInstance vita = m.getAttribute(Attribute.MAX_HEALTH);
                    if (vita != null) {
                        double quanta = capo ? Ondate.vitaCapo(d.ondata, gruppo)
                                : vita.getBaseValue() * Ondate.vita(d.ondata);
                        quanta = Math.min(1000, quanta);
                        vita.setBaseValue(quanta);
                        m.setHealth(Math.min(quanta, vita.getValue()));
                    }
                    AttributeInstance danno = m.getAttribute(Attribute.ATTACK_DAMAGE);
                    if (danno != null) {
                        danno.setBaseValue(danno.getBaseValue() * Ondate.danno(d.ondata) * (capo ? 1.4 : 1));
                    }
                    if (capo) {
                        AttributeInstance misura = m.getAttribute(Attribute.SCALE);
                        if (misura != null) {
                            misura.setBaseValue(1.6);
                        }
                        m.customName(plugin.testo(plugin.getConfig().getString("dungeon.nome-capo",
                                "<dark_red><bold>Guardiano della cripta")));
                        m.setCustomNameVisible(true);
                    }
                });
        d.mostri.add(mostro);
    }

    /** Il bottino delle ondate superate, quando si esce in qualsiasi modo. */
    private void incassa(Player p, Discesa d) {
        if (d.bottino <= 0) {
            return;
        }
        if (Soldi.aggiungi(p, d.bottino)) {
            plugin.invia(p, "cripta-bottino", WestArene.val("bottino", Cifre.soldi(d.bottino)),
                    WestArene.val("ondate", d.pausa < 0 ? d.ondata - 1 : d.ondata));
        }
    }

    private void classifica(Player p) {
        ConfigurationSection tutti = dati.yml().getConfigurationSection("cripta.record");
        List<String> ids = tutti == null ? new ArrayList<>() : new ArrayList<>(tutti.getKeys(false));
        ids.sort(Comparator.comparingInt((String id) -> tutti.getInt(id + ".ondata")).reversed());
        plugin.invia(p, "classifica-cripta");
        int posto = 0;
        for (String id : ids.subList(0, Math.min(10, ids.size()))) {
            plugin.invia(p, "classifica-cripta-riga", WestArene.val("posto", ++posto),
                    WestArene.val("giocatore", tutti.getString(id + ".nome", "?")),
                    WestArene.val("ondata", tutti.getInt(id + ".ondata")));
        }
        if (ids.isEmpty()) {
            plugin.invia(p, "classifica-vuota");
        }
    }

    private void controllaVuota(Discesa d) {
        if (d.squadra.isEmpty()) {
            chiudi(d);
        }
    }

    private void chiudi(Discesa d) {
        if (discese[d.numero] != d) {
            return;
        }
        d.finita = true;
        discese[d.numero] = null;
        for (Player p : new ArrayList<>(d.squadra)) {
            d.squadra.remove(p);
            incassa(p, d);
            if (sessioni.gioco(p) == d) {
                sessioni.esci(p);
            }
        }
        d.mostri.forEach(LivingEntity::remove);
        d.mostri.clear();
        if (d.iniziata && plugin.mondo() != null) {
            prenota(d.numero, false);
        }
    }

    void ferma() {
        for (Discesa d : discese) {
            if (d != null) {
                chiudi(d);
            }
        }
    }

    private void prenota(int numero, boolean si) {
        Piante.Punto o = Piante.origineCripta(numero);
        World mondo = plugin.mondo();
        int r = Piante.CRIPTA_RAGGIO + 1;
        for (int cx = (o.x() - r) >> 4; cx <= (o.x() + r) >> 4; cx++) {
            for (int cz = (o.z() - r) >> 4; cz <= (o.z() + r) >> 4; cz++) {
                if (si) {
                    mondo.addPluginChunkTicket(cx, cz, plugin);
                } else {
                    mondo.removePluginChunkTicket(cx, cz, plugin);
                }
            }
        }
    }

    @EventHandler
    public void muore(EntityDeathEvent event) {
        if (event.getEntity().hasMetadata(SEGNO)) {
            event.getDrops().clear();
            event.setDroppedExp(3);
        }
    }
}
