package it.westsmp.pet;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Il cavallo personale: si compra una volta e si richiama quando serve. */
final class Cavalli implements Listener {

    static final String SEGNO = "westsmp_cavallo";
    private static final long SENZA_CAVALIERE = 30_000L;

    private static final class Fuori {
        final Horse cavallo;
        long sceso = System.currentTimeMillis();

        Fuori(Horse cavallo) {
            this.cavallo = cavallo;
        }
    }

    private final WestPet plugin;
    private final Dati dati;
    private final Map<UUID, Fuori> fuori = new HashMap<>();
    private final Map<UUID, Long> pause = new HashMap<>();

    Cavalli(WestPet plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private static String base(Player p) {
        return p.getUniqueId() + ".cavallo";
    }

    private boolean comprato(Player p) {
        return dati.yml().getBoolean(base(p) + ".comprato", false);
    }

    private int velocita(Player p) {
        return dati.yml().getInt(base(p) + ".velocita");
    }

    private boolean permesso(Player p) {
        return !p.hasMetadata("westsmp_arena") && !p.hasMetadata("westsmp_duello")
                && !plugin.getConfig().getStringList("cavallo.mondi-vietati").contains(p.getWorld().getName());
    }

    void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(java.util.Locale.ROOT);
        if (azione.equals("via")) {
            plugin.invia(p, togli(p.getUniqueId()) ? "cavallo-via" : "cavallo-non-fuori");
        } else if (azione.equals("menu") || !comprato(p)) {
            apri(p);
        } else {
            chiama(p);
        }
    }

    private void chiama(Player p) {
        long manca = pause.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis();
        if (!permesso(p)) {
            plugin.invia(p, "cavallo-qui-no");
            return;
        }
        if (manca > 0) {
            plugin.invia(p, "cavallo-pausa", WestPet.val("tempo", Cifre.durata(manca)));
            return;
        }
        if (p.isInsideVehicle() || p.isGliding() || p.isFlying() || !((Entity) p).isOnGround()) {
            plugin.invia(p, "cavallo-a-terra");
            return;
        }
        togli(p.getUniqueId());
        pause.put(p.getUniqueId(), System.currentTimeMillis() + 10_000L);
        double passo = plugin.getConfig().getDouble("cavallo.velocita-base", 0.225)
                + velocita(p) * plugin.getConfig().getDouble("cavallo.velocita-per-livello", 0.035);
        Horse cavallo = p.getWorld().spawn(p.getLocation(), Horse.class, h -> {
            h.setPersistent(false);
            h.setRemoveWhenFarAway(false);
            h.setCanPickupItems(false);
            h.setTamed(true);
            h.setOwner(p);
            h.setAdult();
            h.setAgeLock(true);
            h.setMetadata(SEGNO, new FixedMetadataValue(plugin, p.getUniqueId().toString()));
            h.getInventory().setSaddle(new ItemStack(Material.SADDLE));
            attributo(h, Attribute.MOVEMENT_SPEED, Math.min(0.34, passo));
            attributo(h, Attribute.JUMP_STRENGTH, 0.7);
            attributo(h, Attribute.MAX_HEALTH, 30);
            h.setHealth(30);
            h.customName(plugin.testo("<gold>Cavallo di <giocatore>", WestPet.val("giocatore", p.getName())));
            h.setCustomNameVisible(true);
        });
        fuori.put(p.getUniqueId(), new Fuori(cavallo));
        p.playSound(p.getLocation(), Sound.ENTITY_HORSE_SADDLE, 1f, 1f);
        plugin.invia(p, "cavallo-arrivato");
    }

    private static void attributo(Horse h, Attribute quale, double valore) {
        AttributeInstance a = h.getAttribute(quale);
        if (a != null) {
            a.setBaseValue(valore);
        }
    }

    /** Il cavallo se ne va: da solo, quindi senza lasciare sella o altro. */
    boolean togli(UUID id) {
        Fuori suo = fuori.remove(id);
        if (suo == null) {
            return false;
        }
        suo.cavallo.eject();
        suo.cavallo.remove();
        return true;
    }

    void togliTutti() {
        new ArrayList<>(fuori.keySet()).forEach(this::togli);
    }

