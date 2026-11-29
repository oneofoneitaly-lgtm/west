package it.westsmp.hub;

import it.westsmp.common.Gui;
import it.westsmp.common.Ologrammi;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/** La lobby d'ingresso di WestSMP: si fa il login e si sceglie la modalità. */
public final class WestHub extends WestPlugin {

    /** segno sul mondo della lobby d'ingresso: lo leggono anche gli altri plugin West */
    static final String SEGNO = "westsmp_hub";
    /** segno che WestLobby mette sul mondo dello spawn dell'SMP */
    static final String SPAWN = "westsmp_spawn";
    static final int QUOTA = 100;

    /** una scritta fluttuante: chiave nel config, posizione, direzione e grandezza */
    private record Scritta(String chiave, double x, double y, double z, float verso, float grandezza) {
    }

    private static final List<Scritta> SCRITTE = List.of(
            new Scritta("npc", 0.5, 3.2, 0.5, 0f, 1.5f),
            new Scritta("portale", 0.5, 8.8, -20.6, 0f, 2.2f),
            new Scritta("benvenuto", -8.0, 2.6, 12.5, -38f, 1.4f),
            new Scritta("aiuto", 9.0, 2.6, 12.5, 38f, 1.4f));

    private final Map<String, TextDisplay> scritte = new HashMap<>();
    private Npc npc;
    private Ingresso ingresso;
    private Menu menu;
    private World hub;

