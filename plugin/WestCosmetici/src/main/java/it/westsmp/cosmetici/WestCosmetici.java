package it.westsmp.cosmetici;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.WestPlugin;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Scie di particelle, colore del nome e messaggi di entrata. */
@SuppressWarnings("deprecation")
public final class WestCosmetici extends WestPlugin implements Listener {

    /** codici colore classici per la chat */
    private static final Map<String, String> CODICI = Map.ofEntries(
            Map.entry("dark_blue", "§1"), Map.entry("dark_green", "§2"), Map.entry("dark_aqua", "§3"),
            Map.entry("dark_red", "§4"), Map.entry("dark_purple", "§5"), Map.entry("gold", "§6"),
            Map.entry("gray", "§7"), Map.entry("blue", "§9"), Map.entry("green", "§a"),
            Map.entry("aqua", "§b"), Map.entry("red", "§c"), Map.entry("light_purple", "§d"),
            Map.entry("yellow", "§e"));

    private final Map<UUID, Location> ultime = new HashMap<>();
    /** colore per la chat, letto anche dal thread della chat */
    private final Map<UUID, String> colori = new ConcurrentHashMap<>();

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("cosmetici", (p, a) -> principale(p), (s, a) -> List.of());
        comando("westcosmetici", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, this::scie, 20L, 4L);
        // il permesso può cambiare (rango tolto o scaduto)
        getServer().getScheduler().runTaskTimer(this,
                () -> getServer().getOnlinePlayers().forEach(this::applica), 40L, 200L);
    }

    @Override
    public void onDisable() {
        for (Player p : getServer().getOnlinePlayers()) {
            p.removeMetadata("westsmp_colore", this);
        }
        Gui.chiudiTutti();
    }

    private NamespacedKey chiave(String categoria) {
        return new NamespacedKey(this, categoria);
    }

    /** La voce scelta, solo se esiste ancora e il giocatore ha il permesso. */
    private String scelta(Player p, String categoria) {
        String id = p.getPersistentDataContainer().get(chiave(categoria), PersistentDataType.STRING);
        if (id == null) {
            return null;
        }
        String permesso = getConfig().getString(categoria + "." + id + ".permesso");
        return permesso != null && p.hasPermission(permesso) ? id : null;
    }

    private void applica(Player p) {
        String id = scelta(p, "colori");
        String colore = id == null ? null : getConfig().getString("colori." + id + ".colore");
        p.removeMetadata("westsmp_colore", this);
        if (colore != null && CODICI.containsKey(colore)) {
            p.setMetadata("westsmp_colore", new FixedMetadataValue(this, colore));
            colori.put(p.getUniqueId(), CODICI.get(colore));
        } else {
            colori.remove(p.getUniqueId());
        }
    }

    private void principale(Player p) {
        Gui gui = new Gui(3, testo("<light_purple><bold>Cosmetici"));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        gui.metti(11, Oggetti.crea(this, Material.BLAZE_POWDER, "<gold><bold>Scie", "<gray>Particelle mentre cammini",
                "<yellow>Clicca per aprire"), c -> categoria(c.giocatore(), "scie", "<gold><bold>Scie"));
        gui.metti(13, Oggetti.crea(this, Material.NAME_TAG, "<aqua><bold>Colore del nome",
                "<gray>In chat, tab e sopra la testa", "<yellow>Clicca per aprire"),
                c -> categoria(c.giocatore(), "colori", "<aqua><bold>Colore del nome"));
        gui.metti(15, Oggetti.crea(this, Material.BELL, "<yellow><bold>Messaggio di entrata",
                "<gray>Annuncia il tuo arrivo", "<yellow>Clicca per aprire"),
                c -> categoria(c.giocatore(), "entrate", "<yellow><bold>Messaggio di entrata"));
        gui.apri(p);
    }

    private void categoria(Player p, String categoria, String titolo) {
        Gui gui = new Gui(4, testo(titolo));
        disegna(gui, p, categoria);
        gui.apri(p);
    }

    private void disegna(Gui gui, Player p, String categoria) {
        gui.svuota();
        for (int i = 27; i < 36; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        ConfigurationSection s = getConfig().getConfigurationSection(categoria);
        String attuale = scelta(p, categoria);
        int slot = 0;
        if (s != null) {
            for (String id : s.getKeys(false)) {
                if (slot >= 27) {
                    break;
                }
                boolean permesso = p.hasPermission(s.getString(id + ".permesso", "westcosmetici.admin"));
                Material icona = Material.matchMaterial(s.getString(id + ".icona", "PAPER"));
                String stato = id.equals(attuale) ? "<green>In uso"
                        : permesso ? "<yellow>Clicca per usare"
                        : "<red>Serve il rango " + s.getString(id + ".rango", "superiore");
                gui.metti(slot++, Oggetti.crea(this, icona == null ? Material.PAPER : icona,
                        s.getString(id + ".nome", id), stato), clic -> {
                    if (!permesso) {
                        invia(clic.giocatore(), "non-sbloccato");
                        return;
                    }
                    clic.giocatore().getPersistentDataContainer()
                            .set(chiave(categoria), PersistentDataType.STRING, id);
                    applica(clic.giocatore());
                    invia(clic.giocatore(), "attivato");
                    disegna(gui, clic.giocatore(), categoria);
                });
            }
        }
        gui.metti(30, Oggetti.crea(this, Material.ARROW, "<yellow>◂ Indietro"), c -> principale(c.giocatore()));
        gui.metti(32, Oggetti.crea(this, Material.BARRIER, "<red>Togli"), clic -> {
            clic.giocatore().getPersistentDataContainer().remove(chiave(categoria));
            applica(clic.giocatore());
            invia(clic.giocatore(), "tolto");
            disegna(gui, clic.giocatore(), categoria);
        });
    }

    private void scie() {
        for (Player p : getServer().getOnlinePlayers()) {
            Location adesso = p.getLocation();
            Location prima = ultime.put(p.getUniqueId(), adesso);
            if (prima == null || !prima.getWorld().equals(adesso.getWorld())
                    || prima.distanceSquared(adesso) < 0.04) {
                continue;
            }
            if (p.getGameMode() == GameMode.SPECTATOR || p.hasMetadata("westsmp_vanish")
                    || p.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                continue;
            }
            String id = scelta(p, "scie");
            if (id == null) {
                continue;
            }
            try {
                Particle particella = Particle.valueOf(
                        getConfig().getString("scie." + id + ".particella", "").toUpperCase(Locale.ROOT));
                if (particella.getDataType() == Void.class) {
                    p.getWorld().spawnParticle(particella, adesso.add(0, 0.15, 0), 2, 0.2, 0.05, 0.2, 0.0);
                }
            } catch (IllegalArgumentException e) {
                // particella scritta male nel config: si ignora
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        applica(p);
        String id = scelta(p, "entrate");
        if (id != null && !p.hasMetadata("westsmp_vanish")) {
            event.joinMessage(testo(getConfig().getString("entrate." + id + ".testo", ""),
                    val("giocatore", p.getName())));
        }
    }

    /** Colora il nome nel formato preparato da LPC. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent event) {
        String codice = colori.get(event.getPlayer().getUniqueId());
        // allo staff il nome lo colora WestBoard, come la taghetta
        if (codice == null || event.getPlayer().hasMetadata("westsmp_staffcolore")) {
            return;
        }
        String formato = event.getFormat();
        String nome = event.getPlayer().getName();
        String cercato = formato.contains("%1$s") ? "%1$s" : nome;
        int dove = formato.indexOf(cercato);
        if (dove >= 0) {
            event.setFormat(formato.substring(0, dove) + codice + cercato + "§r"
                    + formato.substring(dove + cercato.length()));
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        ultime.remove(event.getPlayer().getUniqueId());
        colori.remove(event.getPlayer().getUniqueId());
    }
}
