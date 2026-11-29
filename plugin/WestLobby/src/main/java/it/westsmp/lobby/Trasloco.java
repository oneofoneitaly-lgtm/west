package it.westsmp.lobby;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lo spawn dell'SMP prima si chiamava "lobby", adesso "spawnsmp" (la lobby è quella
 * d'ingresso). Una volta sola, prima che gli altri plugin leggano i loro file, rinomina
 * il mondo (con tutte le modifiche fatte a mano) e aggiorna chi lo cita: casse,
 * personaggi, classifiche, cartellone, zona AFK... Di ogni file cambiato resta una copia.
 */
final class Trasloco {

    static final String VECCHIO = "lobby";
    static final String NUOVO = "spawnsmp";

    private Trasloco() {
    }

    /**
     * @param mondi  la cartella che contiene i mondi
     * @param plugin la cartella plugins
     * @return vero se è stato fatto (o completato) il trasloco
     */
    static boolean esegui(File mondi, File plugin, Logger log) {
        File config = new File(plugin, "WestLobby/config.yml");
        String testo = leggi(config);
        // solo se il config è ancora quello di prima: un nome scelto a mano resta
        if (testo == null || !VECCHIO.equals(valore(testo, "mondo-lobby"))
                || VECCHIO.equalsIgnoreCase(valore(testo, "mondo-gioco"))
                || VECCHIO.equalsIgnoreCase(principale(mondi))) {
            return false;
        }
        File prima = new File(mondi, VECCHIO);
        File dopo = new File(mondi, NUOVO);
        if (prima.isDirectory()) {
            if (dopo.exists()) {
                log.warning("Ci sono sia il mondo '" + VECCHIO + "' sia '" + NUOVO + "': non tocco niente. "
                        + "Tieni quello giusto e scrivi il suo nome in mondo-lobby.");
                return false;
            }
            try {
                Files.move(prima.toPath(), dopo.toPath(), StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                log.warning("Non riesco a rinominare il mondo '" + VECCHIO + "': " + e);
                return false;
            }
        }
        Path copie = new File(plugin, "WestLobby/copia-prima-di-spawnsmp").toPath();
        boolean tutto = true;
        tutto &= cambia(plugin, "WestCasse/casse.yml", Trasloco::chiavi, copie, log);
        for (String file : new String[]{"WestNPC/npc.yml", "WestClassifiche/classifiche.yml",
                "WestRanghi/vip.yml", "WestPremi/premi.yml", "WestArene/config.yml",
                "WestStaff/staffmode.yml", "WestEventi/eventi.yml", "WestClan/guerre.yml"}) {
            tutto &= cambia(plugin, file, t -> valori(t, "mondo"), copie, log);
        }
        tutto &= cambia(plugin, "WestRTP/config.yml", t -> elenco(t, "dalla-lobby"), copie, log);
        tutto &= cambia(plugin, "WestPet/config.yml", t -> elenco(t, "mondi-vietati"), copie, log);
        tutto &= cambia(plugin, "WestMenu/config.yml", t -> elenco(t, "mondi-senza-case"), copie, log);
        // due frasi che dicevano ancora "lobby" per lo spawn
        tutto &= cambia(plugin, "WestChat/config.yml",
                s -> s.replace("sulle casse in lobby", "sulle casse allo spawn"), copie, log);
        tutto &= cambia(plugin, "WestMenu/config.yml",
                s -> s.replace("Torna sull'isola", "Torna nella lobby"), copie, log);
        // le zone di WorldGuard sono in una cartella col nome del mondo
        File zone = new File(plugin, "WorldGuard/worlds/" + VECCHIO);
        File zoneNuove = new File(plugin, "WorldGuard/worlds/" + NUOVO);
        if (zone.isDirectory() && !zoneNuove.exists() && !zone.renameTo(zoneNuove)) {
            log.warning("Rinomina a mano la cartella " + zone);
        }
        // per ultimo: se qualcosa va storto si riprova al prossimo avvio
        if (tutto) {
            tutto = cambia(plugin, "WestLobby/config.yml", t -> valori(t, "mondo-lobby"), copie, log);
        }
        if (tutto) {
            log.info("Lo spawn dell'SMP ora si chiama '" + NUOVO + "': ci si va con /spawn.");
        }
        return tutto;
    }

    /** Il nome del mondo principale, da server.properties. */
    private static String principale(File mondi) {
        String testo = leggi(new File(mondi, "server.properties"));
        if (testo != null) {
            Matcher m = Pattern.compile("(?m)^level-name\\s*=\\s*(.*?)\\s*$").matcher(testo);
            if (m.find()) {
                return m.group(1);
            }
        }
        return "world";
    }

    private static String leggi(File file) {
        try {
            return file.isFile() ? Files.readString(file.toPath(), StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static boolean cambia(File plugin, String nome, UnaryOperator<String> come, Path copie, Logger log) {
        File file = new File(plugin, nome);
        if (!file.isFile()) {
            return true;
        }
        try {
            String prima = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            String dopo = come.apply(prima);
            if (dopo.equals(prima)) {
                return true;
            }
            Files.createDirectories(copie);
            Path copia = copie.resolve(nome.replace('/', '_'));
            if (!Files.exists(copia)) {
                Files.copy(file.toPath(), copia);
            }
            Path nuovo = file.toPath().resolveSibling(file.getName() + ".tmp");
            Files.writeString(nuovo, dopo, StandardCharsets.UTF_8);
            Files.move(nuovo, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException | RuntimeException e) {
            log.warning("Non riesco ad aggiornare " + nome + ": " + e);
            return false;
        }
    }

    // ---------------- le modifiche al testo ----------------

    /** Il valore di "chiave: valore" (anche tra virgolette), oppure null. */
    static String valore(String testo, String chiave) {
        Matcher m = Pattern.compile("(?m)^\\s*" + Pattern.quote(chiave)
                + ":[ \\t]*([\"']?)([^\"'#\\r\\n]*?)\\1[ \\t]*(?:#.*)?\\r?$").matcher(testo);
        return m.find() ? m.group(2) : null;
    }

    /** "chiave: lobby" diventa "chiave: spawnsmp". */
    static String valori(String testo, String chiave) {
        return Pattern.compile("(?m)^([ \\t]*" + Pattern.quote(chiave) + ":[ \\t]*)([\"']?)" + VECCHIO
                + "\\2(?=[ \\t]*(?:#.*)?\\r?$)").matcher(testo).replaceAll("$1$2" + NUOVO + "$2");
    }

    /** Le posizioni scritte come "lobby;x;y;z": tipo. */
    static String chiavi(String testo) {
        return Pattern.compile("(?m)^([ \\t]*[\"']?)" + VECCHIO + ";").matcher(testo)
                .replaceAll("$1" + NUOVO + ";");
    }

    /** Dentro l'elenco "chiave" (su una riga o su più righe) "lobby" diventa "spawnsmp". */
    static String elenco(String testo, String chiave) {
        Pattern intestazione = Pattern.compile("^([ \\t]*)" + Pattern.quote(chiave) + ":(.*)$");
        Pattern voce = Pattern.compile("^([ \\t]*-[ \\t]*)([\"']?)" + VECCHIO + "\\2([ \\t]*(?:#.*)?\\r?)$");
        List<String> righe = new ArrayList<>();
        boolean dentro = false;
        for (String riga : testo.split("\n", -1)) {
            Matcher inizio = intestazione.matcher(riga.replace("\r", ""));
            if (inizio.matches()) {
                String resto = inizio.group(2);
                dentro = resto.isBlank() || resto.trim().startsWith("#");
                if (resto.trim().startsWith("[")) {
                    int due = riga.indexOf(':') + 1;
                    riga = riga.substring(0, due) + riga.substring(due)
                            .replaceAll("(?<=[\\[,])([ \\t]*[\"']?)" + VECCHIO + "(?=[\"']?[ \\t]*[,\\]])",
                                    "$1" + NUOVO);
                }
            } else if (dentro) {
                Matcher m = voce.matcher(riga);
                if (m.matches()) {
                    riga = m.group(1) + m.group(2) + NUOVO + m.group(2) + m.group(3);
                } else if (!riga.isBlank() && !riga.trim().startsWith("-") && !riga.trim().startsWith("#")) {
                    dentro = false;
                }
            }
            righe.add(riga);
        }
        return String.join("\n", righe);
    }
}
