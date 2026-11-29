package it.westsmp.guardaroba;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Cappelli e accessori 3D. Chi li compra li possiede per sempre; l'oggetto in
 * testa è solo l'immagine: fuori dallo slot dell'elmo sparisce, così non si
 * può scambiare né duplicare.
 */
public final class WestGuardaroba extends WestPlugin implements Listener {

    record Cappello(String id, String nome, double prezzo, String permesso) {
    }

    private NamespacedKey chiave;
    private Dati dati;
    private final Map<String, Cappello> cappelli = new LinkedHashMap<>();

    @Override
    protected void avvia() {
        chiave = new NamespacedKey(this, "cappello");
        dati = Dati.apri(new File(getDataFolder(), "cappelli.yml"));
        carica();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("cappelli", (p, a) -> menu(p), (s, a) -> List.of());
        comando("westguardaroba", this::amministra, (s, a) -> a.length == 1 ? List.of("reload", "dai", "togli")
                : a.length == 2 ? null : a.length == 3 ? List.copyOf(cappelli.keySet()) : List.of());
        getServer().getScheduler().runTaskTimer(this, () -> getServer().getOnlinePlayers().forEach(this::sistema),
                20L, 20L);
    }

    @Override
    protected void ricarica() {
        carica();
    }

    @Override
    public void onDisable() {
        Gui.chiudiTutti();
    }

    private void carica() {
        cappelli.clear();
        ConfigurationSection sezione = getConfig().getConfigurationSection("cappelli");
        if (sezione == null) {
            return;
        }
        for (String id : sezione.getKeys(false)) {
            cappelli.put(id, new Cappello(id, sezione.getString(id + ".nome", id),
                    sezione.getDouble(id + ".prezzo", 10000), sezione.getString(id + ".permesso", "")));
        }
    }

