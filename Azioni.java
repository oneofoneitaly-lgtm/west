package it.westsmp.ac;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.BoundingBox;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Combattimento, blocchi e sospetti x-ray. */
final class Azioni implements Listener {

    private static final class Stato {
        final Analisi.Frequenza colpi = new Analisi.Frequenza();
        final Analisi.Frequenza rotti = new Analisi.Frequenza();
        final Analisi.Frequenza piazzati = new Analisi.Frequenza();
        final Analisi.Bersagli bersagli = new Analisi.Bersagli();
        final Analisi.Vene diamanti = new Analisi.Vene();
        final Analisi.Vene detriti = new Analisi.Vene();
    }

    private final WestAC plugin;
    private final Map<UUID, Stato> stati = new HashMap<>();

    Azioni(WestAC plugin) {
        this.plugin = plugin;
    }

    private Stato stato(Player p) {
        return stati.computeIfAbsent(p.getUniqueId(), id -> new Stato());
    }

    private int limite(String chiave, int predefinito) {
        return Math.max(1, plugin.getConfig().getInt(chiave, predefinito));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void attacco(PrePlayerAttackEntityEvent event) {
        Player p = event.getPlayer();
        if (plugin.esente(p) || p.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Stato s = stato(p);
        long adesso = System.currentTimeMillis();
        Entity bersaglio = event.getAttacked();

        int alSecondo = s.colpi.aggiungi(adesso);
        if (plugin.attivo("autoclick") && alSecondo > limite("clic-massimi-al-secondo", 20)) {
            if (plugin.segnala(p, "autoclick", 0.5, alSecondo + " colpi/s")) {
                event.setCancelled(true);
            }
        }
        if (!(bersaglio instanceof LivingEntity)) {
            return;
        }
        Location occhi = p.getEyeLocation();
        // la lancia arriva più lontano di tutto il resto
        boolean lancia = p.getInventory().getItemInMainHand().getType().name().endsWith("_SPEAR");
        if (plugin.attivo("distanza") && !lancia) {
            BoundingBox r = bersaglio.getBoundingBox();
            double distanza = Analisi.distanza(occhi.getX(), occhi.getY(), occhi.getZ(),
                    r.getMinX(), r.getMinY(), r.getMinZ(), r.getMaxX(), r.getMaxY(), r.getMaxZ());
            // con il ritardo di rete il bersaglio si è già spostato
            double concessa = plugin.getConfig().getDouble("distanza-massima", 4.0)
                    + Math.min(p.getPing(), 300) * 0.006;
            if (distanza > concessa && plugin.segnala(p, "distanza", distanza > concessa + 1 ? 2 : 1,
                    String.format(Locale.ITALY, "%.1f blocchi", distanza))) {
                event.setCancelled(true);
            }
        }
        if (plugin.attivo("killaura")) {
            int diversi = s.bersagli.aggiungi(adesso, bersaglio.getEntityId());
            if (diversi >= 3 && plugin.segnala(p, "killaura", 1.5, diversi + " bersagli insieme")) {
                event.setCancelled(true);
            }
            Location centro = bersaglio.getLocation();
            double dx = centro.getX() - occhi.getX();
            double dz = centro.getZ() - occhi.getZ();
            double angolo = Analisi.angolo(occhi.getYaw(), dx, dz);
            // da vicino (o con un mob molto grosso) l'angolo non dice niente
            double larghezza = bersaglio.getBoundingBox().getMaxX() - bersaglio.getBoundingBox().getMinX();
            if (Math.hypot(dx, dz) > 2.0 + larghezza / 2 && angolo > 110
                    && plugin.segnala(p, "killaura", 1, "colpo a " + Math.round(angolo) + " gradi")) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void scava(BlockDamageEvent event) {
        Player p = event.getPlayer();
        if (!plugin.attivo("nuker") || plugin.esente(p) || p.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Location occhi = p.getEyeLocation();
        Location b = event.getBlock().getLocation();
        double distanza = Analisi.distanza(occhi.getX(), occhi.getY(), occhi.getZ(), b.getX(), b.getY(), b.getZ(),
                b.getX() + 1, b.getY() + 1, b.getZ() + 1);
        // al massimo un blocco per tick, cioè 20 al secondo
        int alSecondo = stato(p).rotti.aggiungi(System.currentTimeMillis());
        boolean lontano = distanza > 6.5;
        boolean troppi = alSecondo > limite("blocchi-scavati-massimi-al-secondo", 30);
        if ((lontano || troppi) && plugin.segnala(p, "nuker", lontano ? 1.5 : 0.5,
                lontano ? String.format(Locale.ITALY, "blocco a %.1f", distanza) : alSecondo + " blocchi/s")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void piazza(BlockPlaceEvent event) {
        Player p = event.getPlayer();
        if (!plugin.attivo("piazzamento") || plugin.esente(p) || p.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        int alSecondo = stato(p).piazzati.aggiungi(System.currentTimeMillis());
        if (alSecondo > limite("blocchi-piazzati-massimi-al-secondo", 20)
                && plugin.segnala(p, "piazzamento", 0.5, alSecondo + " blocchi/s")) {
            event.setCancelled(true);
        }
    }

    // solo un avviso: trovare tanti minerali può essere fortuna
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void minerale(BlockBreakEvent event) {
        Player p = event.getPlayer();
        Material tipo = event.getBlock().getType();
        boolean diamante = tipo == Material.DIAMOND_ORE || tipo == Material.DEEPSLATE_DIAMOND_ORE;
        if (!diamante && tipo != Material.ANCIENT_DEBRIS || !plugin.attivo("xray") || plugin.esente(p)
                || p.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Stato s = stato(p);
        long finestra = limite("xray.minuti", 20) * 60_000L;
        Location l = event.getBlock().getLocation();
        int vene = (diamante ? s.diamanti : s.detriti).blocco(System.currentTimeMillis(), finestra,
                l.getBlockX(), l.getBlockY(), l.getBlockZ());
        int soglia = diamante ? limite("xray.vene-di-diamanti", 10) : limite("xray.detriti-antichi", 12);
        if (vene >= soglia) {
            plugin.segnala(p, "xray", 10, vene + (diamante ? " vene di diamanti" : " gruppi di detriti")
                    + " in " + limite("xray.minuti", 20) + " min");
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        // i minerali si ricordano anche se rientra; il resto non serve
        Stato s = stati.get(event.getPlayer().getUniqueId());
        if (s != null) {
            s.colpi.azzera();
            s.rotti.azzera();
            s.piazzati.azzera();
        }
    }
}
