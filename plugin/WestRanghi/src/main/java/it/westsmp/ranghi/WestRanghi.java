package it.westsmp.ranghi;

import it.westsmp.common.Font;
import it.westsmp.common.Gui;
import it.westsmp.common.WestPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public final class WestRanghi extends WestPlugin implements Listener, TabExecutor {

    /** Link e impronta della pack verificata; null finché non è stata scaricata. */
    private record Pack(String url, byte[] impronta) {
    }

    private Pack pack;
    private boolean setupInCorso;
    private int richiestaPack;
    private Vip vip;

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(this, this);
        comando("westsetup", this);
        comando("rango", this);
        comando("westranghi", this);
        vip = new Vip(this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("vip", (p, a) -> vip.apri(p), (s, a) -> List.of());
        comando("westvip", vip::comando, (s, a) -> a.length == 1 ? List.of("cartellone")
                : a.length == 2 ? List.of("crea", "rimuovi") : List.of());
        getServer().getScheduler().runTaskTimer(this, vip::cura, 60L, 100L);
        controllaPack(getServer().getConsoleSender());
    }

    @Override
    public void onDisable() {
        if (vip != null) {
            vip.spegni();
        }
        Gui.chiudiTutti();
    }

    @Override
    protected void ricarica() {
        // il cartellone si ridisegna con i testi nuovi
        vip.spegni();
        vip.cura();
    }

    // ---------------- resource pack ----------------

    /** Scarica la pack in background per verificarla e calcolarne l'impronta SHA-1. */
    private void controllaPack(CommandSender chi) {
        pack = null;
        int numero = ++richiestaPack;
        String url = getConfig().getString("resource-pack.url", "");
        if (!getConfig().getBoolean("resource-pack.attiva", true) || url.isBlank()) {
            return;
        }
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            byte[] impronta = null;
            try {
                impronta = impronta(url);
            } catch (Exception e) {
                getLogger().warning("Resource pack non scaricabile da " + url + ": " + e.getMessage());
            }
            byte[] risultato = impronta;
            getServer().getScheduler().runTask(this, () -> {
                if (numero != richiestaPack) {
                    return;
                }
                if (risultato == null) {
                    invia(chi, "pack-errore");
                    return;
                }
                pack = new Pack(url, risultato);
                invia(chi, "pack-pronta");
                getServer().getOnlinePlayers().forEach(this::mandaPack);
            });
        });
    }

    private byte[] impronta(String url) throws Exception {
        HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .build();
        HttpRequest richiesta = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).build();
        HttpResponse<byte[]> risposta = http.send(richiesta, HttpResponse.BodyHandlers.ofByteArray());
        byte[] dati = risposta.body();
        if (risposta.statusCode() != 200) {
            throw new IllegalStateException("errore HTTP " + risposta.statusCode());
        }
        if (dati.length < 4 || dati[0] != 'P' || dati[1] != 'K') {
            throw new IllegalStateException("il file scaricato non è uno zip");
        }
        return MessageDigest.getInstance("SHA-1").digest(dati);
    }

    private void mandaPack(Player p) {
        if (pack == null) {
            return;
        }
        String richiesta = getConfig().getString("resource-pack.richiesta", "");
        if (getConfig().getBoolean("piccole-maiuscole", true)) {
            richiesta = Font.piccolo(richiesta);
        }
        p.setResourcePack(pack.url(), pack.impronta(), richiesta,
                getConfig().getBoolean("resource-pack.obbligatoria", true));
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        mandaPack(event.getPlayer());
    }

    // ---------------- ranghi ----------------

    private List<Rango> ranghi() {
        List<Rango> lista = new ArrayList<>();
        ConfigurationSection sezione = getConfig().getConfigurationSection("ranghi");
        if (sezione == null) {
            return lista;
        }
        for (String gruppo : sezione.getKeys(false)) {
            ConfigurationSection r = sezione.getConfigurationSection(gruppo);
            if (r == null || !gruppo.matches("[a-z0-9_\\-]+")) {
                getLogger().warning("Rango non valido nel config: " + gruppo);
                continue;
            }
            lista.add(new Rango(gruppo, r.getInt("peso", 1), r.getString("simbolo", ""),
                    r.getStringList("eredita"), r.getStringList("permessi")));
        }
        return lista;
    }

    private boolean senzaLuckPerms(CommandSender sender) {
        if (getServer().getPluginManager().getPlugin("LuckPerms") != null) {
            return false;
        }
        invia(sender, "setup-senza-luckperms");
        return true;
    }

    private void setup(CommandSender sender) {
        if (senzaLuckPerms(sender)) {
            return;
        }
        if (setupInCorso) {
            invia(sender, "setup-in-corso");
            return;
        }
        List<String> comandi = Rango.comandi(ranghi());
        comandi.addAll(getConfig().getStringList("comandi-extra"));
        setupInCorso = true;
        invia(sender, "setup-inizio");
        Iterator<String> prossimi = comandi.iterator();
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!prossimi.hasNext()) {
                    setupInCorso = false;
                    invia(sender, "setup-fine");
                    cancel();
                    return;
                }
                getServer().dispatchCommand(getServer().getConsoleSender(), prossimi.next());
            }
        }.runTaskTimer(this, 1L, 5L);
    }

    private void assegna(CommandSender sender, String[] args) {
        if (args.length != 2) {
            invia(sender, "uso-rango");
            return;
        }
        if (senzaLuckPerms(sender)) {
            return;
        }
        if (!args[0].matches("\\.?[A-Za-z0-9_]{1,16}")) {
            invia(sender, "nome-non-valido");
            return;
        }
        String scelto = args[1].toLowerCase(Locale.ROOT);
        if (scelto.equals("membro")) {
            scelto = "default";
        }
        List<String> nomi = ranghi().stream().map(Rango::gruppo).toList();
        if (!nomi.contains(scelto)) {
            invia(sender, "rango-inesistente", val("elenco", String.join(", ", nomi)));
            return;
        }
        getServer().dispatchCommand(getServer().getConsoleSender(),
                "lp user " + args[0] + " parent set " + scelto);
        invia(sender, "rango-assegnato", val("giocatore", args[0]), val("rango", scelto));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "westsetup" -> setup(sender);
            case "rango" -> assegna(sender, args);
            default -> {
                ricaricaTutto();
                controllaPack(sender);
                sender.sendMessage(testo("<prefisso><green>Configurazione ricaricata!"));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("rango")) {
            return List.of();
        }
        if (args.length == 1) {
            return getServer().getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2) {
            return ranghi().stream().map(Rango::gruppo)
                    .filter(n -> n.startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