    @Override
    protected void avvia() {
        // prima di tutto la sicurezza: deve restare accesa anche se il resto non parte
        Accesso accesso = new Accesso(this);
        getServer().getPluginManager().registerEvents(accesso, this);
        accesso.controlla();
        try {
            avvia(accesso);
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "La lobby non è partita.", e);
        }
    }

    private void avvia(Accesso accesso) {
        ingresso = new Ingresso(this, accesso);
        menu = new Menu(this);
        npc = new Npc(this);
        getServer().getPluginManager().registerEvents(npc, this);
        getServer().getPluginManager().registerEvents(new Zone(this), this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        getServer().getPluginManager().registerEvents(ingresso, this);
        getServer().getPluginManager().registerEvents(new Protezione(this), this);
        Zaino zaino = new Zaino(this::inHub, () -> getConfig().getBoolean("inventario-separato"),
                (p, chiave) -> invia(p, chiave), getLogger());
        getServer().getPluginManager().registerEvents(zaino, this);
        getServer().getScheduler().runTaskTimer(this,
                () -> getServer().getOnlinePlayers().forEach(zaino::sistema), 10L, 10L);
        comandoGiocatore("lobby", (p, a) -> ingresso.comando(p), (s, a) -> List.of());
        comandoGiocatore("smp", (p, a) -> {
            if (inHub(p.getWorld())) {
                menu.apri(p);
            } else {
                invia(p, "solo-in-lobby");
            }
        }, (s, a) -> List.of());
        comando("westhub", this::amministra,
                (s, a) -> a.length == 1 ? List.of("reload", "ricostruisci") : List.of());
        getServer().getScheduler().runTaskTimer(this, ingresso::controlla, 20L, 10L);
        // i mondi si creano quando il server ha finito di avviarsi
        getServer().getScheduler().runTask(this, () -> {
            accesso.controlla();
            if (!accesso.aperto()) {
                getLogger().severe("online-mode=false ma AuthMe non è acceso: per sicurezza non entra "
                        + "nessuno. Metti AuthMe in plugins/ oppure torna a online-mode=true.");
            }
            prepara();
        });
    }

    @Override
    public void onDisable() {
        Gui.chiudiTutti();
        togliScritte();
        if (npc != null) {
            npc.togli();
        }
    }

    @Override
    protected void ricarica() {
        togliScritte();
        npc.togli();
    }

    Ingresso ingresso() {
        return ingresso;
    }

    Menu menu() {
        return menu;
    }

    World hub() {
        return hub;
    }

    boolean inHub(World mondo) {
        return hub != null && hub.equals(mondo);
    }

    Location arrivo() {
        return hub == null ? null : new Location(hub, Piazza.ARRIVO[0], QUOTA + Piazza.ARRIVO[1],
                Piazza.ARRIVO[2], Piazza.ARRIVO_GUARDA, 0f);
    }

    /** Chi è collegato e non è più nella lobby d'ingresso. */
    int giocatoriSmp() {
        return (int) getServer().getOnlinePlayers().stream().filter(p -> !inHub(p.getWorld())).count();
    }

    private void prepara() {
        String nome = getConfig().getString("mondo-lobby", "hub");
        if (nome.equalsIgnoreCase(getServer().getWorlds().get(0).getName())) {
            getLogger().severe("mondo-lobby non può essere il mondo di gioco.");
            return;
        }
        World mondo = getServer().getWorld(nome);
        if (mondo != null && mondo.hasMetadata(SPAWN)) {
            getLogger().severe("mondo-lobby deve essere diverso dal mondo dello spawn.");
            return;
        }
        if (mondo == null) {
            mondo = new WorldCreator(nome).generator(new Cielo()).generateStructures(false).createWorld();
        }
        if (mondo == null) {
            getLogger().severe("Impossibile creare il mondo della lobby.");
            return;
        }
        hub = mondo;
        hub.setMetadata(SEGNO, new FixedMetadataValue(this, true));
        hub.setSpawnLocation(arrivo());
        // se al centro c'è già qualcosa (anche una mappa tua) non si tocca
        if (hub.getBlockAt(0, QUOTA, 0).getType() == Material.AIR) {
            costruisci();
        }
        getServer().getScheduler().runTaskTimer(this, this::cura, 20L, 40L);
        getServer().getScheduler().runTaskTimer(this, this::particelle, 20L, 5L);
    }

    private void costruisci() {
        Map<String, BlockData> tipi = new HashMap<>();
        Piazza piazza = Piazza.progetta();
        piazza.blocchi.forEach((punto, nome) -> {
            BlockData dato = tipi.computeIfAbsent(nome, n -> {
                try {
                    return getServer().createBlockData("minecraft:" + n);
                } catch (IllegalArgumentException e) {
                    getLogger().warning("Blocco non riconosciuto: " + n);
                    return null;
                }
            });
            if (dato != null) {
                hub.getBlockAt(punto.x(), QUOTA + punto.y(), punto.z()).setBlockData(dato, false);
            }
        });
        getLogger().info("Lobby d'ingresso costruita: " + piazza.blocchi.size() + " blocchi");
    }

    /** Sempre giorno, sereno e scritte aggiornate. */
    private void cura() {
        hub.setTime(6000);
        hub.setStorm(false);
        hub.setThundering(false);
        npc.cura();
        for (Scritta s : SCRITTE) {
            String grezzo = getConfig().getString("scritte." + s.chiave(), "");
            Location l = new Location(hub, s.x(), QUOTA + s.y(), s.z(), s.verso(), 0f);
            TextDisplay cartello = scritte.get(s.chiave());
            if (grezzo.isEmpty() || !hub.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                continue;
            }
            Component testo = scritta(grezzo, val("smp", giocatoriSmp()),
                    val("online", getServer().getOnlinePlayers().size()),
                    val("versione", getServer().getMinecraftVersion()));
            if (cartello == null || !cartello.isValid()) {
                scritte.put(s.chiave(), Ologrammi.crea(l, s.grandezza(), testo));
            } else {
                cartello.text(testo);
            }
        }
    }

    private void particelle() {
        if (hub.getPlayers().isEmpty()) {
            return;
        }
        double[] z = Piazza.PORTALE;
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        for (int i = 0; i < 5; i++) {
            hub.spawnParticle(Particle.END_ROD, caso.nextDouble(z[0], z[3]),
                    QUOTA + caso.nextDouble(z[1], z[4]), z[2] + 0.15, 1, 0, 0, 0, 0.01);
        }
    }

    private void togliScritte() {
        scritte.values().forEach(TextDisplay::remove);
        scritte.clear();
    }

    private void amministra(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            ricaricaTutto();
            sender.sendMessage(testo("<prefisso><green>Configurazione ricaricata!"));
        } else if (args.length >= 1 && args[0].equalsIgnoreCase("ricostruisci")) {
            if (hub == null) {
                invia(sender, "non-pronta");
            } else if (args.length != 2 || !args[1].equalsIgnoreCase("si")) {
                invia(sender, "ricostruisci-conferma");
            } else {
                costruisci();
                for (Player p : hub.getPlayers()) {
                    ingresso.inLobby(p);
                }
                invia(sender, "ricostruita");
            }
        } else {
            invia(sender, "uso");
        }
    }
}
