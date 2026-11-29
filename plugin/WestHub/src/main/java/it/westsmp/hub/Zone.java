package it.westsmp.hub;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.BroadcastMessageEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lobby e SMP sono separati: chi è in lobby legge solo la chat della lobby, chi è
 * nell'SMP (spawn compreso) non la legge. Vale anche per annunci, entrate, uscite,
 * morti, obiettivi e suggerimenti dei comandi. Il messaggio di entrata è riservato:
 * in lobby a VIP e staff, nell'SMP ai soli VIP.
 */
@SuppressWarnings("deprecation") // la chat passa da AsyncPlayerChatEvent, come LPC
final class Zone implements Listener {

    /** comandi che hanno senso solo nella lobby */
    private static final List<String> SOLO_LOBBY = List.of("smp", "modalita", "gioca");

    private final WestHub plugin;
    /** chi è in lobby (o ci sta arrivando); la chat lo legge da un altro thread */
    private final Set<UUID> inLobby = ConcurrentHashMap.newKeySet();
    /** il messaggio di entrata da mostrare nell'SMP quando il giocatore ci arriva */
    private final Map<UUID, Component> daAnnunciare = new HashMap<>();

    Zone(WestHub plugin) {
        this.plugin = plugin;
    }

    /** Si sentono fra loro solo quelli della stessa zona. */
    static boolean insieme(Set<UUID> lobby, UUID uno, UUID altro) {
        return lobby.contains(uno) == lobby.contains(altro);
    }

    private boolean separata() {
        return plugin.getConfig().getBoolean("chat-separata", true);
    }

    /** Manda un messaggio a una sola zona (e alla console). */
    private void manda(Component messaggio, boolean lobby) {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (inLobby.contains(p.getUniqueId()) == lobby) {
                p.sendMessage(messaggio);
            }
        }
        plugin.getServer().getConsoleSender().sendMessage(messaggio);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent event) {
        if (!separata()) {
            return;
        }
        UUID chi = event.getPlayer().getUniqueId();
        event.getRecipients().removeIf(altro -> !insieme(inLobby, chi, altro.getUniqueId()));
    }

    /** Gli annunci di eventi, aste, boss... sono dell'SMP: in lobby non arrivano. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void annuncio(BroadcastMessageEvent event) {
        // l'evento può arrivare anche da un altro thread: si guarda solo l'elenco
        if (separata()) {
            event.getRecipients().removeIf(a -> a instanceof Player p && inLobby.contains(p.getUniqueId()));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void arriva(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (plugin.getConfig().getBoolean("entra-in-lobby", true) || plugin.inHub(p.getWorld())) {
            inLobby.add(p.getUniqueId());
        }
    }

    /** Chi si fa annunciare: in lobby VIP e staff, nell'SMP solo i VIP (lo staff no). */
    static boolean annuncia(boolean lobby, boolean vip, boolean staff) {
        return lobby ? vip || staff : vip && !staff;
    }

    private boolean ha(Player p, String chiave) {
        String permesso = plugin.getConfig().getString(chiave);
        return permesso != null && !permesso.isEmpty() && p.hasPermission(permesso);
    }

    // per ultimo: dopo WestBenvenuto e le entrate personalizzate dei cosmetici
    @EventHandler(priority = EventPriority.MONITOR)
    public void entra(PlayerJoinEvent event) {
        Component messaggio = event.joinMessage();
        if (messaggio == null) {
            return;
        }
        Player p = event.getPlayer();
        UUID chi = p.getUniqueId();
        boolean lobby = inLobby.contains(chi);
        boolean riservate = plugin.getConfig().getBoolean("entrate-riservate");
        boolean vip = ha(p, "permesso-vip");
        boolean staff = ha(p, "permesso-staff");
        boolean qui = !riservate || annuncia(lobby, vip, staff);
        if (!separata()) {
            if (!qui) {
                event.joinMessage(null);
            }
            return;
        }
        event.joinMessage(null);
        // quando arriverà nell'SMP
        if (lobby && (!riservate || annuncia(false, vip, staff))) {
            daAnnunciare.put(chi, messaggio);
        }
        if (qui) {
            manda(messaggio, lobby);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void esce(PlayerQuitEvent event) {
        UUID chi = event.getPlayer().getUniqueId();
        Component messaggio = event.quitMessage();
        if (separata() && messaggio != null) {
            event.quitMessage(null);
            manda(messaggio, inLobby.contains(chi));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void dimentica(PlayerQuitEvent event) {
        inLobby.remove(event.getPlayer().getUniqueId());
        daAnnunciare.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void cambia(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        if (plugin.inHub(p.getWorld())) {
            inLobby.add(p.getUniqueId());
        } else {
            inLobby.remove(p.getUniqueId());
            Component messaggio = daAnnunciare.remove(p.getUniqueId());
            if (messaggio != null) {
                manda(messaggio, false);
            }
        }
        // i suggerimenti del tasto Tab cambiano con la zona
        p.updateCommands();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void morte(PlayerDeathEvent event) {
        Component messaggio = event.deathMessage();
        if (separata() && messaggio != null && !inLobby.isEmpty()) {
            event.deathMessage(null);
            manda(messaggio, false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void obiettivo(PlayerAdvancementDoneEvent event) {
        Component messaggio = event.message();
        if (separata() && messaggio != null && !inLobby.isEmpty()) {
            event.message(null);
            manda(messaggio, false);
        }
    }

    @EventHandler
    public void suggerimenti(PlayerCommandSendEvent event) {
        Player p = event.getPlayer();
        if (!plugin.inHub(p.getWorld())) {
            event.getCommands().removeIf(c -> Comandi.permesso(c, SOLO_LOBBY));
        } else if (!p.hasPermission("westhub.comandi")) {
            List<String> permessi = plugin.getConfig().getStringList("comandi-permessi");
            event.getCommands().removeIf(c -> !Comandi.permesso(c, permessi));
        }
    }
}
