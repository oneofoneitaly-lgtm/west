package it.westsmp.eventi;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Font;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Sondaggi creati dallo staff, con le risposte da cliccare in chat. */
final class Sondaggi implements Listener {

    private final WestEventi plugin;
    private final Dati dati;

    Sondaggi(WestEventi plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "sondaggio.yml"));
    }

    private boolean aperto() {
        return dati.yml().getBoolean("aperto");
    }

    private List<String> opzioni() {
        return dati.yml().getStringList("opzioni");
    }

    private String testo(String s) {
        return plugin.getConfig().getBoolean("piccole-maiuscole", true) ? Font.piccolo(s) : s;
    }

    /**
     * Divide "Domanda | a | b" in domanda e risposte; null se mancano la domanda
     * o almeno due risposte, o se sono più di sei.
     */
    static List<String> leggi(String testo) {
        List<String> parti = new ArrayList<>(Arrays.stream(testo.split("\\|")).map(String::trim)
                .filter(s -> !s.isEmpty()).toList());
        return parti.size() >= 3 && parti.size() <= 7 ? parti : null;
    }

    /** Quanti voti ha preso ogni risposta. */
    static int[] conteggio(Iterable<Integer> voti, int opzioni) {
        int[] n = new int[opzioni];
        for (int v : voti) {
            if (v >= 1 && v <= opzioni) {
                n[v - 1]++;
            }
        }
        return n;
    }

    private int[] conteggio() {
        List<Integer> voti = new ArrayList<>();
        var s = dati.yml().getConfigurationSection("voti");
        if (s != null) {
            s.getKeys(false).forEach(k -> voti.add(s.getInt(k)));
        }
        return conteggio(voti, opzioni().size());
    }

    void comando(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        boolean staff = sender.hasPermission("westeventi.admin");
        switch (azione) {
            case "crea" -> {
                if (!staff) {
                    plugin.invia(sender, "sondaggio-solo-staff");
                    return;
                }
                int da = 1;
                int minuti = plugin.getConfig().getInt("sondaggi.durata-minuti", 10);
                // /sondaggio crea 30 Domanda | a | b
                if (args.length > 1 && args[1].matches("\\d{1,4}")) {
                    minuti = Integer.parseInt(args[1]);
                    da = 2;
                }
                List<String> parti = args.length > da
                        ? leggi(String.join(" ", Arrays.copyOfRange(args, da, args.length))) : null;
                if (parti == null) {
                    plugin.invia(sender, "sondaggio-uso-crea");
                } else if (aperto()) {
                    plugin.invia(sender, "sondaggio-gia");
                } else {
                    crea(parti, Math.max(1, Math.min(1440, minuti)));
                }
            }
            case "chiudi" -> {
                if (!staff) {
                    plugin.invia(sender, "sondaggio-solo-staff");
                } else if (!aperto()) {
                    plugin.invia(sender, "sondaggio-nessuno");
                } else {
                    chiudi();
                }
            }
            case "vota" -> {
                if (sender instanceof Player p) {
                    vota(p, args.length > 1 ? Cifre.intero(args[1], 0) : 0);
                }
            }
            case "" -> {
                if (dati.yml().getString("domanda") == null) {
                    plugin.invia(sender, "sondaggio-nessuno");
                } else if (aperto()) {
                    mostra(sender);
                } else {
                    risultati(sender);
                }
            }
            default -> plugin.invia(sender, staff ? "sondaggio-uso-crea" : "sondaggio-uso");
        }
    }

    private void crea(List<String> parti, int minuti) {
        dati.yml().set("aperto", true);
        dati.yml().set("domanda", parti.get(0));
        dati.yml().set("opzioni", parti.subList(1, parti.size()));
        dati.yml().set("scade", System.currentTimeMillis() + minuti * 60_000L);
        dati.yml().set("voti", null);
        dati.salva();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            mostra(p);
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 0.8f);
        }
        plugin.invia(plugin.getServer().getConsoleSender(), "sondaggio-creato",
                WestEventi.val("minuti", minuti));
    }

    private void mostra(CommandSender a) {
        plugin.invia(a, "sondaggio-domanda", WestEventi.val("domanda", testo(dati.yml().getString("domanda", ""))));
        int numero = 0;
        int mio = a instanceof Player p ? dati.yml().getInt("voti." + p.getUniqueId()) : 0;
        for (String opzione : opzioni()) {
            numero++;
            a.sendMessage(plugin.messaggio(numero == mio ? "sondaggio-opzione-scelta" : "sondaggio-opzione",
                    WestEventi.val("numero", numero), WestEventi.val("opzione", testo(opzione)))
                    .clickEvent(ClickEvent.runCommand("/sondaggio vota " + numero)));
        }
        plugin.invia(a, "sondaggio-tempo", WestEventi.val("tempo",
                Cifre.durata(dati.yml().getLong("scade") - System.currentTimeMillis())));
    }

    private void vota(Player p, int numero) {
        if (!aperto()) {
            plugin.invia(p, "sondaggio-nessuno");
        } else if (numero < 1 || numero > opzioni().size()) {
            plugin.invia(p, "sondaggio-uso");
        } else {
            dati.yml().set("voti." + p.getUniqueId(), numero);
            dati.salva();
            plugin.invia(p, "sondaggio-votato", WestEventi.val("opzione", testo(opzioni().get(numero - 1))));
        }
    }

    private void risultati(CommandSender a) {
        int[] n = conteggio();
        int totale = Arrays.stream(n).sum();
        plugin.invia(a, "sondaggio-risultati", WestEventi.val("domanda",
                testo(dati.yml().getString("domanda", ""))), WestEventi.val("voti", totale));
        List<String> opzioni = opzioni();
        for (int i = 0; i < n.length; i++) {
            plugin.invia(a, "sondaggio-risultato", WestEventi.val("opzione", testo(opzioni.get(i))),
                    WestEventi.val("voti", n[i]),
                    WestEventi.val("percento", totale == 0 ? 0 : Math.round(n[i] * 100.0 / totale)));
        }
    }

    private void chiudi() {
        dati.yml().set("aperto", false);
        dati.salva();
        plugin.getServer().getOnlinePlayers().forEach(this::risultati);
        risultati(plugin.getServer().getConsoleSender());
    }

    /** Controlla la scadenza. */
    void tic() {
        if (aperto() && System.currentTimeMillis() >= dati.yml().getLong("scade")) {
            chiudi();
        }
    }

    List<String> suggerimenti(CommandSender s, String[] a) {
        if (a.length == 1) {
            return s.hasPermission("westeventi.admin") ? List.of("vota", "crea", "chiudi") : List.of("vota");
        }
        return List.of();
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && aperto() && !dati.yml().contains("voti." + p.getUniqueId())) {
                mostra(p);
            }
        }, 120L);
    }
}
