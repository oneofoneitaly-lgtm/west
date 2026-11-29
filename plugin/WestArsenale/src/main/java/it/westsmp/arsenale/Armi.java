package it.westsmp.arsenale;

import it.westsmp.common.Cifre;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Revolver, doppietta, lazo e coltello Bowie. */
final class Armi implements Listener {

    static final List<String> ID = List.of("revolver", "doppietta", "lazo", "bowie");

    private final WestArsenale plugin;
    private final NamespacedKey chiaveArma;
    private final NamespacedKey chiaveColpi;
    private final NamespacedKey chiaveSerie;
    private final Map<UUID, Long> pausa = new HashMap<>();
    private final Map<UUID, Long> pausaLazo = new HashMap<>();
    /** serie delle armi che si stanno ricaricando */
    private final Map<UUID, String> ricariche = new HashMap<>();
    private Entity preso;
    private boolean presoValido;

    Armi(WestArsenale plugin) {
        this.plugin = plugin;
        this.chiaveArma = new NamespacedKey(plugin, "arma");
        this.chiaveColpi = new NamespacedKey(plugin, "colpi");
        this.chiaveSerie = new NamespacedKey(plugin, "serie");
    }

    private double val(String arma, String chiave, double predefinito) {
        return plugin.getConfig().getDouble("armi." + arma + "." + chiave, predefinito);
    }

    private int caricatore(String arma) {
        return (int) Math.max(1, val(arma, "colpi", arma.equals("doppietta") ? 2 : 6));
    }

