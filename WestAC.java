package it.westsmp.ac;

import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Anticheat prudente: segna le azioni impossibili, avvisa lo staff, annulla
 * l'azione e (solo se attivato nel config) espelle. Non banna mai da solo.
 */
public final class WestAC extends WestPlugin implements Listener {

    static final List<String> CONTROLLI = List.of("volo", "velocita", "distanza", "autoclick",
            "killaura", "nuker", "piazzamento", "xray");

    /** Tutto quello che si ricorda di un giocatore. */
    static final class Sospetto {
        final Map<String, Analisi.Punti> punti = new HashMap<>();
        final Map<String, Long> ultimoAvviso = new HashMap<>();
        final Map<String, Integer> totale = new HashMap<>();
    }

    private final Map<UUID, Sospetto> sospetti = new HashMap<>();
    private final Set<UUID> silenziati = new HashSet<>();

    @Override
    protected void avvia() {
        Movimento movimento = new Movimento(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(movimento, this);
        getServer().getPluginManager().registerEvents(new Azioni(this), this);
        getServer().getScheduler().runTaskTimer(this, movimento::campiona, 40L, 5L);
        comando("anticheat", this::amministra, (s, a) -> {
            if (a.length == 1) {
                return List.of("info", "reset", "avvisi");
            }
            return a.length == 2 && !a[0].equalsIgnoreCase("avvisi") ? null : List.of();
        });
        comando("westac", (sender, a) -> {
            if (a.length == 1 && a[0].equalsIgnoreCase("reload")) {
                ricaricaTutto();
                sender.sendMessage(testo("<prefisso><green>Configurazione ricaricata!"));
            } else {
                amministra(sender, a);
            }
        }, (s, a) -> a.length == 1 ? List.of("reload") : List.of());
    }

    boolean attivo(String controllo) {
        return getConfig().getBoolean("controlli." + controllo, true);
    }

    boolean esente(Player p) {
        return p.hasPermission("westac.esente");
    }

    /**
     * Registra una violazione.
     *
     * @return true se i punti sono abbastanza da annullare l'azione
     */
    boolean segnala(Player p, String controllo, double peso, String dettaglio) {
        long adesso = System.currentTimeMillis();
        Sospetto s = sospetti.computeIfAbsent(p.getUniqueId(), id -> new Sospetto());
        double punti = s.punti.computeIfAbsent(controllo, c -> new Analisi.Punti())
                .aggiungi(adesso, peso, Math.max(1, getConfig().getDouble("secondi-per-scalare-un-punto", 20)));
        s.totale.merge(controllo, 1, Integer::sum);
        if (punti < getConfig().getDouble("avvisa-da", 3)) {
            return false;
        }
        if (adesso - s.ultimoAvviso.getOrDefault(controllo, 0L)
                >= getConfig().getInt("secondi-tra-avvisi", 5) * 1000L) {
            s.ultimoAvviso.put(controllo, adesso);
            avvisaStaff(p, controllo, punti, dettaglio);
        }
        double espelli = getConfig().getDouble("espelli-da", 0);
        if (espelli > 0 && punti >= espelli && !controllo.equals("xray")) {
            s.punti.remove(controllo);
            // al tick dopo: non si espelle dentro la gestione di un evento
            getServer().getScheduler().runTask(this, () -> {
                if (p.isOnline()) {
                    getLogger().warning(p.getName() + " espulso per " + controllo);
                    p.kick(messaggio("espulso"));
                }
            });
        }
        return true;
    }

    private void avvisaStaff(Player p, String controllo, double punti, String dettaglio) {
        TagResolver[] valori = {val("giocatore", p.getName()), val("controllo", controllo),
                val("punti", String.format(Locale.ITALY, "%.0f", punti)), val("dettaglio", dettaglio),
                val("ping", p.getPing())};
        for (Player staff : getServer().getOnlinePlayers()) {
            if (staff.hasPermission("westac.avvisi") && !silenziati.contains(staff.getUniqueId())) {
                invia(staff, "avviso", valori);
            }
        }
        getLogger().info(p.getName() + " " + controllo + " punti=" + Math.round(punti) + " " + dettaglio
                + " ping=" + p.getPing());
    }

    private void amministra(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (azione.equals("avvisi") && sender instanceof Player p) {
            if (silenziati.remove(p.getUniqueId())) {
                invia(p, "avvisi-accesi");
            } else {
                silenziati.add(p.getUniqueId());
                invia(p, "avvisi-spenti");
            }
            return;
        }
        if (args.length != 2 || !azione.equals("info") && !azione.equals("reset")) {
            invia(sender, "uso");
            return;
        }
        Player bersaglio = getServer().getPlayerExact(args[1]);
        if (bersaglio == null) {
            invia(sender, "giocatore-non-trovato");
            return;
        }
        if (azione.equals("reset")) {
            if (!sender.hasPermission("westac.admin")) {
                invia(sender, "solo-admin");
                return;
            }
            sospetti.remove(bersaglio.getUniqueId());
            invia(sender, "azzerato", val("giocatore", bersaglio.getName()));
            return;
        }
        Sospetto s = sospetti.get(bersaglio.getUniqueId());
        List<String> voci = new ArrayList<>();
        if (s != null) {
            s.totale.forEach((controllo, volte) -> voci.add(controllo + " x" + volte));
        }
        String elenco = voci.isEmpty() ? "nessuna" : String.join(", ", voci);
        invia(sender, "info", val("giocatore", bersaglio.getName()), val("ping", bersaglio.getPing()),
                val("elenco", elenco));
    }

    // i dati restano 10 minuti dopo l'uscita: riconnettersi non li azzera
    @EventHandler
    public void esce(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        getServer().getScheduler().runTaskLater(this, () -> {
            if (getServer().getPlayer(id) == null) {
                sospetti.remove(id);
            }
        }, 12_000L);
    }
}
