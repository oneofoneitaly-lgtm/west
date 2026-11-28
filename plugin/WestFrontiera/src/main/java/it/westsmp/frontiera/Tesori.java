package it.westsmp.frontiera;

import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Cacce al tesoro: una mappa personale che indica un punto lontano. */
final class Tesori implements Listener {

    private record Premio(String nome, int peso) {
    }

    private final WestFrontiera plugin;
    private final Dati dati;
    private final NamespacedKey mappa;
    private final Set<UUID> cercando = new HashSet<>();

    Tesori(WestFrontiera plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
        this.mappa = new NamespacedKey(plugin, "tesoro");
    }

    private static String base(Player p) {
        return "cacce." + p.getUniqueId();
    }

    private boolean attiva(Player p) {
        return dati.yml().contains(base(p) + ".x");
    }

    /** Il punto del tesoro, oppure null se il mondo non c'è più. */
    private Location punto(Player p) {
        org.bukkit.World mondo = plugin.getServer().getWorld(dati.yml().getString(base(p) + ".mondo", ""));
        return mondo == null ? null : new Location(mondo, dati.yml().getInt(base(p) + ".x") + 0.5,
                dati.yml().getInt(base(p) + ".y"), dati.yml().getInt(base(p) + ".z") + 0.5);
    }

    private boolean sua(Player p, ItemStack item) {
        if (item == null || item.getType() != Material.PAPER) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && p.getUniqueId().toString()
                .equals(meta.getPersistentDataContainer().get(mappa, PersistentDataType.STRING));
    }

    private void consegna(Player p, Location dove) {
        for (ItemStack item : p.getInventory().getContents()) {
            if (sua(p, item)) {
                return;
            }
        }
        ItemStack carta = Oggetti.crea(plugin, Material.PAPER, "<gold><bold>Mappa del tesoro",
                "<gray>X <white>" + dove.getBlockX() + " <gray>Z <white>" + dove.getBlockZ(),
                "<gray>Tienila in mano per seguire la freccia,",
                "<gray>poi fai <white>clic destro <gray>sul posto.");
        ItemMeta meta = carta.getItemMeta();
        meta.getPersistentDataContainer().set(mappa, PersistentDataType.STRING, p.getUniqueId().toString());
        carta.setItemMeta(meta);
        Oggetti.dai(p, carta);
    }

