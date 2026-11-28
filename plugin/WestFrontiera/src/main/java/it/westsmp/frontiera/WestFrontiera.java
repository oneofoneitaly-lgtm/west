package it.westsmp.frontiera;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.Listener;

import java.io.File;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Mercante itinerante, boss settimanale, cacce al tesoro e gare di pesca. */
public final class WestFrontiera extends WestPlugin {

    private Dati dati;
    private Mercante mercante;
    private Boss boss;
    private Pesca pesca;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "frontiera.yml"));
        mercante = new Mercante(this, dati);
        boss = new Boss(this, dati);
        Tesori tesori = new Tesori(this, dati);
        pesca = new Pesca(this);
        for (Listener l : List.of(mercante, boss, tesori, pesca, new Gui.Gestore(this))) {
            getServer().getPluginManager().registerEvents(l, this);
        }
        comando("mercante", mercante::comando, (s, a) -> a.length == 1 && s.hasPermission("westfrontiera.admin")
                ? List.of("arriva", "via", "posizione") : List.of());
        comando("boss", boss::comando, (s, a) -> a.length == 1 && s.hasPermission("westfrontiera.admin")
                ? List.of("evoca", "via", "posizione") : List.of());
        comandoGiocatore("tesoro", tesori::comando, (s, a) -> a.length == 1 ? List.of("abbandona") : List.of());
        comando("pesca", pesca::comando, (s, a) -> a.length == 1 && s.hasPermission("westfrontiera.admin")
                ? List.of("avvia", "ferma") : List.of());
        comando("westfrontiera", new it.westsmp.common.ComandoReload(this));
        getServer().getScheduler().runTaskTimer(this, () -> {
            mercante.tic();
            boss.tic();
            pesca.tic();
        }, 100L, 20L);
        getServer().getScheduler().runTaskTimer(this, tesori::guida, 20L, 10L);
    }

    @Override
    public void onDisable() {
        if (mercante == null) {
            return;
        }
        mercante.parti(false);
        boss.ferma();
        pesca.ferma();
        Gui.chiudiTutti();
    }

    private World principale() {
        World scelto = getServer().getWorld(getConfig().getString("mondo", "world"));
        return scelto != null ? scelto : getServer().getWorlds().get(0);
    }

    void salvaPosto(String chiave, Location l) {
        dati.yml().set(chiave, l.getWorld().getName() + ";" + l.getX() + ";" + l.getY() + ";" + l.getZ()
                + ";" + l.getYaw());
        dati.salva();
    }

    private Location leggiPosto(String chiave) {
        String testo = chiave == null ? null : dati.yml().getString(chiave);
        if (testo == null) {
            return null;
        }
        String[] v = testo.split(";");
        World mondo = v.length == 5 ? getServer().getWorld(v[0]) : null;
        return mondo == null ? null : new Location(mondo, Double.parseDouble(v[1]), Double.parseDouble(v[2]),
                Double.parseDouble(v[3]), Float.parseFloat(v[4]), 0f);
    }

    /** Il posto salvato, altrimenti vicino allo spawn del mondo di gioco. */
    Location posto(String chiave, int dx, int dz) {
        Location salvato = leggiPosto(chiave);
        if (salvato != null) {
            return salvato;
        }
        World mondo = principale();
        Location spawn = mondo.getSpawnLocation();
        Block cima = mondo.getHighestBlockAt(spawn.getBlockX() + dx, spawn.getBlockZ() + dz);
        return new Location(mondo, cima.getX() + 0.5, cima.getY() + 1, cima.getZ() + 0.5);
    }

    /**
     * Cerca un punto all'aperto e all'asciutto fra due distanze dallo spawn (o
     * restituisce quello salvato). La risposta arriva più tardi; null = non trovato.
     */
    void trovaPosto(String chiave, int minimo, int massimo, Consumer<Location> risposta) {
        Location salvato = leggiPosto(chiave);
        if (salvato != null) {
            risposta.accept(salvato);
            return;
        }
        cerca(principale(), minimo, massimo, 12, risposta);
    }

    private void cerca(World mondo, int minimo, int massimo, int tentativi, Consumer<Location> risposta) {
        if (tentativi <= 0) {
            risposta.accept(null);
            return;
        }
        ThreadLocalRandom caso = ThreadLocalRandom.current();
        double angolo = caso.nextDouble(Math.PI * 2);
        double distanza = caso.nextDouble(minimo, massimo);
        Location spawn = mondo.getSpawnLocation();
        int x = spawn.getBlockX() + (int) (Math.cos(angolo) * distanza);
        int z = spawn.getBlockZ() + (int) (Math.sin(angolo) * distanza);
        if (!mondo.getWorldBorder().isInside(new Location(mondo, x + 0.5, 64, z + 0.5))) {
            cerca(mondo, Math.min(minimo, 100), Math.max(150, massimo / 2), tentativi - 1, risposta);
            return;
        }
        mondo.getChunkAtAsync(x >> 4, z >> 4).whenComplete((chunk, errore) ->
                getServer().getScheduler().runTask(this, () -> {
                    Block cima = errore == null ? mondo.getHighestBlockAt(x, z) : null;
                    if (cima == null || cima.isLiquid() || cima.getType() == Material.CACTUS
                            || !cima.getType().isSolid() || cima.getType().name().endsWith("_LEAVES")) {
                        cerca(mondo, minimo, massimo, tentativi - 1, risposta);
                    } else {
                        risposta.accept(new Location(mondo, x + 0.5, cima.getY() + 1, z + 0.5));
                    }
                }));
    }
}
