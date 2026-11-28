package it.westsmp.pet;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Breedable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** I pet che seguono il padrone. Sono solo compagnia: non combattono e non si feriscono. */
final class Famigli implements Listener {

    static final String SEGNO = "westsmp_pet";
    private static final Pattern NOME = Pattern.compile("[\\p{L}0-9 _'\\-]{1,16}");

    private final WestPet plugin;
    private final Dati dati;
    private final Map<UUID, Entity> fuori = new HashMap<>();
    /** durante e subito dopo un duello fra giocatori il pet si fa da parte */
    private final Map<UUID, Long> nascosto = new HashMap<>();

    Famigli(WestPet plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private static String base(Player p) {
        return p.getUniqueId().toString();
    }

    private ConfigurationSection tipi() {
        return plugin.getConfig().getConfigurationSection("pet.tipi");
    }

    private static boolean visibile(Player p) {
        return !p.isDead() && p.getGameMode() != GameMode.SPECTATOR && !p.isFlying() && !p.isGliding()
                && !p.hasMetadata("westsmp_vanish") && !p.hasMetadata("westsmp_arena")
                && !p.hasPotionEffect(PotionEffectType.INVISIBILITY);
    }

    /** Ogni mezzo secondo: compare, segue, raggiunge o sparisce. */
    void segui() {
        long adesso = System.currentTimeMillis();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            String tipo = dati.yml().getString(base(p) + ".attivo");
            Entity pet = fuori.get(p.getUniqueId());
            if (tipo == null || !visibile(p) || nascosto.getOrDefault(p.getUniqueId(), 0L) > adesso) {
                togli(p.getUniqueId());
                continue;
            }
            Location qui = p.getLocation();
            if (pet == null || !pet.isValid()) {
                evoca(p, tipo);
            } else if (!pet.getWorld().equals(qui.getWorld()) || pet.getLocation().distanceSquared(qui) > 196) {
                pet.teleport(qui);
            } else if (pet instanceof Mob mob && pet.getLocation().distanceSquared(qui) > 9) {
                mob.getPathfinder().moveTo(p, 1.25);
            }
        }
    }

    private void evoca(Player p, String tipo) {
        Class<? extends Entity> classe;
        try {
            classe = EntityType.valueOf(tipo).getEntityClass();
        } catch (IllegalArgumentException e) {
            return;
        }
        if (classe == null || tipi() == null || !tipi().contains(tipo)) {
            return;
        }
        fuori.put(p.getUniqueId(), crea(p, classe, tipo));
    }

    private <T extends Entity> T crea(Player p, Class<T> classe, String tipo) {
        return p.getWorld().spawn(p.getLocation(), classe, e -> prepara(p, e, tipo));
    }

    private void prepara(Player p, Entity e, String tipo) {
        e.setPersistent(false);
        e.setInvulnerable(true);
        e.setMetadata(SEGNO, new FixedMetadataValue(plugin, p.getUniqueId().toString()));
        String scelto = dati.yml().getString(base(p) + ".nomi." + tipo);
        // il nome scritto dal giocatore resta testo semplice
        e.customName(scelto != null ? Component.text(scelto) : plugin.testo("<gray><nome> di <giocatore>",
                WestPet.val("nome", plugin.getConfig().getString("pet.tipi." + tipo + ".nome", tipo)),
                WestPet.val("giocatore", p.getName())));
        e.setCustomNameVisible(true);
        if (e instanceof Ageable cucciolo) {
            cucciolo.setBaby();
        }
        if (e instanceof Breedable animale) {
            animale.setAgeLock(true);
        }
        if (e instanceof LivingEntity vivo) {
            vivo.setCollidable(false);
            vivo.setRemoveWhenFarAway(false);
            vivo.setCanPickupItems(false);
        }
        if (e instanceof Mob mob) {
            // niente comportamenti propri: si muove solo per seguire
            plugin.getServer().getMobGoals().removeAllGoals(mob);
        }
    }

    void togli(UUID id) {
        Entity pet = fuori.remove(id);
        if (pet != null) {
            pet.remove();
        }
    }