    void comando(Player p, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("abbandona")) {
            if (attiva(p)) {
                chiudi(p);
                plugin.invia(p, "tesoro-abbandonato");
            } else {
                plugin.invia(p, "tesoro-nessuno");
            }
            return;
        }
        if (attiva(p)) {
            Location dove = punto(p);
            if (dove != null) {
                consegna(p, dove);
                plugin.invia(p, "tesoro-in-corso", WestFrontiera.val("x", dove.getBlockX()),
                        WestFrontiera.val("z", dove.getBlockZ()));
                return;
            }
            dati.yml().set(base(p), null);
        }
        long manca = dati.yml().getLong("pause-tesoro." + p.getUniqueId()) - System.currentTimeMillis();
        if (manca > 0 && !p.hasPermission("westfrontiera.admin")) {
            plugin.invia(p, "tesoro-pausa", WestFrontiera.val("tempo", Cifre.durata(manca)));
            return;
        }
        double costo = Math.max(0, plugin.getConfig().getDouble("tesori.costo", 250));
        if (costo > 0 && Soldi.saldo(p) < costo) {
            plugin.invia(p, "soldi-insufficienti", WestFrontiera.val("prezzo", Cifre.soldi(costo)));
            return;
        }
        if (!Oggetti.haPosto(p)) {
            plugin.invia(p, "inventario-pieno");
            return;
        }
        if (!cercando.add(p.getUniqueId())) {
            return;
        }
        plugin.invia(p, "tesoro-cercando");
        int minimo = Math.max(50, plugin.getConfig().getInt("tesori.distanza-minima", 300));
        int massimo = Math.max(minimo + 50, plugin.getConfig().getInt("tesori.distanza-massima", 1500));
        plugin.trovaPosto(null, minimo, massimo, dove -> {
            cercando.remove(p.getUniqueId());
            if (!p.isOnline() || attiva(p)) {
                return;
            }
            if (dove == null || costo > 0 && !Soldi.togli(p, costo)) {
                plugin.invia(p, "tesoro-fallito");
                return;
            }
            dati.yml().set(base(p) + ".mondo", dove.getWorld().getName());
            dati.yml().set(base(p) + ".x", dove.getBlockX());
            dati.yml().set(base(p) + ".y", dove.getBlockY());
            dati.yml().set(base(p) + ".z", dove.getBlockZ());
            dati.salva();
            consegna(p, dove);
            plugin.invia(p, "tesoro-iniziato", WestFrontiera.val("x", dove.getBlockX()),
                    WestFrontiera.val("z", dove.getBlockZ()));
        });
    }

    /** Fine della caccia: via la mappa e si aspetta prima della prossima. */
    private void chiudi(Player p) {
        ItemStack[] oggetti = p.getInventory().getContents();
        for (int i = 0; i < oggetti.length; i++) {
            if (sua(p, oggetti[i])) {
                p.getInventory().setItem(i, null);
            }
        }
        dati.yml().set(base(p), null);
        dati.yml().set("pause-tesoro." + p.getUniqueId(), System.currentTimeMillis()
                + Math.max(0, plugin.getConfig().getInt("tesori.pausa-minuti", 60)) * 60_000L);
        dati.salva();
    }

    /** La freccia sopra la barra per chi tiene la mappa in mano. */
    void guida() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (!sua(p, p.getInventory().getItemInMainHand()) || !attiva(p)) {
                continue;
            }
            Location dove = punto(p);
            Location qui = p.getLocation();
            if (dove == null || !dove.getWorld().equals(qui.getWorld())) {
                p.sendActionBar(plugin.messaggio("tesoro-altro-mondo"));
                continue;
            }
            double dx = dove.getX() - qui.getX();
            double dz = dove.getZ() - qui.getZ();
            double distanza = Math.hypot(dx, dz);
            p.sendActionBar(plugin.messaggio(distanza <= 3 ? "tesoro-sopra" : "tesoro-freccia",
                    WestFrontiera.val("freccia", Calcoli.freccia(qui.getYaw(), dx, dz)),
                    WestFrontiera.val("distanza", Math.round(distanza))));
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void scava(PlayerInteractEvent event) {
        Player p = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !sua(p, event.getItem())
                || event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_AIR) {
            return;
        }
        event.setCancelled(true);
        Location dove = attiva(p) ? punto(p) : null;
        if (dove == null) {
            plugin.invia(p, "tesoro-nessuno");
            return;
        }
        Location qui = p.getLocation();
        if (!dove.getWorld().equals(qui.getWorld())
                || Math.hypot(dove.getX() - qui.getX(), dove.getZ() - qui.getZ()) > 3) {
            plugin.invia(p, "tesoro-non-qui");
            return;
        }
        List<Premio> premi = new ArrayList<>();
        var sezione = plugin.getConfig().getConfigurationSection("tesori.premi");
        if (sezione != null) {
            for (String chiave : sezione.getKeys(false)) {
                premi.add(new Premio(chiave, sezione.getInt(chiave + ".peso", 1)));
            }
        }
        // prima si chiude la caccia: il premio non si può prendere due volte
        chiudi(p);
        Premio vinto = Calcoli.estrai(premi, Premio::peso, ThreadLocalRandom.current().nextDouble());
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, qui, 60, 1.0, 1.0, 1.0, 0.1);
        p.playSound(qui, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        Contatori.aggiungi(p, "tesori", 1);
        if (vinto != null) {
            plugin.premia("tesori.premi." + vinto.nome(), p);
            String nome = plugin.getConfig().getString("tesori.premi." + vinto.nome() + ".nome",
                    vinto.nome().toLowerCase(Locale.ROOT));
            plugin.annuncia("tesoro-trovato", WestFrontiera.val("giocatore", p.getName()),
                    WestFrontiera.val("premio", nome));
        }
    }
}
