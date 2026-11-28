package it.westsmp.carriera;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Piazzati;
import it.westsmp.common.Soldi;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Livelli di miniera, combattimento e pesca, ognuno con un piccolo vantaggio. */
final class Abilita implements Listener {

    static final List<String> NOMI = List.of("miniera", "combattimento", "pesca");

    private final WestCarriera plugin;
    private final Dati dati;
    private boolean modificato;

    Abilita(WestCarriera plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private int massimo() {
        return Math.max(1, plugin.getConfig().getInt("abilita.livello-massimo", 50));
    }

    long esperienza(java.util.UUID id, String abilita) {
        return dati.yml().getLong(id + "." + abilita);
    }

    int livello(Player p, String abilita) {
        return Progressi.livello(esperienza(p.getUniqueId(), abilita), massimo());
    }

    private double vantaggio(Player p, String abilita) {
        return Progressi.vantaggio(livello(p, abilita),
                plugin.getConfig().getDouble("abilita." + abilita + ".percento-per-livello"),
                plugin.getConfig().getDouble("abilita." + abilita + ".percento-massimo"));
    }

    private static boolean gioca(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL && p.hasPermission("westcarriera.usa")
                && !p.hasMetadata("westsmp_duello");
    }

    private void guadagna(Player p, String abilita, int quanta) {
        if (quanta <= 0) {
            return;
        }
        int prima = livello(p, abilita);
        dati.yml().set(p.getUniqueId() + "." + abilita, esperienza(p.getUniqueId(), abilita) + quanta);
        dati.yml().set(p.getUniqueId() + ".nome", p.getName());
        modificato = true;
        int dopo = livello(p, abilita);
        if (dopo > prima) {
            double soldi = plugin.getConfig().getDouble("abilita.soldi-per-livello", 50) * dopo;
            Soldi.aggiungi(p, soldi);
            salva();
            plugin.invia(p, "abilita-livello", WestCarriera.val("abilita", nome(abilita)),
                    WestCarriera.val("livello", dopo));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.1f);
        }
    }

    private String nome(String abilita) {
        return plugin.getConfig().getString("abilita." + abilita + ".nome", abilita);
    }

    void salva() {
        if (modificato && dati.salva()) {
            modificato = false;
        }
    }

    private static boolean minerale(String tipo) {
        return tipo.endsWith("_ORE") || tipo.equals("ANCIENT_DEBRIS");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        Block b = event.getBlock();
        String tipo = b.getType().name();
        Player p = event.getPlayer();
        if (!minerale(tipo) || !gioca(p) || Piazzati.piazzato(b)) {
            return;
        }
        // le varianti di ardesia valgono come quelle normali
        String base = tipo.startsWith("DEEPSLATE_") ? tipo.substring("DEEPSLATE_".length()) : tipo;
        guadagna(p, "miniera", plugin.getConfig().getInt("abilita.miniera.esperienza." + base, 5));
        plugin.pass().azione(p, "minerale");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void bottino(BlockDropItemEvent event) {
        Player p = event.getPlayer();
        Material rotto = event.getBlockState().getType();
        if (!minerale(rotto.name()) || !gioca(p) || event.getItems().isEmpty()
                || Piazzati.piazzato(event.getBlock())
                // con tocco di velluto esce il blocco: niente copie da ripiazzare
                || event.getItems().stream().anyMatch(i -> i.getItemStack().getType() == rotto)
                || ThreadLocalRandom.current().nextDouble() >= vantaggio(p, "miniera")) {
            return;
        }
        ItemStack extra = event.getItems().get(0).getItemStack().clone();
        extra.setAmount(1);
        event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), extra);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void uccide(EntityDeathEvent event) {
        LivingEntity morto = event.getEntity();
        Player p = morto.getKiller();
        if (p == null || !(morto instanceof Enemy) || !gioca(p)) {
            return;
        }
        // i mostri da spawner non contano: altrimenti una farm basterebbe
        CreatureSpawnEvent.SpawnReason origine = morto.getEntitySpawnReason();
        if (origine == CreatureSpawnEvent.SpawnReason.SPAWNER
                || origine == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                || origine == CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER) {
            return;
        }
        guadagna(p, "combattimento", plugin.getConfig().getInt(
                "abilita.combattimento.esperienza." + morto.getType().name(),
                plugin.getConfig().getInt("abilita.combattimento.esperienza-base", 8)));
        plugin.pass().azione(p, "mostro");
    }

