package it.westsmp.arsenale;

import it.westsmp.common.Cifre;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Piazzati;
import it.westsmp.common.Soldi;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Ageable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Il menu /incanti e quello che ogni incantesimo fa. */
final class Incanti implements Listener {

    private final WestArsenale plugin;
    private final Armi armi;
    private final NamespacedKey chiaveRighe;
    /** chi sta scavando con la dinamite: i blocchi in più non ne chiamano altri */
    private final Set<UUID> esplosioni = new HashSet<>();

    Incanti(WestArsenale plugin, Armi armi) {
        this.plugin = plugin;
        this.armi = armi;
        this.chiaveRighe = new NamespacedKey(plugin, "righe");
    }

    private NamespacedKey chiave(Incanto i) {
        return new NamespacedKey(plugin, "inc_" + i.id());
    }

    int livello(ItemStack item, Incanto i) {
        if (item == null || item.getType() == Material.AIR || item.getItemMeta() == null) {
            return 0;
        }
        Integer n = item.getItemMeta().getPersistentDataContainer().get(chiave(i), PersistentDataType.INTEGER);
        return n == null ? 0 : Math.max(0, Math.min(i.massimo, n));
    }

    private double soldi(int livello) {
        return Math.max(0, plugin.getConfig().getDouble("incanti.soldi-per-livello", 15000)) * livello;
    }

    private int esperienza(int livello) {
        return Math.max(0, plugin.getConfig().getInt("incanti.livelli-xp", 10)) * livello;
    }

    private boolean prova(int livello, String chiave, int predefinito) {
        return livello > 0 && ThreadLocalRandom.current().nextInt(100)
                < plugin.getConfig().getInt("incanti.probabilita." + chiave, predefinito) * livello;
    }

    // ---------------- menu ----------------

