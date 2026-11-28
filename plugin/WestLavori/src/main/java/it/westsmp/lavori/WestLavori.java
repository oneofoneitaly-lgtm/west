package it.westsmp.lavori;

import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Piazzati;
import it.westsmp.common.Soldi;
import it.westsmp.common.WestPlugin;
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
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** /lavori: si guadagna scavando, coltivando, cacciando, pescando e tagliando legna. */
public final class WestLavori extends WestPlugin implements Listener {

    private final Map<UUID, Double> daPagare = new HashMap<>();
    private Dati dati;
    private boolean modificato;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "lavori.yml"));
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        getServer().getPluginManager().registerEvents(new Piazzati(this), this);
        comandoGiocatore("lavori", (p, a) -> apri(p), (s, a) -> List.of());
        comando("westlavori", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, this::paga, 100L, 100L);
        getServer().getScheduler().runTaskTimer(this, this::salva, 1200L, 1200L);
    }

    @Override
    public void onDisable() {
        if (dati != null) {
            paga();
            salva();
        }
        Gui.chiudiTutti();
    }

    private void salva() {
        if (modificato && dati.salva()) {
            modificato = false;
        }
    }

    private List<String> lavoriDi(UUID id) {
        return dati.yml().getStringList(id + ".lavori");
    }

    private int massimo(Player p) {
        int massimo = getConfig().getInt("lavori-contemporanei", 2);
        for (int n = 5; n > massimo; n--) {
            if (p.hasPermission("westlavori.limite." + n)) {
                return n;
            }
        }
        return massimo;
    }

    /** Esperienza necessaria per passare dal livello indicato al successivo. */
    static int richiesta(int base, int livello) {
        return Math.max(1, base) * livello;
    }

    /** { livello, esperienza nel livello, esperienza richiesta } */
    static int[] livello(int base, int massimo, long totale) {
        int livello = 1;
        long resto = totale;
        while (livello < massimo && resto >= richiesta(base, livello)) {
            resto -= richiesta(base, livello);
            livello++;
        }
        return new int[]{livello, (int) Math.min(resto, Integer.MAX_VALUE), richiesta(base, livello)};
    }

    private int[] progresso(UUID id, String lavoro) {
        return livello(getConfig().getInt("esperienza-base", 100), getConfig().getInt("livello-massimo", 50),
                dati.yml().getLong(id + ".esperienza." + lavoro));
    }

    private void apri(Player p) {
        Gui gui = new Gui(3, testo("<gold><bold>Lavori WestSMP"));
        disegna(gui, p);
        gui.apri(p);
    }

    private void disegna(Gui gui, Player p) {
        gui.svuota();
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        ConfigurationSection lavori = getConfig().getConfigurationSection("lavori");
        if (lavori == null) {
            return;
        }
        List<String> miei = lavoriDi(p.getUniqueId());
        int slot = 11;
        for (String chiave : lavori.getKeys(false)) {
            if (slot > 15) {
                break;
            }
            boolean attivo = miei.contains(chiave);
            int[] liv = progresso(p.getUniqueId(), chiave);
            Material icona = Material.matchMaterial(lavori.getString(chiave + ".icona", "PAPER"));
            gui.metti(slot++, Oggetti.crea(this, icona == null ? Material.PAPER : icona,
                    lavori.getString(chiave + ".nome", chiave),
                    "<gray>" + lavori.getString(chiave + ".descrizione", ""),
                    " ",
                    "<gray>Livello: <white>" + liv[0],
                    "<gray>Esperienza: <white>" + liv[1] + "/" + liv[2],
                    "<gray>Bonus paga: <green>+"
                            + (int) ((liv[0] - 1) * getConfig().getDouble("bonus-per-livello", 2)) + "%",
                    " ",
                    attivo ? "<green>✔ Attivo <gray>(clicca per lasciare)" : "<yellow>▸ Clicca per iniziare"),
                    clic -> {
                        cambia(clic.giocatore(), chiave);
                        disegna(gui, clic.giocatore());
                    });
        }
        gui.metti(22, Oggetti.crea(this, Material.GOLD_INGOT, "<gold><bold>Oggi",
                "<gray>Guadagnati: <gold>" + Cifre.soldi(Math.floor(oggi(p.getUniqueId()))),
                "<gray>Massimo: <gold>" + Cifre.soldi(getConfig().getDouble("massimo-giornaliero", 5000)),
                "<gray>Lavori attivi: <white>" + miei.size() + "/" + massimo(p)));
    }

    private void cambia(Player p, String lavoro) {
        List<String> miei = new ArrayList<>(lavoriDi(p.getUniqueId()));
        String nome = getConfig().getString("lavori." + lavoro + ".nome", lavoro);
        if (miei.remove(lavoro)) {
            invia(p, "lasciato", net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
                    .component("lavoro", testo(nome)));
        } else {
            if (miei.size() >= massimo(p)) {
                invia(p, "troppi-lavori", val("limite", massimo(p)));
                return;
            }
            miei.add(lavoro);
            invia(p, "iniziato", net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
                    .component("lavoro", testo(nome)));
        }
        dati.yml().set(p.getUniqueId() + ".lavori", miei);
        modificato = true;
        salva();
    }

    private double oggi(UUID id) {
        if (!LocalDate.now().toString().equals(dati.yml().getString(id + ".giorno"))) {
            return 0;
        }
        return dati.yml().getDouble(id + ".oggi");
    }

    /** Assegna paga ed esperienza se uno dei lavori attivi premia questa azione. */
    private void premia(Player p, String azione, String bersaglio) {
        if (p.getGameMode() != GameMode.SURVIVAL || !p.hasPermission("westlavori.usa")) {
            return;
        }
        UUID id = p.getUniqueId();
        for (String lavoro : lavoriDi(id)) {
            String base = "lavori." + lavoro + ".";
            if (!azione.equals(getConfig().getString(base + "azione"))) {
                continue;
            }
            double soldi = getConfig().getDouble(base + "premi." + bersaglio + ".soldi");
            int esperienza = getConfig().getInt(base + "premi." + bersaglio + ".esperienza");
            if (soldi <= 0 && esperienza <= 0) {
                continue;
            }
            int[] prima = progresso(id, lavoro);
            dati.yml().set(id + ".esperienza." + lavoro,
                    dati.yml().getLong(id + ".esperienza." + lavoro) + esperienza);
            int[] dopo = progresso(id, lavoro);
            soldi *= 1 + (prima[0] - 1) * getConfig().getDouble("bonus-per-livello", 2) / 100.0;

            double massimo = getConfig().getDouble("massimo-giornaliero", 5000);
            double gia = oggi(id);
            double pagati = massimo > 0 ? Math.max(0, Math.min(soldi, massimo - gia)) : soldi;
            if (pagati > 0) {
                dati.yml().set(id + ".giorno", LocalDate.now().toString());
                dati.yml().set(id + ".oggi", gia + pagati);
                daPagare.merge(id, pagati, Double::sum);
            }
            modificato = true;
            if (dopo[0] > prima[0]) {
                invia(p, "livello-su", val("livello", dopo[0]),
                        net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component("lavoro",
                                testo(getConfig().getString(base + "nome", lavoro))));
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            }
        }
    }

    /** I guadagni vengono versati ogni pochi secondi, tutti insieme. */
    private void paga() {
        for (UUID id : new ArrayList<>(daPagare.keySet())) {
            double cifra = Math.floor(daPagare.get(id) * 100) / 100;
            if (cifra <= 0 || !Soldi.aggiungi(getServer().getOfflinePlayer(id), cifra)) {
                continue;
            }
            double resto = daPagare.get(id) - cifra;
            if (resto > 0.000001) {
                daPagare.put(id, resto);
            } else {
                daPagare.remove(id);
            }
            Player p = getServer().getPlayer(id);
            if (p != null) {
                p.sendActionBar(messaggio("guadagno", val("soldi", Cifre.soldi(cifra))));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        Block b = event.getBlock();
        String tipo = b.getType().name();
        if (b.getBlockData() instanceof Ageable coltura) {
            if (coltura.getAge() >= coltura.getMaximumAge()) {
                premia(event.getPlayer(), "raccogli", tipo);
            }
        } else if (!Piazzati.piazzato(b)) {
            premia(event.getPlayer(), "rompi", tipo);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void uccide(EntityDeathEvent event) {
        LivingEntity morto = event.getEntity();
        Player p = morto.getKiller();
        if (p == null || morto instanceof Player) {
            return;
        }
        // i mostri da spawner non pagano: altrimenti una farm darebbe soldi senza fine
        CreatureSpawnEvent.SpawnReason origine = morto.getEntitySpawnReason();
        if (origine == CreatureSpawnEvent.SpawnReason.SPAWNER
                || origine == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                || origine == CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER) {
            return;
        }
        premia(p, "uccidi", morto.getType().name());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pesca(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item preso) {
            premia(event.getPlayer(), "pesca", preso.getItemStack().getType().name());
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        paga();
        salva();
    }
}
