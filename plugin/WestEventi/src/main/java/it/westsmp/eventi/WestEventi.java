package it.westsmp.eventi;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Ologrammi;
import it.westsmp.common.Piazzati;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Taglie ed eventi automatici: quiz in chat, casse paracadutate, re della collina. */
@SuppressWarnings("deprecation")
public final class WestEventi extends WestPlugin implements Listener {

    private final Random caso = new Random();
    /** il quiz in corso, letto anche dal thread della chat */
    private final AtomicReference<Quiz> quiz = new AtomicReference<>();
    private Dati dati;
    /** operazioni di chiusura dell'evento in corso; null = nessun evento */
    private Runnable chiusura;
    private int numeroEvento;
    private int minutiPassati;
    private Interaction cassa;
    private Sfida sfida;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "eventi.yml"));
        Taglie taglie = new Taglie(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(taglie, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        sfida = new Sfida(this);
        Sondaggi sondaggi = new Sondaggi(this);
        getServer().getPluginManager().registerEvents(sfida, this);
        getServer().getPluginManager().registerEvents(sondaggi, this);
        getServer().getPluginManager().registerEvents(new Piazzati(this), this);
        comandoGiocatore("sfida", (p, a) -> sfida.comando(p), (s, a) -> List.of());
        comando("sondaggio", sondaggi::comando, sondaggi::suggerimenti);
        getServer().getScheduler().runTaskTimer(this, sfida::minuto, 600L, 1200L);
        getServer().getScheduler().runTaskTimer(this, sondaggi::tic, 100L, 100L);
        comandoGiocatore("taglia", taglie::metti, (s, a) -> a.length == 1 ? null : List.of());
        comandoGiocatore("taglie", (p, a) -> taglie.apri(p), (s, a) -> List.of());
        comando("evento", this::comando, (s, a) -> {
            if (a.length == 1) {
                return List.of("avvia", "ferma", "kothqui");
            }
            return a.length == 2 && a[0].equalsIgnoreCase("avvia") ? List.of("quiz", "cassa", "koth") : List.of();
        });
        comando("westeventi", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, this::ogniMinuto, 1200L, 1200L);
    }

    @Override
    public void onDisable() {
        ferma();
        if (sfida != null) {
            sfida.chiudi();
        }
        Gui.chiudiTutti();
    }

    /** Una sezione del config del server; se manca (config vecchio) quella di serie. */
    ConfigurationSection sezione(String percorso) {
        if (getConfig().isSet(percorso)) {
            return getConfig().getConfigurationSection(percorso);
        }
        return getConfig().getDefaults() == null ? null
                : getConfig().getDefaults().getConfigurationSection(percorso);
    }

    private void ogniMinuto() {
        if (!getConfig().getBoolean("eventi.automatici", true) || chiusura != null) {
            return;
        }
        if (++minutiPassati < Math.max(1, getConfig().getInt("eventi.ogni-minuti", 30))) {
            return;
        }
        if (getServer().getOnlinePlayers().size() < getConfig().getInt("eventi.minimo-giocatori", 2)) {
            return;
        }
        minutiPassati = 0;
        List<String> possibili = new ArrayList<>(List.of("quiz", "cassa"));
        if (zonaKoth() != null) {
            possibili.add("koth");
        }
        avviaEvento(possibili.get(caso.nextInt(possibili.size())));
    }

    private boolean avviaEvento(String tipo) {
        if (chiusura != null) {
            return false;
        }
        numeroEvento++;
        switch (tipo) {
            case "quiz" -> quiz();
            case "cassa" -> cassa();
            case "koth" -> {
                return koth();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void ferma() {
        if (chiusura != null) {
            Runnable azione = chiusura;
            chiusura = null;
            azione.run();
        }
    }

    /** Termina l'evento dopo un certo tempo, se è ancora lo stesso. */
    private void scadenza(long secondi, String messaggio) {
        int mio = numeroEvento;
        getServer().getScheduler().runTaskLater(this, () -> {
            if (mio == numeroEvento && chiusura != null) {
                ferma();
                annuncia(messaggio);
            }
        }, secondi * 20L);
    }

    private void premia(Player p, String evento) {
        esegui(getConfig().getStringList("eventi." + evento + ".premio"), p.getName());
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
    }

    // ---------------- quiz ----------------

    private void quiz() {
        List<String> parole = getConfig().getStringList("eventi.quiz.parole");
        Quiz nuovo = !parole.isEmpty() && caso.nextBoolean()
                ? Quiz.parola(parole.get(caso.nextInt(parole.size())), caso) : Quiz.calcolo(caso);
        quiz.set(nuovo);
        chiusura = () -> quiz.set(null);
        annuncia("quiz-inizio", val("domanda", nuovo.domanda()));
        scadenza(Math.max(10, getConfig().getInt("eventi.quiz.secondi", 45)), "quiz-scaduto");
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void risposta(AsyncPlayerChatEvent event) {
        Quiz attuale = quiz.get();
        Player p = event.getPlayer();
        if (attuale == null || p.hasMetadata("westsmp_muto") || !attuale.giusta(event.getMessage())
                || !quiz.compareAndSet(attuale, null)) {
            return;
        }
        getServer().getScheduler().runTask(this, () -> {
            ferma();
            annuncia("quiz-vinto", val("giocatore", p.getName()), val("risposta", attuale.risposta()));
            premia(p, "quiz");
        });
    }

    // ---------------- cassa paracadutata ----------------

    private void cassa() {
        World mondo = getServer().getWorlds().get(0);
        Location centro = mondo.getSpawnLocation();
        int raggio = Math.max(50, getConfig().getInt("eventi.cassa.raggio", 500));
        int mio = numeroEvento;
        chiusura = () -> {
        };
        cercaPunto(mondo, centro, raggio, mio, 0);
    }

    private void cercaPunto(World mondo, Location centro, int raggio, int mio, int tentativo) {
        int x = centro.getBlockX() + caso.nextInt(raggio * 2) - raggio;
        int z = centro.getBlockZ() + caso.nextInt(raggio * 2) - raggio;
        mondo.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk -> getServer().getScheduler().runTask(this, () -> {
            if (mio != numeroEvento || chiusura == null) {
                return;
            }
            Block suolo = mondo.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            Location punto = new Location(mondo, x + 0.5, suolo.getY() + 1, z + 0.5);
            if (suolo.isLiquid() || !mondo.getWorldBorder().isInside(punto)) {
                if (tentativo < 10) {
                    cercaPunto(mondo, centro, raggio, mio, tentativo + 1);
                } else {
                    chiusura = null;
                }
                return;
            }
            posa(mondo, punto);
        }));
    }

    /** La cassa è fatta di entità: non modifica nessun blocco del mondo. */
    private void posa(World mondo, Location punto) {
        int cx = punto.getBlockX() >> 4;
        int cz = punto.getBlockZ() >> 4;
        mondo.addPluginChunkTicket(cx, cz, this);
        List<Entity> parti = new ArrayList<>();
        parti.add(mondo.spawn(punto.clone().add(0, 0.5, 0), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(new ItemStack(Material.CHEST));
            d.setGlowing(true);
        }));
        parti.addAll(Ologrammi.fronteRetro(punto.clone().add(0, 1.5, 0), 1f,
                scritta("<#ff9a3c><bold>Cassa del cielo<reset><newline><white>Clic destro"),
                t -> {
                }));
        cassa = mondo.spawn(punto, Interaction.class, i -> {
            i.setPersistent(false);
            i.setInteractionWidth(1.2f);
            i.setInteractionHeight(1.2f);
            i.setResponsive(true);
        });
        parti.add(cassa);
        chiusura = () -> {
            parti.forEach(Entity::remove);
            cassa = null;
            mondo.removePluginChunkTicket(cx, cz, this);
        };
        annuncia("cassa-caduta", val("x", punto.getBlockX()), val("y", punto.getBlockY()),
                val("z", punto.getBlockZ()));
        scadenza(Math.max(60, getConfig().getInt("eventi.cassa.secondi", 600)), "cassa-scaduta");
    }

    @EventHandler
    public void apreCassa(PlayerInteractEntityEvent event) {
        if (cassa == null || event.getHand() != EquipmentSlot.HAND
                || !event.getRightClicked().getUniqueId().equals(cassa.getUniqueId())) {
            return;
        }
        Player p = event.getPlayer();
        if (p.getGameMode() == GameMode.SPECTATOR || p.hasMetadata("westsmp_vanish")) {
            return;
        }
        ferma();
        annuncia("cassa-presa", val("giocatore", p.getName()));
        premia(p, "cassa");
    }

    // ---------------- re della collina ----------------

    private Location zonaKoth() {
        String nome = dati.yml().getString("koth.mondo");
        World mondo = nome == null ? null : getServer().getWorld(nome);
        return mondo == null ? null : new Location(mondo, dati.yml().getDouble("koth.x"),
                dati.yml().getDouble("koth.y"), dati.yml().getDouble("koth.z"));
    }

    private boolean koth() {
        Location centro = zonaKoth();
        if (centro == null) {
            return false;
        }
        int raggio = Math.max(2, dati.yml().getInt("koth.raggio", 6));
        int richiesti = Math.max(10, getConfig().getInt("eventi.koth.secondi-per-vincere", 60));
        BossBar barra = BossBar.bossBar(messaggio("koth-barra", val("giocatore", "-")), 0f,
                BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
        final UUID[] re = {null};
        final int[] secondi = {0};
        BukkitTask giro = getServer().getScheduler().runTaskTimer(this, () -> {
            List<Player> dentro = new ArrayList<>();
            for (Player p : getServer().getOnlinePlayers()) {
                p.showBossBar(barra);
                if (p.getWorld().equals(centro.getWorld()) && !p.isDead()
                        && p.getGameMode() == GameMode.SURVIVAL && !p.hasMetadata("westsmp_vanish")
                        && p.getLocation().distanceSquared(centro) <= (double) raggio * raggio) {
                    dentro.add(p);
                }
            }
            if (dentro.size() != 1) {
                barra.name(messaggio(dentro.isEmpty() ? "koth-libera" : "koth-contesa"));
                return; // il tempo resta fermo
            }
            Player p = dentro.get(0);
            if (!p.getUniqueId().equals(re[0])) {
                re[0] = p.getUniqueId();
                secondi[0] = 0;
            }
            secondi[0]++;
            barra.name(messaggio("koth-barra", val("giocatore", p.getName())));
            barra.progress(Math.min(1f, secondi[0] / (float) richiesti));
            if (secondi[0] >= richiesti) {
                ferma();
                annuncia("koth-vinto", val("giocatore", p.getName()));
                premia(p, "koth");
            }
        }, 20L, 20L);
        chiusura = () -> {
            giro.cancel();
            getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(barra));
        };
        annuncia("koth-inizio", val("x", centro.getBlockX()), val("z", centro.getBlockZ()));
        scadenza(Math.max(60, getConfig().getInt("eventi.koth.durata-secondi", 600)), "koth-scaduto");
        return true;
    }

    private void comando(CommandSender sender, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("avvia")) {
            invia(sender, avviaEvento(args[1].toLowerCase(java.util.Locale.ROOT))
                    ? "evento-avviato" : "evento-non-avviato");
        } else if (args.length == 1 && args[0].equalsIgnoreCase("ferma")) {
            ferma();
            invia(sender, "evento-fermato");
        } else if (args.length >= 1 && args[0].equalsIgnoreCase("kothqui") && sender instanceof Player p) {
            Location l = p.getLocation();
            dati.yml().set("koth.mondo", l.getWorld().getName());
            dati.yml().set("koth.x", l.getX());
            dati.yml().set("koth.y", l.getY());
            dati.yml().set("koth.z", l.getZ());
            dati.yml().set("koth.raggio",
                    args.length > 1 ? it.westsmp.common.Cifre.intero(args[1], 6) : 6);
            dati.salva();
            invia(p, "koth-impostato");
        } else {
            invia(sender, "evento-uso");
        }
    }
}