    /** L'id dell'arma, o null se è un oggetto qualunque. */
    String quale(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || item.getItemMeta() == null) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(chiaveArma, PersistentDataType.STRING);
    }

    ItemStack crea(String arma) {
        Material base = arma.equals("bowie") ? Material.IRON_SWORD : Material.IRON_HORSE_ARMOR;
        ItemStack item = Oggetti.crea(plugin, new ItemStack(base),
                plugin.getConfig().getString("armi." + arma + ".nome", arma),
                plugin.getConfig().getStringList("armi." + arma + ".descrizione"));
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString("westsmp:arma_" + arma));
        meta.getPersistentDataContainer().set(chiaveArma, PersistentDataType.STRING, arma);
        // due armi uguali restano distinte: la ricarica riguarda solo quella in mano
        meta.getPersistentDataContainer().set(chiaveSerie, PersistentDataType.STRING, UUID.randomUUID().toString());
        if (arma.equals("revolver") || arma.equals("doppietta")) {
            meta.getPersistentDataContainer().set(chiaveColpi, PersistentDataType.INTEGER, caricatore(arma));
        }
        item.setItemMeta(meta);
        return item;
    }

    void menu(Player p) {
        Gui gui = new Gui(3, plugin.testo(plugin.getConfig().getString("menu-titolo", "<dark_gray>Armeria")));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(plugin));
        }
        int slot = 10;
        for (String arma : ID) {
            double prezzo = val(arma, "prezzo", 50000);
            ItemStack vetrina = crea(arma);
            ItemMeta meta = vetrina.getItemMeta();
            List<net.kyori.adventure.text.Component> righe = new ArrayList<>(meta.lore() == null
                    ? List.of() : meta.lore());
            righe.add(Oggetti.dritto(plugin.testo(" ")));
            righe.add(Oggetti.dritto(plugin.testo("<gray>Prezzo: <gold>" + Cifre.soldi(prezzo))));
            righe.add(Oggetti.dritto(plugin.testo("<yellow>Shift + clic per comprare")));
            meta.lore(righe);
            vetrina.setItemMeta(meta);
            gui.metti(slot, vetrina, clic -> {
                if (clic.tipo().isShiftClick()) {
                    compra(clic.giocatore(), arma, prezzo);
                }
            });
            slot += 2;
        }
        gui.apri(p);
    }

    private void compra(Player p, String arma, double prezzo) {
        if (!Oggetti.haPosto(p)) {
            plugin.invia(p, "inventario-pieno");
        } else if (p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff")) {
            plugin.invia(p, "non-qui");
        } else if (!Soldi.togli(p, prezzo)) {
            plugin.invia(p, "soldi-insufficienti");
        } else {
            Oggetti.dai(p, crea(arma));
            plugin.invia(p, "comprata", WestArsenale.val("arma", arma), WestArsenale.val("prezzo",
                    Cifre.soldi(prezzo)));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
        }
    }

    // ---------------- uso ----------------

    @EventHandler(priority = EventPriority.HIGH)
    public void usa(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack item = event.getItem();
        String arma = quale(item);
        if (arma == null || arma.equals("bowie")) {
            return;
        }
        Player p = event.getPlayer();
        // casse, porte e banchi si aprono come sempre
        if (event.getClickedBlock() != null && event.getClickedBlock().getType().isInteractable()
                && !p.isSneaking()) {
            event.setUseItemInHand(Event.Result.DENY);
            return;
        }
        event.setCancelled(true);
        // le armi si usano con la mano principale
        if (event.getHand() != EquipmentSlot.HAND || p.getGameMode() == GameMode.SPECTATOR
                || !p.hasPermission("westarsenale.usa")) {
            return;
        }
        if (arma.equals("lazo")) {
            lazo(p);
        } else {
            spara(p, item, arma);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void suEntita(PlayerInteractEntityEvent event) {
        ItemStack mano = event.getPlayer().getInventory().getItemInMainHand();
        String arma = quale(mano);
        // l'armeria non è una bardatura per cavalli
        if (arma != null && !arma.equals("bowie")) {
            event.setCancelled(true);
        }
    }

    private void spara(Player p, ItemStack item, String arma) {
        long adesso = System.currentTimeMillis();
        if (ricariche.containsKey(p.getUniqueId()) || adesso < pausa.getOrDefault(p.getUniqueId(), 0L)) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        int colpi = meta.getPersistentDataContainer().getOrDefault(chiaveColpi, PersistentDataType.INTEGER, 0);
        if (colpi <= 0 || p.isSneaking() && colpi < caricatore(arma)) {
            ricarica(p, item, arma);
            return;
        }
        colpi--;
        meta.getPersistentDataContainer().set(chiaveColpi, PersistentDataType.INTEGER, colpi);
        item.setItemMeta(meta);
        p.getInventory().setItemInMainHand(item);
        boolean doppietta = arma.equals("doppietta");
        pausa.put(p.getUniqueId(), adesso + (long) val(arma, "pausa-millisecondi", doppietta ? 900 : 600));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, doppietta ? 0.9f : 0.6f,
                doppietta ? 1.4f : 2f);

        int pallettoni = doppietta ? 6 : 1;
        double apertura = val(arma, "apertura", doppietta ? 0.09 : 0.004);
        double distanza = Math.min(64, val(arma, "distanza", doppietta ? 12 : 30));
        double danno = val(arma, "danno", doppietta ? 2.5 : 6);
        Map<LivingEntity, Double> colpiti = new HashMap<>();
        Location occhi = p.getEyeLocation();
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        for (int i = 0; i < pallettoni; i++) {
            Vector verso = occhi.getDirection().add(new Vector(caso.nextGaussian() * apertura,
                    caso.nextGaussian() * apertura, caso.nextGaussian() * apertura)).normalize();
            double fin = distanza;
            RayTraceResult muro = p.getWorld().rayTraceBlocks(occhi, verso, distanza, FluidCollisionMode.NEVER, true);
            if (muro != null) {
                fin = muro.getHitPosition().distance(occhi.toVector());
            }
            RayTraceResult bersaglio = p.getWorld().rayTraceEntities(occhi, verso, fin, 0.15,
                    e -> bersaglio(p, e));
            if (bersaglio != null && bersaglio.getHitEntity() instanceof LivingEntity vivo) {
                colpiti.merge(vivo, danno, Double::sum);
                fin = bersaglio.getHitPosition().distance(occhi.toVector());
            }
            for (double d = 1.2; d < fin; d += 1.2) {
                p.getWorld().spawnParticle(Particle.CRIT, occhi.clone().add(verso.clone().multiply(d)), 1,
                        0, 0, 0, 0);
            }
        }
        // il danno passa dai soliti controlli: protezioni, PvP spento, fuoco amico
        colpiti.forEach((vivo, totale) -> vivo.damage(totale, p));
        p.sendActionBar(plugin.messaggio("barra-colpi", WestArsenale.val("colpi", colpi),
                WestArsenale.val("massimo", caricatore(arma))));
        if (colpi == 0) {
            ricarica(p, item, arma);
        }
    }

    private static boolean bersaglio(Player chi, Entity e) {
        return e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.equals(chi)
                && !(e instanceof Player altro && (!chi.canSee(altro) || altro.getGameMode() == GameMode.SPECTATOR));
    }

    private void ricarica(Player p, ItemStack item, String arma) {
        Material munizione = Material.matchMaterial(plugin.getConfig().getString("munizione", "GUNPOWDER"));
        boolean gratis = munizione == null || p.getGameMode() == GameMode.CREATIVE || p.hasMetadata("westsmp_arena");
        if (!gratis && !p.getInventory().removeItem(new ItemStack(munizione)).isEmpty()) {
            plugin.invia(p, "senza-munizioni");
            pausa.put(p.getUniqueId(), System.currentTimeMillis() + 1000);
            return;
        }
        String serie = item.getItemMeta().getPersistentDataContainer().get(chiaveSerie, PersistentDataType.STRING);
        if (serie == null) {
            return;
        }
        ricariche.put(p.getUniqueId(), serie);
        long tick = (long) (Math.max(0.5, val(arma, "ricarica-secondi", arma.equals("doppietta") ? 3.5 : 2.5)) * 20);
        p.sendActionBar(plugin.messaggio("barra-ricarica"));
        p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.3f, 1.8f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!serie.equals(ricariche.get(p.getUniqueId()))) {
                return;
            }
            ricariche.remove(p.getUniqueId());
            // si carica l'arma ovunque sia nell'inventario
            for (ItemStack altro : p.getInventory().getContents()) {
                if (altro == null || altro.getItemMeta() == null) {
                    continue;
                }
                ItemMeta meta = altro.getItemMeta();
                if (serie.equals(meta.getPersistentDataContainer().get(chiaveSerie, PersistentDataType.STRING))) {
                    meta.getPersistentDataContainer().set(chiaveColpi, PersistentDataType.INTEGER, caricatore(arma));
                    altro.setItemMeta(meta);
                    p.sendActionBar(plugin.messaggio("barra-carica"));
                    p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.4f, 1.9f);
                    return;
                }
            }
        }, tick);
    }

    private void lazo(Player p) {
        long adesso = System.currentTimeMillis();
        long dopo = pausaLazo.getOrDefault(p.getUniqueId(), 0L);
        if (adesso < dopo) {
            p.sendActionBar(plugin.messaggio("barra-lazo", WestArsenale.val("secondi", (dopo - adesso) / 1000 + 1)));
            return;
        }
        double distanza = Math.min(32, val("lazo", "distanza", 14));
        Location occhi = p.getEyeLocation();
        Vector verso = occhi.getDirection();
        RayTraceResult muro = p.getWorld().rayTraceBlocks(occhi, verso, distanza, FluidCollisionMode.NEVER, true);
        if (muro != null) {
            distanza = muro.getHitPosition().distance(occhi.toVector());
        }
        RayTraceResult r = p.getWorld().rayTraceEntities(occhi, verso, distanza, 0.5, e -> bersaglio(p, e));
        if (r == null || !(r.getHitEntity() instanceof LivingEntity vivo) || vivo instanceof EnderDragon
                || vivo instanceof Wither || vivo instanceof Warden) {
            p.sendActionBar(plugin.messaggio("barra-lazo-vuoto"));
            return;
        }
        pausaLazo.put(p.getUniqueId(), adesso + (long) (val("lazo", "pausa-secondi", 12) * 1000));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 0.6f);
        // un colpetto di prova: se una protezione lo annulla, non si tira nessuno
        preso = vivo;
        presoValido = false;
        vivo.damage(0.1, p);
        preso = null;
        if (!presoValido) {
            return;
        }
        Location da = vivo.getLocation();
        Location a = p.getLocation();
        double dx = a.getX() - da.getX();
        double dy = a.getY() - da.getY();
        double dz = a.getZ() - da.getZ();
        double lunga = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double forza = Math.min(1.7, 0.18 * lunga + 0.4);
        Vector tiro = new Vector(dx / lunga * forza, Math.min(0.9, dy / lunga * forza + 0.35), dz / lunga * forza);
        // dopo il contraccolpo del colpetto, altrimenti lo annulla
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (vivo.isValid()) {
                vivo.setVelocity(tiro);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void presa(EntityDamageByEntityEvent event) {
        if (preso != null && event.getEntity().equals(preso)) {
            presoValido = !event.isCancelled();
        }
    }

    /** Il Bowie lascia una ferita che continua a fare male per qualche secondo. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void taglio(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p) || !(event.getEntity() instanceof LivingEntity vivo)
                || event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || vivo.equals(preso)
                || !"bowie".equals(quale(p.getInventory().getItemInMainHand())) || p.getAttackCooldown() < 0.9f) {
            return;
        }
        int secondi = (int) Math.max(0, val("bowie", "ferita-secondi", 4));
        if (secondi > 0) {
            vivo.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, secondi * 20, 0, false, true, true));
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        pausa.remove(event.getPlayer().getUniqueId());
        ricariche.remove(event.getPlayer().getUniqueId());
    }
}
