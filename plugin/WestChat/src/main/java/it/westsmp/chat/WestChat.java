package it.westsmp.chat;

import java.util.ArrayList;
import org.bukkit.plugin.Plugin;
import it.westsmp.common.Link;
import it.westsmp.common.ComandoReload;
import it.westsmp.common.Font;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Si usa AsyncPlayerChatEvent perché è l'evento compatibile con il formato di LPC
@SuppressWarnings("deprecation")
public final class WestChat extends WestPlugin implements Listener {

    private record Ultimo(long quando, String testo) {
    }

    private final Map<UUID, Ultimo> ultimi = new ConcurrentHashMap<>();
    private volatile boolean bloccata;
    private BukkitTask annunci;
    private int prossimoAnnuncio;

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(this, this);
        comando("westchat", new ComandoReload(this));
        comando("pulisci", staff(sender -> {
            for (Player p : getServer().getOnlinePlayers()) {
                for (int i = 0; i < 100; i++) {
                    p.sendMessage(Component.empty());
                }
            }
            getServer().broadcast(messaggio("chat-pulita", val("staff", sender.getName())));
        }));
        comando("mutochat", staff(sender -> {
            bloccata = !bloccata;
            getServer().broadcast(messaggio(bloccata ? "blocco-attivato" : "blocco-disattivato",
                    val("staff", sender.getName())));
        }));
        avviaAnnunci();
    }

    @Override
    protected void ricarica() {
        avviaAnnunci();
    }

    private void avviaAnnunci() {
        if (annunci != null) {
            annunci.cancel();
            annunci = null;
        }
        if (!getConfig().getBoolean("annunci.attivi", true)) {
            return;
        }
        long periodo = Math.max(1, getConfig().getInt("annunci.ogni-minuti", 8)) * 60L * 20L;
        annunci = getServer().getScheduler().runTaskTimer(this, () -> {
            List<String> lista = annunciPronti();
            if (lista.isEmpty() || getServer().getOnlinePlayers().isEmpty()) {
                return;
            }
            getServer().broadcast(testo(lista.get(Math.floorMod(prossimoAnnuncio++, lista.size()))));
        }, periodo, periodo);
    }

    /** Gli annunci con i link inseriti; quelli senza il loro link vengono saltati. */
    private List<String> annunciPronti() {
        Plugin benvenuto = getServer().getPluginManager().getPlugin("WestBenvenuto");
        String discord = benvenuto == null ? null : benvenuto.getConfig().getString("link.discord");
        String sito = benvenuto == null ? null : benvenuto.getConfig().getString("link.sito");
        List<String> pronti = new ArrayList<>();
        for (String annuncio : getConfig().getStringList("annunci.lista")) {
            String completo = Link.inserisci(annuncio, discord, sito);
            if (completo != null) {
                pronti.add(completo);
            }
        }
        return pronti;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent event) {
        Player p = event.getPlayer();
        String messaggio = event.getMessage();

        if (!p.hasPermission("westchat.staff")) {
            if (bloccata) {
                event.setCancelled(true);
                invia(p, "chat-bloccata");
                return;
            }
            long adesso = System.currentTimeMillis();
            long attesa = getConfig().getInt("antispam.secondi-tra-messaggi", 2) * 1000L;
            Ultimo prima = ultimi.get(p.getUniqueId());
            if (prima != null && adesso - prima.quando() < attesa) {
                event.setCancelled(true);
                invia(p, "troppo-veloce", val("secondi", (attesa - (adesso - prima.quando())) / 1000 + 1));
                return;
            }
            String confronto = messaggio.toLowerCase(Locale.ROOT).trim();
            if (getConfig().getBoolean("antispam.blocca-messaggi-uguali", true)
                    && prima != null && prima.testo().equals(confronto) && adesso - prima.quando() < 60_000L) {
                event.setCancelled(true);
                invia(p, "ripetuto");
                return;
            }
            if (getConfig().getBoolean("antispam.blocca-pubblicita", true)
                    && Filtro.pubblicita(messaggio, getConfig().getStringList("antispam.domini-permessi"))) {
                event.setCancelled(true);
                invia(p, "pubblicita");
                return;
            }
            ultimi.put(p.getUniqueId(), new Ultimo(adesso, confronto));
        }

        if (getConfig().getBoolean("menzioni.attive", true)) {
            avvisaMenzionati(p.getUniqueId(), p.getName(), messaggio);
        }
        if (getConfig().getBoolean("converti-chat-giocatori", true) && !p.hasPermission("westchat.fontnormale")) {
            event.setMessage(Font.piccolo(messaggio));
        }
    }

    private void avvisaMenzionati(UUID autore, String nomeAutore, String messaggio) {
        // L'evento è asincrono: suoni e lista giocatori vanno gestiti sul thread principale
        getServer().getScheduler().runTask(this, () -> {
            Player chi = getServer().getPlayer(autore);
            for (Player altro : getServer().getOnlinePlayers()) {
                // lobby e SMP hanno chat separate
                if (chi != null && chi.getWorld().hasMetadata("westsmp_hub")
                        != altro.getWorld().hasMetadata("westsmp_hub")) {
                    continue;
                }
                if (!altro.getUniqueId().equals(autore) && Filtro.menziona(messaggio, altro.getName())) {
                    altro.playSound(altro.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
                    altro.sendActionBar(messaggio("menzione", val("giocatore", nomeAutore)));
                }
            }
        });
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        // Si tiene l'ultimo messaggio solo per pochi secondi dopo l'uscita
        UUID id = event.getPlayer().getUniqueId();
        getServer().getScheduler().runTaskLater(this, () -> {
            if (getServer().getPlayer(id) == null) {
                ultimi.remove(id);
            }
        }, 20L * 60L);
    }

    private interface Azione {
        void esegui(CommandSender sender);
    }

    private TabExecutor staff(Azione azione) {
        return new TabExecutor() {
            @Override
            public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
                azione.esegui(sender);
                return true;
            }

            @Override
            public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
                return List.of();
            }
        };
    }
}
