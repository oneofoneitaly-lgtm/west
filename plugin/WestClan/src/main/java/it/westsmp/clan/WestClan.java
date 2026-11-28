package it.westsmp.clan;

import it.westsmp.common.Cifre;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Soldi;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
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

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "clan.yml"));
        carica();
        getServer().getPluginManager().registerEvents(this, this);
        comandoGiocatore("clan", this::comando, (s, a) -> {
            if (a.length == 1) {
                return List.of("crea", "invita", "accetta", "esci", "caccia", "promuovi", "degrada", "sciogli",
                        "sethome", "home", "fuocoamico", "info", "lista");
            }
            return a.length == 2 ? null : List.of();
        });
        comandoGiocatore("cc", this::chat, (s, a) -> List.of());
        comando("westclan", new ComandoReload(this));
        getServer().getOnlinePlayers().forEach(this::segna);
    }

    @Override
    public void onDisable() {
        for (Player p : getServer().getOnlinePlayers()) {
            p.removeMetadata("westsmp_clan", this);
        }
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

    private void salva(Clan c) {
        String base = "clan." + Clan.chiave(c.tag);
        dati.yml().set(base, null);
        if (clan.containsKey(Clan.chiave(c.tag))) {
            dati.yml().set(base + ".tag", c.tag);
            dati.yml().set(base + ".capo", c.capo.toString());
            dati.yml().set(base + ".fuoco-amico", c.fuocoAmico);
            dati.yml().set(base + ".uccisioni", c.uccisioni);
            dati.yml().set(base + ".casa", c.casa);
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

    private void aiClan(Clan c, String chiave, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... v) {
        for (UUID id : c.membri.keySet()) {
            Player p = getServer().getPlayer(id);
            if (p != null) {
                invia(p, chiave, v);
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
                } else if (c.membri.size() >= getConfig().getInt("membri-massimi", 10)) {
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
            case "invita", "esci", "caccia", "promuovi", "degrada", "sciogli", "sethome", "home", "fuocoamico" -> {
                if (mio == null) {
                    invia(p, "non-in-clan");
                } else {
                    gestisci(p, mio, azione, argomento);
                }
            }
            default -> righe("aiuto").forEach(p::sendMessage);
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
                } else if (c.membri.size() >= getConfig().getInt("membri-massimi", 10)) {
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
                } else {
                    annuncia("sciolto", val("tag", c.tag));
                    clan.remove(Clan.chiave(c.tag));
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
            default -> {
            }
        }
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
        } else if (!p.hasMetadata("westsmp_muto")) {
            String testo = String.join(" ", args);
            aiClan(c, "chat", val("giocatore", p.getName()), val("testo",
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
