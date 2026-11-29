package it.westsmp.lobby;

import it.westsmp.common.Dati;
import it.westsmp.common.Ologrammi;
import it.westsmp.common.WestPlugin;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.metadata.FixedMetadataValue;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Lo spawn dell'SMP (spawnsmp) e il mondo di gioco a tema West. */
public final class WestLobby extends WestPlugin implements Listener {

    private final MondoWest mondoWest = new MondoWest();
    private final Map<String, TextDisplay> scritte = new HashMap<>();
    /** il benvenuto con il proprio nome: ognuno vede solo il suo */
    private final Map<UUID, TextDisplay> benvenuti = new HashMap<>();
    private Disegno disegno;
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

    // prima di tutti gli altri plugin: i loro file non sono ancora stati letti
    @Override
    public void onLoad() {
        File plugin = getDataFolder().getAbsoluteFile().getParentFile();
        Trasloco.esegui(getServer().getWorldContainer(), plugin, getLogger());
    }

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "lobby.yml"));
        // chi ha già la vecchia isola la tiene finché non ricostruisce
        boolean vecchia = dati.yml().getBoolean("costruita", false) && dati.yml().getInt("disegno", 1) < 2;
        disegno = vecchia ? Isola.progetta() : Regno.progetta();
        if (vecchia) {
            getLogger().warning("C'è un nuovo spawn! Per sostituire la vecchia isola: /westlobby ricostruisci si "
                    + "(le modifiche fatte a mano in lobby vengono cancellate)");
        }
        viaggi = new Viaggi(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(viaggi, this);
        getServer().getPluginManager().registerEvents(new Protezione(this), this);
        volo = new Volo(this);
        getServer().getPluginManager().registerEvents(volo, this);
        getServer().getScheduler().runTaskTimer(this, volo::controlla, 20L, 5L);
        comandoGiocatore("fly", (p, a) -> volo.comando(p), (s, a) -> List.of());
        comandoGiocatore("spawn", (p, a) -> viaggi.comando(p), (s, a) -> List.of());
        comando("westlobby", this::amministra, (s, a) -> {
            if (a.length == 1) {
                return List.of("reload", "ricostruisci", "scritta");
            }
            if (!a[0].equalsIgnoreCase("scritta")) {
                return List.of();
            }
            if (a.length == 2) {
                List<String> nomi = new java.util.ArrayList<>(nomiScritte());
                nomi.add("tutte");
                return nomi;
            }
            return a.length == 3 ? List.of("su", "giu", "qui", "reset") : List.of();
        });
        // i mondi si possono creare solo quando il server ha finito di avviarsi
        getServer().getScheduler().runTask(this, this::prepara);
    }

    @Override
    public void onDisable() {
        if (volo != null) {
            volo.spegniTutti();
        }
        togliScritte();
    }

    @Override
    protected void ricarica() {
        togliScritte();
    }

    private void togliScritte() {
        scritte.values().forEach(TextDisplay::remove);
        scritte.clear();
        benvenuti.values().forEach(TextDisplay::remove);
        benvenuti.clear();
    }

    Disegno disegno() {
        return disegno;
    }

    World lobby() {
        return lobby;
    }

    /** Il mondo SMP del config; se quel nome non esiste, il mondo principale del server. */
    World gioco() {
        World mondo = getServer().getWorld(getConfig().getString("mondo-gioco", "world"));
        return mondo != null ? mondo : getServer().getWorlds().get(0);
    }

    Location arrivo() {
        double[] a = disegno.arrivo();
        return lobby == null ? null : new Location(lobby, a[0], Vuoto.QUOTA + a[1], a[2],
                disegno.arrivoGuarda(), 0f);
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
        String nome = getConfig().getString("mondo-lobby", Trasloco.NUOVO);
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
        // lo leggono WestHub e gli altri plugin per riconoscere lo spawn
        lobby.setMetadata("westsmp_spawn", new FixedMetadataValue(this, true));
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
        getServer().getScheduler().runTaskTimer(this, this::cura, 20L, 40L);
        getServer().getScheduler().runTaskTimer(this, this::particelle, 20L, 8L);
    }

    private void costruisci(boolean pulisci) {
        long inizio = System.currentTimeMillis();
        if (pulisci) {
            // si ripulisce lo spazio di tutti i disegni, vecchi e nuovi
            pulisci(Math.max(Isola.LIMITE, Regno.LIMITE), Math.min(Isola.FONDO, Regno.FONDO),
                    Math.max(Isola.CIMA, Regno.CIMA));
            // le posizioni scelte a mano valevano per lo spawn di prima
            dati.yml().set("scritte", null);
        }
        togliScritte();
        disegno = Regno.progetta();
        Map<String, BlockData> tipi = new HashMap<>();
        disegno.blocchi().forEach((punto, nome) -> {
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
        // prato verde anche nelle lobby nate col bioma di prima
        for (int x = -Regno.LIMITE; x <= Regno.LIMITE; x += 4) {
            for (int z = -Regno.LIMITE; z <= Regno.LIMITE; z += 4) {
                for (int y = -4; y <= 20; y += 4) {
                    lobby.setBiome(x, Vuoto.QUOTA + y, z, Biome.PLAINS);
                }
            }
        }
        lobby.setSpawnLocation(arrivo());
        dati.yml().set("costruita", true);
        dati.yml().set("disegno", 2);
        dati.salva();
        collega();
        getLogger().info("Lobby costruita: " + disegno.blocchi().size() + " blocchi in "
                + (System.currentTimeMillis() - inizio) + " ms");
    }

    /** Svuota il cubo intorno al centro; la fotografia del pezzo di mondo evita di toccare l'aria. */
    private void pulisci(int limite, int fondo, int cima) {
        for (int cx = -limite >> 4; cx <= limite >> 4; cx++) {
            for (int cz = -limite >> 4; cz <= limite >> 4; cz++) {
                ChunkSnapshot foto = lobby.getChunkAt(cx, cz).getChunkSnapshot();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int px = (cx << 4) + x;
                        int pz = (cz << 4) + z;
                        if (Math.abs(px) > limite || Math.abs(pz) > limite) {
                            continue;
                        }
                        for (int y = Vuoto.QUOTA + fondo; y <= Vuoto.QUOTA + cima; y++) {
                            if (foto.getBlockType(x, y, z) != Material.AIR) {
                                lobby.getBlockAt(px, y, pz).setType(Material.AIR, false);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Registra casse, classifiche, personaggi, cartellone VIP, parkour e zona AFK negli altri plugin West. */
    private void collega() {
        String mondo = lobby.getName();
        if (acceso("WestCasse")) {
            console("cassa pulisci " + mondo);
            disegno.casse.forEach((tipo, p) -> console("cassa crea " + tipo + " " + mondo + " " + p.x() + " "
                    + (Vuoto.QUOTA + p.y()) + " " + p.z() + " " + (int) disegno.versoCasse));
        }
        if (acceso("WestClassifiche")) {
            console("ologramma pulisci " + mondo);
            disegno.classifiche.forEach((tipo, p) -> console(String.format(Locale.ROOT,
                    "ologramma crea %s %s %.1f %.1f %.1f %.0f", tipo, mondo, p[0], Vuoto.QUOTA + p[1], p[2], p[3])));
        }
        if (acceso("WestNPC")) {
            console("westnpc:npc pulisci " + mondo);
            disegno.npc.forEach((tipo, p) -> console(String.format(Locale.ROOT, "westnpc:npc crea %s %s %.1f %.1f %.1f %.0f",
                    tipo, mondo, p[0], Vuoto.QUOTA + p[1], p[2], p[3])));
        }
        if (acceso("WestRanghi") && disegno.vip != null) {
            double[] v = disegno.vip;
            console(String.format(Locale.ROOT, "westvip cartellone crea %s %.2f %.2f %.2f %.0f",
                    mondo, v[0], Vuoto.QUOTA + v[1], v[2], v[3]));
        }
        if (acceso("WestArene") && disegno.parkour != null) {
            console("westarene parkour " + disegno.parkour[0] + " " + disegno.parkour[1]);
        }
        if (acceso("WestPremi")) {
            int[] afk = disegno.afk();
            console("afkzona imposta " + disegno.afkRaggio() + " " + mondo + " " + afk[0] + " "
                    + (Vuoto.QUOTA + afk[1]) + " " + afk[2]);
        }
    }

    private boolean acceso(String plugin) {
        return getServer().getPluginManager().isPluginEnabled(plugin);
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
        for (Disegno.Scritta s : disegno.scritte) {
            if (s.chiave().equals("benvenuto")) {
                benvenuti(s);
                continue;
            }
            TextDisplay vecchia = scritte.get(s.chiave());
            if (vecchia != null && vecchia.isValid()) {
                continue;
            }
            String testo = getConfig().getString("scritte." + s.chiave(), "");
            Location l = postoScritta(s);
            if (testo.isEmpty() || !lobby.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                continue;
            }
            scritte.put(s.chiave(), Ologrammi.crea(l, s.grandezza(), scritta(testo)));
        }
    }

    /** Il cartello di benvenuto è personale: <giocatore> è il nome di chi lo legge. */
    private void benvenuti(Disegno.Scritta s) {
        benvenuti.entrySet().removeIf(e -> {
            Player p = getServer().getPlayer(e.getKey());
            if (p != null && p.getWorld().equals(lobby) && e.getValue().isValid()) {
                return false;
            }
            e.getValue().remove();
            return true;
        });
        String testo = getConfig().getString("scritte." + s.chiave(), "");
        Location l = postoScritta(s);
        if (testo.isEmpty() || !lobby.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
            return;
        }
        for (Player p : lobby.getPlayers()) {
            if (benvenuti.containsKey(p.getUniqueId())) {
                continue;
            }
            TextDisplay cartello = Ologrammi.crea(l, s.grandezza(),
                    scritta(testo, val("giocatore", p.getName())), t -> t.setVisibleByDefault(false));
            p.showEntity(this, cartello);
            benvenuti.put(p.getUniqueId(), cartello);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        TextDisplay cartello = benvenuti.remove(event.getPlayer().getUniqueId());
        if (cartello != null) {
            cartello.remove();
        }
    }

    /** Dove sta una scritta: il punto scelto con /westlobby scritta, altrimenti quello di partenza. */
    private Location postoScritta(Disegno.Scritta s) {
        String base = "scritte." + s.chiave() + ".";
        return new Location(lobby, dati.yml().getDouble(base + "x", s.x()),
                dati.yml().getDouble(base + "y", Vuoto.QUOTA + s.y()),
                dati.yml().getDouble(base + "z", s.z()),
                (float) dati.yml().getDouble(base + "yaw", s.verso()), 0f);
    }

    /** /westlobby scritta NOME su|giu [blocchi] | qui | reset */
    private void sposta(CommandSender sender, String[] args) {
        if (lobby == null) {
            invia(sender, "spawn-non-pronto");
            return;
        }
        String nome = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        String azione = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : "";
        List<Disegno.Scritta> scelte = disegno.scritte.stream()
                .filter(s -> nome.equals("tutte") || s.chiave().equals(nome)).toList();
        if (scelte.isEmpty()) {
            invia(sender, "uso-scritta", val("nomi", String.join(", ", nomiScritte())));
            return;
        }
        double passo = 0;
        Location qui = null;
        if (azione.equals("su") || azione.equals("giu")) {
            passo = args.length > 3 ? numero(args[3]) : 0.5;
            // il confronto scritto così scarta anche "NaN"
            if (!(passo > 0 && passo <= 30)) {
                invia(sender, "uso-scritta", val("nomi", String.join(", ", nomiScritte())));
                return;
            }
            if (azione.equals("giu")) {
                passo = -passo;
            }
        } else if (azione.equals("qui") && scelte.size() == 1) {
            if (!(sender instanceof Player p) || !p.getWorld().equals(lobby)) {
                invia(sender, "spawn-solo-qui");
                return;
            }
            qui = p.getEyeLocation();
            // la scritta resta girata verso chi la mette
            qui.setYaw(qui.getYaw() + 180f);
        } else if (!azione.equals("reset")) {
            invia(sender, "uso-scritta", val("nomi", String.join(", ", nomiScritte())));
            return;
        }
        for (Disegno.Scritta s : scelte) {
            String base = "scritte." + s.chiave();
            if (azione.equals("reset")) {
                dati.yml().set(base, null);
            } else {
                Location l = qui != null ? qui : postoScritta(s).add(0, passo, 0);
                dati.yml().set(base + ".x", l.getX());
                dati.yml().set(base + ".y", l.getY());
                dati.yml().set(base + ".z", l.getZ());
                dati.yml().set(base + ".yaw", (double) l.getYaw());
            }
            TextDisplay vecchia = scritte.remove(s.chiave());
            if (vecchia != null) {
                vecchia.remove();
            }
            if (s.chiave().equals("benvenuto")) {
                benvenuti.values().forEach(TextDisplay::remove);
                benvenuti.clear();
            }
        }
        dati.salva();
        cura();
        invia(sender, "scritta-spostata", val("nome", nome));
    }

    private static double numero(String testo) {
        try {
            return Double.parseDouble(testo.replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private List<String> nomiScritte() {
        return disegno.scritte.stream().map(Disegno.Scritta::chiave).toList();
    }

    private void particelle() {
        if (lobby.getPlayers().isEmpty()) {
            return;
        }
        double[] z = disegno.portale();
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
                invia(sender, "spawn-non-pronto");
            } else if (args.length != 2 || !args[1].equalsIgnoreCase("si")) {
                invia(sender, "ricostruisci-conferma");
            } else {
                costruisci(true);
                for (Player p : lobby.getPlayers()) {
                    viaggi.inLobby(p);
                }
                invia(sender, "spawn-ricostruito", val("blocchi", disegno.blocchi().size()));
            }
        } else if (args.length >= 1 && args[0].equalsIgnoreCase("scritta")) {
            sposta(sender, args);
        } else {
            invia(sender, "uso");
        }
    }
}
