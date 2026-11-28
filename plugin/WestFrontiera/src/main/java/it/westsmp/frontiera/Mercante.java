package it.westsmp.frontiera;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import it.westsmp.common.Cifre;
import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Il mercante itinerante: arriva ogni tanto con poche offerte rare, poi riparte. */
final class Mercante implements Listener {

    private static final String SEGNO = "westsmp_mercante";

    private final WestFrontiera plugin;
    private final Dati dati;
    /** offerta -> pezzi rimasti in questa visita */
    private final Map<String, Integer> scorte = new LinkedHashMap<>();
    /** giocatore -> offerte già comprate in questa visita */
    private final Map<UUID, Set<String>> comprato = new HashMap<>();
    private Location posto;
    private WanderingTrader mercante;
    private long parte;

    Mercante(WestFrontiera plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private boolean presente() {
        return posto != null;
    }

    private long intervallo() {
        return Math.max(15, plugin.getConfig().getInt("mercante.ogni-minuti", 90)) * 60_000L;
    }

    void tic() {
        long adesso = System.currentTimeMillis();
        if (presente()) {
            if (adesso >= parte) {
                parti(true);
            } else if (mercante == null || !mercante.isValid()) {
                evoca();
            }
            return;
        }
        long prossima = dati.yml().getLong("mercante.prossima");
        if (prossima == 0) {
            programma();
        } else if (adesso >= prossima && !plugin.getServer().getOnlinePlayers().isEmpty()) {
            arriva();
        }
    }

    private void programma() {
        dati.yml().set("mercante.prossima", System.currentTimeMillis() + intervallo());
        dati.salva();
    }

    private void arriva() {
        ConfigurationSection offerte = plugin.getConfig().getConfigurationSection("mercante.offerte");
        List<String> chiavi = offerte == null ? new ArrayList<>() : new ArrayList<>(offerte.getKeys(false));
        Location dove = plugin.posto("mercante.posto", 5, 5);
        if (chiavi.isEmpty() || dove == null) {
            programma();
            return;
        }
        Collections.shuffle(chiavi);
        scorte.clear();
        comprato.clear();
        int quante = Math.max(1, Math.min(7, plugin.getConfig().getInt("mercante.offerte-per-visita", 5)));
        for (String chiave : chiavi.subList(0, Math.min(quante, chiavi.size()))) {
            scorte.put(chiave, Math.max(1, offerte.getInt(chiave + ".scorta", 3)));
        }
        posto = dove;
        int minuti = Math.max(2, plugin.getConfig().getInt("mercante.resta-minuti", 10));
        parte = System.currentTimeMillis() + minuti * 60_000L;
        posto.getWorld().addPluginChunkTicket(posto.getBlockX() >> 4, posto.getBlockZ() >> 4, plugin);
        evoca();
        plugin.annuncia("mercante-arrivato", WestFrontiera.val("x", posto.getBlockX()),
                WestFrontiera.val("z", posto.getBlockZ()), WestFrontiera.val("minuti", minuti));
    }

    private void evoca() {
        if (!posto.getWorld().isChunkLoaded(posto.getBlockX() >> 4, posto.getBlockZ() >> 4)) {
            return;
        }
        mercante = posto.getWorld().spawn(posto, WanderingTrader.class, m -> {
            m.setPersistent(false);
            m.setAI(false);
            m.setSilent(true);
            m.setCollidable(false);
            m.setRemoveWhenFarAway(false);
            m.setDespawnDelay(0);
            m.setMetadata(SEGNO, new FixedMetadataValue(plugin, true));
            m.customName(plugin.testo(plugin.getConfig().getString("mercante.nome", "Mercante itinerante")));
            m.setCustomNameVisible(true);
        });
    }

    void parti(boolean annuncia) {
        if (!presente()) {
            return;
        }
        if (mercante != null) {
            mercante.remove();
            mercante = null;
        }
        posto.getWorld().removePluginChunkTicket(posto.getBlockX() >> 4, posto.getBlockZ() >> 4, plugin);
        posto = null;
        scorte.clear();
        programma();
        if (annuncia) {
            plugin.annuncia("mercante-partito");
        }
    }

    void comando(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!azione.isEmpty() && sender.hasPermission("westfrontiera.admin")) {
            if (azione.equals("arriva")) {
                parti(false);
                arriva();
            } else if (azione.equals("via")) {
                parti(true);
            } else if (azione.equals("posizione") && sender instanceof Player p) {
                plugin.salvaPosto("mercante.posto", p.getLocation());
                plugin.invia(p, "posizione-salvata");
            } else {
                plugin.invia(sender, "uso-mercante");
            }
        } else if (presente()) {
            plugin.invia(sender, "mercante-qui", WestFrontiera.val("x", posto.getBlockX()),
                    WestFrontiera.val("z", posto.getBlockZ()),
                    WestFrontiera.val("tempo", Cifre.durata(parte - System.currentTimeMillis())));
        } else {
            long manca = dati.yml().getLong("mercante.prossima") - System.currentTimeMillis();
            plugin.invia(sender, "mercante-assente",
                    WestFrontiera.val("tempo", Cifre.durata(Math.max(60_000L, manca))));
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void clic(PlayerInteractEntityEvent event) {
        if (!event.getRightClicked().hasMetadata(SEGNO)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            apri(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (event.getEntity().hasMetadata(SEGNO)) {
            event.setCancelled(true);
        }
    }

    private void apri(Player p) {
        if (!presente()) {
            return;
        }
        Gui gui = new Gui(3, plugin.testo(plugin.getConfig().getString("mercante.titolo", "Offerte rare")));
        int slot = 10;
        for (Map.Entry<String, Integer> voce : scorte.entrySet()) {
            String base = "mercante.offerte." + voce.getKey() + ".";
            ItemStack icona = oggetto(base);
            if (icona == null) {
                continue;
            }
            String chiave = voce.getKey();
            gui.metti(slot++, Oggetti.crea(plugin, icona,
                    plugin.getConfig().getString(base + "nome", chiave), List.of(
                            "<gray>Prezzo: <gold>" + Cifre.soldi(plugin.getConfig().getDouble(base + "prezzo")),
                            "<gray>Rimasti: <white>" + voce.getValue(),
                            "<dark_gray>Uno a testa per visita", " ", "<yellow>▸ Clicca per comprare")),
                    clic -> compra(clic.giocatore(), chiave));
        }
        gui.apri(p);
    }

    /** L'oggetto di un'offerta, con i suoi incantesimi. */
    private ItemStack oggetto(String base) {
        Material materiale = Material.matchMaterial(plugin.getConfig().getString(base + "materiale", ""));
        if (materiale == null) {
            return null;
        }
        ItemStack item = new ItemStack(materiale, Math.max(1,
                Math.min(materiale.getMaxStackSize(), plugin.getConfig().getInt(base + "quantita", 1))));
        for (String riga : plugin.getConfig().getStringList(base + "incantesimi")) {
            String[] parti = riga.split(":");
            Enchantment incantesimo = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)
                    .get(NamespacedKey.minecraft(parti[0].toLowerCase(Locale.ROOT)));
            int livello = parti.length > 1 ? Cifre.intero(parti[1], 1) : 1;
            if (incantesimo == null) {
                plugin.getLogger().warning("Incantesimo sconosciuto: " + riga);
            } else if (item.getItemMeta() instanceof EnchantmentStorageMeta libro) {
                libro.addStoredEnchant(incantesimo, livello, true);
                item.setItemMeta(libro);
            } else {
                item.addUnsafeEnchantment(incantesimo, livello);
            }
        }
        return item;
    }

    private void compra(Player p, String chiave) {
        String base = "mercante.offerte." + chiave + ".";
        double prezzo = plugin.getConfig().getDouble(base + "prezzo");
        ItemStack item = oggetto(base);
        if (!presente() || item == null || prezzo <= 0) {
            p.closeInventory();
            return;
        }
        if (scorte.getOrDefault(chiave, 0) <= 0) {
            plugin.invia(p, "mercante-esaurito");
            return;
        }
        Set<String> suoi = comprato.computeIfAbsent(p.getUniqueId(), id -> new HashSet<>());
        if (suoi.contains(chiave)) {
            plugin.invia(p, "mercante-gia-comprato");
            return;
        }
        List<String> comandi = plugin.getConfig().getStringList(base + "comandi");
        if (comandi.isEmpty() && !Oggetti.haPosto(p)) {
            plugin.invia(p, "inventario-pieno");
            return;
        }
        if (!Soldi.togli(p, prezzo)) {
            plugin.invia(p, "soldi-insufficienti", WestFrontiera.val("prezzo", Cifre.soldi(prezzo)));
            return;
        }
        scorte.merge(chiave, -1, Integer::sum);
        suoi.add(chiave);
        // un'offerta con comandi (chiavi, kit) non dà l'oggetto mostrato
        if (comandi.isEmpty()) {
            Oggetti.dai(p, item);
        } else {
            plugin.esegui(comandi, p.getName());
        }
        Contatori.aggiungi(p, "affari", 1);
        p.saveData();
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.8f);
        plugin.invia(p, "mercante-comprato", WestFrontiera.val("prezzo", Cifre.soldi(prezzo)));
        apri(p);
    }
}
