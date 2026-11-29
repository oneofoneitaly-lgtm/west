package it.westsmp.npc;

import it.westsmp.common.Dati;
import it.westsmp.common.Ologrammi;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Personaggi da cliccare che aprono negozio, aste, kit... Non vengono salvati nel
 * mondo: il plugin li ricrea quando il chunk è caricato, così non si duplicano.
 */
public final class WestNPC extends WestPlugin implements Listener {

    /** "id" -> personaggio presente nel mondo */
    private final Map<String, Villager> presenti = new HashMap<>();
    /** "id" -> cartello sopra il personaggio (davanti e dietro) */
    private final Map<String, List<TextDisplay>> cartelli = new HashMap<>();
    private final Map<UUID, Long> ultimiClic = new HashMap<>();
    private NamespacedKey segno;
    private Dati dati;

    @Override
    protected void avvia() {
        segno = new NamespacedKey(this, "npc");
        dati = Dati.apri(new File(getDataFolder(), "npc.yml"));
        getServer().getPluginManager().registerEvents(this, this);
        comando("npc", this::comandoNpc, (s, a) -> {
            if (a.length == 1) {
                return List.of("crea", "rimuovi", "lista");
            }
            return a.length == 2 && a[0].equalsIgnoreCase("crea") ? tipi() : List.of();
        });
        comando("westnpc", (sender, a) -> {
            if (a.length == 1 && a[0].equalsIgnoreCase("reload")) {
                ricaricaTutto();
                sender.sendMessage(testo("<prefisso><green>Configurazione ricaricata!"));
            } else {
                comandoNpc(sender, a);
            }
        }, (s, a) -> a.length == 1 ? List.of("reload") : List.of());
        getServer().getScheduler().runTaskTimer(this, this::cura, 20L, 40L);
    }

    @Override
    public void onDisable() {
        togliTutti();
    }

    @Override
    protected void ricarica() {
        togliTutti();
    }

    private void togliTutti() {
        presenti.values().forEach(Villager::remove);
        presenti.clear();
        cartelli.values().forEach(lista -> lista.forEach(TextDisplay::remove));
        cartelli.clear();
    }

    /** Toglie un personaggio dal mondo insieme al suo cartello. */
    private void togli(String id) {
        Villager vecchio = presenti.remove(id);
        if (vecchio != null) {
            vecchio.remove();
        }
        List<TextDisplay> cartello = cartelli.remove(id);
        if (cartello != null) {
            cartello.forEach(TextDisplay::remove);
        }
    }

    /** "Nome" sopra e "Clicca npc" sotto, fermi come un'insegna. */
    private void cartello(String id, String tipo, Location l) {
        List<TextDisplay> vecchio = cartelli.get(id);
        if (vecchio != null && vecchio.stream().allMatch(TextDisplay::isValid)) {
            return;
        }
        if (vecchio != null) {
            vecchio.forEach(TextDisplay::remove);
        }
        Component testo = null;
        for (String riga : getConfig().getStringList("cartello.righe")) {
            Component c = scritta(riga, val("nome", getConfig().getString("npc." + tipo + ".nome", tipo)));
            testo = testo == null ? c : testo.append(Component.newline()).append(c);
        }
        if (testo == null) {
            return;
        }
        Location sopra = l.clone().add(0, getConfig().getDouble("cartello.altezza", 2.15), 0);
        cartelli.put(id, Ologrammi.fronteRetro(sopra, (float) getConfig().getDouble("cartello.grandezza", 1.0),
                testo, t -> {
                }));
    }

