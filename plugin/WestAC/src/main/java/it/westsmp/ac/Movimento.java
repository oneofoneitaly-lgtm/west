package it.westsmp.ac;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fly e speed. La posizione viene guardata 4 volte al secondo; a ogni minimo
 * dubbio (spinte, acqua, elytra, ritardo...) il controllo si sospende.
 */
final class Movimento implements Listener {

    private static final class Stato {
        final Analisi.Volo volo = new Analisi.Volo();
        final Analisi.Velocita velocita = new Analisi.Velocita();
        Location prima;
        Location sicura;
        /** i controlli sono sospesi fino a questo momento */
        long pausa;
    }

    private final WestAC plugin;
    private final Map<UUID, Stato> stati = new HashMap<>();

    Movimento(WestAC plugin) {
        this.plugin = plugin;
    }

    private Stato stato(Player p) {
        return stati.computeIfAbsent(p.getUniqueId(), id -> {
            Stato s = new Stato();
            s.pausa = System.currentTimeMillis() + 5000;
            return s;
        });
    }

    private void pausa(Player p, long millisecondi) {
        Stato s = stato(p);
        s.pausa = Math.max(s.pausa, System.currentTimeMillis() + millisecondi);
    }

    void campiona() {
        // con il server in affanno le misure non sono affidabili
        boolean lento = plugin.getServer().getTPS()[0] < 17.5;
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            controlla(p, lento);
        }
    }

    private void controlla(Player p, boolean lento) {
        Stato s = stato(p);
        Location adesso = p.getLocation();
        Location prima = s.prima;
        s.prima = adesso;
        if (lento || plugin.esente(p) || p.isDead() || p.getPing() > 450) {
            azzera(s);
            return;
        }
        // chi può volare, planare o è trasportato da qualcosa non va controllato
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR
                || p.getAllowFlight() || p.isGliding() || p.isRiptiding() || p.isInsideVehicle()
                || p.hasPotionEffect(PotionEffectType.LEVITATION)) {
            azzera(s);
            // dopo il volo serve il tempo di tornare a terra
            s.pausa = Math.max(s.pausa, System.currentTimeMillis() + 4000);
            return;
        }
        String mano = p.getInventory().getItemInMainHand().getType().name();
        if (mano.endsWith("_SPEAR") || mano.equals("MACE")) {
            // lance e mazza danno spinte forti e legittime
            azzera(s);
            s.pausa = Math.max(s.pausa, System.currentTimeMillis() + 3000);
            return;
        }
        long spinta = ambiente(p, adesso);
        if (spinta > 0) {
            azzera(s);
            s.pausa = Math.max(s.pausa, System.currentTimeMillis() + spinta);
            return;
        }
        boolean aTerra = appoggiato(p, adesso);
        if (System.currentTimeMillis() < s.pausa || prima == null || !prima.getWorld().equals(adesso.getWorld())) {
            azzera(s);
            if (aTerra) {
                s.sicura = adesso;
            }
            return;
        }
        if (plugin.attivo("volo") && !p.hasPotionEffect(PotionEffectType.SLOW_FALLING)) {
            String motivo = s.volo.campione(aTerra, adesso.getY(), extraSalto(p));
            if (motivo != null && plugin.segnala(p, "volo", 1.5, motivo)) {
                riporta(p, s);
                return;
            }
        }
        if (plugin.attivo("velocita")) {
            double dx = adesso.getX() - prima.getX();
            double dz = adesso.getZ() - prima.getZ();
            double media = s.velocita.campione(Math.hypot(dx, dz), limite(p));
            if (media > 0 && plugin.segnala(p, "velocita", 1.5, Math.round(media) + " blocchi/s")) {
                riporta(p, s);
                return;
            }
        }
        if (aTerra) {
            s.sicura = adesso;
        }
    }

    private static void azzera(Stato s) {
        s.volo.azzera();
        s.velocita.azzera();
    }

    private void riporta(Player p, Stato s) {
        azzera(s);
        if (!plugin.getConfig().getBoolean("riporta-indietro", true) || s.sicura == null
                || !s.sicura.getWorld().equals(p.getWorld())) {
            return;
        }
        // causa UNKNOWN: il blocco teletrasporti del combattimento non deve fermarlo
        p.teleport(s.sicura, PlayerTeleportEvent.TeleportCause.UNKNOWN);
        p.setFallDistance(0);
    }

    /** Millisecondi di pausa se intorno c'è qualcosa che cambia il movimento. */
    private static long ambiente(Player p, Location l) {
        if (p.isInWater() || p.isClimbing()) {
            return 2000;
        }
        long pausa = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -3; dy <= 2; dy++) {
                    Block b = l.clone().add(dx * 0.4, dy, dz * 0.4).getBlock();
                    Material tipo = b.getType();
                    if (tipo.isAir()) {
                        continue;
                    }
                    String nome = tipo.name();
                    if (nome.equals("SLIME_BLOCK") || nome.endsWith("_BED")) {
                        pausa = Math.max(pausa, 8000); // rimbalzi
                    } else if (b.isLiquid() || nome.equals("COBWEB") || nome.equals("POWDER_SNOW")
                            || nome.equals("HONEY_BLOCK") || nome.equals("BUBBLE_COLUMN") || nome.equals("SCAFFOLDING")
                            || nome.contains("VINE") || nome.equals("LADDER") || nome.contains("PISTON")) {
                        pausa = Math.max(pausa, 2000);
                    } else if (dy <= 0 && (nome.contains("ICE") || nome.startsWith("SOUL_"))) {
                        pausa = Math.max(pausa, 3000); // si va più veloci
                    }
                }
            }
        }
        return pausa;
    }

    /** C'è qualcosa sotto i piedi? Non ci si fida di quello che dice il client. */
    private static boolean appoggiato(Player p, Location l) {
        for (double dx : new double[]{-0.31, 0, 0.31}) {
            for (double dz : new double[]{-0.31, 0, 0.31}) {
                // -1.1 per staccionate e muretti, alti un blocco e mezzo
                for (double dy : new double[]{-0.05, -0.55, -1.1}) {
                    if (!l.clone().add(dx, dy, dz).getBlock().isPassable()) {
                        return true;
                    }
                }
            }
        }
        for (Entity vicina : p.getNearbyEntities(3, 2.5, 3)) {
            String tipo = vicina.getType().name();
            if (tipo.contains("BOAT") || tipo.contains("RAFT") || tipo.equals("SHULKER")
                    || tipo.equals("HAPPY_GHAST")) {
                return true;
            }
        }
        return false;
    }

    private static double extraSalto(Player p) {
        PotionEffect salto = p.getPotionEffect(PotionEffectType.JUMP_BOOST);
        if (salto == null) {
            return 0;
        }
        int livello = salto.getAmplifier() + 1;
        return livello * 0.6 + livello * livello * 0.1;
    }

    /** Blocchi al secondo concessi: correndo e saltando se ne fanno circa 7. */
    private double limite(Player p) {
        double limite = plugin.getConfig().getDouble("velocita-massima", 11);
        PotionEffect rapidita = p.getPotionEffect(PotionEffectType.SPEED);
        if (rapidita != null) {
            limite *= 1 + 0.25 * (rapidita.getAmplifier() + 1);
        }
        if (p.hasPotionEffect(PotionEffectType.DOLPHINS_GRACE)) {
            limite *= 2;
        }
        // velocità cambiata da un plugin (per esempio /speed)
        return limite * Math.max(1, p.getWalkSpeed() / 0.2f);
    }

    // ---------------- cose che spingono il giocatore ----------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void spinta(PlayerVelocityEvent event) {
        double forza = event.getVelocity().length();
        pausa(event.getPlayer(), 2000 + (long) Math.min(8000, forza * 2000));
        azzera(stato(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) {
            pausa(p, 2500);
            azzera(stato(p));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teletrasporto(PlayerTeleportEvent event) {
        Stato s = stato(event.getPlayer());
        azzera(s);
        s.prima = null;
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.UNKNOWN) {
            s.sicura = null;
            pausa(event.getPlayer(), 3000);
        }
    }

    /** Cariche di vento e altri colpi: chi è vicino può volare via. */
    @EventHandler
    public void proiettile(ProjectileHitEvent event) {
        if (!event.getEntity().getType().name().contains("WIND_CHARGE")) {
            return;
        }
        for (Entity vicina : event.getEntity().getNearbyEntities(6, 6, 6)) {
            if (vicina instanceof Player p) {
                pausa(p, 6000);
                azzera(stato(p));
            }
        }
    }

    @EventHandler
    public void rinasce(PlayerRespawnEvent event) {
        Stato s = stato(event.getPlayer());
        s.sicura = null;
        pausa(event.getPlayer(), 3000);
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        stati.remove(event.getPlayer().getUniqueId());
    }
}