    void controlla() {
        long adesso = System.currentTimeMillis();
        for (UUID id : new ArrayList<>(fuori.keySet())) {
            Fuori suo = fuori.get(id);
            Player p = plugin.getServer().getPlayer(id);
            if (p == null || !suo.cavallo.isValid() || !permesso(p)
                    || !p.getWorld().equals(suo.cavallo.getWorld())) {
                togli(id);
            } else if (!suo.cavallo.getPassengers().isEmpty()) {
                suo.sceso = adesso;
            } else if (adesso - suo.sceso > SENZA_CAVALIERE) {
                togli(id);
                plugin.invia(p, "cavallo-via");
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void muore(EntityDeathEvent event) {
        if (!event.getEntity().hasMetadata(SEGNO)) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        for (Map.Entry<UUID, Fuori> voce : new ArrayList<>(fuori.entrySet())) {
            if (voce.getValue().cavallo.equals(event.getEntity())) {
                fuori.remove(voce.getKey());
                int minuti = plugin.getConfig().getInt("cavallo.pausa-se-muore-minuti", 5);
                pause.put(voce.getKey(), System.currentTimeMillis() + minuti * 60_000L);
                Player p = plugin.getServer().getPlayer(voce.getKey());
                if (p != null) {
                    plugin.invia(p, "cavallo-caduto", WestPet.val("minuti", minuti));
                }
            }
        }
    }

    // prima del salvataggio del giocatore, così il cavallo non resta legato a lui
    @EventHandler(priority = EventPriority.LOWEST)
    public void esce(PlayerQuitEvent event) {
        togli(event.getPlayer().getUniqueId());
    }

    private void apri(Player p) {
        Gui gui = new Gui(3, plugin.testo("<gold><bold>La tua stalla"));
        if (!comprato(p)) {
            double prezzo = plugin.getConfig().getDouble("cavallo.prezzo", 8000);
            gui.metti(13, Oggetti.crea(plugin, Material.SADDLE, "<gold><bold>Compra il cavallo",
                    "<gray>Si compra una volta sola,", "<gray>poi lo chiami con <white>/cavallo", " ",
                    "<gray>Prezzo: <gold>" + Cifre.soldi(prezzo), "<yellow>Clicca per aprire"),
                    clic -> compra(clic.giocatore(), "il cavallo", prezzo, -1));
            gui.apri(p);
            return;
        }
        gui.metti(11, Oggetti.crea(plugin, Material.SADDLE, "<gold><bold>Chiama il cavallo", "<yellow>Clicca per aprire"),
                clic -> {
                    clic.giocatore().closeInventory();
                    chiama(clic.giocatore());
                });
        int livello = velocita(p);
        List<Double> prezzi = plugin.getConfig().getDoubleList("cavallo.prezzi-velocita");
        List<String> righe = new ArrayList<>();
        righe.add("<gray>Livello <white>" + livello + "<gray>/" + prezzi.size());
        if (livello < prezzi.size()) {
            righe.add("<gray>Prezzo: <gold>" + Cifre.soldi(prezzi.get(livello)));
            righe.add("<yellow>Clicca per migliorare");
            gui.metti(15, Oggetti.crea(plugin, new ItemStack(Material.GOLDEN_CARROT), "<aqua><bold>Velocità",
                    righe), clic -> compra(clic.giocatore(), "più velocità", prezzi.get(livello), livello + 1));
        } else {
            righe.add("<green>Al massimo!");
            gui.metti(15, Oggetti.crea(plugin, new ItemStack(Material.GOLDEN_CARROT), "<aqua><bold>Velocità",
                    righe));
        }
        gui.apri(p);
    }

    /** livello -1 = il cavallo stesso. */
    private void compra(Player p, String cosa, double prezzo, int livello) {
        plugin.conferma(p, cosa, prezzo, () -> {
            // controllo di nuovo: nel frattempo potrebbe averlo già comprato
            if (livello < 0 ? comprato(p) : velocita(p) != livello - 1) {
                return;
            }
            if (!Soldi.togli(p, prezzo)) {
                plugin.invia(p, "soldi-insufficienti", WestPet.val("prezzo", Cifre.soldi(prezzo)));
                return;
            }
            if (livello < 0) {
                dati.yml().set(base(p) + ".comprato", true);
            } else {
                dati.yml().set(base(p) + ".velocita", livello);
                togli(p.getUniqueId());
            }
            dati.salva();
            p.saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
            plugin.invia(p, "cavallo-comprato");
        });
    }
}
