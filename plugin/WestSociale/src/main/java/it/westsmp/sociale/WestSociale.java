package it.westsmp.sociale;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Profili, amici, pacchi e oggetti mostrati in chat. */
public final class WestSociale extends WestPlugin implements Listener {

    private Amici amici;
    private Pacchi pacchi;
    private Profilo profilo;
    /** quando ognuno può mostrare di nuovo un oggetto */
    private final Map<UUID, Long> mostrato = new HashMap<>();

    @Override
    protected void avvia() {
        amici = new Amici(this, Dati.apri(new File(getDataFolder(), "amici.yml")));
        pacchi = new Pacchi(this, Dati.apri(new File(getDataFolder(), "pacchi.yml")));
        profilo = new Profilo(this, amici);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(profilo, this);
        getServer().getPluginManager().registerEvents(new Gui.Gestore(this), this);
        comandoGiocatore("profilo", profilo::comando, (s, a) -> a.length == 1 ? null : List.of());
        comandoGiocatore("amico", amici::comando, (s, a) -> a.length == 1
                ? List.of("aggiungi", "accetta", "rimuovi", "lista") : a.length == 2 ? null : List.of());
        comandoGiocatore("pacco", pacchi::comando, (s, a) -> a.length == 1 ? null : List.of());
        comandoGiocatore("mostra", (p, a) -> mostra(p), (s, a) -> List.of());
        Inviti inviti = new Inviti(this, Dati.apri(new File(getDataFolder(), "inviti.yml")));
        comandoGiocatore("invitato", inviti::comando, (s, a) -> a.length == 1 ? null : List.of());
        comandoGiocatore("inviti", (p, a) -> inviti.elenco(p), (s, a) -> List.of());
        getServer().getScheduler().runTaskTimer(this, inviti::minuto, 600L, 1200L);
        comando("westsociale", new ComandoReload(this));
    }

    @Override
    public void onDisable() {
        Gui.chiudiTutti();
    }

    /** Il giocatore online o già entrato almeno una volta; null se non esiste. */
    OfflinePlayer cerca(Player chi, String nome) {
        Player online = getServer().getPlayerExact(nome);
        // chi è invisibile per lo staff risulta come non connesso
        if (online != null && chi.canSee(online)) {
            return online;
        }
        return getServer().getOfflinePlayerIfCached(nome);
    }

    private void mostra(Player p) {
        ItemStack mano = p.getInventory().getItemInMainHand();
        long adesso = System.currentTimeMillis();
        long dopo = mostrato.getOrDefault(p.getUniqueId(), 0L);
        if (p.hasMetadata("westsmp_muto")) {
            invia(p, "mostra-muto");
        } else if (mano.getType() == Material.AIR) {
            invia(p, "mano-vuota");
        } else if (adesso < dopo) {
            invia(p, "mostra-attendi", val("secondi", (dopo - adesso + 999) / 1000));
        } else {
            mostrato.put(p.getUniqueId(), adesso + getConfig().getInt("mostra.attesa-secondi", 15) * 1000L);
            // il nome dell'oggetto porta con sé la scheda che compare passandoci sopra
            annuncia("mostra", val("giocatore", p.getName()), Placeholder.component("oggetto", mano.displayName()),
                    val("quanti", mano.getAmount()));
        }
    }

    @EventHandler
    public void entra(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        amici.entrato(p);
        // un attimo dopo, per non perdersi fra i messaggi di entrata
        getServer().getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) {
                pacchi.avvisa(p);
            }
        }, 80L);
    }

    // per primi: lo staff invisibile va riconosciuto prima che il suo segno venga tolto
    @EventHandler(priority = EventPriority.LOWEST)
    public void esce(PlayerQuitEvent event) {
        amici.uscito(event.getPlayer());
    }
}