    private void amministra(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            ricaricaTutto();
            invia(sender, "ricaricato");
            return;
        }
        String azione = args.length == 3 ? args[0].toLowerCase(Locale.ROOT) : "";
        var chi = args.length == 3 ? getServer().getOfflinePlayerIfCached(args[1]) : null;
        Cappello c = args.length == 3 ? cappelli.get(args[2].toLowerCase(Locale.ROOT)) : null;
        if (chi == null || c == null || !azione.equals("dai") && !azione.equals("togli")) {
            invia(sender, "uso-admin");
            return;
        }
        UUID id = chi.getUniqueId();
        List<String> suoi = posseduti(id);
        if (azione.equals("dai")) {
            if (!suoi.contains(c.id())) {
                suoi.add(c.id());
            }
        } else {
            suoi.remove(c.id());
            if (c.id().equals(indossato(id))) {
                dati.yml().set("indossato." + id, null);
            }
        }
        dati.yml().set("posseduti." + id, suoi);
        dati.salva();
        invia(sender, "fatto", val("giocatore", args[1]));
    }

    private List<String> posseduti(UUID id) {
        return new ArrayList<>(dati.yml().getStringList("posseduti." + id));
    }

    private String indossato(UUID id) {
        return dati.yml().getString("indossato." + id);
    }

    /** I cappelli riservati a un grado si hanno finché si ha il permesso. */
    private boolean ha(Player p, Cappello c) {
        return posseduti(p.getUniqueId()).contains(c.id())
                || !c.permesso().isEmpty() && p.hasPermission(c.permesso());
    }

    private String quale(ItemStack item) {
        if (item == null || item.getType() != Material.PAPER || item.getItemMeta() == null) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(chiave, PersistentDataType.STRING);
    }

    private ItemStack oggetto(Cappello c, List<String> descrizione) {
        ItemStack item = Oggetti.crea(this, new ItemStack(Material.PAPER), c.nome(), descrizione);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString("westsmp:cappello_" + c.id()));
        meta.getPersistentDataContainer().set(chiave, PersistentDataType.STRING, c.id());
        item.setItemMeta(meta);
        return item;
    }

    private static boolean occupato(Player p) {
        // nella lobby d'ingresso l'inventario resta vuoto: niente cappello
        return p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff")
                || p.getWorld().hasMetadata("westsmp_hub");
    }

    /** Toglie le copie fuori posto e rimette in testa il cappello scelto. */
    private void sistema(Player p) {
        PlayerInventory inv = p.getInventory();
        ItemStack elmo = inv.getHelmet();
        String scelto = indossato(p.getUniqueId());
        Cappello c = scelto == null ? null : cappelli.get(scelto);
        ItemStack[] tutto = inv.getContents();
        for (int i = 0; i < tutto.length; i++) {
            // lo slot 39 è l'elmo
            if (i != 39 && quale(tutto[i]) != null) {
                inv.setItem(i, null);
            }
        }
        for (int i = 0; i < p.getEnderChest().getSize(); i++) {
            if (quale(p.getEnderChest().getItem(i)) != null) {
                p.getEnderChest().setItem(i, null);
            }
        }
        if (quale(p.getItemOnCursor()) != null) {
            p.setItemOnCursor(null);
        }
        if (occupato(p)) {
            return;
        }
        String inTesta = quale(elmo);
        boolean giusto = c != null && ha(p, c);
        if (inTesta != null && (!giusto || !inTesta.equals(c.id()))) {
            inv.setHelmet(null);
            elmo = null;
            inTesta = null;
        }
        if (giusto && inTesta == null && (elmo == null || elmo.getType() == Material.AIR) && !p.isDead()
                && p.getGameMode() != GameMode.SPECTATOR) {
            inv.setHelmet(oggetto(c, getConfig().getStringList("descrizione-in-testa")));
        }
    }

    // ---------------- menu ----------------

    private void menu(Player p) {
        Gui gui = new Gui(4, testo(getConfig().getString("titolo-menu", "<dark_gray>Cappelli")));
        for (int i = 0; i < 36; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        int[] slot = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        int n = 0;
        String scelto = indossato(p.getUniqueId());
        for (Cappello c : cappelli.values()) {
            if (n >= slot.length) {
                break;
            }
            boolean mio = ha(p, c);
            List<String> righe = new ArrayList<>();
            if (c.id().equals(scelto) && mio) {
                righe.add("<green>Lo stai indossando");
                righe.add("<yellow>Clicca per toglierlo");
            } else if (mio) {
                righe.add("<green>È tuo");
                righe.add("<yellow>Clicca per indossarlo");
            } else if (!c.permesso().isEmpty()) {
                righe.add("<red>Riservato ai gradi VIP");
            } else {
                righe.add("<gray>Prezzo: <gold>" + Cifre.soldi(c.prezzo()));
                righe.add("<yellow>Shift + clic per comprarlo");
            }
            gui.metti(slot[n++], oggettoVetrina(c, righe), clic -> scegli(clic.giocatore(), c,
                    clic.tipo().isShiftClick()));
        }
        gui.metti(31, Oggetti.crea(this, Material.BARRIER, "<red><bold>Togli il cappello",
                "<gray>Il cappello resta tuo"), clic -> {
            togli(clic.giocatore());
            menu(clic.giocatore());
        });
        gui.apri(p);
    }

    /** Come il cappello, ma senza il segno: nel menu non va ripulito. */
    private ItemStack oggettoVetrina(Cappello c, List<String> righe) {
        ItemStack item = Oggetti.crea(this, new ItemStack(Material.PAPER), c.nome(), righe);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString("westsmp:cappello_" + c.id()));
        item.setItemMeta(meta);
        return item;
    }

    private void scegli(Player p, Cappello c, boolean shift) {
        if (occupato(p)) {
            invia(p, "non-qui");
            return;
        }
        UUID id = p.getUniqueId();
        if (!ha(p, c)) {
            if (!c.permesso().isEmpty() || !shift) {
                return;
            }
            if (!Soldi.togli(p, c.prezzo())) {
                invia(p, "soldi-insufficienti");
                return;
            }
            List<String> suoi = posseduti(id);
            suoi.add(c.id());
            dati.yml().set("posseduti." + id, suoi);
            dati.salva();
            invia(p, "comprato", nome(c));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
            indossa(p, c);
        } else if (c.id().equals(indossato(id))) {
            togli(p);
        } else {
            indossa(p, c);
        }
        menu(p);
    }

    private void indossa(Player p, Cappello c) {
        ItemStack elmo = p.getInventory().getHelmet();
        dati.yml().set("indossato." + p.getUniqueId(), c.id());
        dati.salva();
        if (elmo != null && elmo.getType() != Material.AIR && quale(elmo) == null) {
            invia(p, "togli-elmo");
            return;
        }
        sistema(p);
        invia(p, "indossato", nome(c));
        p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 1f);
    }

    private net.kyori.adventure.text.minimessage.tag.resolver.TagResolver nome(Cappello c) {
        return net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component("cappello",
                testo(c.nome()));
    }

    private void togli(Player p) {
        if (indossato(p.getUniqueId()) == null) {
            return;
        }
        dati.yml().set("indossato." + p.getUniqueId(), null);
        dati.salva();
        if (quale(p.getInventory().getHelmet()) != null) {
            p.getInventory().setHelmet(null);
        }
        invia(p, "tolto");
    }

    // ---------------- l'oggetto non esce dalla testa ----------------

    @EventHandler(priority = EventPriority.LOW)
    public void clic(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player p)) {
            return;
        }
        boolean cliccato = quale(event.getCurrentItem()) != null;
        if (!cliccato && quale(event.getCursor()) == null) {
            return;
        }
        event.setCancelled(true);
        if (cliccato && event.getClickedInventory() == p.getInventory() && event.getSlot() == 39
                && !occupato(p)) {
            // un clic sul cappello lo toglie, così si può mettere l'elmo
            getServer().getScheduler().runTask(this, () -> togli(p));
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void trascina(InventoryDragEvent event) {
        if (quale(event.getOldCursor()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void morte(PlayerDeathEvent event) {
        event.getDrops().removeIf(i -> quale(i) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void caduto(ItemSpawnEvent event) {
        if (quale(event.getEntity().getItemStack()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        if (quale(event.getPlayer().getInventory().getHelmet()) != null) {
            event.getPlayer().getInventory().setHelmet(null);
        }
    }
}
