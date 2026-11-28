package it.westsmp.combat;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.WestPlugin;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class WestCombat extends WestPlugin implements Listener {

    /** giocatore -> momento in cui finisce il combattimento */
    private final Map<UUID, Long> inLotta = new HashMap<>();

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(this, this);
        comando("westcombat", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, this::conto, 20L, 20L);
    }

    private void conto() {
        long adesso = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> it = inLotta.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> voce = it.next();
            Player p = getServer().getPlayer(voce.getKey());
            long manca = voce.getValue() - adesso;
            if (p == null || manca <= 0) {
                it.remove();
                if (p != null) {
                    invia(p, "fine");
                }
                continue;
            }
            p.sendActionBar(messaggio("conto", val("secondi", (manca + 999) / 1000)));
        }
    }

    private long secondiRimasti(Player p) {
        Long fine = inLotta.get(p.getUniqueId());
        if (fine == null) {
            return 0;
        }
        return Math.max(0, (fine - System.currentTimeMillis() + 999) / 1000);
    }

    private void segna(Player p) {
        // nelle arene (duelli, corse, miniere) non si perde niente: non serve punire chi esce
        if (p.hasMetadata("westsmp_arena") || p.hasPermission("westcombat.bypass")
                || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (secondiRimasti(p) == 0) {
            invia(p, "inizio");
        }
        inLotta.put(p.getUniqueId(),
                System.currentTimeMillis() + getConfig().getInt("durata-secondi", 15) * 1000L);
    }

    // MONITOR + ignoreCancelled: dove il PvP è vietato (WorldGuard) non si entra in combattimento
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colpo(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player vittima)) {
            return;
        }
        Player aggressore = null;
        if (event.getDamager() instanceof Player diretto) {
            aggressore = diretto;
        } else if (event.getDamager() instanceof Projectile proiettile
                && proiettile.getShooter() instanceof Player tiratore) {
            aggressore = tiratore;
        }
        if (aggressore == null || aggressore.equals(vittima) || event.getDamage() <= 0
                || aggressore.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        segna(vittima);
        segna(aggressore);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void comandoUsato(PlayerCommandPreprocessEvent event) {
        long secondi = secondiRimasti(event.getPlayer());
        if (secondi == 0) {
            return;
        }
        String nome = event.getMessage().substring(1).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        int duePunti = nome.indexOf(':');
        if (duePunti >= 0) {
            nome = nome.substring(duePunti + 1);
        }
        if (getConfig().getStringList("comandi-bloccati").contains(nome)) {
            event.setCancelled(true);
            invia(event.getPlayer(), "comando-bloccato", val("secondi", secondi));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void teletrasporto(PlayerTeleportEvent event) {
        if (secondiRimasti(event.getPlayer()) == 0 || !getConfig().getBoolean("blocca-teletrasporti", true)) {
            return;
        }
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND
                || event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN) {
            event.setCancelled(true);
            invia(event.getPlayer(), "teletrasporto-bloccato");
        }
    }

    @EventHandler
    public void morte(PlayerDeathEvent event) {
        inLotta.remove(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void esce(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        boolean combatteva = secondiRimasti(p) > 0;
        inLotta.remove(p.getUniqueId());
        if (!combatteva || p.isDead() || !getConfig().getBoolean("punisci-disconnessione", true)) {
            return;
        }
        PlayerQuitEvent.QuitReason motivo = event.getReason();
        boolean volontaria = motivo == PlayerQuitEvent.QuitReason.DISCONNECTED;
        boolean timeout = motivo == PlayerQuitEvent.QuitReason.TIMED_OUT
                && getConfig().getBoolean("punisci-timeout", false);
        if (!volontaria && !timeout) {
            return; // espulsioni e riavvii non vengono puniti
        }
        // WestTombe vede questo segno e lascia cadere gli oggetti a terra
        p.setMetadata("westsmp_fuggito", new FixedMetadataValue(this, true));
        try {
            p.setHealth(0.0);
        } finally {
            p.removeMetadata("westsmp_fuggito", this);
        }
        getServer().broadcast(messaggio("fuggito", val("giocatore", p.getName())));
    }
}
