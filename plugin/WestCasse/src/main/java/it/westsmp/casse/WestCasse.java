package it.westsmp.casse;

import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import it.westsmp.common.Ologrammi;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Casse premio: si aprono con le chiavi, con animazione e anteprima. */
public final class WestCasse extends WestPlugin implements Listener {

    private final Map<UUID, Apertura> aperture = new HashMap<>();
    /** "mondo;x;y;z" -> tipo di cassa */
    private final Map<String, String> casse = new HashMap<>();
    private final Map<String, TextDisplay> scritte = new HashMap<>();
    /** il modello della resource pack disegnato sopra il blocco della cassa */
    private final Map<String, ItemDisplay> modelli = new HashMap<>();
    private NamespacedKey chiave;
    private Dati dati;

    @Override
    protected void avvia() {
        chiave = new NamespacedKey(this, "chiave");
        dati = Dati.apri(new File(getDataFolder(), "casse.yml"));
        ConfigurationSection posizioni = dati.yml().getConfigurationSection("posizioni");
        if (posizioni != null) {
            for (String k : posizioni.getKeys(false)) {
                casse.put(k, posizioni.getString(k));
            }
        }
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("casse", (p, a) -> elenco(p), (s, a) -> List.of());
        comando("cassa", this::cassa, (s, a) -> {
            if (a.length == 1) {
                return List.of("crea", "rimuovi");
            }
            return a.length == 2 && a[0].equalsIgnoreCase("crea") ? tipi() : List.of();
        });
        comando("chiave", this::chiavi, (s, a) -> switch (a.length) {
            case 1 -> List.of("dai", "tutti");
            case 2 -> a[0].equalsIgnoreCase("dai") ? null : tipi();
            case 3 -> a[0].equalsIgnoreCase("dai") ? tipi() : List.of("1");
            case 4 -> List.of("1", "5");
            default -> List.of();
        });
        comando("westcasse", new ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, this::scritte, 40L, 100L);
    }

    @Override
    public void onDisable() {
        // nessun premio va perso se il server si ferma durante un'animazione
        new ArrayList<>(aperture.values()).forEach(Apertura::consegna);
        scritte.values().forEach(TextDisplay::remove);
        scritte.clear();
        modelli.values().forEach(ItemDisplay::remove);
        modelli.clear();
        Gui.chiudiTutti();
    }

    @Override
    protected void ricarica() {
        scritte.values().forEach(TextDisplay::remove);
        scritte.clear();
        modelli.values().forEach(ItemDisplay::remove);
        modelli.clear();
        scritte();
        getServer().getOnlinePlayers().forEach(this::aggiornaChiavi);
    }

    /** Il modello "cassa" o "chiave" di un tipo; null se i modelli sono spenti o il tipo non ne ha. */
    private NamespacedKey modello(String genere, String tipo) {
        if (!getConfig().getBoolean("modelli", true)) {
            return null;
        }
        // senza secondo argomento: nei config già creati vale quello scritto nel plugin
        String nome = getConfig().getString("casse." + tipo + ".modello");
        return nome == null || nome.isBlank() ? null : NamespacedKey.fromString("westsmp:" + genere + "_" + nome);
    }

