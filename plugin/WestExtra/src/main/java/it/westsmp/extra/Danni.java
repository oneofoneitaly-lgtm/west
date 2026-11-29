package it.westsmp.extra;

import it.westsmp.common.Ologrammi;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** Il danno fatto compare sopra il bersaglio; per i mostri anche la vita che resta. */
final class Danni implements Listener {

    private static final int PEZZI = 20;

    private final WestExtra plugin;
    private final NamespacedKey spento;
    private final Set<TextDisplay> numeri = new HashSet<>();

    Danni(WestExtra plugin) {
        this.plugin = plugin;
        this.spento = new NamespacedKey(plugin, "danni-spenti");
    }

    void cambia(Player p) {
        boolean era = p.getPersistentDataContainer().has(spento, PersistentDataType.BYTE);
        if (era) {
            p.getPersistentDataContainer().remove(spento);
        } else {
            p.getPersistentDataContainer().set(spento, PersistentDataType.BYTE, (byte) 1);
        }
        plugin.invia(p, era ? "danni-accesi" : "danni-spenti");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colpo(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity bersaglio) || bersaglio instanceof ArmorStand) {
            return;
        }
        Player p = event.getDamager() instanceof Player diretto ? diretto
                : event.getDamager() instanceof Projectile freccia && freccia.getShooter() instanceof Player chi
                ? chi : null;
        double danno = event.getFinalDamage();
        if (p == null || p.equals(bersaglio) || danno <= 0 || !p.canSee(bersaglio)
                || p.getPersistentDataContainer().has(spento, PersistentDataType.BYTE)) {
            return;
        }
        if (plugin.getConfig().getBoolean("danni.numeri", true) && numeri.size() < 60) {
            numero(p, bersaglio, danno);
        }
        // contro i giocatori la barra in basso serve al conto del combattimento
        if (plugin.getConfig().getBoolean("danni.vita-mostri", true) && !(bersaglio instanceof Player)) {
            vita(p, bersaglio, danno);
        }
    }

    private void numero(Player p, LivingEntity bersaglio, double danno) {
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        Location sopra = bersaglio.getLocation().add(caso.nextDouble(-0.4, 0.4),
                bersaglio.getHeight() + caso.nextDouble(0.05, 0.35), caso.nextDouble(-0.4, 0.4));
        Component testo = plugin.scritta("<#ff5555><bold><danno>",
                WestExtra.val("danno", String.format(Locale.ROOT, "%.1f", danno / 2)));
        TextDisplay cartello = Ologrammi.crea(sopra, 1f, testo, t -> {
            t.setBillboard(Display.Billboard.CENTER);
            t.setVisibleByDefault(false);
        });
        p.showEntity(plugin, cartello);
        numeri.add(cartello);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            cartello.remove();
            numeri.remove(cartello);
        }, 18L);
    }

    private void vita(Player p, LivingEntity bersaglio, double danno) {
        AttributeInstance massima = bersaglio.getAttribute(Attribute.MAX_HEALTH);
        if (massima == null || massima.getValue() <= 0) {
            return;
        }
        double resta = Math.max(0, bersaglio.getHealth() - danno);
        int pieni = (int) Math.ceil(Math.min(1, resta / massima.getValue()) * PEZZI);
        String colore = pieni > PEZZI / 2 ? "<green>" : pieni > PEZZI / 5 ? "<yellow>" : "<red>";
        p.sendActionBar(plugin.scritta("<white><nome>  " + colore + "|".repeat(pieni) + "<dark_gray>"
                + "|".repeat(PEZZI - pieni) + "  <white><vita>",
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component("nome", bersaglio.name()),
                WestExtra.val("vita", (int) Math.ceil(resta) + "/" + (int) Math.ceil(massima.getValue()))));
    }

    void spegni() {
        numeri.forEach(TextDisplay::remove);
        numeri.clear();
    }
}
