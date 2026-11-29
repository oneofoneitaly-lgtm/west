package it.westsmp.arene;

import it.westsmp.common.Contatori;
import it.westsmp.common.Dati;
import it.westsmp.common.Ologrammi;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Il percorso di salti accanto all'isola della lobby, a tempo. */
final class Parkour implements Listener {

    private static final class Prova {
        int preso;
        long inizio;
    }

    private final WestArene plugin;
    private final Dati dati;
    private List<Piante.Piattaforma> percorso;
    private final Map<UUID, Prova> prove = new HashMap<>();
    private final List<UUID> riportati = new ArrayList<>();
    private final List<TextDisplay> classifica = new ArrayList<>();

    Parkour(WestArene plugin, Dati dati) {
        this.plugin = plugin;
        this.dati = dati;
        this.percorso = Piante.parkour(centroX(), centroZ());
    }

    private int centroX() {
        return dati.yml().getInt("parkour-centro.x", Piante.CENTRO_X);
    }

    private int centroZ() {
        return dati.yml().getInt("parkour-centro.z", Piante.CENTRO_Z);
    }

    /** Sposta il percorso (lo chiede la lobby quando ricostruisce lo spawn) e lo rifà. */
    void sposta(int x, int z) {
        World mondo = lobby();
        if (mondo == null) {
            return;
        }
        if (costruito() && (x != centroX() || z != centroZ())) {
            // via le piattaforme vecchie, ma solo se sono ancora le sue
            for (Piante.Piattaforma p : percorso) {
                for (int dx = -p.meta(); dx <= p.meta(); dx++) {
                    for (int dz = -p.meta(); dz <= p.meta(); dz++) {
                        org.bukkit.block.Block b = mondo.getBlockAt(p.x() + dx, Piante.QUOTA + p.y(), p.z() + dz);
                        if (b.getType() == Material.matchMaterial(p.blocco())) {
                            b.setType(Material.AIR, false);
                        }
                    }
                }
            }
        }
        dati.yml().set("parkour-centro.x", x);
        dati.yml().set("parkour-centro.z", z);
        dati.salva();
        percorso = Piante.parkour(x, z);
        prove.clear();
        spegni();
        costruisci(true);
    }

    private World lobby() {
        return plugin.getServer().getWorld(plugin.getConfig().getString("parkour.mondo", "spawnsmp"));
    }

    private boolean costruito() {
        return dati.yml().getBoolean("parkour-costruito", false);
    }

    private Location sopra(World mondo, int i) {
        Piante.Piattaforma p = percorso.get(i);
        Piante.Piattaforma avanti = percorso.get(Math.min(i + 1, percorso.size() - 1));
        float guarda = (float) Math.toDegrees(Math.atan2(-(avanti.x() - p.x()), avanti.z() - p.z()));
        return new Location(mondo, p.x() + 0.5, Piante.QUOTA + p.y() + 1, p.z() + 0.5, guarda, 0f);
    }

    void costruisci(boolean rifai) {
        World mondo = lobby();
        if (mondo == null || costruito() && !rifai) {
            return;
        }
        Piante.Piattaforma primo = percorso.get(0);
        if (!rifai && !mondo.getBlockAt(primo.x(), Piante.QUOTA + primo.y(), primo.z()).getType().isAir()) {
            plugin.getLogger().warning("Dove va il parkour c'è già qualcosa: /westarene parkour per forzare.");
            return;
        }
        for (Piante.Piattaforma p : percorso) {
            for (int dx = -p.meta(); dx <= p.meta(); dx++) {
                for (int dz = -p.meta(); dz <= p.meta(); dz++) {
                    mondo.getBlockAt(p.x() + dx, Piante.QUOTA + p.y(), p.z() + dz).setBlockData(
                            plugin.getServer().createBlockData("minecraft:" + p.blocco()), false);
                }
            }
        }
        dati.yml().set("parkour-costruito", true);
        dati.salva();
    }

