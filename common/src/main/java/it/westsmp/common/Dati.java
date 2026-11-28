package it.westsmp.common;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Un file .yml di dati. Se esiste ma non si legge viene lanciata un'eccezione:
 * meglio fermarsi che sovrascrivere i dati dei giocatori.
 */
public final class Dati {

    private final File file;
    private YamlConfiguration yml = new YamlConfiguration();

    private Dati(File file) {
        this.file = file;
    }

    public static Dati apri(File file) {
        Dati dati = new Dati(file);
        if (file.exists()) {
            try {
                dati.yml.load(file);
            } catch (IOException | InvalidConfigurationException e) {
                throw new IllegalStateException("File illeggibile: " + file.getName(), e);
            }
        }
        return dati;
    }

    public YamlConfiguration yml() {
        return yml;
    }

    /** Scrive su un file temporaneo e poi lo sostituisce. */
    public boolean salva() {
        try {
            Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
            File temporaneo = new File(file.getPath() + ".tmp");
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