    private List<String> tipi() {
        ConfigurationSection s = getConfig().getConfigurationSection("npc");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    private Location posto(String id) {
        String base = "npc." + id + ".";
        World mondo = getServer().getWorld(dati.yml().getString(base + "mondo", ""));
        if (mondo == null) {
            return null;
        }
        return new Location(mondo, dati.yml().getDouble(base + "x"), dati.yml().getDouble(base + "y"),
                dati.yml().getDouble(base + "z"), (float) dati.yml().getDouble(base + "yaw"), 0f);
    }

    /** Ricrea chi manca nei chunk caricati e riporta al posto chi è stato spinto via. */
    private void cura() {
        ConfigurationSection s = dati.yml().getConfigurationSection("npc");
        if (s == null) {
            return;
        }
        for (String id : s.getKeys(false)) {
            Location l = posto(id);
            String tipo = dati.yml().getString("npc." + id + ".tipo", "");
            if (l == null || !tipi().contains(tipo)
                    || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                continue;
            }
            cartello(id, tipo, l);
            Villager presente = presenti.get(id);
            if (presente != null && presente.isValid()) {
                if (!presente.getWorld().equals(l.getWorld())
                        || presente.getLocation().distanceSquared(l) > 0.25) {
                    presente.teleport(l);
                }
                continue;
            }
            presenti.put(id, crea(l, tipo));
        }
    }

    private Villager crea(Location l, String tipo) {
        String base = "npc." + tipo + ".";
        return l.getWorld().spawn(l, Villager.class, v -> {
            v.setPersistent(false);
            v.setAI(false);
            v.setSilent(true);
            v.setCollidable(false);
            v.setRemoveWhenFarAway(false);
            v.setAdult();
            v.setVillagerType(l.getWorld().getEnvironment() == World.Environment.NORMAL
                    ? Villager.Type.DESERT : Villager.Type.PLAINS);
            v.setProfession(Mestiere.leggi(getConfig().getString(base + "professione")));
            // con esperienza il mestiere non si perde
            v.setVillagerExperience(1);
            // il nome sta nel cartello fermo, non sopra la testa
            v.setCustomNameVisible(false);
            v.setRotation(l.getYaw(), 0f);
            v.getPersistentDataContainer().set(segno, PersistentDataType.STRING, tipo);
        });
    }

    private String tipoDi(Entity entita) {
        return entita.getPersistentDataContainer().get(segno, PersistentDataType.STRING);
    }

    private void salvaNpc(String id, String tipo, Location l, float yaw) {
        String base = "npc." + id + ".";
        dati.yml().set(base + "tipo", tipo);
        dati.yml().set(base + "mondo", l.getWorld().getName());
        dati.yml().set(base + "x", l.getX());
        dati.yml().set(base + "y", l.getY());
        dati.yml().set(base + "z", l.getZ());
        dati.yml().set(base + "yaw", (double) yaw);
        dati.salva();
        togli(id);
        cura();
    }

    private void comandoNpc(CommandSender sender, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (azione.equals("lista")) {
            invia(sender, "lista", val("tipi", String.join(", ", tipi())));
        } else if (azione.equals("crea") && (args.length == 2 || args.length == 7)) {
            String tipo = args[1].toLowerCase(Locale.ROOT);
            if (!tipi().contains(tipo)) {
                invia(sender, "tipo-sconosciuto", val("tipi", String.join(", ", tipi())));
            } else if (args.length == 7) {
                // /npc crea TIPO MONDO X Y Z YAW: usata anche da WestLobby
                World mondo = getServer().getWorld(args[2]);
                try {
                    if (mondo != null) {
                        Location l = new Location(mondo, Double.parseDouble(args[3]),
                                Double.parseDouble(args[4]), Double.parseDouble(args[5]));
                        // stesso nome per lo stesso mondo: rifarlo non crea doppioni
                        salvaNpc("f_" + tipo + "_" + mondo.getName(), tipo, l, Float.parseFloat(args[6]));
                        invia(sender, "creato", val("tipo", tipo));
                        return;
                    }
                } catch (NumberFormatException e) {
                    // coordinate scritte male: si mostra l'uso
                }
                invia(sender, "uso");
            } else if (sender instanceof Player p) {
                Location l = p.getLocation();
                // il personaggio guarda nella stessa direzione di chi lo crea
                salvaNpc("n" + System.currentTimeMillis(), tipo, l, l.getYaw());
                invia(p, "creato", val("tipo", tipo));
            } else {
                invia(sender, "uso");
            }
        } else if (azione.equals("pulisci") && args.length == 2 && !(sender instanceof Player)) {
            // usata da WestLobby quando ricostruisce lo spawn
            ConfigurationSection s = dati.yml().getConfigurationSection("npc");
            if (s != null) {
                for (String id : new ArrayList<>(s.getKeys(false))) {
                    if (args[1].equals(dati.yml().getString("npc." + id + ".mondo"))) {
                        dati.yml().set("npc." + id, null);
                        togli(id);
                    }
                }
                dati.salva();
            }
        } else if (azione.equals("rimuovi") && sender instanceof Player p) {
            String vicino = null;
            double migliore = 16;
            ConfigurationSection s = dati.yml().getConfigurationSection("npc");
            if (s != null) {
                for (String id : s.getKeys(false)) {
                    Location l = posto(id);
                    if (l != null && l.getWorld().equals(p.getWorld())
                            && l.distanceSquared(p.getLocation()) <= migliore) {
                        migliore = l.distanceSquared(p.getLocation());
                        vicino = id;
                    }
                }
            }
            if (vicino == null) {
                invia(p, "nessuno-vicino");
                return;
            }
            dati.yml().set("npc." + vicino, null);
            dati.salva();
            togli(vicino);
            invia(p, "rimosso");
        } else {
            invia(sender, "uso");
        }
    }

    /** Esegue il comando come se lo scrivesse il giocatore (combattimento e blocchi compresi). */
    private void usa(Player p, String tipo) {
        long adesso = System.currentTimeMillis();
        if (adesso - ultimiClic.getOrDefault(p.getUniqueId(), 0L) < 500) {
            return;
        }
        ultimiClic.put(p.getUniqueId(), adesso);
        String comando = getConfig().getString("npc." + tipo + ".comando", "");
        if (comando.isBlank()) {
            return;
        }
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
        // al tick dopo: il clic sul personaggio deve essere già concluso
        getServer().getScheduler().runTask(this, () -> {
            if (!p.isOnline()) {
                return;
            }
            PlayerCommandPreprocessEvent controllo = new PlayerCommandPreprocessEvent(p, "/" + comando);
            getServer().getPluginManager().callEvent(controllo);
            if (!controllo.isCancelled()) {
                p.performCommand(controllo.getMessage().substring(1));
            }
        });
    }

    @EventHandler(priority = EventPriority.LOW)
    public void clic(PlayerInteractEntityEvent event) {
        String tipo = tipoDi(event.getRightClicked());
        if (tipo == null) {
            return;
        }
        // niente schermata di scambio del villager, targhette o guinzagli
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            usa(event.getPlayer(), tipo);
        }
    }

    // vale anche il clic sinistro (il danno è annullato sotto); HIGH così si vede anche se un'altra protezione l'ha già annullato
    @EventHandler(priority = EventPriority.HIGH)
    public void colpito(EntityDamageByEntityEvent event) {
        String tipo = tipoDi(event.getEntity());
        if (tipo != null && event.getDamager() instanceof Player p) {
            usa(p, tipo);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void danno(EntityDamageEvent event) {
        if (tipoDi(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void bersaglio(EntityTargetEvent event) {
        if (event.getTarget() != null && tipoDi(event.getTarget()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void trasforma(EntityTransformEvent event) {
        if (tipoDi(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void sale(VehicleEnterEvent event) {
        if (tipoDi(event.getEntered()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        ultimiClic.remove(event.getPlayer().getUniqueId());
    }
}
