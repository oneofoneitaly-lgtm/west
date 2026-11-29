package it.westsmp.cucina;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Contatori;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.FoodComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Cucina del West: piatti nuovi, da preparare vicino a un fuoco, con effetti. */
public final class WestCucina extends WestPlugin implements Listener {

    private record Piatto(String id, String nome, Material base, int porzioni, int fame, double saziet,
                          List<Ingrediente> ingredienti, List<String> effetti) {
    }

    private NamespacedKey chiave;
    private final Map<String, Piatto> piatti = new LinkedHashMap<>();

    @Override
    protected void avvia() {
        chiave = new NamespacedKey(this, "piatto");
        carica();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("cucina", (p, a) -> menu(p), (s, a) -> List.of());
        comando("westcucina", new ComandoReload(this));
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
        piatti.clear();
        ConfigurationSection sezione = getConfig().getConfigurationSection("piatti");
        if (sezione == null) {
            return;
        }
        for (String id : sezione.getKeys(false)) {
            ConfigurationSection s = sezione.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            Material base = Material.matchMaterial(s.getString("base", "BREAD"));
            List<Ingrediente> ingredienti = new ArrayList<>();
            boolean giusti = true;
            for (String riga : s.getStringList("ingredienti")) {
                Ingrediente i = Ingrediente.leggi(riga);
                if (i == null || i.materiali().stream().anyMatch(n -> Material.matchMaterial(n) == null)) {
                    giusti = false;
                } else {
                    ingredienti.add(i);
                }
            }
            // una ricetta senza ingredienti regalerebbe il cibo
            if (base == null || !base.isEdible() || !giusti || ingredienti.isEmpty()) {
                getLogger().warning("Piatto '" + id + "' scritto male: ignorato.");
                continue;
            }
            piatti.put(id, new Piatto(id, s.getString("nome", id), base,
                    Math.max(1, Math.min(16, s.getInt("porzioni", 1))), Math.max(0, s.getInt("fame", 6)),
                    Math.max(0, s.getDouble("sazieta", 8)), ingredienti, s.getStringList("effetti")));
        }
    }

