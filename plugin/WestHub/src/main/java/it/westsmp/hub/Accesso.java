package it.westsmp.hub;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.Plugin;

import java.util.logging.Level;

/**
 * La sicurezza dell'ingresso. Con online-mode=false chiunque può presentarsi con
 * qualunque nome: se manca AuthMe (il login con password) non entra nessuno.
 */
final class Accesso implements Listener {

    private static final String LOGIN = "AuthMe";

    private final WestHub plugin;
    private volatile boolean aperto;
    private volatile Component rifiuto = Component.empty();
    private boolean errore;

    Accesso(WestHub plugin) {
        this.plugin = plugin;
    }

    /** Si può far entrare qualcuno solo se Mojang controlla i nomi o se c'è il login. */
    static boolean sicuro(boolean onlineMode, boolean loginAcceso) {
        return onlineMode || loginAcceso;
    }

    void controlla() {
        controlla(plugin.getServer().getPluginManager().isPluginEnabled(LOGIN));
    }

    private void controlla(boolean loginAcceso) {
        rifiuto = plugin.messaggio("senza-login");
        aperto = sicuro(plugin.getServer().getOnlineMode(), loginAcceso);
    }

    boolean aperto() {
        return aperto;
    }

    /** Ha già fatto il login? Senza AuthMe vale solo se i nomi li controlla Mojang. */
    boolean autenticato(Player p) {
        Plugin login = plugin.getServer().getPluginManager().getPlugin(LOGIN);
        if (login == null || !login.isEnabled()) {
            return plugin.getServer().getOnlineMode();
        }
        try {
            // senza dipendere da AuthMe quando si compila
            Class<?> api = Class.forName("fr.xephi.authme.api.v3.AuthMeApi", true,
                    login.getClass().getClassLoader());
            Object istanza = api.getMethod("getInstance").invoke(null);
            return (Boolean) api.getMethod("isAuthenticated", Player.class).invoke(istanza, p);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!errore) {
                errore = true;
                plugin.getLogger().log(Level.WARNING, "Non riesco a chiedere ad AuthMe chi ha fatto il login.", e);
            }
            return plugin.getServer().getOnlineMode();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void bussa(AsyncPlayerPreLoginEvent event) {
        if (!aperto) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, rifiuto);
        }
    }

    @EventHandler
    public void acceso(PluginEnableEvent event) {
        if (event.getPlugin().getName().equals(LOGIN)) {
            controlla(true);
        }
    }

    @EventHandler
    public void spento(PluginDisableEvent event) {
        if (!event.getPlugin().getName().equals(LOGIN)) {
            return;
        }
        controlla(false);
        if (!aperto) {
            // senza login chi è dentro non è più controllato
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                p.kick(rifiuto);
            }
        }
    }
}
