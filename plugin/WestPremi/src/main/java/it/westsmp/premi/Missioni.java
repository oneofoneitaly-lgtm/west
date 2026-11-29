package it.westsmp.premi;

import it.westsmp.common.Gui;
import it.westsmp.common.Piazzati;
import it.westsmp.common.Sfondo;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** /missioni: obiettivi giornalieri e settimanali. */
final class Missioni implements Listener {

    /** le azioni che nella pack hanno la loro icona */
    private static final List<String> ICONE = List.of("rompi", "raccogli", "uccidi", "pesca", "minuti");

    private final WestPremi plugin;

    Missioni(WestPremi plugin) {
        this.plugin = plugin;
    }

    /** Le missioni del periodo; se il giorno o la settimana sono cambiati si riparte da zero. */
    private List<String> attive(Player p, String tipo) {
        LocalDate oggi = LocalDate.now();
        String periodo = tipo.equals("giornaliere") ? oggi.toString() : Calendario.settimana(oggi);
        String base = p.getUniqueId() + ".missioni." + tipo;
        if (!periodo.equals(plugin.dati.yml().getString(base + ".periodo"))) {
            plugin.dati.yml().set(base, null);
            plugin.dati.yml().set(base + ".periodo", periodo);
            plugin.modificato();
        }
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("missioni." + tipo + ".elenco");
        if (s == null) {
            return List.of();
        }
        return Calendario.scegli(new ArrayList<>(s.getKeys(false)),
                plugin.getConfig().getInt("missioni." + tipo + ".quante", 3), p.getUniqueId(), periodo);
    }

    void avanza(Player p, String azione, String bersaglio, int quanto) {
        if (p.getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        for (String tipo : new String[]{"giornaliere", "settimanali"}) {
            for (String id : attive(p, tipo)) {
                String config = "missioni." + tipo + ".elenco." + id + ".";
                if (!azione.equals(plugin.getConfig().getString(config + "azione"))) {
                    continue;
                }
                List<String> bersagli = plugin.getConfig().getStringList(config + "bersagli");
                if (!bersagli.isEmpty() && !bersagli.contains(bersaglio)) {
                    continue;
                }
                String base = p.getUniqueId() + ".missioni." + tipo + ".progresso." + id;
                int richiesto = Math.max(1, plugin.getConfig().getInt(config + "quantita", 1));
                int prima = plugin.dati.yml().getInt(base);
                if (prima >= richiesto) {
                    continue;
                }
                int dopo = Math.min(richiesto, prima + quanto);
                plugin.dati.yml().set(base, dopo);
                plugin.modificato();
                if (dopo >= richiesto && plugin.salva()) {
                    plugin.invia(p, "missione-completata", net.kyori.adventure.text.minimessage.tag.resolver
                            .Placeholder.component("missione",
                            plugin.testo(plugin.getConfig().getString(config + "nome", id))));
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
                    plugin.esegui(plugin.getConfig().getStringList(config + "comandi"), p.getName());
                }
            }
        }
    }

    void apri(Player p) {
        Gui gui = Sfondo.menu(plugin, Sfondo.MISSIONI);
        // le fasce disegnate stanno sulle righe 0 e 3, le schede sulle righe 1 e 4
        riga(gui, p, "giornaliere", 9);
        riga(gui, p, "settimanali", 36);
        gui.metti(49, Sfondo.invisibile(plugin, "<yellow>Torna al pass", List.of()),
                clic -> clic.giocatore().performCommand("pass"));
        gui.apri(p);
    }

    /** Fino a quattro missioni per periodo, ognuna in una scheda larga due slot. */
    private void riga(Gui gui, Player p, String tipo, int inizio) {
        List<String> missioni = attive(p, tipo);
        for (int i = 0; i < Math.min(4, missioni.size()); i++) {
            String id = missioni.get(i);
            String config = "missioni." + tipo + ".elenco." + id + ".";
            int richiesto = Math.max(1, plugin.getConfig().getInt(config + "quantita", 1));
            int fatto = plugin.dati.yml().getInt(p.getUniqueId() + ".missioni." + tipo + ".progresso." + id);
            boolean finita = fatto >= richiesto;
            String nome = plugin.getConfig().getString(config + "nome", id);
            List<String> righe = List.of("<gray>Progresso: <white>" + fatto + "/" + richiesto,
                    "<gray>Premio: " + plugin.getConfig().getString(config + "premio", "-"),
                    " ", finita ? "<green>Completata" : "<yellow>In corso");
            int posto = inizio + i * 2 + (i > 1 ? 1 : 0);
            ItemStack scheda = Sfondo.invisibile(plugin, nome, righe);
            for (int slot : new int[]{posto, posto + 1, posto + 9, posto + 10}) {
                gui.metti(slot, scheda);
            }
            String azione = plugin.getConfig().getString(config + "azione", "");
            // l'icona è grande quanto la scheda: dice che tipo di missione è
            gui.metti(posto, Sfondo.icona(plugin, "missione_"
                    + (finita ? "fatta" : ICONE.contains(azione) ? azione : "minuti"), nome, righe));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        Block b = event.getBlock();
        if (b.getBlockData() instanceof Ageable coltura) {
            if (coltura.getAge() >= coltura.getMaximumAge()) {
                avanza(event.getPlayer(), "raccogli", b.getType().name(), 1);
            }
        } else if (!Piazzati.piazzato(b)) {
            avanza(event.getPlayer(), "rompi", b.getType().name(), 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void uccide(EntityDeathEvent event) {
        LivingEntity morto = event.getEntity();
        Player p = morto.getKiller();
        CreatureSpawnEvent.SpawnReason origine = morto.getEntitySpawnReason();
        if (p != null && !(morto instanceof Player) && origine != CreatureSpawnEvent.SpawnReason.SPAWNER
                && origine != CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                && origine != CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER) {
            avanza(p, "uccidi", morto.getType().name(), 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pesca(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item preso) {
            avanza(event.getPlayer(), "pesca", preso.getItemStack().getType().name(), 1);
        }
    }
}
