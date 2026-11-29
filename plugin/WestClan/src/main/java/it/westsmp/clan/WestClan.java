package it.westsmp.clan;

import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Piazzati;
import it.westsmp.common.Soldi;
import it.westsmp.common.WestPlugin;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Clan: tag in chat e tab, chat privata, casa comune e fuoco amico. */
@SuppressWarnings("deprecation")
public final class WestClan extends WestPlugin implements Listener {

    private record Invito(String clan, long scade) {
    }

    private final Map<String, Clan> clan = new LinkedHashMap<>();
    private final Map<UUID, Invito> inviti = new HashMap<>();
    /** letto anche dal thread della chat */
    private final Map<UUID, String> tag = new ConcurrentHashMap<>();
    private Dati dati;
    private Guerre guerre;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "clan.yml"));
        carica();
        guerre = new Guerre(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Piazzati(this), this);
        comandoGiocatore("clan", this::comando, (s, a) -> {
            if (a.length == 1) {
                return List.of("crea", "invita", "accetta", "esci", "caccia", "promuovi", "degrada", "sciogli",
                        "sethome", "home", "fuocoamico", "info", "lista", "banca", "livello", "potenzia");
            }
            if (a.length == 2 && a[0].equalsIgnoreCase("banca")) {
                return List.of("deposita", "preleva");
            }
            return a.length == 2 ? null : List.of();
        });
        comandoGiocatore("cc", this::chat, (s, a) -> List.of());
        comando("westclan", new ComandoReload(this));
        comando("guerra", guerre::comando, guerre::suggerimenti);
        getServer().getScheduler().runTaskTimer(this, guerre::tic, 20L, 20L);
        getServer().getOnlinePlayers().forEach(this::segna);
    }

    @Override
    public void onDisable() {
        if (guerre != null) {
            guerre.spegni();
        }
        for (Player p : getServer().getOnlinePlayers()) {
            p.removeMetadata("westsmp_clan", this);
        }
    }

    @Override
    protected void ricarica() {
        guerre.programma();
    }

    private void carica() {
        ConfigurationSection s = dati.yml().getConfigurationSection("clan");
        if (s == null) {
            return;
        }
        for (String chiave : s.getKeys(false)) {
            ConfigurationSection v = s.getConfigurationSection(chiave);
            if (v == null) {
                continue;
            }
            Clan c = new Clan(v.getString("tag", chiave), UUID.fromString(v.getString("capo", "")));
            c.fuocoAmico = v.getBoolean("fuoco-amico", false);
            c.uccisioni = v.getInt("uccisioni");
            c.casa = v.getString("casa");
            c.livello = Math.max(1, v.getInt("livello", 1));
            c.banca = Math.max(0, v.getDouble("banca"));
            ConfigurationSection m = v.getConfigurationSection("membri");
            if (m != null) {
                for (String id : m.getKeys(false)) {
                    c.membri.put(UUID.fromString(id), new Clan.Membro(m.getString(id + ".nome", "?"),
                            m.getBoolean(id + ".ufficiale", false)));
                    tag.put(UUID.fromString(id), c.tag);
                }
            }
            clan.put(chiave, c);
        }
    }

    void salva(Clan c) {
        String base = "clan." + Clan.chiave(c.tag);
        dati.yml().set(base, null);
        if (clan.containsKey(Clan.chiave(c.tag))) {
            dati.yml().set(base + ".tag", c.tag);
            dati.yml().set(base + ".capo", c.capo.toString());
            dati.yml().set(base + ".fuoco-amico", c.fuocoAmico);
            dati.yml().set(base + ".uccisioni", c.uccisioni);
            dati.yml().set(base + ".casa", c.casa);
            dati.yml().set(base + ".livello", c.livello);
            dati.yml().set(base + ".banca", c.banca);
            c.membri.forEach((id, m) -> {
                dati.yml().set(base + ".membri." + id + ".nome", m.nome);
                dati.yml().set(base + ".membri." + id + ".ufficiale", m.ufficiale);
            });
        }
        dati.salva();
    }

    private Clan di(UUID id) {
        String t = tag.get(id);
        return t == null ? null : clan.get(Clan.chiave(t));
    }

    /** Il tag viene letto da WestBoard (tab e nome sopra la testa) tramite i metadata. */
    private void segna(Player p) {
        p.removeMetadata("westsmp_clan", this);
        String t = tag.get(p.getUniqueId());
        if (t != null) {
            p.setMetadata("westsmp_clan", new FixedMetadataValue(this, t));
        }
    }

    private void aggiorna(UUID id) {
        Player p = getServer().getPlayer(id);
        if (p != null) {
            segna(p);
        }
    }

    Clan clan(String chiave) {
        return clan.get(chiave);
    }

    /** La chiave del clan di un giocatore, o null. */
    String chiaveDi(UUID id) {
        String t = tag.get(id);
        return t == null ? null : Clan.chiave(t);
    }

    void aiClan(Clan c, String chiave, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... v) {
        for (UUID id : c.membri.keySet()) {
            Player p = getServer().getPlayer(id);
            if (p != null) {
                invia(p, chiave, v);
            }
        }
    }

    /** La chat del clan resta nell'SMP: chi è in lobby non la vede. */
    private void chatClan(Clan c, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... v) {
        for (UUID id : c.membri.keySet()) {
            Player p = getServer().getPlayer(id);
            if (p != null && !p.getWorld().hasMetadata("westsmp_hub")) {
                invia(p, "chat", v);
            }
        }
    }

    private void entraNel(Clan c, Player p) {
        c.membri.put(p.getUniqueId(), new Clan.Membro(p.getName(), false));
        tag.put(p.getUniqueId(), c.tag);
        segna(p);
        salva(c);
    }

    private void togli(Clan c, UUID id) {
        c.membri.remove(id);
        tag.remove(id);
        aggiorna(id);
        salva(c);
    }

    private UUID trova(Clan c, String nome) {
        return c.membri.entrySet().stream().filter(e -> e.getValue().nome.equalsIgnoreCase(nome))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "aiuto" : args[0].toLowerCase(Locale.ROOT);
        String argomento = args.length > 1 ? args[1] : null;
        Clan mio = di(p.getUniqueId());
        switch (azione) {
            case "crea" -> crea(p, mio, argomento);
            case "accetta" -> {
                Invito i = inviti.remove(p.getUniqueId());
                Clan c = i == null ? null : clan.get(i.clan());
                if (mio != null) {
                    invia(p, "gia-in-clan");
                } else if (c == null || i.scade() < System.currentTimeMillis()) {
                    invia(p, "nessun-invito");
                } else if (c.membri.size() >= posti(c)) {
                    invia(p, "clan-pieno");
                } else {
                    entraNel(c, p);
                    aiClan(c, "entrato", val("giocatore", p.getName()));
                }
            }
            case "info" -> {
                Clan c = argomento == null ? mio : clan.get(Clan.chiave(argomento));
                if (c == null) {
                    invia(p, argomento == null ? "non-in-clan" : "clan-inesistente");
                } else {
                    info(p, c);
                }
            }
            case "lista" -> {
                invia(p, "lista-titolo");
                int[] posto = {1};
                clan.values().stream()
                        .sorted(Comparator.comparingInt((Clan c) -> c.uccisioni).reversed())
                        .limit(10)
                        .forEach(c -> invia(p, "lista-riga", val("posto", posto[0]++), val("tag", c.tag),
                                val("membri", c.membri.size()), val("uccisioni", c.uccisioni)));
            }
            case "invita", "esci", "caccia", "promuovi", "degrada", "sciogli", "sethome", "home", "fuocoamico",
                    "livello", "potenzia" -> {
                if (mio == null) {
                    invia(p, "non-in-clan");
                } else {
                    gestisci(p, mio, azione, argomento);
                }
            }
            case "banca" -> {
                if (mio == null) {
                    invia(p, "non-in-clan");
                } else {
                    banca(p, mio, argomento, args.length > 2 ? args[2] : null);
                }
            }
            default -> {
                righe("aiuto").forEach(p::sendMessage);
                righe("aiuto-guerre").forEach(p::sendMessage);
            }
        }
    }

    private void crea(Player p, Clan mio, String nome) {
        int massimo = getConfig().getInt("lunghezza-tag", 5);
        if (mio != null) {
            invia(p, "gia-in-clan");
        } else if (nome == null || !Clan.tagValido(nome, massimo)) {
            invia(p, "tag-non-valido", val("massimo", massimo));
        } else if (clan.containsKey(Clan.chiave(nome))
                || getConfig().getStringList("tag-vietati").contains(Clan.chiave(nome))) {
            invia(p, "tag-occupato");
        } else {
            double costo = getConfig().getDouble("costo-creazione", 5000);
            if (costo > 0 && !Soldi.togli(p, costo)) {
                invia(p, "soldi-insufficienti", val("prezzo", Cifre.soldi(costo)));
                return;
            }
            Clan c = new Clan(nome, p.getUniqueId());
            clan.put(Clan.chiave(nome), c);
            entraNel(c, p);
            annuncia("creato", val("giocatore", p.getName()), val("tag", nome));
        }
    }

    private void info(Player p, Clan c) {
        List<String> nomi = new ArrayList<>();
        c.membri.forEach((id, m) -> nomi.add(
                (id.equals(c.capo) ? "★" : m.ufficiale ? "☆" : "") + m.nome));
        invia(p, "info", val("tag", c.tag), val("membri", String.join(", ", nomi)),
                val("numero", c.membri.size()), val("uccisioni", c.uccisioni));
        invia(p, "info-livello", val("livello", c.livello), val("posti", posti(c)));
    }

    private void gestisci(Player p, Clan c, String azione, String argomento) {
        UUID id = p.getUniqueId();
        boolean capo = c.capo.equals(id);
        switch (azione) {
            case "invita" -> {
                Player altro = argomento == null ? null : getServer().getPlayerExact(argomento);
                if (!c.comanda(id)) {
                    invia(p, "solo-ufficiali");
                } else if (altro == null) {
                    invia(p, "giocatore-non-trovato");
                } else if (di(altro.getUniqueId()) != null) {
                    invia(p, "ha-gia-clan");
                } else if (c.membri.size() >= posti(c)) {
                    invia(p, "clan-pieno");
                } else {
                    inviti.put(altro.getUniqueId(),
                            new Invito(Clan.chiave(c.tag), System.currentTimeMillis() + 120_000L));
                    invia(p, "invitato", val("giocatore", altro.getName()));
                    invia(altro, "invito", val("giocatore", p.getName()), val("tag", c.tag));
                }
            }
            case "esci" -> {
                if (capo) {
                    invia(p, "capo-non-esce");
                } else {
                    aiClan(c, "uscito", val("giocatore", p.getName()));
                    togli(c, id);
                }
            }
            case "caccia" -> {
                UUID bersaglio = argomento == null ? null : trova(c, argomento);
                if (!c.comanda(id)) {
                    invia(p, "solo-ufficiali");
                } else if (bersaglio == null) {
                    invia(p, "giocatore-non-trovato");
                } else if (bersaglio.equals(c.capo) || (!capo && c.membri.get(bersaglio).ufficiale)) {
                    invia(p, "non-puoi");
                } else {
                    aiClan(c, "cacciato", val("giocatore", c.membri.get(bersaglio).nome));
                    togli(c, bersaglio);
                }
            }
            case "promuovi", "degrada" -> {
                UUID bersaglio = argomento == null ? null : trova(c, argomento);
                if (!capo) {
                    invia(p, "solo-capo");
                } else if (bersaglio == null || bersaglio.equals(id)) {
                    invia(p, "giocatore-non-trovato");
                } else {
                    boolean su = azione.equals("promuovi");
                    c.membri.get(bersaglio).ufficiale = su;
                    salva(c);
                    aiClan(c, su ? "promosso" : "degradato", val("giocatore", c.membri.get(bersaglio).nome));
                }
            }
            case "sciogli" -> {
                if (!capo) {
                    invia(p, "solo-capo");
                } else if (argomento == null || !argomento.equalsIgnoreCase("si")) {
                    invia(p, "conferma-sciogli");
                } else if (c.banca > 0 && !Soldi.aggiungi(getServer().getOfflinePlayer(c.capo), c.banca)) {
                    // senza economia i soldi andrebbero persi
                    invia(p, "banca-non-disponibile");
                } else {
                    c.banca = 0;
                    annuncia("sciolto", val("tag", c.tag));
                    clan.remove(Clan.chiave(c.tag));
                    guerre.dimentica(Clan.chiave(c.tag));
                    for (UUID membro : new ArrayList<>(c.membri.keySet())) {
                        tag.remove(membro);
                        aggiorna(membro);
                    }
                    salva(c);
                }
            }
            case "sethome" -> {
                if (!c.comanda(id)) {
                    invia(p, "solo-ufficiali");
                } else {
                    Location l = p.getLocation();
                    c.casa = String.join(";", l.getWorld().getName(), String.valueOf(l.getX()),
                            String.valueOf(l.getY()), String.valueOf(l.getZ()), String.valueOf(l.getYaw()),
                            String.valueOf(l.getPitch()));
                    salva(c);
                    aiClan(c, "casa-impostata", val("giocatore", p.getName()));
                }
            }
            case "home" -> {
                Location casa = leggi(c.casa);
                if (casa == null) {
                    invia(p, "nessuna-casa");
                } else {
                    p.teleportAsync(casa).thenAccept(riuscito -> {
                        if (riuscito) {
                            invia(p, "a-casa");
                        }
                    });
                }
            }
            case "fuocoamico" -> {
                if (!c.comanda(id)) {
                    invia(p, "solo-ufficiali");
                } else {
                    c.fuocoAmico = !c.fuocoAmico;
                    salva(c);
                    aiClan(c, c.fuocoAmico ? "fuoco-acceso" : "fuoco-spento");
                }
            }
            case "livello" -> livello(p, c);
            case "potenzia" -> potenzia(p, c, argomento);
            default -> {
            }
        }
    }

    // ---------------- banca e livelli ----------------

    /** Il costo di ogni livello: il primo è quello di partenza. */
    private List<Double> costi() {
        List<Double> costi = new ArrayList<>();
        if (getConfig().isSet("livelli.costi")) {
            for (Object o : getConfig().getList("livelli.costi", List.of())) {
                if (o instanceof Number n) {
                    costi.add(n.doubleValue());
                }
            }
        }
        return costi.isEmpty() ? List.of(0.0, 25000.0, 75000.0, 200000.0, 500000.0) : costi;
    }

    private int posti(Clan c) {
        return Livelli.membriMassimi(getConfig().getInt("membri-massimi", 10), c.livello,
                getConfig().getInt("livelli.membri-in-piu", 2));
    }

    private int percentoEsperienza(int livello) {
        return Livelli.bonus(livello, getConfig().getInt("livelli.esperienza-percento", 5));
    }

    private int percentoMinerali(int livello) {
        return Livelli.bonus(livello, getConfig().getInt("livelli.minerali-percento", 3));
    }

    private void banca(Player p, Clan c, String azione, String quanto) {
        boolean deposita = azione != null && azione.equalsIgnoreCase("deposita");
        boolean preleva = azione != null && azione.equalsIgnoreCase("preleva");
        if (!deposita && !preleva) {
            invia(p, "banca-saldo", val("saldo", Cifre.soldi(c.banca)));
            return;
        }
        if (preleva && !c.comanda(p.getUniqueId())) {
            invia(p, "solo-ufficiali");
            return;
        }
        double disponibile = deposita ? Soldi.saldo(p) : c.banca;
        double cifra = quanto != null && quanto.equalsIgnoreCase("tutto")
                ? Math.floor(disponibile * 100) / 100 : Cifre.leggi(quanto);
        if (cifra <= 0) {
            invia(p, "banca-uso");
        } else if (deposita) {
            if (!Soldi.togli(p, cifra)) {
                invia(p, "soldi-insufficienti", val("prezzo", Cifre.soldi(cifra)));
                return;
            }
            c.banca += cifra;
            salva(c);
            aiClan(c, "banca-deposito", val("giocatore", p.getName()), val("cifra", Cifre.soldi(cifra)),
                    val("saldo", Cifre.soldi(c.banca)));
        } else if (cifra > c.banca) {
            invia(p, "banca-insufficiente", val("saldo", Cifre.soldi(c.banca)));
        } else if (!Soldi.aggiungi(p, cifra)) {
            invia(p, "banca-non-disponibile");
        } else {
            c.banca = Math.max(0, c.banca - cifra);
            salva(c);
            aiClan(c, "banca-prelievo", val("giocatore", p.getName()), val("cifra", Cifre.soldi(cifra)),
                    val("saldo", Cifre.soldi(c.banca)));
        }
    }

    private void livello(Player p, Clan c) {
        double costo = Livelli.costoProssimo(costi(), c.livello);
        invia(p, "livello-info", val("tag", c.tag), val("livello", c.livello), val("massimo",
                Livelli.massimo(costi())), val("saldo", Cifre.soldi(c.banca)));
        invia(p, "livello-vantaggi", val("xp", percentoEsperienza(c.livello)),
                val("minerali", percentoMinerali(c.livello)), val("posti", posti(c)),
                val("guerra", Livelli.bonus(c.livello, getConfig().getInt("livelli.premio-guerra-percento", 10))));
        if (costo < 0) {
            invia(p, "livello-massimo");
        } else {
            invia(p, "livello-prossimo", val("livello", c.livello + 1), val("costo", Cifre.soldi(costo)));
        }
    }

    private void potenzia(Player p, Clan c, String conferma) {
        double costo = Livelli.costoProssimo(costi(), c.livello);
        if (!c.comanda(p.getUniqueId())) {
            invia(p, "solo-ufficiali");
        } else if (costo < 0) {
            invia(p, "livello-massimo");
        } else if (c.banca < costo) {
            invia(p, "banca-insufficiente", val("saldo", Cifre.soldi(c.banca)));
            invia(p, "livello-prossimo", val("livello", c.livello + 1), val("costo", Cifre.soldi(costo)));
        } else if (conferma == null || !conferma.equalsIgnoreCase("si")) {
            invia(p, "livello-conferma", val("livello", c.livello + 1), val("costo", Cifre.soldi(costo)));
        } else {
            c.banca -= costo;
            c.livello++;
            salva(c);
            annuncia("livello-salito", val("tag", c.tag), val("livello", c.livello));
        }
    }

    /** Esperienza in più dai globi (non da quella persa dai giocatori). */
    @EventHandler
    public void esperienza(PlayerExpChangeEvent event) {
        Clan c = di(event.getPlayer().getUniqueId());
        if (c == null || c.livello < 2 || event.getAmount() <= 0
                || !(event.getSource() instanceof ExperienceOrb globo)
                || globo.getSpawnReason() == ExperienceOrb.SpawnReason.PLAYER_DEATH) {
            return;
        }
        event.setAmount(event.getAmount() + Livelli.esperienzaInPiu(event.getAmount(),
                percentoEsperienza(c.livello), ThreadLocalRandom.current().nextInt(100)));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void minerale(BlockBreakEvent event) {
        Block b = event.getBlock();
        String tipo = b.getType().name();
        if (!tipo.endsWith("_ORE") && !tipo.equals("ANCIENT_DEBRIS")) {
            return;
        }
        Player p = event.getPlayer();
        Clan c = di(p.getUniqueId());
        ItemStack mano = p.getInventory().getItemInMainHand();
        // i detriti antichi cadono sempre come blocco: solo quelli trovati nel mondo
        if (c == null || p.getGameMode() != GameMode.SURVIVAL || mano.containsEnchantment(Enchantment.SILK_TOUCH)
                || Piazzati.piazzato(b)
                || ThreadLocalRandom.current().nextInt(100) >= percentoMinerali(c.livello)) {
            return;
        }
        b.getDrops(mano).forEach(d -> b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.3, 0.5), d));
    }

    private Location leggi(String testo) {
        if (testo == null) {
            return null;
        }
        String[] v = testo.split(";");
        World mondo = v.length == 6 ? getServer().getWorld(v[0]) : null;
        if (mondo == null) {
            return null;
        }
        Location l = new Location(mondo, Double.parseDouble(v[1]), Double.parseDouble(v[2]),
                Double.parseDouble(v[3]));
        l.setYaw(Float.parseFloat(v[4]));
        l.setPitch(Float.parseFloat(v[5]));
        return l;
    }

    private void chat(Player p, String[] args) {
        Clan c = di(p.getUniqueId());
        if (c == null) {
            invia(p, "non-in-clan");
        } else if (args.length == 0) {
            invia(p, "uso-chat");
        } else if (!p.hasMetadata("westsmp_muto") && !p.getWorld().hasMetadata("westsmp_hub")) {
            String testo = String.join(" ", args);
            chatClan(c, val("giocatore", p.getName()), val("testo",
                    getConfig().getBoolean("piccole-maiuscole", true)
                            ? it.westsmp.common.Font.piccolo(testo) : testo));
            getLogger().info("[" + c.tag + "] " + p.getName() + ": " + testo);
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        Clan c = di(p.getUniqueId());
        if (c != null && !c.membri.get(p.getUniqueId()).nome.equals(p.getName())) {
            c.membri.get(p.getUniqueId()).nome = p.getName();
            salva(c);
        }
        segna(p);
    }

    /** Aggiunge il tag davanti al formato preparato da LPC. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void formato(AsyncPlayerChatEvent event) {
        String t = tag.get(event.getPlayer().getUniqueId());
        if (t != null && getConfig().getBoolean("tag-in-chat", true)) {
            event.setFormat("§8[§e" + t + "§8] §r" + event.getFormat());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void colpo(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player vittima)) {
            return;
        }
        Player aggressore = null;
        if (event.getDamager() instanceof Player diretto) {
            aggressore = diretto;
        } else if (event.getDamager() instanceof Projectile proiettile
                && proiettile.getShooter() instanceof Player tiratore) {
            aggressore = tiratore;
        }
        // in duello si combatte anche fra compagni di clan
        if (aggressore == null || aggressore.equals(vittima)
                || vittima.hasMetadata("westsmp_duello") && aggressore.hasMetadata("westsmp_duello")) {
            return;
        }
        Clan c = di(vittima.getUniqueId());
        if (c != null && !c.fuocoAmico && c.membri.containsKey(aggressore.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void morte(PlayerDeathEvent event) {
        Player assassino = event.getEntity().getKiller();
        if (assassino == null) {
            return;
        }
        Clan c = di(assassino.getUniqueId());
        if (c != null && !c.membri.containsKey(event.getEntity().getUniqueId())) {
            c.uccisioni++;
            salva(c);
        }
    }
}
