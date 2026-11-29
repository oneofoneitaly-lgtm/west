package it.westsmp.sociale;

import it.westsmp.common.Dati;
import it.westsmp.common.Oggetti;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** /pacco: manda l'oggetto che hai in mano a un giocatore, anche se non è connesso. */
final class Pacchi {

    private final WestSociale plugin;
    private final Dati dati;
    private final Map<UUID, Long> spedito = new HashMap<>();

    Pacchi(WestSociale plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
    }

    private List<String> inArrivo(UUID id) {
        ConfigurationSection s = dati.yml().getConfigurationSection("pacchi." + id);
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    void comando(Player p, String[] args) {
        if (args.length != 1) {
            plugin.invia(p, "pacco-uso", WestSociale.val("numero", inArrivo(p.getUniqueId()).size()));
        } else if (args[0].equalsIgnoreCase("ritira")) {
            ritira(p);
        } else {
            spedisci(p, args[0]);
        }
    }

    private void spedisci(Player p, String nome) {
        OfflinePlayer chi = plugin.cerca(p, nome);
        ItemStack mano = p.getInventory().getItemInMainHand();
        long adesso = System.currentTimeMillis();
        long dopo = spedito.getOrDefault(p.getUniqueId(), 0L);
        // in arena e in staff mode l'inventario è in prestito; in creativa gli oggetti sono gratis
        if (p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff") || p.getGameMode() != GameMode.SURVIVAL
                && !p.hasPermission("westsociale.admin")) {
            plugin.invia(p, "pacco-non-qui");
        } else if (chi == null) {
            plugin.invia(p, "mai-visto", WestSociale.val("giocatore", nome));
        } else if (chi.getUniqueId().equals(p.getUniqueId())) {
            plugin.invia(p, "pacco-te-stesso");
        } else if (mano.getType() == Material.AIR) {
            plugin.invia(p, "mano-vuota");
        } else if (adesso < dopo) {
            plugin.invia(p, "pacco-attendi", WestSociale.val("secondi", (dopo - adesso + 999) / 1000));
        } else if (inArrivo(chi.getUniqueId()).size() >= plugin.getConfig().getInt("pacchi.massimi", 18)) {
            plugin.invia(p, "pacco-pieno", WestSociale.val("giocatore", nome));
        } else {
            ItemStack spedizione = mano.clone();
            String base = "pacchi." + chi.getUniqueId() + "." + adesso + "-" + p.getUniqueId();
            dati.yml().set(base + ".da", p.getName());
            dati.yml().set(base + ".oggetto", spedizione);
            // si toglie dalla mano solo se il pacco è stato salvato
            if (!dati.salva()) {
                dati.yml().set(base, null);
                plugin.invia(p, "errore-salvataggio");
                return;
            }
            p.getInventory().setItemInMainHand(null);
            p.saveData();
            spedito.put(p.getUniqueId(), adesso + plugin.getConfig().getInt("pacchi.attesa-secondi", 10) * 1000L);
            plugin.invia(p, "pacco-spedito", WestSociale.val("giocatore", nome),
                    WestSociale.val("quanti", spedizione.getAmount()));
            Player online = chi.getPlayer();
            if (online != null) {
                avvisa(online);
            }
        }
    }

    void avvisa(Player p) {
        int quanti = inArrivo(p.getUniqueId()).size();
        if (quanti > 0) {
            plugin.invia(p, "pacco-arrivato", WestSociale.val("numero", quanti));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 0.8f);
        }
    }

    private void ritira(Player p) {
        if (p.hasMetadata("westsmp_arena") || p.hasMetadata("westsmp_staff")) {
            plugin.invia(p, "pacco-non-qui");
            return;
        }
        List<String> chiavi = inArrivo(p.getUniqueId());
        if (chiavi.isEmpty()) {
            plugin.invia(p, "pacco-nessuno");
            return;
        }
        int presi = 0;
        for (String chiave : chiavi) {
            if (!Oggetti.haPosto(p)) {
                plugin.invia(p, "pacco-inventario-pieno");
                break;
            }
            String base = "pacchi." + p.getUniqueId() + "." + chiave;
            ItemStack oggetto = dati.yml().getItemStack(base + ".oggetto");
            String da = dati.yml().getString(base + ".da", "?");
            if (oggetto == null) {
                plugin.getLogger().warning("Pacco illeggibile, lasciato nel file: " + base);
                continue;
            }
            // prima si cancella e si salva, poi si consegna: niente doppioni
            dati.yml().set(base, null);
            if (!dati.salva()) {
                dati.yml().set(base + ".da", da);
                dati.yml().set(base + ".oggetto", oggetto);
                plugin.invia(p, "errore-salvataggio");
                break;
            }
            Oggetti.dai(p, oggetto);
            plugin.invia(p, "pacco-ritirato", WestSociale.val("giocatore", da),
                    WestSociale.val("quanti", oggetto.getAmount()));
            presi++;
        }
        if (presi > 0) {
            p.saveData();
        }
    }
}