    void menu(Player p) {
        ItemStack mano = p.getInventory().getItemInMainHand();
        List<Incanto> adatti = Incanto.per(mano.getType().name());
        String arma = armi.quale(mano);
        if (adatti.isEmpty() || arma != null && !arma.equals("bowie") || mano.getAmount() != 1) {
            plugin.invia(p, "incanti-niente");
            return;
        }
        Gui gui = new Gui(3, plugin.testo(plugin.getConfig().getString("incanti.titolo",
                "<dark_gray>Incantesimi del West")));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(plugin));
        }
        gui.metti(4, mano.clone());
        int slot = 13 - (adatti.size() - 1);
        for (Incanto inc : adatti) {
            int ora = livello(mano, inc);
            int dopo = ora + 1;
            List<String> righe = new ArrayList<>();
            righe.add("<gray>" + inc.descrizione);
            righe.add(" ");
            if (ora >= inc.massimo) {
                righe.add("<green>Al massimo");
            } else {
                righe.add("<gray>Livello <white>" + Incanto.romano(dopo));
                righe.add("<gray>Costo: <gold>" + Cifre.soldi(soldi(dopo)) + " <gray>e <green>" + esperienza(dopo)
                        + " livelli");
                righe.add("<yellow>Clicca per incantare");
            }
            Material icona = Material.matchMaterial(inc.icona);
            gui.metti(slot, Oggetti.crea(plugin, new ItemStack(icona == null ? Material.BOOK : icona),
                    "<light_purple><bold>" + inc.nome + (ora > 0 ? " " + Incanto.romano(ora) : ""), righe),
                    clic -> incanta(clic.giocatore(), mano, inc, dopo));
            slot += 2;
        }
        gui.apri(p);
    }

    private void incanta(Player p, ItemStack scelto, Incanto inc, int livello) {
        ItemStack mano = p.getInventory().getItemInMainHand();
        // l'oggetto in mano deve essere ancora quello del menu
        if (!mano.equals(scelto) || livello > inc.massimo || livello(mano, inc) != livello - 1) {
            p.closeInventory();
            return;
        }
        int xp = esperienza(livello);
        if (p.getGameMode() != GameMode.CREATIVE && p.getLevel() < xp) {
            plugin.invia(p, "incanti-pochi-livelli", WestArsenale.val("livelli", xp));
            return;
        }
        if (!Soldi.togli(p, soldi(livello))) {
            plugin.invia(p, "soldi-insufficienti");
            return;
        }
        if (p.getGameMode() != GameMode.CREATIVE) {
            p.setLevel(p.getLevel() - xp);
        }
        scrivi(mano, inc, livello);
        p.getInventory().setItemInMainHand(mano);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 0.7f);
        plugin.invia(p, "incantato", WestArsenale.val("nome", inc.nome),
                WestArsenale.val("livello", Incanto.romano(livello)));
        menu(p);
    }

    /** Mette il livello sull'oggetto e rifà le righe in fondo alla descrizione. */
    private void scrivi(ItemStack item, Incanto inc, int livello) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(chiave(inc), PersistentDataType.INTEGER, livello);
        List<Component> righe = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
        int nostre = meta.getPersistentDataContainer().getOrDefault(chiaveRighe, PersistentDataType.INTEGER, 0);
        for (int i = 0; i < nostre && !righe.isEmpty(); i++) {
            righe.remove(righe.size() - 1);
        }
        int aggiunte = 0;
        for (Incanto altro : Incanto.values()) {
            Integer n = meta.getPersistentDataContainer().get(chiave(altro), PersistentDataType.INTEGER);
            if (n != null && n > 0) {
                righe.add(Oggetti.dritto(plugin.testo("<#ffb347>" + altro.nome + " " + Incanto.romano(n))));
                aggiunte++;
            }
        }
        meta.getPersistentDataContainer().set(chiaveRighe, PersistentDataType.INTEGER, aggiunte);
        meta.lore(righe);
        meta.setEnchantmentGlintOverride(true);
        item.setItemMeta(meta);
    }

    // ---------------- effetti ----------------

    private static boolean minerale(Material m) {
        return m.name().endsWith("_ORE") || m.name().equals("ANCIENT_DEBRIS");
    }

    private static boolean coltura(Material m) {
        return switch (m.name()) {
            case "WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "NETHER_WART", "COCOA" -> true;
            default -> false;
        };
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void scava(BlockBreakEvent event) {
        Player p = event.getPlayer();
        if (p.getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        Block b = event.getBlock();
        ItemStack mano = p.getInventory().getItemInMainHand();
        if (minerale(b.getType()) && !mano.containsEnchantment(Enchantment.SILK_TOUCH) && !Piazzati.piazzato(b)
                && prova(livello(mano, Incanto.CERCATORE), "cercatore", 4)) {
            double premio = Math.max(0, plugin.getConfig().getDouble("incanti.cercatore-premio", 120));
            if (Soldi.aggiungi(p, premio)) {
                p.sendActionBar(plugin.messaggio("barra-cercatore", WestArsenale.val("cifra", Cifre.soldi(premio))));
            }
        }
        if (coltura(b.getType()) && b.getBlockData() instanceof Ageable pianta
                && pianta.getAge() == pianta.getMaximumAge()
                && prova(livello(mano, Incanto.RACCOLTO), "raccolto", 12)) {
            b.getDrops(mano).forEach(d -> b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.2, 0.5), d));
        }
        if (!p.isSneaking() && !esplosioni.contains(p.getUniqueId())
                && prova(livello(mano, Incanto.DINAMITE), "dinamite", 10)) {
            esplodi(p, b, mano.getType());
        }
    }

    /** Gli altri 8 blocchi del quadrato 3x3 davanti al piccone. */
    private void esplodi(Player p, Block centro, Material attrezzo) {
        BlockFace faccia = p.getTargetBlockFace(6);
        if (faccia == null) {
            return;
        }
        boolean alto = faccia == BlockFace.UP || faccia == BlockFace.DOWN;
        boolean lungoX = faccia == BlockFace.EAST || faccia == BlockFace.WEST;
        List<Block> altri = new ArrayList<>();
        for (int a = -1; a <= 1; a++) {
            for (int c = -1; c <= 1; c++) {
                if (a != 0 || c != 0) {
                    altri.add(alto ? centro.getRelative(a, 0, c) : lungoX ? centro.getRelative(0, a, c)
                            : centro.getRelative(c, a, 0));
                }
            }
        }
        esplosioni.add(p.getUniqueId());
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                for (Block b : altri) {
                    ItemStack mano = p.getInventory().getItemInMainHand();
                    if (!p.isOnline() || p.isDead() || mano.getType() != attrezzo) {
                        break;
                    }
                    float durezza = b.getType().getHardness();
                    // solo roccia e minerali: casse, spawner e blocchi speciali restano
                    if (durezza > 0 && durezza <= 5 && b.isPreferredTool(mano) && !(b.getState() instanceof TileState)) {
                        p.breakBlock(b);
                    }
                }
                centro.getWorld().playSound(centro.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.4f, 1.3f);
            } finally {
                esplosioni.remove(p.getUniqueId());
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void caccia(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player p && event.getEntity() instanceof LivingEntity
                && !(event.getEntity() instanceof Player)
                && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            int livello = livello(p.getInventory().getItemInMainHand(), Incanto.CACCIATORE);
            if (livello > 0) {
                int percento = plugin.getConfig().getInt("incanti.cacciatore-percento", 12);
                event.setDamage(event.getDamage() * (1 + percento * livello / 100.0));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colpo(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p) || !(event.getEntity() instanceof LivingEntity vivo)
                || event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || event.getFinalDamage() < 2 || p.getAttackCooldown() < 0.9f) {
            return;
        }
        ItemStack mano = p.getInventory().getItemInMainHand();
        if (prova(livello(mano, Incanto.SONAGLI), "sonagli", 12)) {
            vivo.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 0, false, true, true));
        }
        if (prova(livello(mano, Incanto.AVVOLTOIO), "avvoltoio", 8) && !p.isDead()) {
            var massima = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            p.setHealth(Math.min(massima == null ? 20 : massima.getValue(), p.getHealth() + 2));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pesca(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item preso)) {
            return;
        }
        Player p = event.getPlayer();
        ItemStack pesce = preso.getItemStack();
        int livello = Math.max(livello(p.getInventory().getItemInMainHand(), Incanto.PESCATORE),
                livello(p.getInventory().getItemInOffHand(), Incanto.PESCATORE));
        // solo i pesci: i tesori non si raddoppiano
        boolean pescePeso = switch (pesce.getType().name()) {
            case "COD", "SALMON", "TROPICAL_FISH", "PUFFERFISH" -> true;
            default -> false;
        };
        if (pescePeso && prova(livello, "pescatore", 10)) {
            Oggetti.dai(p, pesce.clone());
            p.sendActionBar(plugin.messaggio("barra-pescatore"));
        }
    }

    /** Ogni due secondi: gli incantesimi dell'armatura. */
    void addosso() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (p.hasMetadata("westsmp_arena")) {
                continue;
            }
            int galoppo = livello(p.getInventory().getBoots(), Incanto.GALOPPO);
            if (galoppo > 0 && p.isSprinting()) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, galoppo - 1, true, false, true));
            }
            if (livello(p.getInventory().getHelmet(), Incanto.CIVETTA) > 0) {
                // abbastanza lunga da non lampeggiare
                p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, true, false, true));
            }
        }
    }
}
