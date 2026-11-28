package it.westsmp.staff;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** /segnala per i giocatori e /segnalazioni per lo staff. */
final class Segnalazioni {

    private final WestStaff plugin;
    private final Dati dati;
    private final Map<UUID, Long> ultime = new HashMap<>();

    Segnalazioni(WestStaff plugin) {
        this.plugin = plugin;
        this.dati = Dati.apri(new File(plugin.getDataFolder(), "segnalazioni.yml"));
    }

    void segnala(Player p, String[] args) {
        if (args.length < 2) {
            plugin.invia(p, "uso-segnala");
            return;
        }
        Player bersaglio = plugin.getServer().getPlayerExact(args[0]);
        if (bersaglio == null || !p.canSee(bersaglio)) {
            plugin.invia(p, "giocatore-non-trovato");
            return;
        }
        if (bersaglio.equals(p)) {
            plugin.invia(p, "segnala-te-stesso");
            return;
        }
        long attesa = plugin.getConfig().getInt("segnalazioni.secondi-di-attesa", 60) * 1000L;
        if (System.currentTimeMillis() - ultime.getOrDefault(p.getUniqueId(), 0L) < attesa) {
            plugin.invia(p, "segnala-attendi");
            return;
        }
        String motivo = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        if (motivo.length() > 200) {
            motivo = motivo.substring(0, 200);
        }
        String base = "aperte.s" + System.currentTimeMillis() + ".";
        dati.yml().set(base + "da", p.getName());
        dati.yml().set(base + "contro", bersaglio.getName());
        dati.yml().set(base + "motivo", motivo);
        if (!dati.salva()) {
            plugin.invia(p, "errore-salvataggio");
            return;
        }
        ultime.put(p.getUniqueId(), System.currentTimeMillis());
        plugin.invia(p, "segnalazione-inviata");
        plugin.avvisaStaff("segnalazione-staff", WestStaff.val("da", p.getName()),
                WestStaff.val("giocatore", bersaglio.getName()), WestStaff.val("motivo", motivo));
        for (Player staff : plugin.getServer().getOnlinePlayers()) {
            if (staff.hasPermission("weststaff.chat")) {
                staff.playSound(staff.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.8f);
            }
        }
    }

    List<String> aperte() {
        ConfigurationSection s = dati.yml().getConfigurationSection("aperte");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    void apri(Player p) {
        Gui gui = new Gui(6, plugin.testo("<red><bold>Segnalazioni aperte"));
        List<String> elenco = aperte();
        for (int i = 0; i < Math.min(54, elenco.size()); i++) {
            String id = elenco.get(i);
            String base = "aperte." + id + ".";
            String contro = dati.yml().getString(base + "contro", "?");
            gui.metti(i, Oggetti.crea(plugin, Material.WRITABLE_BOOK, "<red><bold>" + contro,
                    "<gray>Da: <white>" + dati.yml().getString(base + "da", "?"),
                    "<gray>Motivo: <white>" + pulito(dati.yml().getString(base + "motivo", "?")),
                    " ", "<yellow>Sinistro <gray>vai dal giocatore",
                    "<green>Destro <gray>chiudi la segnalazione"), clic -> {
                Player staff = clic.giocatore();
                if (clic.tipo().isRightClick()) {
                    dati.yml().set("aperte." + id, null);
                    dati.salva();
                    plugin.invia(staff, "segnalazione-chiusa");
                    apri(staff);
                    return;
                }
                Player bersaglio = plugin.getServer().getPlayerExact(contro);
                if (bersaglio == null) {
                    plugin.invia(staff, "giocatore-non-trovato");
                } else if (staff.hasPermission("weststaff.teletrasporto")) {
                    staff.closeInventory();
                    staff.teleportAsync(bersaglio.getLocation());
                } else {
                    plugin.invia(staff, "senza-permesso");
                }
            });
        }
        gui.apri(p);
    }

    /** Il motivo è scritto dai giocatori: niente tag di formattazione. */
    private static String pulito(String testo) {
        return testo.replace("<", "(").replace(">", ")");
    }
}
