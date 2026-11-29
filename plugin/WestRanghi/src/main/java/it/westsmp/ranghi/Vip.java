package it.westsmp.ranghi;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Sfondo;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** I ranghi in vendita: il menu /vip e il cartellone allo spawn. */
final class Vip {

    /** nell'ordine delle tre colonne disegnate nella resource pack */
    static final String[] PACCHETTI = {"vip", "westside", "infernal"};
    /** il modello della pack è 15/16 x 9/16: ingrandito di 16 fa 15 blocchi per 9 */
    private static final float GRANDEZZA = 16f;
    /** la versione delle coordinate salvate: la 2 è quella del tabellone grande */
    private static final int VERSIONE = 2;

    private final WestRanghi plugin;
    private final Dati dati;
    /** id -> le parti del cartellone presenti nel mondo */
    private final Map<String, List<Entity>> presenti = new HashMap<>();

    Vip(WestRanghi plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "vip.yml"));
        aggiorna();
    }

    /** I cartelloni messi quando erano alti 5 blocchi vanno alzati, o finirebbero nel pavimento. */
    private void aggiorna() {
        ConfigurationSection s = dati.yml().getConfigurationSection("cartelloni");
        if (s == null) {
            return;
        }
        for (String id : s.getKeys(false)) {
            String base = "cartelloni." + id + ".";
            if (dati.yml().getInt(base + "versione", 1) >= VERSIONE) {
                continue;
            }
            dati.yml().set(base + "y", dati.yml().getDouble(base + "y") + 1.5);
            // quello della lobby si centra sulla nuova parete
            if (id.startsWith("f_")) {
                dati.yml().set(base + "z", dati.yml().getDouble(base + "z") + 0.5);
            }
            dati.yml().set(base + "versione", VERSIONE);
            dati.salva();
        }
    }

    private String voce(String pacchetto, String campo, String altrimenti) {
        return plugin.getConfig().getString("vip.pacchetti." + pacchetto + "." + campo, altrimenti);
    }

    private List<String> vantaggi(String pacchetto) {
        return plugin.getConfig().getStringList("vip.pacchetti." + pacchetto + ".vantaggi");
    }

    // ---------------- menu ----------------

    void apri(Player p) {
        Gui gui = Sfondo.menu(plugin, Sfondo.VIP);
        for (int i = 0; i < PACCHETTI.length; i++) {
            String id = PACCHETTI[i];
            boolean suo = p.hasPermission("westkit." + id);
            List<String> righe = new ArrayList<>();
            righe.add("<white>Prezzo: <gold><bold>" + voce(id, "prezzo", "?"));
            righe.add(" ");
            for (String v : vantaggi(id)) {
                righe.add("<white>" + v);
            }
            righe.add(" ");
            righe.add(suo ? "<green>Ce l'hai già" : "<yellow>Clicca per comprarlo");
            ItemStack scheda = Sfondo.invisibile(plugin,
                    "<" + voce(id, "colore", "#ffffff") + "><bold>" + voce(id, "nome", id), righe);
            Sfondo.area(gui, i * 3, 0, 3, Sfondo.RIGHE, scheda, clic -> compra(clic.giocatore(), id));
        }
        gui.apri(p);
        p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.6f, 1.4f);
    }

    private void compra(Player p, String id) {
        p.closeInventory();
        plugin.invia(p, "vip-scelto", WestRanghi.val("rango", voce(id, "nome", id)),
                WestRanghi.val("prezzo", voce(id, "prezzo", "?")));
        String link = plugin.getConfig().getString("vip.store", "").trim();
        if (link.startsWith("https://") && !link.contains("'") && !link.contains("<")) {
            // senza il font piccolo, così il link si legge e si copia
            p.sendMessage(plugin.scritta("<aqua><underlined><click:open_url:'" + link + "'>" + link + "</click>"));
        } else {
            plugin.invia(p, "vip-senza-store");
        }
    }

    // ---------------- cartellone ----------------

    void comando(CommandSender sender, String[] args) {
        String azione = args.length >= 2 && args[0].equalsIgnoreCase("cartellone")
                ? args[1].toLowerCase(Locale.ROOT) : "";
        if (azione.equals("crea") && args.length == 7) {
            // /westvip cartellone crea MONDO X Y Z YAW: usata anche da WestLobby
            World mondo = plugin.getServer().getWorld(args[2]);
            try {
                if (mondo != null) {
                    salva("f_" + mondo.getName(), new Location(mondo, Double.parseDouble(args[3]),
                            Double.parseDouble(args[4]), Double.parseDouble(args[5]),
                            Float.parseFloat(args[6]), 0f));
                    plugin.invia(sender, "vip-cartellone-creato");
                    return;
                }
            } catch (NumberFormatException e) {
                // coordinate scritte male: si mostra l'uso
            }
            plugin.invia(sender, "vip-uso");
        } else if (azione.equals("crea") && args.length == 2 && sender instanceof Player p) {
            // dieci blocchi davanti, girato verso chi lo crea (a quarti di giro)
            Location l = p.getLocation();
            float guarda = Math.floorMod(Math.round(l.getYaw() / 90f) * 90, 360);
            double radianti = Math.toRadians(guarda);
            Location centro = new Location(l.getWorld(), l.getX() - Math.sin(radianti) * 10, l.getY() + 4.5,
                    l.getZ() + Math.cos(radianti) * 10, guarda + 180f, 0f);
            salva("c" + System.currentTimeMillis(), centro);
            plugin.invia(p, "vip-cartellone-creato");
        } else if (azione.equals("rimuovi") && sender instanceof Player p) {
            ConfigurationSection s = dati.yml().getConfigurationSection("cartelloni");
            if (s != null) {
                for (String id : new ArrayList<>(s.getKeys(false))) {
                    Location l = posto(id);
                    if (l != null && l.getWorld().equals(p.getWorld())
                            && l.distanceSquared(p.getLocation()) <= 256) {
                        dati.yml().set("cartelloni." + id, null);
                        dati.salva();
                        togli(id);
                        plugin.invia(p, "vip-cartellone-rimosso");
                        return;
                    }
                }
            }
            plugin.invia(p, "vip-nessun-cartellone");
        } else {
            plugin.invia(sender, "vip-uso");
        }
    }

    private void salva(String id, Location l) {
        String base = "cartelloni." + id + ".";
        dati.yml().set(base + "mondo", l.getWorld().getName());
        dati.yml().set(base + "x", l.getX());
        dati.yml().set(base + "y", l.getY());
        dati.yml().set(base + "z", l.getZ());
        dati.yml().set(base + "yaw", (double) l.getYaw());
        dati.yml().set(base + "versione", VERSIONE);
        dati.salva();
        togli(id);
        cura();
    }

    private Location posto(String id) {
        String base = "cartelloni." + id + ".";
        World mondo = plugin.getServer().getWorld(dati.yml().getString(base + "mondo", ""));
        if (mondo == null) {
            return null;
        }
        return new Location(mondo, dati.yml().getDouble(base + "x"), dati.yml().getDouble(base + "y"),
                dati.yml().getDouble(base + "z"), (float) dati.yml().getDouble(base + "yaw"), 0f);
    }

    private void togli(String id) {
        List<Entity> parti = presenti.remove(id);
        if (parti != null) {
            parti.forEach(Entity::remove);
        }
    }

    void spegni() {
        new ArrayList<>(presenti.keySet()).forEach(this::togli);
    }

    /** Ricrea i cartelloni nei chunk caricati (non vengono salvati nel mondo). */
    void cura() {
        ConfigurationSection s = dati.yml().getConfigurationSection("cartelloni");
        if (s == null) {
            return;
        }
        for (String id : s.getKeys(false)) {
            Location l = posto(id);
            if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                continue;
            }
            List<Entity> parti = presenti.get(id);
            if (parti != null && parti.stream().allMatch(Entity::isValid)) {
                continue;
            }
            togli(id);
            presenti.put(id, disegna(l));
        }
    }

    /** Il manifesto (ranghi, prezzi e vantaggi) è tutto disegnato nel modello della pack. */
    private List<Entity> disegna(Location centro) {
        ItemStack foglio = new ItemStack(Material.PAPER);
        ItemMeta meta = foglio.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString("westsmp:cartellone_vip"));
        foglio.setItemMeta(meta);
        return List.of(centro.getWorld().spawn(centro, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(foglio);
            d.setRotation(centro.getYaw(), 0f);
            d.setBrightness(new Display.Brightness(15, 15));
            // visibile anche da lontano, come un cartellone vero
            d.setViewRange(2f);
            Transformation forma = d.getTransformation();
            forma.getScale().set(GRANDEZZA, GRANDEZZA, GRANDEZZA);
            d.setTransformation(forma);
        }));
    }
}