    private static ItemStack vesti(ItemStack item, NamespacedKey aspetto) {
        if (aspetto != null) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(aspetto);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Con il modello non serve il luccichio, che coprirebbe i colori. */
    private void aspettoChiave(ItemStack item, String tipo) {
        NamespacedKey aspetto = modello("chiave", tipo);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(aspetto);
        meta.setEnchantmentGlintOverride(aspetto == null ? Boolean.TRUE : null);
        item.setItemMeta(meta);
    }

    /** Anche le chiavi ricevute prima prendono l'aspetto attuale. */
    private void aggiornaChiavi(Player p) {
        for (ItemStack item : p.getInventory().getContents()) {
            String tipo = tipoChiave(item);
            if (tipo != null) {
                aspettoChiave(item, tipo);
            }
        }
    }

    private List<String> tipi() {
        ConfigurationSection s = getConfig().getConfigurationSection("casse");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    private String nome(String tipo) {
        return getConfig().getString("casse." + tipo + ".nome", tipo);
    }

    private List<Premio> premi(String tipo) {
        List<Premio> lista = new ArrayList<>();
        for (Map<?, ?> voce : getConfig().getMapList("casse." + tipo + ".premi")) {
            Premio p = Premio.leggi(voce);
            if (p != null) {
                lista.add(p);
            } else {
                getLogger().warning("Premio non valido nella cassa " + tipo + ": " + voce);
            }
        }
        return lista;
    }

    private String descrizione(Premio premio) {
        if (premio.nome() != null) {
            return premio.nome();
        }
        if (premio.oggetto()) {
            return "<white>" + premio.quantita() + "x " + Cifre.nome(premio.icona().name());
        }
        return premio.soldi() > 0 ? "<gold>" + Cifre.soldi(premio.soldi()) : "<white>Premio";
    }

    private ItemStack mostra(Premio premio, int totale) {
        List<String> righe = new ArrayList<>();
        if (totale > 0) {
            righe.add("<gray>Probabilità: <yellow>"
                    + String.format(java.util.Locale.ITALY, "%.1f%%", premio.peso() * 100.0 / totale));
        }
        if (premio.kit() != null && totale > 0) {
            righe.add("<yellow>▸ Clicca per vedere cosa contiene");
        }
        ItemStack base = new ItemStack(premio.icona(),
                Math.max(1, Math.min(premio.quantita(), premio.icona().getMaxStackSize())));
        ItemStack icona = Oggetti.crea(this, base, descrizione(premio), righe);
        for (String comando : premio.comandi()) {
            // un premio che dà una chiave mostra il modello di quella chiave
            String[] parti = comando.split(" ");
            if (parti.length >= 4 && parti[0].endsWith("chiave") && parti[1].equals("dai")) {
                vesti(icona, modello("chiave", parti[3]));
            }
        }
        return icona;
    }

    private ItemStack creaChiave(String tipo, int quante) {
        ItemStack item = Oggetti.crea(this, new ItemStack(Material.TRIPWIRE_HOOK, quante),
                "<yellow><bold>Chiave " + nome(tipo),
                List.of("<gray>Usala sulla cassa <white>" + tipo, "<gray>allo spawn"));
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(chiave, PersistentDataType.STRING, tipo);
        item.setItemMeta(meta);
        aspettoChiave(item, tipo);
        return item;
    }

    private String tipoChiave(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(chiave, PersistentDataType.STRING);
    }

    private static String posizione(Block b) {
        return b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ();
    }

    /** Tiene modelli e scritte delle casse nei chunk caricati. */
    private void scritte() {
        casse.forEach((pos, tipo) -> {
            String[] v = pos.split(";");
            World mondo = getServer().getWorld(v[0]);
            if (mondo == null) {
                return;
            }
            int x = Integer.parseInt(v[1]);
            int y = Integer.parseInt(v[2]);
            int z = Integer.parseInt(v[3]);
            if (!mondo.isChunkLoaded(x >> 4, z >> 4)) {
                return;
            }
            NamespacedKey aspetto = modello("cassa", tipo);
            Block blocco = mondo.getBlockAt(x, y, z);
            ItemDisplay cassa = modelli.get(pos);
            if (aspetto == null || blocco.getType() == Material.AIR) {
                // niente modello sospeso in aria se il blocco è stato tolto
                if (cassa != null) {
                    cassa.remove();
                    modelli.remove(pos);
                }
            } else if (cassa == null || !cassa.isValid()) {
                modelli.put(pos, mostraCassa(blocco, aspetto));
            }
            TextDisplay vecchia = scritte.get(pos);
            if (vecchia != null && vecchia.isValid()) {
                return;
            }
            // con il modello la scritta sta più in alto, sopra la decorazione
            Location l = new Location(mondo, x + 0.5, y + (aspetto == null ? 1.3 : 1.75), z + 0.5);
            l.setYaw(verso(pos, blocco));
            scritte.put(pos, Ologrammi.crea(l, 1f, scritta("<bold>" + nome(tipo)
                    + "<reset><newline><#ff9a3c>▪ <white>Serve una chiave <#ff9a3c>▪")));
        });
        scritte.entrySet().removeIf(e -> {
            if (casse.containsKey(e.getKey())) {
                return false;
            }
            e.getValue().remove();
            return true;
        });
        modelli.entrySet().removeIf(e -> {
            if (casse.containsKey(e.getKey())) {
                return false;
            }
            e.getValue().remove();
            return true;
        });
    }

    /** Da che parte è girata la scritta: quella salvata, altrimenti il davanti del blocco. */
    private float verso(String pos, Block b) {
        if (dati.yml().contains("versi." + pos)) {
            return (float) dati.yml().getDouble("versi." + pos);
        }
        if (b.getBlockData() instanceof Directional d) {
            if (d.getFacing() == BlockFace.NORTH) {
                return 180f;
            }
            if (d.getFacing() == BlockFace.EAST) {
                return -90f;
            }
            if (d.getFacing() == BlockFace.WEST) {
                return 90f;
            }
        }
        return 0f;
    }

    /** Un oggetto fluttuante grande quanto il blocco, che lo ricopre. Non intercetta i clic. */
    private ItemDisplay mostraCassa(Block b, NamespacedKey aspetto) {
        ItemStack oggetto = vesti(new ItemStack(Material.PAPER), aspetto);
        float verso = 0f;
        if (b.getBlockData() instanceof Directional d
                && (d.getFacing() == BlockFace.EAST || d.getFacing() == BlockFace.WEST)) {
            verso = 90f;
        }
        Location l = new Location(b.getWorld(), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, verso, 0f);
        return b.getWorld().spawn(l, ItemDisplay.class, m -> {
            m.setPersistent(false);
            m.setItemStack(oggetto);
            // dentro un blocco pieno non arriva luce: la si imposta a mano
            m.setBrightness(new Display.Brightness(13, 15));
        });
    }

    private void cassa(CommandSender sender, String[] args) {
        // /cassa pulisci MONDO: usata da WestLobby quando ricostruisce lo spawn
        if (args.length == 2 && args[0].equalsIgnoreCase("pulisci") && !(sender instanceof Player)) {
            for (String pos : new ArrayList<>(casse.keySet())) {
                if (pos.startsWith(args[1] + ";")) {
                    casse.remove(pos);
                    dati.yml().set("posizioni." + pos, null);
                    dati.yml().set("versi." + pos, null);
                }
            }
            dati.salva();
            scritte();
            return;
        }
        // /cassa crea TIPO MONDO X Y Z [YAW]: usata anche da WestLobby
        if ((args.length == 6 || args.length == 7) && args[0].equalsIgnoreCase("crea")) {
            World mondo = getServer().getWorld(args[2]);
            if (!tipi().contains(args[1]) || mondo == null) {
                invia(sender, "tipo-sconosciuto", val("tipi", String.join(", ", tipi())));
                return;
            }
            Block scelto = mondo.getBlockAt(Cifre.intero(args[3], 0), Cifre.intero(args[4], 0),
                    Cifre.intero(args[5], 0));
            registra(scelto, args[1], args.length == 7 ? (float) Cifre.intero(args[6], 0) : null);
            invia(sender, "cassa-creata", val("tipo", args[1]));
            return;
        }
        if (!(sender instanceof Player p)) {
            invia(sender, "solo-giocatori");
            return;
        }
        Block b = p.getTargetBlockExact(5);
        if (args.length == 2 && args[0].equalsIgnoreCase("crea")) {
            if (!tipi().contains(args[1])) {
                invia(p, "tipo-sconosciuto", val("tipi", String.join(", ", tipi())));
            } else if (b == null) {
                invia(p, "guarda-blocco");
            } else {
                // la scritta resta girata verso chi crea la cassa
                registra(b, args[1], (float) Math.floorMod(Math.round((p.getLocation().getYaw() + 180f) / 90f) * 90, 360));
                invia(p, "cassa-creata", val("tipo", args[1]));
            }
        } else if (args.length == 1 && args[0].equalsIgnoreCase("rimuovi")) {
            if (b == null || casse.remove(posizione(b)) == null) {
                invia(p, "guarda-blocco");
            } else {
                dati.yml().set("posizioni." + posizione(b), null);
                dati.yml().set("versi." + posizione(b), null);
                dati.salva();
                scritte();
                invia(p, "cassa-rimossa");
            }
        } else {
            invia(p, "uso-cassa");
        }
    }

    private void registra(Block b, String tipo, Float verso) {
        casse.put(posizione(b), tipo);
        dati.yml().set("posizioni." + posizione(b), tipo);
        dati.yml().set("versi." + posizione(b), verso == null ? null : (double) verso);
        dati.salva();
        TextDisplay vecchia = scritte.remove(posizione(b));
        if (vecchia != null) {
            vecchia.remove();
        }
        ItemDisplay modello = modelli.remove(posizione(b));
        if (modello != null) {
            modello.remove();
        }
        scritte();
    }

    private void chiavi(CommandSender sender, String[] args) {
        if (args.length >= 3 && args[0].equalsIgnoreCase("dai")) {
            String tipo = args[2];
            int quante = args.length > 3 ? Cifre.intero(args[3], 0) : 1;
            if (!tipi().contains(tipo) || quante < 1 || quante > 640) {
                invia(sender, "uso-chiave");
                return;
            }
            Player p = getServer().getPlayerExact(args[1]);
            if (p != null) {
                consegnaChiavi(p, tipo, quante);
            } else {
                org.bukkit.OfflinePlayer offline = getServer().getOfflinePlayerIfCached(args[1]);
                if (offline == null) {
                    invia(sender, "giocatore-non-trovato");
                    return;
                }
                String k = "attesa." + offline.getUniqueId() + "." + tipo;
                dati.yml().set(k, dati.yml().getInt(k) + quante);
                dati.salva();
            }
            invia(sender, "chiavi-date", val("giocatore", args[1]), val("quantita", quante), val("tipo", tipo));
        } else if (args.length >= 2 && args[0].equalsIgnoreCase("tutti")) {
            String tipo = args[1];
            int quante = args.length > 2 ? Cifre.intero(args[2], 0) : 1;
            if (!tipi().contains(tipo) || quante < 1 || quante > 64) {
                invia(sender, "uso-chiave");
                return;
            }
            getServer().getOnlinePlayers().forEach(p -> consegnaChiavi(p, tipo, quante));
        } else {
            invia(sender, "uso-chiave");
        }
    }

    private void consegnaChiavi(Player p, String tipo, int quante) {
        int rimaste = quante;
        while (rimaste > 0) {
            int blocco = Math.min(64, rimaste);
            Oggetti.dai(p, creaChiave(tipo, blocco));
            rimaste -= blocco;
        }
        invia(p, "chiavi-ricevute", val("quantita", quante), val("tipo", tipo));
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.5f);
    }

    private void elenco(Player p) {
        Gui gui = new Gui(3, testo("<gold><bold>Casse WestSMP"));
        for (int i = 0; i < 27; i++) {
            gui.metti(i, Gui.vuoto(this));
        }
        int slot = 10;
        for (String tipo : tipi()) {
            if (slot > 16) {
                break;
            }
            Material icona = Material.matchMaterial(getConfig().getString("casse." + tipo + ".icona", "CHEST"));
            ItemStack cassa = Oggetti.crea(this, icona == null ? Material.CHEST : icona, "<bold>" + nome(tipo),
                    "<yellow>▸ Clicca per vedere i premi");
            gui.metti(slot, vesti(cassa, modello("cassa", tipo)), clic -> anteprima(clic.giocatore(), tipo));
            slot += 2;
        }
        gui.apri(p);
    }

    private void anteprima(Player p, String tipo) {
        List<Premio> lista = premi(tipo);
        Gui gui = new Gui(6, testo("<bold>" + nome(tipo)));
        int totale = Premio.totale(lista);
        for (int i = 0; i < Math.min(45, lista.size()); i++) {
            Premio premio = lista.get(i);
            String kit = premio.kit();
            if (kit == null) {
                gui.metti(i, mostra(premio, totale));
            } else {
                gui.metti(i, mostra(premio, totale), clic -> clic.giocatore().performCommand("westkit:kit vedi " + kit));
            }
        }
        gui.metti(49, Oggetti.crea(this, Material.ARROW, "<yellow>◂ Tutte le casse"),
                clic -> elenco(clic.giocatore()));
        gui.apri(p);
    }

    /** Il premio è deciso subito; l'animazione serve solo a mostrarlo. */
    private final class Apertura {
        private static final int PASSI = 28;
        private final Player giocatore;
        private final String tipo;
        private final Premio vinto;
        private final List<Premio> nastro = new ArrayList<>();
        private final Gui gui;
        private int passo;
        private boolean consegnato;

        Apertura(Player giocatore, String tipo, List<Premio> lista) {
            this.giocatore = giocatore;
            this.tipo = tipo;
            ThreadLocalRandom caso = ThreadLocalRandom.current();
            int totale = Premio.totale(lista);
            this.vinto = Premio.estrai(lista, caso.nextInt(totale));
            for (int i = 0; i < PASSI + 9; i++) {
                nastro.add(lista.get(caso.nextInt(lista.size())));
            }
            nastro.set(PASSI + 4, vinto); // al centro quando il nastro si ferma
            this.gui = new Gui(3, testo("<bold>" + nome(tipo)));
        }

        void avvia() {
            for (int i = 0; i < 27; i++) {
                gui.metti(i, Gui.vuoto(WestCasse.this));
            }
            ItemStack freccia = Oggetti.crea(WestCasse.this, Material.HOPPER, "<yellow><bold>▼");
            gui.metti(4, freccia);
            gui.metti(22, Oggetti.crea(WestCasse.this, Material.LIME_STAINED_GLASS_PANE, "<yellow><bold>▲"));
            gira();
            gui.apri(giocatore);
        }

        private void gira() {
            if (consegnato) {
                return;
            }
            for (int i = 0; i < 9; i++) {
                gui.getInventory().setItem(9 + i, mostra(nastro.get(passo + i), 0));
            }
            giocatore.playSound(giocatore.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.7f, 1.4f);
            if (passo >= PASSI) {
                consegna();
                return;
            }
            passo++;
            long attesa = passo < 16 ? 2 : passo < 23 ? 4 : 7;
            getServer().getScheduler().runTaskLater(WestCasse.this, this::gira, attesa);
        }

        void consegna() {
            if (consegnato) {
                return;
            }
            consegnato = true;
            aperture.remove(giocatore.getUniqueId());
            if (vinto.oggetto()) {
                int rimasti = vinto.quantita();
                while (rimasti > 0) {
                    int blocco = Math.min(rimasti, vinto.icona().getMaxStackSize());
                    Oggetti.dai(giocatore, new ItemStack(vinto.icona(), blocco));
                    rimasti -= blocco;
                }
            }
            if (vinto.soldi() > 0) {
                Soldi.aggiungi(giocatore, vinto.soldi());
            }
            esegui(vinto.comandi(), giocatore.getName());
            giocatore.saveData();
            var premio = net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
                    .component("premio", testo(descrizione(vinto)));
            invia(giocatore, "vinto", premio);
            if (vinto.annuncia()) {
                annuncia("annuncio", val("giocatore", giocatore.getName()), val("tipo", tipo), premio);
            }
            giocatore.playSound(giocatore.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        }
    }

    private void apri(Player p, String tipo) {
        if (aperture.containsKey(p.getUniqueId())) {
            return;
        }
        List<Premio> lista = premi(tipo);
        ItemStack mano = p.getInventory().getItemInMainHand();
        if (lista.isEmpty() || !tipo.equals(tipoChiave(mano))) {
            return;
        }
        if (!Oggetti.haPosto(p)) {
            invia(p, "inventario-pieno");
            return;
        }
        mano.setAmount(mano.getAmount() - 1);
        Apertura apertura = new Apertura(p, tipo, lista);
        aperture.put(p.getUniqueId(), apertura);
        apertura.avvia();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void usa(PlayerInteractEvent event) {
        Block b = event.getClickedBlock();
        String tipo = b == null ? null : casse.get(posizione(b));
        if (tipo == null || event.getAction() == Action.PHYSICAL) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player p = event.getPlayer();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && tipo.equals(tipoChiave(event.getItem()))) {
            apri(p, tipo);
        } else {
            if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                invia(p, "serve-chiave", val("tipo", tipo));
            }
            anteprima(p, tipo);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void piazza(BlockPlaceEvent event) {
        if (tipoChiave(event.getItemInHand()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void crea(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (tipoChiave(item) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void rompe(BlockBreakEvent event) {
        if (casse.containsKey(posizione(event.getBlock()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void esplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> casse.containsKey(posizione(b)));
    }

    @EventHandler(ignoreCancelled = true)
    public void esplodeBlocco(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> casse.containsKey(posizione(b)));
    }

    @EventHandler(ignoreCancelled = true)
    public void spinge(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> casse.containsKey(posizione(b)))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void tira(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> casse.containsKey(posizione(b)))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        aggiornaChiavi(p);
        getServer().getScheduler().runTaskLater(this, () -> {
            ConfigurationSection s = dati.yml().getConfigurationSection("attesa." + p.getUniqueId());
            if (!p.isOnline() || s == null) {
                return;
            }
            Map<String, Integer> attesa = new HashMap<>();
            s.getKeys(false).forEach(tipo -> attesa.put(tipo, s.getInt(tipo)));
            dati.yml().set("attesa." + p.getUniqueId(), null);
            if (dati.salva()) {
                attesa.forEach((tipo, quante) -> consegnaChiavi(p, tipo, quante));
            }
        }, 40L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void esce(PlayerQuitEvent event) {
        Apertura a = aperture.get(event.getPlayer().getUniqueId());
        if (a != null) {
            a.consegna();
        }
    }
}