    void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (azione.equals("classifica")) {
            plugin.invia(p, "classifica-parkour");
            List<String> righe = migliori();
            int posto = 0;
            for (String id : righe) {
                plugin.invia(p, "classifica-tempo-riga", WestArene.val("posto", ++posto),
                        WestArene.val("giocatore", dati.yml().getString("parkour." + id + ".nome", "?")),
                        WestArene.val("tempo", secondi(dati.yml().getLong("parkour." + id + ".tempo"))));
            }
            if (righe.isEmpty()) {
                plugin.invia(p, "classifica-vuota");
            }
            return;
        }
        if (azione.equals("esci")) {
            plugin.invia(p, prove.remove(p.getUniqueId()) != null ? "parkour-fermato" : "non-in-gioco");
            return;
        }
        World mondo = lobby();
        if (mondo == null || !costruito() || plugin.sessioni().occupato(p)) {
            plugin.invia(p, "non-pronto");
            return;
        }
        prove.remove(p.getUniqueId());
        if (p.teleport(sopra(mondo, 0))) {
            p.setFallDistance(0);
            plugin.invia(p, "parkour-arrivato");
        }
    }

    private static String secondi(long millisecondi) {
        return String.format(Locale.ITALY, "%.2fs", millisecondi / 1000.0);
    }

    private static boolean regolare(Player p) {
        GameMode modo = p.getGameMode();
        return (modo == GameMode.SURVIVAL || modo == GameMode.ADVENTURE) && !p.getAllowFlight()
                && !p.isGliding() && !p.hasPotionEffect(PotionEffectType.SPEED)
                && !p.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                && !p.hasPotionEffect(PotionEffectType.LEVITATION)
                && !p.hasPotionEffect(PotionEffectType.SLOW_FALLING);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void muove(PlayerMoveEvent event) {
        Location a = event.getTo();
        double x = a.getX();
        double z = a.getZ();
        Player p = event.getPlayer();
        Prova prova = prove.get(p.getUniqueId());
        // controllo veloce: lontano dalla spirale non serve guardare altro
        if (prova == null && (Math.abs(x - centroX()) > Piante.RAGGIO + 4
                || Math.abs(z - centroZ()) > Piante.RAGGIO + 4)) {
            return;
        }
        if (!a.getWorld().equals(lobby()) || !costruito()) {
            return;
        }
        double y = a.getY() - Piante.QUOTA;
        int tappa = Piante.tappa(percorso, x, y, z);
        if (tappa == 0) {
            if (!regolare(p)) {
                if (prova != null || event.hasChangedBlock()) {
                    prove.remove(p.getUniqueId());
                    p.sendActionBar(plugin.messaggio("parkour-irregolare"));
                }
                return;
            }
            if (prova == null) {
                prova = new Prova();
                prove.put(p.getUniqueId(), prova);
                plugin.invia(p, "parkour-pronto");
            }
            // il tempo parte quando si lascia la partenza
            prova.preso = 0;
            prova.inizio = System.currentTimeMillis();
            return;
        }
        if (prova == null) {
            return;
        }
        if (!regolare(p)) {
            prove.remove(p.getUniqueId());
            plugin.invia(p, "parkour-irregolare");
            return;
        }
        if (y < percorso.get(Piante.CHECKPOINT[prova.preso]).y() - 3) {
            Location torna = sopra(a.getWorld(), Piante.CHECKPOINT[prova.preso]);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && prove.containsKey(p.getUniqueId())) {
                    riportati.add(p.getUniqueId());
                    p.teleport(torna);
                    p.setFallDistance(0);
                    riportati.remove(p.getUniqueId());
                }
            });
            return;
        }
        int nuovo = Piante.avanza(prova.preso, tappa);
        if (nuovo == Piante.SALTI) {
            arrivo(p, System.currentTimeMillis() - prova.inizio);
        } else if (nuovo != prova.preso) {
            prova.preso = nuovo;
            plugin.invia(p, "parkour-checkpoint", WestArene.val("numero", nuovo));
            p.playSound(a, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        } else {
            p.sendActionBar(plugin.messaggio("parkour-barra",
                    WestArene.val("tempo", secondi(System.currentTimeMillis() - prova.inizio))));
        }
    }

    private void arrivo(Player p, long tempo) {
        prove.remove(p.getUniqueId());
        // sotto questo tempo non è possibile saltando
        if (tempo < 12_000L) {
            return;
        }
        plugin.invia(p, "parkour-finito", WestArene.val("tempo", secondi(tempo)));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        String base = "parkour." + p.getUniqueId();
        long record = dati.yml().getLong(base + ".tempo", Long.MAX_VALUE);
        if (tempo < record) {
            dati.yml().set(base + ".nome", p.getName());
            dati.yml().set(base + ".tempo", tempo);
            plugin.annuncia("parkour-record", WestArene.val("giocatore", p.getName()),
                    WestArene.val("tempo", secondi(tempo)));
        }
        // premio al massimo una volta al giorno
        long adesso = System.currentTimeMillis();
        if (adesso - dati.yml().getLong(base + ".premiato") >= 20 * 3_600_000L) {
            dati.yml().set(base + ".premiato", adesso);
            Contatori.aggiungi(p, "parkour", 1);
            plugin.premia("parkour.premio", p);
        }
        dati.salva();
    }

    private List<String> migliori() {
        ConfigurationSection tutti = dati.yml().getConfigurationSection("parkour");
        List<String> ids = tutti == null ? new ArrayList<>() : new ArrayList<>(tutti.getKeys(false));
        ids.removeIf(id -> tutti.getLong(id + ".tempo") <= 0);
        ids.sort(Comparator.comparingLong((String id) -> tutti.getLong(id + ".tempo")));
        return ids.subList(0, Math.min(10, ids.size()));
    }

    /** La classifica scritta accanto alla partenza. */
    void aggiorna() {
        World mondo = lobby();
        if (mondo == null || !costruito()) {
            return;
        }
        Location l = sopra(mondo, 0).add(-1.5, 2.2, 0);
        if (!mondo.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
            return;
        }
        Component testo = plugin.messaggio("parkour-cartello");
        int posto = 0;
        for (String id : migliori()) {
            testo = testo.append(Component.newline()).append(plugin.messaggio("classifica-tempo-riga",
                    WestArene.val("posto", ++posto),
                    WestArene.val("giocatore", dati.yml().getString("parkour." + id + ".nome", "?")),
                    WestArene.val("tempo", secondi(dati.yml().getLong("parkour." + id + ".tempo")))));
        }
        if (classifica.isEmpty() || !classifica.stream().allMatch(TextDisplay::isValid)) {
            spegni();
            l.setYaw(90f);
            classifica.addAll(Ologrammi.fronteRetro(l, 1f, testo, t -> {
            }));
        }
        Component scritto = testo;
        classifica.forEach(t -> t.text(scritto));
    }

    void spegni() {
        classifica.forEach(TextDisplay::remove);
        classifica.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teletrasporto(PlayerTeleportEvent event) {
        if (!riportati.contains(event.getPlayer().getUniqueId())
                && prove.remove(event.getPlayer().getUniqueId()) != null) {
            plugin.invia(event.getPlayer(), "parkour-fermato");
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        prove.remove(event.getPlayer().getUniqueId());
    }
}
