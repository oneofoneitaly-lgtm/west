package it.westsmp.lobby;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** La lobby sull'isola nel cielo e il mondo di gioco a tema West. */
public final class WestLobby extends WestPlugin {

    private final MondoWest mondoWest = new MondoWest();
    private final Map<String, TextDisplay> scritte = new HashMap<>();
    private Isola isola;
    private Viaggi viaggi;
    private Volo volo;
    private Dati dati;
    private World lobby;

    // chiamati dal server prima di caricare il mondo di gioco (vedi bukkit.yml)
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String mondo, String id) {
        return mondoWest;
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(String mondo, String id) {
        return mondoWest.biomi();
    }

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "lobby.yml"));
        isola = Isola.progetta();
        viaggi = new Viaggi(this);
        getServer().getPluginManager().registerEvents(viaggi, this);
        getServer().getPluginManager().registerEvents(new Protezione(this), this);
        volo = new Volo(this, dati);
        getServer().getPluginManager().registerEvents(volo, this);
        getServer().getScheduler().runTaskTimer(this, volo::controlla, 20L, 5L);
        comandoGiocatore("fly", (p, a) -> volo.comando(p), (s, a) -> List.of());
        comandoGiocatore("lobby", (p, a) -> viaggi.comando(p), (s, a) -> List.of());
        comando("westlobby", this::amministra, (s, a) -> a.length == 1
                ? List.of("reload", "ricostruisci", "spawnvolo") : List.of());
        // i mondi si possono creare solo quando il server ha finito di avviarsi
        getServer().getScheduler().runTask(this, this::prepara);
    }

    @Override
    public void onDisable() {
        if (volo != null) {
            volo.spegniTutti();
        }
        scritte.values().forEach(TextDisplay::remove);
        scritte.clear();
    }

    @Override
    protected void ricarica() {
        scritte.values().forEach(TextDisplay::remove);
        scritte.clear();
    }

    World lobby() {
        return lobby;
    }

    World gioco() {
        return getServer().getWorld(getConfig().getString("mondo-gioco", "world"));
    }

    Location arrivo() {
        return lobby == null ? null : new Location(lobby, Isola.ARRIVO[0], Vuoto.QUOTA + Isola.ARRIVO[1],
                Isola.ARRIVO[2], Isola.ARRIVO_GUARDA, 0f);
    }

    private void prepara() {
        World gioco = gioco();
        if (gioco != null) {
            if (!(gioco.getGenerator() instanceof MondoWest)) {
                getLogger().warning("Il mondo '" + gioco.getName() + "' non usa il tema West: aggiungi in "
                        + "bukkit.yml  worlds -> " + gioco.getName() + " -> generator: WestLobby");
            }
            double bordo = getConfig().getDouble("bordo-mondo", 10000);
            if (bordo > 0) {
                gioco.getWorldBorder().setCenter(0, 0);
                gioco.getWorldBorder().setSize(bordo);
            }
        }
        String nome = getConfig().getString("mondo-lobby", "lobby");
        if (gioco != null && gioco.getName().equalsIgnoreCase(nome)) {
            getLogger().severe("mondo-lobby e mondo-gioco devono essere diversi.");
            return;
        }
        lobby = getServer().getWorld(nome);
        if (lobby == null) {
            lobby = new WorldCreator(nome).generator(new Vuoto()).generateStructures(false).createWorld();
        }
        if (lobby == null) {
            getLogger().severe("Impossibile creare il mondo della lobby.");
            return;
        }
        lobby.setSpawnLocation(arrivo());
        if (!dati.yml().getBoolean("costruita", false)) {
            // se al centro c'è già qualcosa è una mappa di qualcun altro: non si tocca
            if (lobby.getBlockAt(0, Vuoto.QUOTA, 0).getType() == Material.AIR) {
                costruisci(false);
            } else {
                getLogger().warning("Nel mondo '" + nome + "' c'è già una costruzione. Per sostituirla: "
                        + "/westlobby ricostruisci si");
            }
        }
        getServer().getScheduler().runTaskTimer(this, this::cura, 20L, 100L);
        getServer().getScheduler().runTaskTimer(this, this::particelle, 20L, 8L);
    }

    private void costruisci(boolean pulisci) {
        long inizio = System.currentTimeMillis();
        if (pulisci) {
            for (int x = -Isola.LIMITE; x <= Isola.LIMITE; x++) {
                for (int z = -Isola.LIMITE; z <= Isola.LIMITE; z++) {
                    for (int y = Isola.FONDO; y <= Isola.CIMA; y++) {
                        Block b = lobby.getBlockAt(x, Vuoto.QUOTA + y, z);
                        if (b.getType() != Material.AIR) {
                            b.setType(Material.AIR, false);
                        }
                    }
                }
            }
        }
        Map<String, BlockData> tipi = new HashMap<>();
        isola.blocchi().forEach((punto, nome) -> {
            BlockData dato = tipi.computeIfAbsent(nome, n -> {
                try {
                    return getServer().createBlockData("minecraft:" + n);
                } catch (IllegalArgumentException e) {
                    getLogger().warning("Blocco non riconosciuto: " + n);
                    return null;
                }
            });
            if (dato != null) {
                lobby.getBlockAt(punto.x(), Vuoto.QUOTA + punto.y(), punto.z()).setBlockData(dato, false);
            }
        });
        dati.yml().set("costruita", true);
        dati.salva();
        collega();
        getLogger().info("Lobby costruita: " + isola.blocchi().size() + " blocchi in "
                + (System.currentTimeMillis() - inizio) + " ms");
    }

    /** Registra casse, classifiche, personaggi e zona AFK negli altri plugin West. */
    private void collega() {
        String mondo = lobby.getName();
        if (getServer().getPluginManager().isPluginEnabled("WestCasse")) {
            isola.casse.forEach((tipo, p) -> console("cassa crea " + tipo + " " + mondo + " " + p.x() + " "
                    + (Vuoto.QUOTA + p.y()) + " " + p.z()));
        }
        if (getServer().getPluginManager().isPluginEnabled("WestClassifiche")) {
            isola.classifiche.forEach((tipo, p) -> console(String.format(Locale.ROOT,
                    "ologramma crea %s %s %.1f %.1f %.1f", tipo, mondo, p[0], Vuoto.QUOTA + p[1], p[2])));
        }
        if (getServer().getPluginManager().isPluginEnabled("WestNPC")) {
            isola.npc.forEach((tipo, p) -> console(String.format(Locale.ROOT, "westnpc:npc crea %s %s %.1f %.1f %.1f %.0f",
                    tipo, mondo, p[0], Vuoto.QUOTA + p[1], p[2], p[3])));
        }
        if (getServer().getPluginManager().isPluginEnabled("WestPremi")) {
            console("afkzona imposta " + Isola.AFK_RAGGIO + " " + mondo + " " + Isola.AFK[0] + " "
                    + (Vuoto.QUOTA + Isola.AFK[1]) + " " + Isola.AFK[2]);
        }
    }

    private void console(String comando) {
        getServer().dispatchCommand(getServer().getConsoleSender(), comando);
    }

    /** Sempre giorno, sereno e scritte al loro posto. */
    private void cura() {
        lobby.setTime(6000);
        lobby.setStorm(false);
        lobby.setThundering(false);
        if (!dati.yml().getBoolean("costruita", false)) {
            return;
        }
        for (Isola.Scritta s : isola.scritte) {
            TextDisplay vecchia = scritte.get(s.chiave());
            if (vecchia != null && vecchia.isValid()) {
                continue;
            }
            String testo = getConfig().getString("scritte." + s.chiave(), "");
            int cx = (int) Math.floor(s.x()) >> 4;
            int cz = (int) Math.floor(s.z()) >> 4;
            if (testo.isEmpty() || !lobby.isChunkLoaded(cx, cz)) {
                continue;
            }
            Location l = new Location(lobby, s.x(), Vuoto.QUOTA + s.y(), s.z());
            scritte.put(s.chiave(), lobby.spawn(l, TextDisplay.class, t -> {
                t.setPersistent(false);
                t.setBillboard(Display.Billboard.CENTER);
                t.text(testo(testo));
            }));
        }
    }

    private void particelle() {
        if (lobby.getPlayers().isEmpty()) {
            return;
        }
        double[] z = Isola.PORTALE;
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        for (int i = 0; i < 6; i++) {
            lobby.spawnParticle(Particle.END_ROD, caso.nextDouble(z[0], z[3]),
                    Vuoto.QUOTA + caso.nextDouble(z[1], z[4]), z[2] + 0.2, 1, 0, 0, 0, 0.01);
        }
    }

    private void amministra(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            ricaricaTutto();
            sender.sendMessage(testo("<prefisso><green>Configurazione ricaricata!"));
        } else if (args.length >= 1 && args[0].equalsIgnoreCase("ricostruisci")) {
            if (lobby == null) {
                invia(sender, "lobby-non-pronta");
            } else if (args.length != 2 || !args[1].equalsIgnoreCase("si")) {
                invia(sender, "ricostruisci-conferma");
            } else {
                costruisci(true);
                for (Player p : lobby.getPlayers()) {
                    viaggi.inLobby(p);
                }
                invia(sender, "ricostruita", val("blocchi", isola.blocchi().size()));
            }
        } else if (args.length >= 1 && args[0].equalsIgnoreCase("spawnvolo")) {
            int raggio = args.length > 1 ? Cifre.intero(args[1], 0) : 60;
            if (!(sender instanceof Player p) || !p.getWorld().equals(gioco()) || raggio < 1 || raggio > 1000) {
                invia(sender, "uso-spawnvolo");
            } else {
                volo.impostaCentro(p.getLocation(), raggio);
                invia(p, "spawnvolo-impostato", val("raggio", raggio));
            }
        } else {
            invia(sender, "uso");
        }
    }
}
