package it.westsmp.hub;

import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * In lobby l'inventario è vuoto: quello dell'SMP si mette da parte entrando e torna
 * identico uscendo. Tutto resta nei dati del giocatore, che il server salva in un colpo
 * solo insieme all'inventario: anche dopo un crash niente si perde o si raddoppia.
 * Quello che un plugin regala a chi è in lobby (premi, chiavi, kit di benvenuto) viene
 * tenuto in attesa e arriva nell'SMP.
 */
final class Zaino implements Listener {

    /** l'inventario dell'SMP, mentre il giocatore è in lobby */
    static final NamespacedKey DA_PARTE = NamespacedKey.fromString("westhub:inventario_smp");
    /** oggetti ricevuti in lobby, o che non ci stavano ancora */
    static final NamespacedKey IN_ATTESA = NamespacedKey.fromString("westhub:oggetti_in_attesa");
    /** in lobby è stato in creativa: quello che ha preso lì resta lì */
    static final NamespacedKey CREATIVA = NamespacedKey.fromString("westhub:creativa_in_lobby");

    private final Predicate<World> inLobby;
    private final BooleanSupplier separato;
    private final BiConsumer<Player, String> avvisa;
    private final Logger log;
    private final Set<UUID> errori = new HashSet<>();
    private final Set<UUID> pieni = new HashSet<>();

    Zaino(Predicate<World> inLobby, BooleanSupplier separato, BiConsumer<Player, String> avvisa, Logger log) {
        this.inLobby = inLobby;
        this.separato = separato;
        this.avvisa = avvisa;
        this.log = log;
    }

    /** Mette l'inventario come deve essere nel posto in cui si trova il giocatore. */
    void sistema(Player p) {
        // da morti non c'è niente da spostare; in staff mode l'inventario lo gestisce WestStaff
        if (!p.isOnline() || p.isDead() || p.hasMetadata("westsmp_staff")) {
            return;
        }
        try {
            PersistentDataContainer dati = p.getPersistentDataContainer();
            if (separato.getAsBoolean() && inLobby.test(p.getWorld())) {
                if (!dati.has(DA_PARTE, PersistentDataType.BYTE_ARRAY)) {
                    mettiDaParte(p);
                }
                if (p.getGameMode() == GameMode.CREATIVE) {
                    segnaCreativa(p);
                } else if (!dati.has(CREATIVA, PersistentDataType.BYTE)) {
                    raccogli(p);
                }
            } else {
                if (dati.has(DA_PARTE, PersistentDataType.BYTE_ARRAY)) {
                    ridai(p);
                }
                consegna(p);
            }
            errori.remove(p.getUniqueId());
        } catch (RuntimeException e) {
            if (errori.add(p.getUniqueId())) {
                log.log(Level.SEVERE, "Inventario di " + p.getName() + " non sistemato: non è stato cancellato niente.", e);
                avvisa.accept(p, "inventario-errore");
            }
        }
    }

    private void mettiDaParte(Player p) {
        p.closeInventory();
        byte[] copia = ItemStack.serializeItemsAsBytes(p.getInventory().getContents());
        // si svuota solo se la copia si rilegge
        ItemStack.deserializeItemsFromBytes(copia);
        p.getPersistentDataContainer().set(DA_PARTE, PersistentDataType.BYTE_ARRAY, copia);
        p.getInventory().clear();
    }

    private void segnaCreativa(Player p) {
        p.getPersistentDataContainer().set(CREATIVA, PersistentDataType.BYTE, (byte) 1);
    }

    /** Sposta in attesa quello che si trova nell'inventario. */
    private void raccogli(Player p) {
        List<ItemStack> nuovi = veri(p.getInventory().getContents());
        if (nuovi.isEmpty()) {
            return;
        }
        List<ItemStack> tutti = attesa(p);
        tutti.addAll(nuovi);
        scriviAttesa(p, tutti);
        p.getInventory().clear();
    }

    private void ridai(Player p) {
        PersistentDataContainer dati = p.getPersistentDataContainer();
        ItemStack[] salvato = ItemStack.deserializeItemsFromBytes(dati.get(DA_PARTE, PersistentDataType.BYTE_ARRAY));
        if (!dati.has(CREATIVA, PersistentDataType.BYTE)) {
            raccogli(p);
        }
        PlayerInventory inventario = p.getInventory();
        int posti = inventario.getContents().length;
        if (salvato.length > posti) {
            List<ItemStack> tutti = attesa(p);
            tutti.addAll(veri(Arrays.copyOfRange(salvato, posti, salvato.length)));
            scriviAttesa(p, tutti);
            salvato = Arrays.copyOf(salvato, posti);
        }
        inventario.setContents(salvato);
        dati.remove(DA_PARTE);
        dati.remove(CREATIVA);
    }

    /** Dà gli oggetti in attesa; quelli che non ci stanno aspettano ancora. */
    private void consegna(Player p) {
        if (!p.getPersistentDataContainer().has(IN_ATTESA, PersistentDataType.BYTE_ARRAY)) {
            pieni.remove(p.getUniqueId());
            return;
        }
        ItemStack[] da = attesa(p).toArray(new ItemStack[0]);
        List<ItemStack> avanzi = new ArrayList<>(p.getInventory().addItem(da).values());
        scriviAttesa(p, avanzi);
        if (avanzi.isEmpty()) {
            pieni.remove(p.getUniqueId());
        } else if (pieni.add(p.getUniqueId())) {
            avvisa.accept(p, "oggetti-in-attesa");
        }
    }

    private List<ItemStack> attesa(Player p) {
        byte[] byteAttesa = p.getPersistentDataContainer().get(IN_ATTESA, PersistentDataType.BYTE_ARRAY);
        return byteAttesa == null ? new ArrayList<>() : veri(ItemStack.deserializeItemsFromBytes(byteAttesa));
    }

    private void scriviAttesa(Player p, List<ItemStack> oggetti) {
        if (oggetti.isEmpty()) {
            p.getPersistentDataContainer().remove(IN_ATTESA);
        } else {
            p.getPersistentDataContainer().set(IN_ATTESA, PersistentDataType.BYTE_ARRAY,
                    ItemStack.serializeItemsAsBytes(oggetti.toArray(new ItemStack[0])));
        }
    }

    private static List<ItemStack> veri(ItemStack[] oggetti) {
        List<ItemStack> lista = new ArrayList<>();
        for (ItemStack o : oggetti) {
            if (o != null && !o.isEmpty()) {
                lista.add(o);
            }
        }
        return lista;
    }

    // subito al cambio di mondo; il controllo ogni mezzo secondo fa il resto
    @EventHandler(priority = EventPriority.HIGH)
    public void cambia(PlayerChangedWorldEvent event) {
        sistema(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void modo(PlayerGameModeChangeEvent event) {
        Player p = event.getPlayer();
        if (event.getNewGameMode() == GameMode.CREATIVE && inLobby.test(p.getWorld())
                && p.getPersistentDataContainer().has(DA_PARTE, PersistentDataType.BYTE_ARRAY)) {
            segnaCreativa(p);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        errori.remove(event.getPlayer().getUniqueId());
        pieni.remove(event.getPlayer().getUniqueId());
    }
}