    private String quale(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || item.getItemMeta() == null) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(chiave, PersistentDataType.STRING);
    }

    private static PotionEffectType effetto(String nome) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)
                .get(NamespacedKey.minecraft(nome.toLowerCase(Locale.ROOT)));
    }

    /** "SPEED:120:1" = velocità I per 120 secondi. */
    private static PotionEffect leggiEffetto(String riga) {
        String[] p = riga.split(":");
        PotionEffectType tipo = effetto(p[0].trim());
        if (tipo == null) {
            return null;
        }
        int secondi = p.length > 1 ? Math.max(1, Cifre.intero(p[1].trim(), 30)) : 30;
        int livello = p.length > 2 ? Math.max(1, Math.min(5, Cifre.intero(p[2].trim(), 1))) : 1;
        return new PotionEffect(tipo, secondi * 20, livello - 1);
    }

    /** Il nome dell'effetto nella lingua del giocatore, con durata e livello. */
    private List<Component> descriviEffetti(Piatto piatto) {
        List<Component> righe = new ArrayList<>();
        for (String riga : piatto.effetti()) {
            PotionEffect e = leggiEffetto(riga);
            if (e != null) {
                righe.add(Oggetti.dritto(messaggio("riga-effetto",
                        Placeholder.component("effetto", Component.translatable(e.getType().translationKey())),
                        val("livello", e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : ""),
                        val("durata", Cifre.durata(e.getDuration() * 50L)))));
            }
        }
        return righe;
    }

    private ItemStack crea(Piatto piatto) {
        ItemStack item = Oggetti.crea(this, new ItemStack(piatto.base(), 1), piatto.nome(), List.of());
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString("westsmp:cibo_" + piatto.id()));
        meta.lore(descriviEffetti(piatto));
        // si può mangiare anche a fame piena, per avere gli effetti
        FoodComponent cibo = meta.getFood();
        cibo.setNutrition(piatto.fame());
        cibo.setSaturation((float) piatto.saziet());
        cibo.setCanAlwaysEat(true);
        meta.setFood(cibo);
        meta.getPersistentDataContainer().set(chiave, PersistentDataType.STRING, piatto.id());
        item.setItemMeta(meta);
        return item;
    }

    private boolean fuocoVicino(Player p) {
        if (!getConfig().getBoolean("serve-fuoco", true)) {
            return true;
        }
        int r = Math.max(1, Math.min(8, getConfig().getInt("raggio-fuoco", 4)));
        Block qui = p.getLocation().getBlock();
        for (int x = -r; x <= r; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -r; z <= r; z++) {
                    Block b = qui.getRelative(x, y, z);
                    Material m = b.getType();
                    if (m == Material.FURNACE || m == Material.SMOKER) {
                        return true;
                    }
                    if ((m == Material.CAMPFIRE || m == Material.SOUL_CAMPFIRE)
                            && b.getBlockData() instanceof Lightable l && l.isLit()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static TagResolver nomi(Ingrediente voce) {
        Component testo = Component.empty();
        for (int i = 0; i < voce.materiali().size(); i++) {
            Material m = Material.matchMaterial(voce.materiali().get(i));
            if (i > 0) {
                testo = testo.append(Component.text(" / "));
            }
            testo = testo.append(Component.translatable(m == null ? "?" : m.translationKey()));
        }
        return Placeholder.component("ingrediente", testo);
    }

    private void menu(Player p) {
        Gui gui = new Gui(4, testo(getConfig().getString("titolo-menu", "<dark_gray>Cucina del West")));
        for (int i = 0; i < 36; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        int[] slot = {10, 12, 14, 16, 19, 21, 23, 25, 11, 13, 15, 20, 22, 24};
        int n = 0;
        for (Piatto piatto : piatti.values()) {
            if (n >= slot.length) {
                break;
            }
            ItemStack vetrina = crea(piatto);
            vetrina.setAmount(Math.min(piatto.porzioni(), vetrina.getMaxStackSize()));
            ItemMeta meta = vetrina.getItemMeta();
            List<Component> righe = new ArrayList<>(descriviEffetti(piatto));
            righe.add(Component.empty());
            righe.add(Oggetti.dritto(messaggio("titolo-ingredienti")));
            for (Ingrediente voce : piatto.ingredienti()) {
                righe.add(Oggetti.dritto(messaggio("riga-ingrediente", val("quanti", voce.quanti()), nomi(voce))));
            }
            righe.add(Component.empty());
            righe.add(Oggetti.dritto(messaggio("clic-cucina", val("porzioni", piatto.porzioni()))));
            meta.lore(righe);
            vetrina.setItemMeta(meta);
            gui.metti(slot[n++], vetrina, clic -> cucina(clic.giocatore(), piatto,
                    clic.tipo().isShiftClick() ? 8 : 1));
        }
        gui.apri(p);
    }

    private void cucina(Player p, Piatto piatto, int volte) {
        if (p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff")) {
            invia(p, "non-qui");
            return;
        }
        if (!fuocoVicino(p)) {
            invia(p, "serve-fuoco");
            return;
        }
        int fatte = 0;
        for (; fatte < volte; fatte++) {
            ItemStack[] zaino = p.getInventory().getStorageContents();
            String[] materiali = new String[zaino.length];
            int[] quanti = new int[zaino.length];
            for (int i = 0; i < zaino.length; i++) {
                ItemStack item = zaino[i];
                // gli oggetti rinominati e i piatti già pronti non si toccano
                if (item != null && item.getType() != Material.AIR && quale(item) == null
                        && (item.getItemMeta() == null || !item.getItemMeta().hasDisplayName())) {
                    materiali[i] = item.getType().name();
                    quanti[i] = item.getAmount();
                }
            }
            int[] tolti = Ingrediente.prelievo(materiali, quanti, piatto.ingredienti());
            if (tolti == null) {
                break;
            }
            int bottiglie = 0;
            for (int i = 0; i < zaino.length; i++) {
                if (tolti[i] > 0) {
                    if (zaino[i].getType() == Material.HONEY_BOTTLE) {
                        bottiglie += tolti[i];
                    }
                    zaino[i].setAmount(zaino[i].getAmount() - tolti[i]);
                }
            }
            p.getInventory().setStorageContents(zaino);
            for (int i = 0; i < piatto.porzioni(); i++) {
                Oggetti.dai(p, crea(piatto));
            }
            if (bottiglie > 0) {
                Oggetti.dai(p, new ItemStack(Material.GLASS_BOTTLE, bottiglie));
            }
        }
        if (fatte == 0) {
            invia(p, "mancano-ingredienti");
            return;
        }
        Contatori.aggiungi(p, "piatti", (long) fatte * piatto.porzioni());
        p.playSound(p.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 0.8f, 1.3f);
        invia(p, "cucinato", val("quanti", fatte * piatto.porzioni()),
                Placeholder.component("piatto", testo(piatto.nome())));
    }

    // ---------------- mangiare ----------------

    @EventHandler(ignoreCancelled = true)
    public void mangia(PlayerItemConsumeEvent event) {
        String id = quale(event.getItem());
        Piatto piatto = id == null ? null : piatti.get(id);
        if (piatto == null) {
            return;
        }
        Player p = event.getPlayer();
        // un tick dopo: così gli effetti del cibo di base non li coprono
        getServer().getScheduler().runTask(this, () -> {
            if (!p.isOnline() || p.isDead()) {
                return;
            }
            for (String riga : piatto.effetti()) {
                PotionEffect e = leggiEffetto(riga);
                if (e != null) {
                    p.addPotionEffect(e);
                }
            }
        });
    }

    @EventHandler
    public void ricetta(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (quale(item) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void alambicco(BrewEvent event) {
        if (quale(event.getContents().getIngredient()) != null) {
            event.setCancelled(true);
        }
    }

    /** I piatti non si danno agli animali per sbaglio. */
    @EventHandler(ignoreCancelled = true)
    public void animali(PlayerInteractEntityEvent event) {
        if (quale(event.getPlayer().getInventory().getItem(event.getHand())) != null) {
            event.setCancelled(true);
        }
    }
}
