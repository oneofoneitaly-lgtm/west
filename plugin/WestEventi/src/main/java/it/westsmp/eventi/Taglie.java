package it.westsmp.eventi;

import it.westsmp.common.Cifre;
import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.Soldi;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** /taglia: soldi sulla testa di un giocatore, per chi lo sconfigge. */
final class Taglie implements Listener {

    private final WestEventi plugin;
    private final Dati dati;

    Taglie(WestEventi plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "taglie.yml"));
    }

    private double valore(UUID id) {
        return dati.yml().getDouble("taglie." + id + ".cifra");
    }

    void metti(Player p, String[] args) {
        if (args.length != 2) {
            plugin.invia(p, "taglia-uso");
            return;
        }
        Player bersaglio = plugin.getServer().getPlayerExact(args[0]);
        if (bersaglio == null || !p.canSee(bersaglio)) {
            plugin.invia(p, "giocatore-non-trovato");
            return;
        }
        if (bersaglio.equals(p)) {
            plugin.invia(p, "taglia-te-stesso");
            return;
        }
        double cifra = Cifre.leggi(args[1]);
        double minima = plugin.getConfig().getDouble("taglie.minima", 500);
        if (cifra < minima) {
            plugin.invia(p, "taglia-minima", WestEventi.val("minima", Cifre.soldi(minima)));
            return;
        }
        if (!Soldi.togli(p, cifra)) {
            plugin.invia(p, "soldi-insufficienti", WestEventi.val("prezzo", Cifre.soldi(cifra)));
            return;
        }
        UUID id = bersaglio.getUniqueId();
        double prima = valore(id);
        dati.yml().set("taglie." + id + ".nome", bersaglio.getName());
        dati.yml().set("taglie." + id + ".cifra", prima + cifra);
        if (!dati.salva()) {
            dati.yml().set("taglie." + id + ".cifra", prima);
            Soldi.aggiungi(p, cifra);
            plugin.invia(p, "errore-salvataggio");
            return;
        }
        plugin.annuncia("taglia-messa", WestEventi.val("giocatore", p.getName()),
                WestEventi.val("bersaglio", bersaglio.getName()),
                WestEventi.val("cifra", Cifre.soldi(cifra)),
                WestEventi.val("totale", Cifre.soldi(prima + cifra)));
    }

    void apri(Player p) {
        Gui gui = new Gui(6, plugin.testo("<red><bold>Taglie attive"));
        record Voce(UUID id, String nome, double cifra) {
        }
        List<Voce> voci = new ArrayList<>();
        ConfigurationSection s = dati.yml().getConfigurationSection("taglie");
        if (s != null) {
            for (String chiave : s.getKeys(false)) {
                if (s.getDouble(chiave + ".cifra") > 0) {
                    voci.add(new Voce(UUID.fromString(chiave), s.getString(chiave + ".nome", "?"),
                            s.getDouble(chiave + ".cifra")));
                }
            }
        }
        voci.sort(Comparator.comparingDouble(Voce::cifra).reversed());
        for (int i = 0; i < Math.min(45, voci.size()); i++) {
            Voce v = voci.get(i);
            OfflinePlayer giocatore = plugin.getServer().getOfflinePlayer(v.id());
            ItemStack testa = Oggetti.crea(plugin, Material.PLAYER_HEAD, "<red><bold>" + v.nome(),
                    "<gray>Taglia: <gold>" + Cifre.soldi(v.cifra()),
                    giocatore.isOnline() ? "<green>● Online" : "<dark_gray>● Offline");
            if (testa.getItemMeta() instanceof SkullMeta meta) {
                meta.setOwningPlayer(giocatore);
                testa.setItemMeta(meta);
            }
            gui.metti(i, testa);
        }
        gui.metti(49, Oggetti.crea(plugin, Material.IRON_SWORD, "<yellow><bold>Metti una taglia",
                "<white>/taglia NOME CIFRA"));
        gui.apri(p);
    }

    @EventHandler
    public void morte(PlayerDeathEvent event) {
        Player vittima = event.getEntity();
        Player assassino = vittima.getKiller();
        double cifra = valore(vittima.getUniqueId());
        if (assassino == null || assassino.equals(vittima) || cifra <= 0) {
            return;
        }
        // un compagno di clan non può incassare
        String clan = clan(vittima);
        if (clan != null && clan.equals(clan(assassino))) {
            return;
        }
        String percorso = "taglie." + vittima.getUniqueId();
        dati.yml().set(percorso, null);
        if (!dati.salva() || !Soldi.aggiungi(assassino, cifra)) {
            dati.yml().set(percorso + ".nome", vittima.getName());
            dati.yml().set(percorso + ".cifra", cifra);
            dati.salva();
            return;
        }
        plugin.annuncia("taglia-incassata", WestEventi.val("giocatore", assassino.getName()),
                WestEventi.val("bersaglio", vittima.getName()), WestEventi.val("cifra", Cifre.soldi(cifra)));
    }

    private static String clan(Player p) {
        return p.hasMetadata("westsmp_clan") ? p.getMetadata("westsmp_clan").get(0).asString() : null;
    }
}
