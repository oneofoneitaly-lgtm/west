package it.westsmp.common;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

/** Base comune dei plugin WestSMP: config, messaggi e comandi. */
public abstract class WestPlugin extends JavaPlugin {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        aggiornaConfig();
        try {
            avvia();
        } catch (RuntimeException e) {
            // per esempio un file di dati illeggibile: meglio spegnersi che sovrascriverlo
            getLogger().log(Level.SEVERE, "Avvio non riuscito: plugin disattivato, nessun dato modificato.", e);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    /**
     * Se il config sul server è di una versione vecchia lo mette da parte
     * (config-vecchio.yml) e crea quello nuovo.
     */
    private void aggiornaConfig() {
        InputStream interno = getResource("config.yml");
        if (interno == null) {
            return;
        }
        int nuova;
        try (Reader lettore = new InputStreamReader(interno, StandardCharsets.UTF_8)) {
            nuova = YamlConfiguration.loadConfiguration(lettore).getInt("versione", 1);
        } catch (IOException e) {
            getLogger().warning("Impossibile leggere il config interno: " + e.getMessage());
            return;
        }
        File file = new File(getDataFolder(), "config.yml");
        if (YamlConfiguration.loadConfiguration(file).getInt("versione", 1) >= nuova) {
            return;
        }
        try {
            Files.move(file.toPath(), new File(getDataFolder(), "config-vecchio.yml").toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            getLogger().warning("Impossibile aggiornare il config: " + e.getMessage());
            return;
        }
        saveDefaultConfig();
        reloadConfig();
        getLogger().info("Config aggiornato: quello precedente è in config-vecchio.yml");
    }

    /** Registrazione di eventi e comandi del plugin. */
    protected abstract void avvia();

    /** Chiamato dopo /<plugin> reload. */
    protected void ricarica() {
    }

    public final void ricaricaTutto() {
        reloadConfig();
        ricarica();
    }

    /** Trasforma un testo del config in componente, applicando il font. */
    public Component testo(String grezzo, TagResolver... segnaposto) {
        String s = grezzo == null ? "" : senzaFregi(grezzo);
        String prefisso = getConfig().getString("prefisso", "");
        if (getConfig().getBoolean("piccole-maiuscole", true)) {
            s = Font.piccolo(s);
            prefisso = Font.piccolo(prefisso);
        }
        TagResolver tutti = TagResolver.resolver(
                TagResolver.resolver(segnaposto),
                Placeholder.component("prefisso", MINI.deserialize(prefisso)));
        return MINI.deserialize(s, tutti);
    }

    /** Toglie freccette e spunte rimaste nelle configurazioni create dalle versioni precedenti. */
    static String senzaFregi(String s) {
        for (String fregio : new String[]{"\u25B8 ", " \u25B8", "\u2714 ", "\u2716 "}) {
            s = s.replace(fregio, "");
        }
        return s;
    }

    /** Come {@link #testo} ma senza il font piccolo: per cartelli e scritte fluttuanti. */
    public Component scritta(String grezzo, TagResolver... segnaposto) {
        return MINI.deserialize(grezzo == null ? "" : grezzo, segnaposto);
    }

    /** Messaggio preso da "messaggi.chiave" nel config. */
    public Component messaggio(String chiave, TagResolver... segnaposto) {
        // senza il secondo argomento valgono anche i messaggi nuovi non ancora presenti nel config del server
        String grezzo = getConfig().getString("messaggi." + chiave);
        return testo(grezzo != null ? grezzo : "<red>Messaggio mancante: " + chiave, segnaposto);
    }

    /** Invia un messaggio; se nel config è vuoto non invia nulla. */
    public void invia(CommandSender destinatario, String chiave, TagResolver... segnaposto) {
        String grezzo = getConfig().getString("messaggi." + chiave);
        if (grezzo != null && grezzo.isEmpty()) {
            return;
        }
        destinatario.sendMessage(messaggio(chiave, segnaposto));
    }

    public List<Component> righe(String percorso, TagResolver... segnaposto) {
        List<Component> lista = new ArrayList<>();
        for (String riga : getConfig().getStringList(percorso)) {
            lista.add(testo(riga, segnaposto));
        }
        return lista;
    }

    /** Segnaposto di testo semplice: il valore non viene convertito né interpretato. */
    public static TagResolver val(String nome, Object valore) {
        return Placeholder.unparsed(nome, String.valueOf(valore));
    }

    /** Comando eseguibile anche da console, con suggerimenti per il tasto Tab. */
    protected void comando(String nome, Azione azione, Suggerimenti suggerimenti) {
        comando(nome, new TabExecutor() {
            @Override
            public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
                azione.esegui(sender, args);
                return true;
            }

            @Override
            public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
                List<String> proposte = suggerimenti.per(sender, args);
                if (proposte == null) {
                    return null; // Bukkit propone i nomi dei giocatori
                }
                String scritto = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
                return proposte.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(scritto)).toList();
            }
        });
    }

    /** Comando riservato ai giocatori. */
    protected void comandoGiocatore(String nome, AzioneGiocatore azione, Suggerimenti suggerimenti) {
        comando(nome, (sender, args) -> {
            if (sender instanceof Player p) {
                azione.esegui(p, args);
            } else {
                sender.sendMessage(testo("<prefisso><red>Solo i giocatori possono usare questo comando."));
            }
        }, suggerimenti);
    }

    @FunctionalInterface
    public interface Azione {
        void esegui(CommandSender sender, String[] args);
    }

    @FunctionalInterface
    public interface AzioneGiocatore {
        void esegui(Player giocatore, String[] args);
    }

    @FunctionalInterface
    public interface Suggerimenti {
        List<String> per(CommandSender sender, String[] args);
    }

    /** Messaggio inviato a tutti. */
    public void annuncia(String chiave, TagResolver... segnaposto) {
        String grezzo = getConfig().getString("messaggi." + chiave);
        if (grezzo == null || !grezzo.isEmpty()) {
            getServer().broadcast(messaggio(chiave, segnaposto));
        }
    }

    /** Esegue dalla console i comandi di un premio; {player} diventa il nome del giocatore. */
    public void esegui(List<String> comandi, String giocatore) {
        for (String comando : comandi) {
            getServer().dispatchCommand(getServer().getConsoleSender(),
                    comando.replace("{player}", giocatore));
        }
    }

    /** Dà il premio scritto nel config in "percorso": soldi e comandi. */
    public void premia(String percorso, Player p) {
        double soldi = getConfig().getDouble(percorso + ".soldi");
        if (soldi > 0) {
            Soldi.aggiungi(p, soldi);
        }
        esegui(getConfig().getStringList(percorso + ".comandi"), p.getName());
    }

    protected void comando(String nome, TabExecutor esecutore) {
        PluginCommand comando = getCommand(nome);
        if (comando == null) {
            getLogger().warning("Comando non dichiarato in plugin.yml: " + nome);
            return;
        }
        comando.setExecutor(esecutore);
        comando.setTabCompleter(esecutore);
    }
}
