package it.westsmp.frontiera;

import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Vindicator;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.util.Vector;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Il Bandito: un boss che compare una volta alla settimana. */
final class Boss implements Listener {

    private static final String SEGNO = "westsmp_boss";
    private static final String SCAGNOZZO = "westsmp_scagnozzo";

    private final WestFrontiera plugin;
    private final Dati dati;
    private final Map<UUID, Double> danni = new HashMap<>();
    private final List<Entity> scagnozzi = new ArrayList<>();
    private Vindicator boss;
    private Location origine;
    private BossBar barra;
    private int secondi;
    private boolean cercando;

    Boss(WestFrontiera plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private ZoneId zona() {
        try {
            return ZoneId.of(plugin.getConfig().getString("boss.fuso-orario", "Europe/Rome"));
        } catch (RuntimeException e) {
            return ZoneId.systemDefault();
        }
    }

    private LocalTime ora() {
        try {
            return LocalTime.parse(plugin.getConfig().getString("boss.ora", "21:00"));
        } catch (DateTimeParseException e) {
            return LocalTime.of(21, 0);
        }
    }

    private ZonedDateTime prossimo() {
        return Calcoli.prossimo(ZonedDateTime.now(zona()),
                Calcoli.giorno(plugin.getConfig().getString("boss.giorno", "sabato")), ora());
    }

    void tic() {
        if (origine != null) {
            combatti();
            return;
        }
        // se si cambia giorno o ora l'appuntamento va ricalcolato
        String regola = plugin.getConfig().getString("boss.giorno") + " " + ora() + " " + zona();
        long quando = dati.yml().getLong("boss.prossimo");
        long adesso = System.currentTimeMillis();
        if (quando == 0 || !regola.equals(dati.yml().getString("boss.regola"))) {
            programma(regola);
        } else if (adesso >= quando) {
            // se il server era spento all'ora giusta si salta alla settimana dopo
            if (adesso - quando < 15 * 60_000L) {
                if (plugin.getServer().getOnlinePlayers().isEmpty()) {
                    return;
                }
                evoca();
            }
            programma(regola);
        } else if (quando - adesso <= 600_000L && quando - adesso > 599_000L) {
            plugin.annuncia("boss-preavviso");
        }
    }

    private void programma(String regola) {
        dati.yml().set("boss.prossimo", prossimo().toInstant().toEpochMilli());
        dati.yml().set("boss.regola", regola);
        dati.salva();
    }

    private void evoca() {
        if (origine != null || cercando) {
            return;
        }
        cercando = true;
        plugin.trovaPosto("boss.posto", 150, 250, dove -> {
            cercando = false;
            if (dove == null || origine != null) {
                if (dove == null) {
                    plugin.getLogger().warning("Boss: nessun posto adatto, imposta /boss posizione");
                }
                return;
            }
            compari(dove);
        });
    }

    private void compari(Location dove) {
        origine = dove;
        prenota(true);
        danni.clear();
        secondi = 0;
        double vita = Math.max(100, Math.min(1000, plugin.getConfig().getDouble("boss.vita", 600)));
        boss = dove.getWorld().spawn(dove, Vindicator.class, b -> {
            b.setPersistent(false);
            b.setRemoveWhenFarAway(false);
            b.setCanPickupItems(false);
            b.setMetadata(SEGNO, new FixedMetadataValue(plugin, true));
            b.customName(plugin.testo(plugin.getConfig().getString("boss.nome", "Il Bandito")));
            b.setCustomNameVisible(true);
            attributo(b, Attribute.MAX_HEALTH, vita);
            attributo(b, Attribute.SCALE, 1.6);
            attributo(b, Attribute.ATTACK_DAMAGE, plugin.getConfig().getDouble("boss.danno", 12));
            attributo(b, Attribute.KNOCKBACK_RESISTANCE, 0.9);
            attributo(b, Attribute.FOLLOW_RANGE, 40);
            b.setHealth(vita);
        });
        barra = BossBar.bossBar(plugin.testo(plugin.getConfig().getString("boss.nome", "Il Bandito")), 1f,
                BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        plugin.annuncia("boss-comparso", WestFrontiera.val("x", dove.getBlockX()),
                WestFrontiera.val("z", dove.getBlockZ()));
    }

    private static void attributo(Vindicator b, Attribute quale, double valore) {
        AttributeInstance a = b.getAttribute(quale);
        if (a != null) {
            a.setBaseValue(valore);
        }
    }

    private void prenota(boolean si) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int cx = (origine.getBlockX() >> 4) + dx;
                int cz = (origine.getBlockZ() >> 4) + dz;
                if (si) {
                    origine.getWorld().addPluginChunkTicket(cx, cz, plugin);
                } else {
                    origine.getWorld().removePluginChunkTicket(cx, cz, plugin);
                }
            }
        }
    }

    private List<Player> vicini(double raggio) {
        return origine.getWorld().getPlayers().stream()
                .filter(p -> !p.isDead() && p.getGameMode() != GameMode.SPECTATOR
                        && p.getLocation().distanceSquared(boss.getLocation()) <= raggio * raggio)
                .toList();
    }

    private void combatti() {
        if (boss == null) {
            // appena sconfitto: ci pensa la pulizia del tick successivo
            chiudi(null);
            return;
        }
        if (!boss.isValid() || boss.isDead()) {
            // sparito senza essere sconfitto (per esempio in difficoltà pacifica)
            chiudi("boss-fuggito");
            return;
        }
        if (++secondi >= Math.max(5, plugin.getConfig().getInt("boss.durata-minuti", 20)) * 60) {
            chiudi("boss-fuggito");
            return;
        }
        if (!boss.getWorld().equals(origine.getWorld()) || boss.getLocation().distanceSquared(origine) > 1600) {
            boss.teleport(origine);
        }
        AttributeInstance massima = boss.getAttribute(Attribute.MAX_HEALTH);
        double totale = massima == null ? 1 : massima.getValue();
        barra.progress((float) Math.max(0, Math.min(1, boss.getHealth() / totale)));
        List<Player> vicini = vicini(60);
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (vicini.contains(p)) {
                p.showBossBar(barra);
            } else {
                p.hideBossBar(barra);
            }
        }
        if (secondi % 9 == 0) {
            mossa(vicini(24));
        }
    }

    private void mossa(List<Player> bersagli) {
        List<Player> veri = bersagli.stream().filter(p -> p.getGameMode() != GameMode.CREATIVE).toList();
        if (veri.isEmpty()) {
            return;
        }
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        Player scelto = veri.get(caso.nextInt(veri.size()));
        switch (caso.nextInt(3)) {
            case 0 -> {
                scagnozzi.removeIf(e -> !e.isValid() || e.isDead());
                for (int i = scagnozzi.size(), n = 0; i < 6 && n < 3; i++, n++) {
                    Location l = boss.getLocation().add(caso.nextDouble(-3, 3), 0.5, caso.nextDouble(-3, 3));
                    scagnozzi.add(l.getWorld().spawn(l, Pillager.class, s -> {
                        s.setPersistent(false);
                        s.setCanPickupItems(false);
                        s.setMetadata(SCAGNOZZO, new FixedMetadataValue(plugin, true));
                        s.setTarget(scelto);
                    }));
                }
                veri.forEach(p -> plugin.invia(p, "boss-scagnozzi"));
            }
            case 1 -> {
                for (Player p : vicini(8)) {
                    p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 40, 0.6, 0.8, 0.6, 0.05);
                    p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.2f);
                    p.damage(plugin.getConfig().getDouble("boss.danno-dinamite", 8), boss);
                    p.setVelocity(p.getVelocity().add(new Vector(0, 0.6, 0)));
                    plugin.invia(p, "boss-dinamite");
                }
            }
            default -> {
                boss.teleport(scelto.getLocation());
                boss.setTarget(scelto);
                plugin.invia(scelto, "boss-carica");
            }
        }
    }

    private void chiudi(String messaggio) {
        if (origine == null) {
            return;
        }
        if (barra != null) {
            plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(barra));
        }
        if (boss != null && !boss.isDead()) {
            boss.remove();
        }
        scagnozzi.forEach(Entity::remove);
        scagnozzi.clear();
        prenota(false);
        boss = null;
        origine = null;
        if (messaggio != null) {
            plugin.annuncia(messaggio);
        }
    }

    void ferma() {
        chiudi(null);
    }

    private static Player autore(Entity chi) {
        if (chi instanceof Player diretto) {
            return diretto;
        }
        return chi instanceof Projectile proiettile && proiettile.getShooter() instanceof Player tiratore
                ? tiratore : null;
    }

    // il boss si ferisce solo per mano dei giocatori (niente trappole o lava)
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void proteggi(EntityDamageEvent event) {
        if (!event.getEntity().hasMetadata(SEGNO)) {
            return;
        }
        if (!(event instanceof EntityDamageByEntityEvent colpo) || autore(colpo.getDamager()) == null) {
            event.setCancelled(true);
        } else if (event.getDamage() > 40) {
            // niente colpo unico, per esempio con la mazza dall'alto
            event.setDamage(40);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void conta(EntityDamageByEntityEvent event) {
        if (boss == null || !event.getEntity().equals(boss)) {
            return;
        }
        Player p = autore(event.getDamager());
        if (p != null) {
            danni.merge(p.getUniqueId(), Math.min(event.getFinalDamage(), boss.getHealth()), Double::sum);
        }
    }

    @EventHandler
    public void muore(EntityDeathEvent event) {
        if (event.getEntity().hasMetadata(SCAGNOZZO)) {
            event.getDrops().clear();
        }
        if (boss == null || !event.getEntity().equals(boss)) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(300);
        double totale = danni.values().stream().mapToDouble(Double::doubleValue).sum();
        List<Map.Entry<UUID, Double>> ordine = new ArrayList<>(danni.entrySet());
        ordine.sort(Map.Entry.<UUID, Double>comparingByValue().reversed());
        plugin.annuncia("boss-sconfitto");
        int posto = 0;
        for (Map.Entry<UUID, Double> voce : ordine) {
            Player p = plugin.getServer().getPlayer(voce.getKey());
            // premiato chi ha fatto almeno il 5% del danno
            if (p == null || voce.getValue() < totale * 0.05) {
                continue;
            }
            posto++;
            Contatori.aggiungi(p, "boss", 1);
            plugin.premia("boss.premio", p);
            if (posto == 1) {
                plugin.premia("boss.premio-migliore", p);
            }
            if (posto <= 3) {
                plugin.annuncia("boss-classifica", WestFrontiera.val("posto", posto),
                        WestFrontiera.val("giocatore", p.getName()),
                        WestFrontiera.val("danno", Math.round(voce.getValue())));
            }
        }
        // al tick dopo: la morte deve finire prima di togliere il resto
        Vindicator morto = boss;
        boss = null;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (boss == null && origine != null && morto.isDead()) {
                chiudi(null);
            }
        });
    }

    void comando(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!azione.isEmpty() && sender.hasPermission("westfrontiera.admin")) {
            if (azione.equals("evoca")) {
                evoca();
                plugin.invia(sender, "boss-evocato");
            } else if (azione.equals("via")) {
                chiudi("boss-fuggito");
            } else if (azione.equals("posizione") && sender instanceof Player p) {
                plugin.salvaPosto("boss.posto", p.getLocation());
                plugin.invia(p, "posizione-salvata");
            } else {
                plugin.invia(sender, "uso-boss");
            }
        } else if (origine != null) {
            plugin.invia(sender, "boss-qui", WestFrontiera.val("x", origine.getBlockX()),
                    WestFrontiera.val("z", origine.getBlockZ()));
        } else {
            plugin.invia(sender, "boss-quando", WestFrontiera.val("data",
                    prossimo().format(DateTimeFormatter.ofPattern("EEEE d MMMM 'alle' HH:mm", Locale.ITALY))));
        }
    }
}
