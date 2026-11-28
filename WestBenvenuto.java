package it.westsmp.benvenuto;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Link;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerListPingEvent;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.List;

public final class WestBenvenuto extends WestPlugin implements Listener {

    @Override
    protected void avvia() {
        getServer().getPluginManager().registerEvents(this, this);
        comando("regole", semplice(sender -> righe("regole").forEach(sender::sendMessage)));
        comando("discord", semplice(sender -> link(sender, "link-discord")));
        comando("sito", semplice(sender -> link(sender, "link-sito")));
        comando("westbenvenuto", new ComandoReload(this));
    }

    // Priorità bassa così Essentials o altri plugin possono ancora nascondere il messaggio (es. vanish)
    @EventHandler(priority = EventPriority.LOW)
    public void quandoEntra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        event.joinMessage(messaggio("entrata", val("giocatore", p.getName())));

        boolean nuovo = !p.hasPlayedBefore();
        getServer().getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline()) {
                return;
            }
            if (getConfig().getBoolean("titolo.attivo", true)) {
                p.showTitle(Title.title(
                        testo(getConfig().getString("titolo.titolo"), val("giocatore", p.getName())),
                        testo(getConfig().getString("titolo.sottotitolo"), val("giocatore", p.getName())),
                        Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(800))));
            }
            righe("benvenuto-privato", val("giocatore", p.getName())).forEach(p::sendMessage);
            if (nuovo) {
                getServer().broadcast(messaggio("primo-ingresso",
                        val("giocatore", p.getName()),
                        val("numero", getServer().getOfflinePlayers().length)));
                daiKit(p);
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void quandoEsce(PlayerQuitEvent event) {
        event.quitMessage(messaggio("uscita", val("giocatore", event.getPlayer().getName())));
    }

    @EventHandler
    public void listaServer(ServerListPingEvent event) {
        if (!getConfig().getBoolean("motd.attivo", true)) {
            return;
        }
        event.motd(testo(getConfig().getString("motd.riga1"))
                .append(Component.newline())
                .append(testo(getConfig().getString("motd.riga2"))));
    }

    private void link(CommandSender sender, String chiave) {
        String testo = Link.inserisci(getConfig().getString("messaggi." + chiave, ""),
                getConfig().getString("link.discord"), getConfig().getString("link.sito"));
        if (testo == null) {
            invia(sender, "link-mancante");
        } else {
            sender.sendMessage(testo(testo));
        }
    }

    private void daiKit(Player p) {
        for (String voce : getConfig().getStringList("kit-primo-ingresso")) {
            String[] parti = voce.split(":");
            Material materiale = Material.matchMaterial(parti[0].trim());
            if (materiale == null) {
                getLogger().warning("Materiale sconosciuto nel kit: " + voce);
                continue;
            }
            int quantita = 1;
            if (parti.length > 1) {
                try {
                    quantita = Math.max(1, Integer.parseInt(parti[1].trim()));
                } catch (NumberFormatException e) {
                    getLogger().warning("Quantità non valida nel kit: " + voce);
                }
            }
            for (ItemStack avanzo : p.getInventory().addItem(new ItemStack(materiale, quantita)).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), avanzo);
            }
        }
    }

    private interface Azione {
        void esegui(CommandSender sender);
    }

    private TabExecutor semplice(Azione azione) {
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
