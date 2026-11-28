package it.westsmp.arene;

import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Corse di cavalli: tutti con lo stesso cavallo, due giri della pista. */
final class Corse implements Listener, Sessioni.Gioco {

    private static final String SEGNO = "westsmp_corsa";

    private static final class Cavaliere {
        final Player giocatore;
        final Horse cavallo;
        int passati;
        boolean arrivato;

        Cavaliere(Player giocatore, Horse cavallo) {
            this.giocatore = giocatore;
            this.cavallo = cavallo;
        }
    }

    private final WestArene plugin;
    private final Sessioni sessioni;
    private final Dati dati;
    private final Set<UUID> attesa = new LinkedHashSet<>();
    private final Map<UUID, Cavaliere> inGara = new HashMap<>();
    private int mancaPartenza = -1;
    private int conto;
    private long via;
    private int partiti;
    private int arrivati;

    Corse(WestArene plugin, Sessioni sessioni, Dati dati) {
        this.plugin = plugin;
        this.sessioni = sessioni;
        this.dati = dati;
    }

    void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (azione.equals("classifica")) {
            classifica(p);
        } else if (azione.equals("esci")) {
            if (attesa.remove(p.getUniqueId())) {
                plugin.invia(p, "corsa-uscito");
            } else if (inGara.containsKey(p.getUniqueId())) {
                ritira(p);
                sessioni.esci(p);
            } else {
                plugin.invia(p, "non-in-gioco");
            }
        } else if (!inGara.isEmpty()) {
            plugin.invia(p, "corsa-in-corso");
        } else if (!sessioni.disponibile(p) || plugin.mondo() == null) {
            plugin.invia(p, "non-disponibile");
        } else if (attesa.contains(p.getUniqueId())) {
            plugin.invia(p, "gia-in-attesa", WestArene.val("secondi", mancaPartenza));
        } else if (attesa.size() >= Piante.MAX_CAVALIERI) {
            plugin.invia(p, "corsa-piena");
        } else {
            attesa.add(p.getUniqueId());
            if (attesa.size() == 1) {
                mancaPartenza = Math.max(5, plugin.getConfig().getInt("corse.attesa-secondi", 20));
                plugin.annuncia("corsa-annuncio", WestArene.val("giocatore", p.getName()),
                        WestArene.val("secondi", mancaPartenza));
            }
            plugin.invia(p, "corsa-iscritto", WestArene.val("secondi", mancaPartenza));
        }
    }

    /** Una volta al secondo: attesa, conto alla rovescia, tempo massimo. */
    void secondo() {
        if (inGara.isEmpty()) {
            if (!attesa.isEmpty() && --mancaPartenza <= 0) {
                parti();
            }
            return;
        }
        if (conto > 0) {
            conto--;
            for (Cavaliere c : inGara.values()) {
                c.giocatore.showTitle(plugin.titolo(conto == 0 ? "titolo-via" : "titolo-conto", "",
                        WestArene.val("secondi", conto)));
                c.giocatore.playSound(c.giocatore.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f,
                        conto == 0 ? 2f : 1f);
                if (conto == 0) {
                    velocita(c.cavallo, plugin.getConfig().getDouble("corse.velocita-cavalli", 0.28));
                }
            }
            if (conto == 0) {
                via = System.currentTimeMillis();
            }
        } else if (System.currentTimeMillis() - via > 180_000L) {
            for (Cavaliere c : new ArrayList<>(inGara.values())) {
                plugin.invia(c.giocatore, "corsa-tempo-scaduto");
                ritira(c.giocatore);
                sessioni.esci(c.giocatore);
            }
        }
    }

    /** Ogni 2 tick: chi ha passato il prossimo traguardo. */
    void tic() {
        if (inGara.isEmpty() || conto > 0) {
            return;
        }
        Piante.Punto o = Piante.PISTA;
        int totale = Piante.TRAGUARDI.length * Piante.GIRI;
        for (Cavaliere c : new ArrayList<>(inGara.values())) {
            if (c.arrivato) {
                continue;
            }
            if (!c.cavallo.isValid()) {
                ritira(c.giocatore);
                sessioni.esci(c.giocatore);
                continue;
            }
            if (c.giocatore.getVehicle() == null) {
                c.cavallo.addPassenger(c.giocatore);
            }
            Location l = c.cavallo.getLocation();
            if (Piante.passato(c.passati, l.getX() - o.x(), l.getZ() - o.z())) {
                c.passati++;
                c.giocatore.playSound(c.giocatore.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
            }
            long tempo = System.currentTimeMillis() - via;
            if (c.passati >= totale) {
                arrivo(c, tempo);
            } else {
                c.giocatore.sendActionBar(plugin.messaggio("corsa-barra",
                        WestArene.val("giro", c.passati / Piante.TRAGUARDI.length + 1),
                        WestArene.val("giri", Piante.GIRI), WestArene.val("tempo", secondi(tempo))));
            }
        }
    }

    private static String secondi(long millisecondi) {
        return String.format(Locale.ITALY, "%.1fs", millisecondi / 1000.0);
    }

    private void parti() {
        World mondo = plugin.mondo();
        List<UUID> iscritti = new ArrayList<>(attesa);
        attesa.clear();
        if (mondo == null) {
            return;
        }
        prenota(mondo, true);
        int posto = 0;
        for (UUID id : iscritti) {
            Player p = plugin.getServer().getPlayer(id);
            if (p == null) {
                continue;
            }
            Location l = plugin.posto(Piante.PISTA, Piante.partenza(posto));
            if (!sessioni.entra(p, l, this)) {
                plugin.invia(p, "non-disponibile");
                continue;
            }
            Horse cavallo = mondo.spawn(l, Horse.class, h -> {
                h.setPersistent(false);
                h.setInvulnerable(true);
                h.setAdult();
                h.setTamed(true);
                h.setOwner(p);
                h.getInventory().setSaddle(new ItemStack(Material.SADDLE));
                h.setMetadata(SEGNO, new org.bukkit.metadata.FixedMetadataValue(plugin, true));
                velocita(h, 0);
                AttributeInstance salto = h.getAttribute(Attribute.JUMP_STRENGTH);
                if (salto != null) {
                    salto.setBaseValue(0);
                }
            });
            inGara.put(id, new Cavaliere(p, cavallo));
            cavallo.addPassenger(p);
            posto++;
        }
        partiti = inGara.size();
        arrivati = 0;
        conto = 5;
        if (inGara.isEmpty()) {
            prenota(mondo, false);
        }
    }

    /** I pezzi di mondo della pista restano caricati durante la gara. */
    private void prenota(World mondo, boolean si) {
        Piante.Punto o = Piante.PISTA;
        for (int cx = (o.x() - 64) >> 4; cx <= (o.x() + 64) >> 4; cx++) {
            for (int cz = (o.z() - 32) >> 4; cz <= (o.z() + 32) >> 4; cz++) {
                if (si) {
                    mondo.addPluginChunkTicket(cx, cz, plugin);
                } else {
                    mondo.removePluginChunkTicket(cx, cz, plugin);
                }
            }
        }
    }

    private static void velocita(Horse cavallo, double valore) {
        AttributeInstance a = cavallo.getAttribute(Attribute.MOVEMENT_SPEED);
        if (a != null) {
            a.setBaseValue(valore);
        }
    }

    private void arrivo(Cavaliere c, long tempo) {
        c.arrivato = true;
        Player p = c.giocatore;
        int posto = ++arrivati;
        plugin.annuncia("corsa-arrivo", WestArene.val("giocatore", p.getName()), WestArene.val("posto", posto),
                WestArene.val("tempo", secondi(tempo)));
        String base = "corse." + p.getUniqueId();
        long record = dati.yml().getLong(base + ".tempo", Long.MAX_VALUE);
        if (tempo < record) {
            dati.yml().set(base + ".nome", p.getName());
            dati.yml().set(base + ".tempo", tempo);
            dati.salva();
            plugin.invia(p, "corsa-record", WestArene.val("tempo", secondi(tempo)));
        }
        // vittoria premiata solo se c'era qualcuno da battere
        if (posto == 1 && partiti >= 2) {
            Contatori.aggiungi(p, "corse", 1);
            plugin.premia("corse.premio", p);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (inGara.get(p.getUniqueId()) == c) {
                ritira(p);
                sessioni.esci(p);
            }
        }, 60L);
    }

    /** Toglie il cavaliere dalla gara (il ritorno lo fa chi chiama). */
    private void ritira(Player p) {
        Cavaliere c = inGara.remove(p.getUniqueId());
        if (c == null) {
            return;
        }
        c.cavallo.eject();
        c.cavallo.remove();
        if (inGara.isEmpty() && plugin.mondo() != null) {
            prenota(plugin.mondo(), false);
        }
    }

    void ferma() {
        attesa.clear();
        for (Cavaliere c : new ArrayList<>(inGara.values())) {
            ritira(c.giocatore);
            sessioni.esci(c.giocatore);
        }
    }

    @Override
    public void sconfitto(Player p) {
        // in pista non ci si fa male
    }

    @Override
    public boolean vulnerabile(Player p) {
        return false;
    }

    @Override
    public void abbandona(Player p) {
        ritira(p);
    }

    private void classifica(Player p) {
        ConfigurationSection tutti = dati.yml().getConfigurationSection("corse");
        List<String> ids = tutti == null ? new ArrayList<>() : new ArrayList<>(tutti.getKeys(false));
        ids.sort(Comparator.comparingLong((String id) -> tutti.getLong(id + ".tempo")));
        plugin.invia(p, "classifica-corse");
        int posto = 0;
        for (String id : ids.subList(0, Math.min(10, ids.size()))) {
            plugin.invia(p, "classifica-tempo-riga", WestArene.val("posto", ++posto),
                    WestArene.val("giocatore", tutti.getString(id + ".nome", "?")),
                    WestArene.val("tempo", secondi(tutti.getLong(id + ".tempo"))));
        }
        if (ids.isEmpty()) {
            plugin.invia(p, "classifica-vuota");
        }
    }

    // ---------------- i cavalli della pista ----------------

    @EventHandler(ignoreCancelled = true)
    public void scende(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player p) {
            Cavaliere c = inGara.get(p.getUniqueId());
            if (c != null && c.cavallo.equals(event.getDismounted()) && !p.isDead()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (event.getEntity().hasMetadata(SEGNO)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void tocca(PlayerInteractEntityEvent event) {
        if (event.getRightClicked().hasMetadata(SEGNO)) {
            event.setCancelled(true);
        }
    }

    // la sella e l'inventario del cavallo non si toccano
    @EventHandler(ignoreCancelled = true)
    public void apre(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof Entity e && e.hasMetadata(SEGNO)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void clic(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Entity e && e.hasMetadata(SEGNO)) {
            event.setCancelled(true);
        }
    }
}
