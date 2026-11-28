package it.westsmp.tombe;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Salva le tombe su tombe.yml; ogni modifica viene scritta subito. */
final class Archivio {

    private final File file;
    private final Map<UUID, Tomba> tombe = new LinkedHashMap<>();

    Archivio(File cartella) {
        this.file = new File(cartella, "tombe.yml");
    }

    void carica() throws IOException, InvalidConfigurationException {
        tombe.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yml = new YamlConfiguration();
        yml.load(file);
        ConfigurationSection sezione = yml.getConfigurationSection("tombe");
        if (sezione == null) {
            return;
        }
        for (String chiave : sezione.getKeys(false)) {
            ConfigurationSection s = sezione.getConfigurationSection(chiave);
            if (s == null) {
                continue;
            }
            List<ItemStack> oggetti = new ArrayList<>();
            for (Object o : s.getList("oggetti", List.of())) {
                if (!(o instanceof ItemStack item)) {
                    throw new InvalidConfigurationException("Oggetto illeggibile nella tomba " + chiave);
                }
                oggetti.add(item);
            }
            UUID id = UUID.fromString(chiave);
            tombe.put(id, new Tomba(id, UUID.fromString(s.getString("proprietario", "")),
                    s.getString("nome", "?"), s.getString("mondo", "world"),
                    s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                    s.getLong("creata"), s.getInt("esperienza"), oggetti));
        }
        // copia di sicurezza, fatta solo se il file è stato letto correttamente
        Files.copy(file.toPath(), file.toPath().resolveSibling("tombe.yml.bak"),
                StandardCopyOption.REPLACE_EXISTING);
    }

    Tomba trova(UUID id) {
        return tombe.get(id);
    }

    Collection<Tomba> tutte() {
        return tombe.values();
    }

    /** Restituisce false (senza cambiare nulla) se il salvataggio fallisce. */
    boolean aggiungi(Tomba t) {
        tombe.put(t.id(), t);
        if (salva()) {
            return true;
        }
        tombe.remove(t.id());
        return false;
    }

    boolean rimuovi(Tomba t) {
        tombe.remove(t.id());
        if (salva()) {
            return true;
        }
        tombe.put(t.id(), t);
        return false;
    }

    private boolean salva() {
        try {
            YamlConfiguration yml = new YamlConfiguration();
            for (Tomba t : tombe.values()) {
                String base = "tombe." + t.id() + ".";
                yml.set(base + "proprietario", t.proprietario().toString());
                yml.set(base + "nome", t.nome());
                yml.set(base + "mondo", t.mondo());
                yml.set(base + "x", t.x());
                yml.set(base + "y", t.y());
                yml.set(base + "z", t.z());
                yml.set(base + "creata", t.creata());
                yml.set(base + "esperienza", t.esperienza());
                yml.set(base + "oggetti", t.oggetti());
            }
            Files.createDirectories(file.getParentFile().toPath());
            File temporaneo = new File(file.getParentFile(), "tombe.yml.tmp");
            yml.save(temporaneo);
            try {
                Files.move(temporaneo.toPath(), file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaneo.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            return false;
        }
    }
}
