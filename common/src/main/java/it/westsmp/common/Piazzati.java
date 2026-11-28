package it.westsmp.common;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Ricorda i blocchi piazzati dai giocatori (salvati nel chunk), così romperli
 * di nuovo non vale per lavori e missioni.
 */
public final class Piazzati implements Listener {

    private static final NamespacedKey ELENCO = NamespacedKey.fromString("westsmp:piazzati");

    private final Plugin plugin;

    public Piazzati(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Posizione dentro il chunk in un solo numero. */
    public static int codice(int x, int y, int z) {
        return ((y + 2048) << 8) | ((x & 15) << 4) | (z & 15);
    }

    public static boolean piazzato(Block b) {
        int[] elenco = b.getChunk().getPersistentDataContainer().get(ELENCO, PersistentDataType.INTEGER_ARRAY);
        if (elenco == null) {
            return false;
        }
        int cercato = codice(b.getX(), b.getY(), b.getZ());
        for (int valore : elenco) {
            if (valore == cercato) {
                return true;
            }
        }
        return false;
    }

    private static void segna(Block b, boolean presente) {
        if (piazzato(b) == presente) {
            return;
        }
        Chunk chunk = b.getChunk();
        int[] elenco = chunk.getPersistentDataContainer()
                .getOrDefault(ELENCO, PersistentDataType.INTEGER_ARRAY, new int[0]);
        int cercato = codice(b.getX(), b.getY(), b.getZ());
        int[] nuovo = new int[elenco.length + (presente ? 1 : -1)];
        int i = 0;
        for (int valore : elenco) {
            if (valore != cercato) {
                nuovo[i++] = valore;
            }
        }
        if (presente) {
            nuovo[i] = cercato;
        }
        chunk.getPersistentDataContainer().set(ELENCO, PersistentDataType.INTEGER_ARRAY, nuovo);
    }

    /** Si tiene traccia solo dei blocchi che possono dare premi. */
    private static boolean interessa(Block b) {
        String n = b.getType().name();
        return n.endsWith("_ORE") || n.endsWith("_LOG") || n.endsWith("_STEM") || n.endsWith("STONE")
                || n.equals("ANCIENT_DEBRIS") || n.equals("DEEPSLATE") || n.equals("SAND") || n.equals("DIRT")
                || n.equals("GRAVEL") || n.equals("MELON") || n.equals("PUMPKIN") || n.equals("NETHERRACK");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void piazza(BlockPlaceEvent event) {
        if (interessa(event.getBlockPlaced())) {
            segna(event.getBlockPlaced(), true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        Block b = event.getBlock();
        if (piazzato(b)) {
            // al tick dopo: prima tutti i plugin devono poter leggere il segno
            plugin.getServer().getScheduler().runTask(plugin, () -> segna(b, false));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void estende(BlockPistonExtendEvent event) {
        sposta(event, event.getBlocks());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void ritira(BlockPistonRetractEvent event) {
        sposta(event, event.getBlocks());
    }

    /** I pistoni portano il segno insieme al blocco. */
    private void sposta(BlockPistonEvent event, List<Block> blocchi) {
        List<Block> arrivi = new ArrayList<>();
        Block pistone = event.getBlock();
        for (Block b : blocchi) {
            if (!piazzato(b) && !interessa(b)) {
                continue;
            }
            BlockFace verso = event.getDirection();
            // quando il pistone si ritira i blocchi vanno verso di lui
            int avvicina = (pistone.getX() - b.getX()) * verso.getModX()
                    + (pistone.getY() - b.getY()) * verso.getModY()
                    + (pistone.getZ() - b.getZ()) * verso.getModZ();
            if (event instanceof BlockPistonRetractEvent && avvicina < 0) {
                verso = verso.getOppositeFace();
            }
            arrivi.add(b.getRelative(verso));
        }
        if (!arrivi.isEmpty()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> arrivi.forEach(b -> segna(b, true)));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void cresce(StructureGrowEvent event) {
        for (BlockState stato : event.getBlocks()) {
            segna(stato.getBlock(), false);
        }
    }
}