    // il bonus di combattimento vale solo contro le creature, mai contro i giocatori
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void colpisce(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Enemy)) {
            return;
        }
        Player p = event.getDamager() instanceof Player diretto ? diretto
                : event.getDamager() instanceof Projectile freccia && freccia.getShooter() instanceof Player tiratore
                ? tiratore : null;
        if (p != null) {
            event.setDamage(event.getDamage() * (1 + vantaggio(p, "combattimento")));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pesca(PlayerFishEvent event) {
        Player p = event.getPlayer();
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH
                || !(event.getCaught() instanceof Item preso) || !gioca(p)) {
            return;
        }
        ItemStack bottino = preso.getItemStack();
        String tipo = bottino.getType().name();
        boolean pesce = tipo.equals("COD") || tipo.equals("SALMON") || tipo.equals("TROPICAL_FISH")
                || tipo.equals("PUFFERFISH");
        guadagna(p, "pesca", plugin.getConfig().getInt(
                pesce ? "abilita.pesca.esperienza.pesce" : "abilita.pesca.esperienza.altro", pesce ? 15 : 25));
        plugin.pass().azione(p, "pesce");
        if (pesce && ThreadLocalRandom.current().nextDouble() < vantaggio(p, "pesca")) {
            ItemStack doppio = bottino.clone();
            doppio.setAmount(1);
            Oggetti.dai(p, doppio);
            plugin.invia(p, "abilita-pesce-doppio");
        }
    }

    void comando(Player p, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("top")) {
            String quale = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "miniera";
            if (!NOMI.contains(quale)) {
                plugin.invia(p, "uso-abilita");
                return;
            }
            record Voce(String nome, long esperienza) {
            }
            List<Voce> voci = new ArrayList<>();
            for (String id : dati.yml().getKeys(false)) {
                long xp = dati.yml().getLong(id + "." + quale);
                if (xp > 0) {
                    voci.add(new Voce(dati.yml().getString(id + ".nome", "?"), xp));
                }
            }
            voci.sort((a, b) -> Long.compare(b.esperienza(), a.esperienza()));
            plugin.invia(p, "abilita-top", WestCarriera.val("abilita", nome(quale)));
            for (int i = 0; i < voci.size() && i < 10; i++) {
                plugin.invia(p, "abilita-top-riga", WestCarriera.val("posto", i + 1),
                        WestCarriera.val("giocatore", voci.get(i).nome()),
                        WestCarriera.val("livello", Progressi.livello(voci.get(i).esperienza(), massimo())));
            }
            return;
        }
        Gui gui = new Gui(3, plugin.testo("<gold><bold>Le tue abilità"));
        Material[] icone = {Material.IRON_PICKAXE, Material.IRON_SWORD, Material.FISHING_ROD};
        for (int i = 0; i < NOMI.size(); i++) {
            String a = NOMI.get(i);
            int livello = livello(p, a);
            long xp = esperienza(p.getUniqueId(), a);
            String prossimo = livello >= massimo() ? "<green>Livello massimo!"
                    : "<gray>Esperienza: <white>" + xp + "<gray>/<white>" + Progressi.soglia(livello + 1);
            String percento = String.format(Locale.ITALY, "%.1f", vantaggio(p, a) * 100);
            gui.metti(11 + i * 2, Oggetti.crea(plugin, icone[i], "<gold><bold>" + nome(a),
                    "<gray>Livello <white>" + livello + "<gray>/" + massimo(), prossimo, " ",
                    "<aqua>" + plugin.getConfig().getString("abilita." + a + ".vantaggio", "")
                            .replace("{percento}", percento),
                    " ", "<dark_gray>Classifica: /abilita top " + a));
        }
        gui.apri(p);
    }
}