    void togliTutti() {
        fuori.values().forEach(Entity::remove);
        fuori.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void combatte(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player vittima)) {
            return;
        }
        Player autore = event.getDamager() instanceof Player diretto ? diretto
                : event.getDamager() instanceof Projectile freccia && freccia.getShooter() instanceof Player tiratore
                ? tiratore : null;
        if (autore == null || autore.equals(vittima)) {
            return;
        }
        long fino = System.currentTimeMillis() + 15_000L;
        for (Player p : List.of(autore, vittima)) {
            nascosto.put(p.getUniqueId(), fino);
            togli(p.getUniqueId());
        }
    }

    // un pet non deve fermare le frecce
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void proiettile(ProjectileHitEvent event) {
        if (event.getHitEntity() != null && event.getHitEntity().hasMetadata(SEGNO)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        togli(event.getPlayer().getUniqueId());
        nascosto.remove(event.getPlayer().getUniqueId());
    }

    void comando(Player p, String[] args) {
        if (args.length == 0) {
            apri(p);
        } else if (args[0].equalsIgnoreCase("via")) {
            ritira(p);
        } else if (args[0].equalsIgnoreCase("nome") && args.length > 1) {
            String tipo = dati.yml().getString(base(p) + ".attivo");
            String nome = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
            if (tipo == null) {
                plugin.invia(p, "pet-nessuno");
            } else if (!NOME.matcher(nome).matches()) {
                plugin.invia(p, "pet-nome-non-valido");
            } else {
                dati.yml().set(base(p) + ".nomi." + tipo, nome);
                dati.salva();
                togli(p.getUniqueId());
                plugin.invia(p, "pet-rinominato", WestPet.val("nome", nome));
            }
        } else {
            plugin.invia(p, "uso-pet");
        }
    }

    private void ritira(Player p) {
        dati.yml().set(base(p) + ".attivo", null);
        dati.salva();
        togli(p.getUniqueId());
        plugin.invia(p, "pet-via");
    }

    private void apri(Player p) {
        ConfigurationSection tipi = tipi();
        if (tipi == null) {
            return;
        }
        Gui gui = new Gui(4, plugin.testo("<gold><bold>I tuoi pet"));
        List<String> miei = dati.yml().getStringList(base(p) + ".posseduti");
        String attivo = dati.yml().getString(base(p) + ".attivo");
        int slot = 10;
        for (String tipo : tipi.getKeys(false)) {
            if (slot > 25) {
                break;
            }
            Material icona = Material.matchMaterial(tipi.getString(tipo + ".icona", "LEAD"));
            boolean mio = miei.contains(tipo);
            double prezzo = tipi.getDouble(tipo + ".prezzo");
            String stato = tipo.equals(attivo) ? "<green>Con te adesso"
                    : mio ? "<yellow>▸ Clicca per chiamarlo" : "<yellow>▸ Clicca per comprarlo";
            gui.metti(slot, Oggetti.crea(plugin, icona == null ? Material.LEAD : icona,
                    "<gold><bold>" + tipi.getString(tipo + ".nome", tipo),
                    mio ? "<gray>Già tuo" : "<gray>Prezzo: <gold>" + Cifre.soldi(prezzo), " ", stato),
                    clic -> scegli(clic.giocatore(), tipo));
            // due file da sette, saltando i bordi
            slot += slot == 16 ? 3 : 1;
        }
        gui.metti(31, Oggetti.crea(plugin, Material.BARRIER, "<red>Rimanda a casa",
                "<gray>Nome: <white>/pet nome NOME"), clic -> {
            ritira(clic.giocatore());
            clic.giocatore().closeInventory();
        });
        gui.apri(p);
    }

    private void scegli(Player p, String tipo) {
        List<String> miei = new ArrayList<>(dati.yml().getStringList(base(p) + ".posseduti"));
        if (miei.contains(tipo)) {
            attiva(p, tipo);
            p.closeInventory();
            return;
        }
        // l'acquisto si conferma in un secondo menu
        double prezzo = plugin.getConfig().getDouble("pet.tipi." + tipo + ".prezzo");
        plugin.conferma(p, plugin.getConfig().getString("pet.tipi." + tipo + ".nome", tipo), prezzo, () -> {
            List<String> ora = new ArrayList<>(dati.yml().getStringList(base(p) + ".posseduti"));
            if (ora.contains(tipo)) {
                return;
            }
            if (!Soldi.togli(p, prezzo)) {
                plugin.invia(p, "soldi-insufficienti", WestPet.val("prezzo", Cifre.soldi(prezzo)));
                return;
            }
            ora.add(tipo);
            dati.yml().set(base(p) + ".posseduti", ora);
            dati.salva();
            p.saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
            attiva(p, tipo);
        });
    }

    private void attiva(Player p, String tipo) {
        togli(p.getUniqueId());
        dati.yml().set(base(p) + ".attivo", tipo);
        dati.salva();
        plugin.invia(p, "pet-chiamato", WestPet.val("nome",
                plugin.getConfig().getString("pet.tipi." + tipo + ".nome", tipo)));
    }
}
