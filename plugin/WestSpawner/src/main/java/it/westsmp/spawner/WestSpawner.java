package it.westsmp.spawner;

import it.westsmp.common.Cifre;
import it.westsmp.common.Oggetti;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Spawner che si raccolgono con Tocco di velluto e si impilano uno sull'altro. */
public final class WestSpawner extends WestPlugin implements Listener {

    private NamespacedKey chiaveTipo;
    private NamespacedKey chiavePila;
    /** vero mentre si chiede alle protezioni se si può impilare lì */
    private boolean controllo;

    @Override
    protected void avvia() {
        chiaveTipo = new NamespacedKey(this, "tipo");
        chiavePila = new NamespacedKey(this, "pila");
        getServer().getPluginManager().registerEvents(this, this);
        comando("westspawner", this::comando, (s, a) -> a.length == 1 ? List.of("reload", "dai")
                : a.length == 2 ? null : a.length == 3
                ? List.of("zombie", "skeleton", "spider", "blaze", "iron_golem", "cow") : List.of());
    }

    private void comando(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            ricaricaTutto();
            invia(sender, "ricaricato");
            return;
        }
        if (args.length < 3 || !args[0].equalsIgnoreCase("dai")) {
            invia(sender, "uso");
            return;
        }
        Player p = getServer().getPlayerExact(args[1]);
        EntityType tipo = tipo(args[2]);
        int quanti = args.length > 3 ? Math.max(1, Math.min(64, Cifre.intero(args[3], 1))) : 1;
        if (p == null || tipo == null) {
            invia(sender, "uso");
            return;
        }
        Oggetti.dai(p, oggetto(tipo, quanti));
        invia(sender, "dato", val("giocatore", p.getName()), val("quanti", quanti), nomeMostro(tipo));
    }

    private static EntityType tipo(String nome) {
        if (nome == null) {
            return null;
        }
        try {
            return EntityType.valueOf(nome.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Il nome del mostro nella lingua di chi legge. */
    private static TagResolver nomeMostro(EntityType tipo) {
        return Placeholder.component("mostro", tipo == null ? Component.text("vuoto")
                : Component.translatable(tipo.translationKey()));
    }

    private ItemStack oggetto(EntityType tipo, int quanti) {
        ItemStack item = new ItemStack(Material.SPAWNER, quanti);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Oggetti.dritto(messaggio("nome-oggetto", nomeMostro(tipo))));
        meta.lore(righe("descrizione-oggetto", nomeMostro(tipo)).stream().map(Oggetti::dritto).toList());
        meta.getPersistentDataContainer().set(chiaveTipo, PersistentDataType.STRING,
                tipo == null ? "" : tipo.name());
        item.setItemMeta(meta);
        return item;
    }

    /** Il tipo scritto sull'oggetto, "" per uno spawner vuoto, null se non è dei nostri. */
    private String tipoOggetto(ItemStack item) {
        if (item == null || item.getType() != Material.SPAWNER || item.getItemMeta() == null) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(chiaveTipo, PersistentDataType.STRING);
    }

    private int pila(CreatureSpawner s) {
        Integer n = s.getPersistentDataContainer().get(chiavePila, PersistentDataType.INTEGER);
        return n == null ? 1 : Math.max(1, n);
    }

    private int massimo() {
        return Math.max(1, Math.min(64, getConfig().getInt("pila-massima", 10)));
    }

    /** Più la pila è alta, più mostri escono a ogni giro. */
    private void applica(CreatureSpawner s, int pila) {
        s.getPersistentDataContainer().set(chiavePila, PersistentDataType.INTEGER, pila);
        s.setSpawnCount(Pila.mostriPerGiro(pila));
        s.setMaxNearbyEntities(Pila.massimiVicini(pila));
        s.update(true, false);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void piazza(BlockPlaceEvent event) {
        String nome = tipoOggetto(event.getItemInHand());
        if (controllo || nome == null || !(event.getBlockPlaced().getState() instanceof CreatureSpawner s)) {
            return;
        }
        EntityType tipo = tipo(nome);
        if (tipo != null) {
            // il gioco non conserva il tipo quando lo piazza chi non è operatore
            s.setSpawnedType(tipo);
        }
        applica(s, 1);
    }

    /** Clic destro con uno spawner uguale in mano: si aggiunge alla pila. */
    @EventHandler(priority = EventPriority.HIGH)
    public void impila(PlayerInteractEvent event) {
        Block b = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || b == null
                || b.getType() != Material.SPAWNER || !(b.getState() instanceof CreatureSpawner s)) {
            return;
        }
        Player p = event.getPlayer();
        ItemStack mano = p.getInventory().getItemInMainHand();
        if (mano.getType() == Material.AIR) {
            invia(p, "info", val("pila", pila(s)), val("massimo", massimo()), nomeMostro(s.getSpawnedType()));
            return;
        }
        // un uovo cambierebbe il mostro a tutta la pila
        if (mano.getType().name().endsWith("_SPAWN_EGG") && !p.hasPermission("westspawner.admin")) {
            event.setCancelled(true);
            invia(p, "niente-uova");
            return;
        }
        String nome = tipoOggetto(mano);
        if (nome == null || p.isSneaking() || event.useInteractedBlock() == Event.Result.DENY
                || !p.hasPermission("westspawner.usa")) {
            return;
        }
        event.setCancelled(true);
        EntityType tipo = tipo(nome);
        int pila = pila(s);
        if (tipo == null || tipo != s.getSpawnedType()) {
            invia(p, "diverso", nomeMostro(s.getSpawnedType()));
        } else if (pila >= massimo()) {
            invia(p, "pila-piena", val("massimo", massimo()));
        } else {
            // le protezioni si controllano come per un blocco piazzato lì
            BlockPlaceEvent prova = new BlockPlaceEvent(b, b.getState(), b, mano, p, true, EquipmentSlot.HAND);
            controllo = true;
            try {
                getServer().getPluginManager().callEvent(prova);
            } finally {
                controllo = false;
            }
            if (prova.isCancelled() || !prova.canBuild()) {
                return;
            }
            if (p.getGameMode() != GameMode.CREATIVE) {
                mano.setAmount(mano.getAmount() - 1);
            }
            applica((CreatureSpawner) b.getState(), pila + 1);
            p.playSound(b.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.5f, 1.6f);
            invia(p, "impilato", val("pila", pila + 1), val("massimo", massimo()), nomeMostro(tipo));
        }
    }

    // per ultimo: claim e altre protezioni hanno già deciso
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        Block b = event.getBlock();
        Player p = event.getPlayer();
        if (b.getType() != Material.SPAWNER || p.getGameMode() == GameMode.CREATIVE
                || !(b.getState() instanceof CreatureSpawner s)) {
            return;
        }
        ItemStack attrezzo = p.getInventory().getItemInMainHand();
        boolean velluto = attrezzo.containsEnchantment(Enchantment.SILK_TOUCH)
                && attrezzo.getType().name().endsWith("_PICKAXE") && p.hasPermission("westspawner.usa");
        int pila = pila(s);
        if (!velluto) {
            // per non perderlo per sbaglio: da accovacciati si distrugge come sempre
            if (!p.isSneaking()) {
                event.setCancelled(true);
                invia(p, "serve-velluto");
            }
            return;
        }
        event.setExpToDrop(0);
        event.setDropItems(false);
        int presi = Pila.daTogliere(pila, p.isSneaking());
        if (presi < pila) {
            event.setCancelled(true);
            applica(s, pila - presi);
        }
        b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.3, 0.5), oggetto(s.getSpawnedType(), presi));
        invia(p, "raccolto", val("quanti", presi), val("resta", pila - presi), nomeMostro(s.getSpawnedType()));
    }
}
