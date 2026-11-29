package it.westsmp.clan;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Orari;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Guerre a orario per i territori: vince chi tiene la zona più a lungo. */
final class Guerre {

    private static final class Zona {
        final String nome;
        String mondo;
        double x;
        double y;
        double z;
        int raggio;
        /** chiave del clan che la possiede, o null */
        String padrone;

        Zona(String nome) {
            this.nome = nome;
        }

        boolean dentro(Location l) {
            if (l.getWorld() == null || !l.getWorld().getName().equals(mondo) || Math.abs(l.getY() - y) > 40) {
                return false;
            }
            double dx = l.getX() - x;
            double dz = l.getZ() - z;
            return dx * dx + dz * dz <= (double) raggio * raggio;
        }
    }

    private final WestClan plugin;
    private final Dati dati;
    private final Map<String, Zona> zone = new LinkedHashMap<>();
    /** presente solo mentre c'è una guerra */
    private Map<String, Contesa> contese;
    private BossBar barra;
    private long fine;
    private long durata;
    private long ultimaRendita;
    private LocalDateTime prossima;

    Guerre(WestClan plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "guerre.yml"));
        ConfigurationSection s = dati.yml().getConfigurationSection("zone");
        if (s != null) {
            for (String nome : s.getKeys(false)) {
                Zona z = new Zona(nome);
                z.mondo = s.getString(nome + ".mondo", "world");
                z.x = s.getDouble(nome + ".x");
                z.y = s.getDouble(nome + ".y");
                z.z = s.getDouble(nome + ".z");
                z.raggio = s.getInt(nome + ".raggio", 20);
                z.padrone = s.getString(nome + ".padrone");
                zone.put(nome.toLowerCase(Locale.ROOT), z);
            }
        }
        // la rendita si conta dall'ultima pagata, anche attraverso i riavvii
        ultimaRendita = dati.yml().getLong("ultima-rendita", System.currentTimeMillis());
        programma();
    }

    private void salva() {
        dati.yml().set("zone", null);
        for (Zona z : zone.values()) {
            String base = "zone." + z.nome + ".";
            dati.yml().set(base + "mondo", z.mondo);
            dati.yml().set(base + "x", z.x);
            dati.yml().set(base + "y", z.y);
            dati.yml().set(base + "z", z.z);
            dati.yml().set(base + "raggio", z.raggio);
            dati.yml().set(base + "padrone", z.padrone);
        }
        dati.yml().set("ultima-rendita", ultimaRendita);
        dati.salva();
    }

    private LocalDateTime adesso() {
        return LocalDateTime.now(Orari.fuso(plugin.getConfig().getString("guerra.fuso", "Europe/Rome")));
    }

    void programma() {
        List<String> orari = plugin.getConfig().isSet("guerra.orari")
                ? plugin.getConfig().getStringList("guerra.orari") : List.of("21:00");
        prossima = plugin.getConfig().getBoolean("guerra.attive", true) ? Orari.prossimo(adesso(), orari) : null;
    }

    void dimentica(String chiaveClan) {
        boolean cambiato = false;
        for (Zona z : zone.values()) {
            if (chiaveClan.equals(z.padrone)) {
                z.padrone = null;
                cambiato = true;
            }
        }
        if (contese != null) {
            contese.values().forEach(c -> c.togli(chiaveClan));
        }
        if (cambiato) {
            salva();
        }
    }

    private String nomeClan(String chiave) {
        Clan c = chiave == null ? null : plugin.clan(chiave);
        return c == null ? "-" : c.tag;
    }

    // ---------------- comandi ----------------

    void comando(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "info" : args[0].toLowerCase(Locale.ROOT);
        if (azione.equals("info")) {
            info(sender);
        } else if (!sender.hasPermission("westclan.admin")) {
            plugin.invia(sender, "guerra-solo-staff");
        } else if (azione.equals("avvia")) {
            int minuti = args.length > 1 ? Cifre.intero(args[1], 0) : plugin.getConfig().getInt("guerra.durata-minuti",
                    15);
            if (contese != null) {
                plugin.invia(sender, "guerra-gia");
            } else if (zone.isEmpty()) {
                plugin.invia(sender, "guerra-senza-zone");
            } else {
                avvia(Math.max(1, Math.min(180, minuti)));
            }
        } else if (azione.equals("ferma")) {
            if (contese == null) {
                plugin.invia(sender, "guerra-nessuna");
            } else {
                chiudi();
                plugin.annuncia("guerra-fermata");
            }
        } else if (azione.equals("zona") && args.length >= 3 && args[1].equalsIgnoreCase("crea")
                && sender instanceof Player p) {
            String nome = args[2];
            if (!nome.matches("[A-Za-z0-9_-]{2,20}")) {
                plugin.invia(sender, "guerra-uso");
                return;
            }
            Zona vecchia = zone.get(nome.toLowerCase(Locale.ROOT));
            Zona z = new Zona(vecchia == null ? nome : vecchia.nome);
            Location l = p.getLocation();
            z.mondo = l.getWorld().getName();
            z.x = l.getX();
            z.y = l.getY();
            z.z = l.getZ();
            z.raggio = Math.max(3, Math.min(200, args.length > 3 ? Cifre.intero(args[3], 20) : 20));
            z.padrone = vecchia == null ? null : vecchia.padrone;
            zone.put(z.nome.toLowerCase(Locale.ROOT), z);
            salva();
            plugin.invia(sender, "zona-creata", WestClan.val("zona", z.nome), WestClan.val("raggio", z.raggio));
        } else if (azione.equals("zona") && args.length == 3 && args[1].equalsIgnoreCase("rimuovi")) {
            Zona z = zone.remove(args[2].toLowerCase(Locale.ROOT));
            if (z == null) {
                plugin.invia(sender, "zona-inesistente");
            } else {
                if (contese != null) {
                    contese.remove(z.nome);
                }
                salva();
                plugin.invia(sender, "zona-rimossa", WestClan.val("zona", z.nome));
            }
        } else {
            plugin.invia(sender, "guerra-uso");
        }
    }

    List<String> suggerimenti(CommandSender sender, String[] a) {
        if (!sender.hasPermission("westclan.admin")) {
            return a.length == 1 ? List.of("info") : List.of();
        }
        if (a.length == 1) {
            return List.of("info", "zona", "avvia", "ferma");
        }
        if (a.length == 2 && a[0].equalsIgnoreCase("zona")) {
            return List.of("crea", "rimuovi");
        }
        return a.length == 3 && a[1].equalsIgnoreCase("rimuovi")
                ? zone.values().stream().map(z -> z.nome).toList() : List.of();
    }

    private void info(CommandSender sender) {
        plugin.invia(sender, "guerra-titolo");
        if (zone.isEmpty()) {
            plugin.invia(sender, "guerra-senza-zone");
            return;
        }
        for (Zona z : zone.values()) {
            plugin.invia(sender, "guerra-riga", WestClan.val("zona", z.nome), WestClan.val("tag", nomeClan(z.padrone)),
                    WestClan.val("x", (int) Math.floor(z.x)), WestClan.val("z", (int) Math.floor(z.z)),
                    WestClan.val("mondo", z.mondo));
        }
        if (contese != null) {
            plugin.invia(sender, "guerra-in-corso", WestClan.val("tempo",
                    Cifre.durata(fine - System.currentTimeMillis())));
        } else if (prossima != null) {
            plugin.invia(sender, "guerra-prossima", WestClan.val("quando",
                    prossima.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))));
        }
    }

    // ---------------- la guerra ----------------

    private void avvia(int minuti) {
        contese = new HashMap<>();
        zone.values().forEach(z -> contese.put(z.nome, new Contesa()));
        durata = minuti * 60_000L;
        fine = System.currentTimeMillis() + durata;
        barra = BossBar.bossBar(plugin.messaggio("guerra-barra", WestClan.val("tempo", Cifre.durata(durata))), 1f,
                BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        plugin.annuncia("guerra-inizio", WestClan.val("minuti", minuti), WestClan.val("zone",
                String.join(", ", zone.values().stream().map(z -> z.nome).toList())));
        plugin.getServer().getOnlinePlayers().forEach(p -> p.playSound(p.getLocation(),
                Sound.EVENT_RAID_HORN, 60f, 1f));
    }

    private static boolean combatte(Player p) {
        return !p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)
                && !p.hasMetadata("westsmp_vanish") && !p.hasMetadata("westsmp_staff")
                && !p.hasMetadata("westsmp_arena") && !p.isFlying() && !p.isInvulnerable();
    }

    /** Una volta al secondo. */
    void tic() {
        rendita();
        if (contese == null) {
            if (prossima != null && !adesso().isBefore(prossima)) {
                if (!zone.isEmpty()) {
                    avvia(Math.max(1, plugin.getConfig().getInt("guerra.durata-minuti", 15)));
                }
                programma();
            }
            return;
        }
        long resta = fine - System.currentTimeMillis();
        if (resta <= 0) {
            concludi();
            return;
        }
        barra.progress((float) Math.max(0, Math.min(1, (double) resta / durata)));
        barra.name(plugin.messaggio("guerra-barra", WestClan.val("tempo", Cifre.durata(resta))));
        plugin.getServer().getOnlinePlayers().forEach(p -> p.showBossBar(barra));
        for (Zona z : zone.values()) {
            Contesa contesa = contese.computeIfAbsent(z.nome, n -> new Contesa());
            Set<String> presenti = new HashSet<>();
            List<Player> dentro = new ArrayList<>();
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                if (combatte(p) && z.dentro(p.getLocation())) {
                    dentro.add(p);
                    String c = plugin.chiaveDi(p.getUniqueId());
                    if (c != null) {
                        presenti.add(c);
                    }
                }
            }
            String avanza = contesa.tic(presenti);
            for (Player p : dentro) {
                String mio = plugin.chiaveDi(p.getUniqueId());
                String chiave = mio == null ? "guerra-senza-clan" : avanza == null ? "guerra-contesa"
                        : "guerra-conquista";
                p.sendActionBar(plugin.messaggio(chiave, WestClan.val("zona", z.nome),
                        WestClan.val("secondi", mio == null ? 0 : contesa.secondi(mio)),
                        WestClan.val("primo", nomeClan(contesa.primo()))));
            }
        }
    }

    private void concludi() {
        int minimo = plugin.getConfig().getInt("guerra.minimo-secondi", 60);
        double premio = Math.max(0, plugin.getConfig().getDouble("guerra.premio", 20000));
        int extra = plugin.getConfig().getInt("livelli.premio-guerra-percento", 10);
        Map<String, Contesa> finite = contese;
        chiudi();
        plugin.annuncia("guerra-fine");
        for (Zona z : zone.values()) {
            Contesa contesa = finite.get(z.nome);
            String vince = contesa == null ? null : contesa.vincitore(minimo, z.padrone);
            Clan c = vince == null ? null : plugin.clan(vince);
            if (c == null) {
                plugin.annuncia("guerra-zona-invariata", WestClan.val("zona", z.nome),
                        WestClan.val("tag", nomeClan(z.padrone)));
                continue;
            }
            z.padrone = vince;
            double suo = Math.floor(premio * (100 + Livelli.bonus(c.livello, extra)) / 100);
            c.banca += suo;
            plugin.salva(c);
            plugin.annuncia("guerra-zona-vinta", WestClan.val("zona", z.nome), WestClan.val("tag", c.tag),
                    WestClan.val("premio", Cifre.soldi(suo)));
        }
        salva();
    }

    private void chiudi() {
        contese = null;
        if (barra != null) {
            plugin.getServer().getOnlinePlayers().forEach(p -> p.hideBossBar(barra));
            barra = null;
        }
    }

    /** Chi possiede un territorio riceve soldi ogni ora, se almeno un membro è collegato. */
    private void rendita() {
        long adesso = System.currentTimeMillis();
        if (adesso - ultimaRendita < 3_600_000L) {
            return;
        }
        ultimaRendita = adesso;
        double cifra = Math.max(0, plugin.getConfig().getDouble("guerra.rendita-oraria", 1000));
        for (Zona z : zone.values()) {
            Clan c = z.padrone == null ? null : plugin.clan(z.padrone);
            if (c != null && cifra > 0 && c.membri.keySet().stream()
                    .anyMatch(id -> plugin.getServer().getPlayer(id) != null)) {
                c.banca += cifra;
                plugin.salva(c);
                plugin.aiClan(c, "guerra-rendita", WestClan.val("zona", z.nome),
                        WestClan.val("cifra", Cifre.soldi(cifra)));
            }
        }
        salva();
    }

    void spegni() {
        chiudi();
    }
}
