package it.westsmp.comfort;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Piazzati;
import it.westsmp.common.WestPlugin;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Zaino, taglio alberi, scavo di vene e ripiantatura automatica. */
public final class WestComfort extends WestPlugin implements Listener {

    private static final Map<Material, Material> SEMI = Map.of(
            Material.WHEAT, Material.WHEAT_SEEDS,
            Material.CARROTS, Material.CARROT,
            Material.POTATOES, Material.POTATO,
            Material.BEETROOTS, Material.BEETROOT_SEEDS,
            Material.NETHER_WART, Material.NETHER_WART);

    /** giocatori per cui stiamo rompendo altri blocchi: evita reazioni a catena */
    private final Set<UUID> inCorso = new HashSet<>();
    private Zaini zaini;

    @Override
    protected void avvia() {
        zaini = new Zaini(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(zaini, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        getServer().getPluginManager().registerEvents(new Piazzati(this), this);
        comandoGiocatore("zaino", zaini::comando,
                (s, a) -> a.length == 1 && s.hasPermission("westzaino.altri") ? null : List.of());
        comandoGiocatore("comodita", (p, a) -> menu(p), (s, a) -> List.of());
        comando("westcomfort", new ComandoReload(this));
    }

    @Override
    public void onDisable() {
        if (zaini != null) {
            zaini.chiudiTutti();
        }
        Gui.chiudiTutti();
    }

    private NamespacedKey spento(String funzione) {
        return new NamespacedKey(this, "spento_" + funzione);
    }

    private boolean attiva(Player p, String funzione) {
        return getConfig().getBoolean(funzione + ".attiva", true) && p.hasPermission("westcomfort." + funzione)
                && !p.getPersistentDataContainer().has(spento(funzione), PersistentDataType.BYTE);
    }

    private void menu(Player p) {
        Gui gui = new Gui(3, testo("<gold><bold>Comodità"));
        disegna(gui, p);
        gui.apri(p);
    }

    private void disegna(Gui gui, Player p) {
        gui.svuota();
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        voce(gui, p, 11, "alberi", Material.IRON_AXE, "<#c8864a><bold>Taglia alberi",
                "<gray>Abbassati (Shift) e rompi un tronco");
        voce(gui, p, 13, "vene", Material.IRON_PICKAXE, "<aqua><bold>Scava vene",
                "<gray>Abbassati (Shift) e rompi un minerale");
        voce(gui, p, 15, "ripianta", Material.WHEAT, "<green><bold>Ripianta raccolti",
                "<gray>Raccogli con una zappa in mano");
    }

    private void voce(Gui gui, Player p, int slot, String funzione, Material icona, String nome, String come) {
        gui.metti(slot, Oggetti.crea(this, icona, nome, come, " ",
                attiva(p, funzione) ? "<green>✔ Attivo" : "<red>✖ Spento", "<yellow>▸ Clicca per cambiare"), clic -> {
            var dati = clic.giocatore().getPersistentDataContainer();
            if (dati.has(spento(funzione), PersistentDataType.BYTE)) {
                dati.remove(spento(funzione));
            } else {
                dati.set(spento(funzione), PersistentDataType.BYTE, (byte) 1);
            }
            disegna(gui, clic.giocatore());
        });
    }

    private static boolean tronco(Material m) {
        String n = m.name();
        return (n.endsWith("_LOG") || n.endsWith("_STEM")) && !n.startsWith("STRIPPED_")
                && !n.equals("MUSHROOM_STEM") && !n.equals("PUMPKIN_STEM") && !n.equals("MELON_STEM");
    }

    private static boolean minerale(Material m) {
        return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    // HIGH: le protezioni (claim, WorldGuard) hanno già deciso
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        Player p = event.getPlayer();
        if (!p.isSneaking() || p.getGameMode() != GameMode.SURVIVAL || inCorso.contains(p.getUniqueId())) {
            return;
        }
        Block origine = event.getBlock();
        Material tipo = origine.getType();
        Material attrezzo = p.getInventory().getItemInMainHand().getType();
        List<Block> altri;
        if (tronco(tipo) && attrezzo.name().endsWith("_AXE") && attiva(p, "alberi")) {
            altri = collegati(origine, Math.max(1, getConfig().getInt("alberi.massimo", 128)), true);
        } else if (minerale(tipo) && attrezzo.name().endsWith("_PICKAXE") && attiva(p, "vene")) {
            altri = collegati(origine, Math.max(1, getConfig().getInt("vene.massimo", 32)), false);
        } else {
            return;
        }
        if (altri.isEmpty()) {
            return;
        }
        inCorso.add(p.getUniqueId());
        getServer().getScheduler().runTask(this, () -> {
            try {
                for (Block b : altri) {
                    // ci si ferma se l'attrezzo si rompe o viene cambiato
                    if (!p.isOnline() || p.isDead() || p.getInventory().getItemInMainHand().getType() != attrezzo) {
                        break;
                    }
                    if (b.getType() == tipo) {
                        p.breakBlock(b); // come se lo rompesse lui: protezioni e usura comprese
                    }
                }
            } finally {
                inCorso.remove(p.getUniqueId());
            }
        });
    }

    /**
     * Blocchi dello stesso tipo attaccati a quello di partenza. Per gli alberi si
     * va solo verso l'alto e servono foglie naturali, così le case non si toccano.
     */
    private List<Block> collegati(Block origine, int massimo, boolean albero) {
        List<Block> trovati = new ArrayList<>();
        Set<Block> visti = new HashSet<>();
        Deque<Block> coda = new ArrayDeque<>();
        coda.add(origine);
        visti.add(origine);
        boolean foglie = false;
        while (!coda.isEmpty() && trovati.size() < massimo) {
            Block b = coda.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = albero ? 0 : -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Block vicino = b.getRelative(dx, dy, dz);
                        if (albero && !foglie && vicino.getBlockData() instanceof Leaves l && !l.isPersistent()) {
                            foglie = true;
                        }
                        if (vicino.getType() == origine.getType() && visti.add(vicino) && trovati.size() < massimo) {
                            if (albero && Piazzati.piazzato(vicino)) {
                                continue;
                            }
                            trovati.add(vicino);
                            coda.add(vicino);
                        }
                    }
                }
            }
        }
        // i funghi giganti del Nether non hanno foglie
        boolean nether = origine.getType().name().endsWith("_STEM");
        if (albero && (Piazzati.piazzato(origine) || (!foglie && !nether))) {
            return List.of();
        }
        return trovati;
    }

    @EventHandler(ignoreCancelled = true)
    public void raccolto(BlockDropItemEvent event) {
        Player p = event.getPlayer();
        Material coltura = event.getBlockState().getType();
        Material seme = SEMI.get(coltura);
        if (seme == null || !(event.getBlockState().getBlockData() instanceof Ageable eta)
                || eta.getAge() < eta.getMaximumAge()
                || !p.getInventory().getItemInMainHand().getType().name().endsWith("_HOE")
                || !attiva(p, "ripianta")) {
            return;
        }
        // un seme del raccolto viene usato per ripiantare
        Iterator<Item> oggetti = event.getItems().iterator();
        while (oggetti.hasNext()) {
            Item entita = oggetti.next();
            ItemStack item = entita.getItemStack();
            if (item.getType() != seme) {
                continue;
            }
            if (item.getAmount() > 1) {
                item.setAmount(item.getAmount() - 1);
                entita.setItemStack(item);
            } else {
                oggetti.remove();
            }
            Block b = event.getBlock();
            getServer().getScheduler().runTask(this, () -> {
                Material sotto = b.getRelative(0, -1, 0).getType();
                Material richiesto = coltura == Material.NETHER_WART ? Material.SOUL_SAND : Material.FARMLAND;
                if (b.getType() == Material.AIR && sotto == richiesto) {
                    b.setType(coltura);
                } else {
                    b.getWorld().dropItemNaturally(b.getLocation(), new ItemStack(seme));
                }
            });
            return;
        }
    }
}
