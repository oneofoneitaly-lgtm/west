import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scarica Paper e i plugin base di WestSMP dalle fonti ufficiali (PaperMC e Modrinth).
 * Uso: java strumenti/Scarica.java server
 */
public class Scarica {

    static final String VERSIONE = "1.21.11";
    static final String AGENTE = "WestSMP-Scarica/1.0 (https://github.com/oneofoneitaly-lgtm)";
    static final String MODRINTH = System.getProperty("westsmp.modrinth", "https://api.modrinth.com");
    static final String PAPER = System.getProperty("westsmp.paper", "https://fill.papermc.io");

    /**
     * nome del progetto su Modrinth -> nome del file salvato; il terzo valore, se c'è,
     * è la piattaforma da scegliere quando il progetto pubblica un jar per ognuna
     */
    static final String[][] PLUGIN = {
            {"luckperms", "LuckPerms.jar"},
            {"vaultunlocked", "VaultUnlocked.jar"},
            {"essentialsx", "EssentialsX.jar"},
            {"lpc-free", "LPC.jar"},
            {"placeholderapi", "PlaceholderAPI.jar"},
            {"worldedit", "WorldEdit.jar"},
            {"worldguard", "WorldGuard.jar"},
            {"coreprotect", "CoreProtect.jar"},
            {"chunky", "Chunky.jar"},
            {"viaversion", "ViaVersion.jar"},
            // login con password per premium e non premium, e le loro skin
            {"authmereloaded", "AuthMe.jar", "paper"},
            {"skinsrestorer", "SkinsRestorer.jar"},
            // serve ad AuthMe per riconoscere i premium (/premium)
            {"packetevents", "PacketEvents.jar", "spigot"},
    };

    static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public static void main(String[] args) throws Exception {
        Path server = Path.of(args.length > 0 ? args[0] : "server");
        Path cartella = server.resolve("plugins");
        Files.createDirectories(cartella);
        List<String> errori = new ArrayList<>();

        try {
            paper(server.resolve("paper.jar"));
        } catch (Exception e) {
            errori.add("Paper: " + e.getMessage());
        }
        for (String[] p : PLUGIN) {
            try {
                modrinth(p[0], cartella.resolve(p[1]), p.length > 2 ? p[2] : null);
            } catch (Exception e) {
                errori.add(p[0] + ": " + e.getMessage());
            }
        }

        System.out.println();
        if (errori.isEmpty()) {
            System.out.println("Tutto scaricato!");
            return;
        }
        System.out.println("Non sono riuscito a scaricare:");
        errori.forEach(r -> System.out.println("  - " + r));
        System.exit(1);
    }

    static void paper(Path destinazione) throws Exception {
        Object risposta = json(PAPER + "/v3/projects/paper/versions/" + VERSIONE + "/builds");
        Map<?, ?> scelta = null;
        boolean stabile = false;
        for (Object o : lista(risposta)) {
            Map<?, ?> b = mappa(o);
            boolean s = "STABLE".equals(b.get("channel"));
            long id = ((Number) b.get("id")).longValue();
            if (scelta == null || (s && !stabile)
                    || (s == stabile && id > ((Number) scelta.get("id")).longValue())) {
                scelta = b;
                stabile = s;
            }
        }
        if (scelta == null) {
            throw new IOException("nessuna build per " + VERSIONE);
        }
        Map<?, ?> file = mappa(mappa(scelta.get("downloads")).get("server:default"));
        System.out.println("Paper " + VERSIONE + " build " + ((Number) scelta.get("id")).longValue() + (stabile ? "" : " (non stabile)"));
        scarica((String) file.get("url"), destinazione, "SHA-256",
                (String) mappa(file.get("checksums")).get("sha256"));
    }

    static void modrinth(String progetto, Path destinazione, String piattaforma) throws Exception {
        String loader = piattaforma != null ? "[\"" + piattaforma + "\"]"
                : "[\"paper\",\"spigot\",\"bukkit\"]";
        String url = MODRINTH + "/v2/project/" + progetto + "/version"
                + "?game_versions=" + codifica("[\"" + VERSIONE + "\"]")
                + "&loaders=" + codifica(loader);
        List<?> versioni = lista(json(url));
        // Modrinth le elenca dalla più recente: prima le release, poi le altre
        for (boolean soloRelease : new boolean[]{true, false}) {
            for (Object o : versioni) {
                Map<?, ?> v = mappa(o);
                if (soloRelease && !"release".equals(v.get("version_type"))) {
                    continue;
                }
                Map<?, ?> file = scegliFile(lista(v.get("files")), piattaforma);
                if (file != null) {
                    System.out.println(progetto + " " + v.get("version_number"));
                    scarica((String) file.get("url"), destinazione, "SHA-512",
                            (String) mappa(file.get("hashes")).get("sha512"));
                    return;
                }
            }
        }
        throw new IOException("nessuna versione per " + VERSIONE);
    }

    static Map<?, ?> scegliFile(List<?> files, String piattaforma) {
        Map<?, ?> scelto = null;
        for (Object o : files) {
            Map<?, ?> f = mappa(o);
            String nome = String.valueOf(f.get("filename")).toLowerCase();
            if (!nome.endsWith(".jar") || nome.contains("java8") || nome.contains("-sources")
                    || piattaforma != null && !nome.contains(piattaforma)) {
                continue;
            }
            if (Boolean.TRUE.equals(f.get("primary"))) {
                return f;
            }
            if (scelto == null) {
                scelto = f;
            }
        }
        return scelto;
    }

    static void scarica(String url, Path destinazione, String algoritmo, String atteso) throws Exception {
        Path parziale = destinazione.resolveSibling(destinazione.getFileName() + ".part");
        HttpResponse<Path> r = HTTP.send(richiesta(url), HttpResponse.BodyHandlers.ofFile(parziale));
        if (r.statusCode() != 200) {
            Files.deleteIfExists(parziale);
            throw new IOException("errore HTTP " + r.statusCode());
        }
        if (atteso != null) {
            MessageDigest md = MessageDigest.getInstance(algoritmo);
            String reale = HexFormat.of().formatHex(md.digest(Files.readAllBytes(parziale)));
            if (!reale.equalsIgnoreCase(atteso)) {
                Files.deleteIfExists(parziale);
                throw new IOException("file corrotto (controllo " + algoritmo + " fallito)");
            }
        }
        Files.move(parziale, destinazione, StandardCopyOption.REPLACE_EXISTING);
    }

    static HttpRequest richiesta(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", AGENTE)
                .timeout(Duration.ofMinutes(5))
                .build();
    }

    static Object json(String url) throws Exception {
        HttpResponse<String> r = HTTP.send(richiesta(url), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) {
            throw new IOException("errore HTTP " + r.statusCode());
        }
        return new Json(r.body()).valore();
    }

    static String codifica(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    static List<?> lista(Object o) throws IOException {
        if (o instanceof List<?> l) {
            return l;
        }
        throw new IOException("risposta inattesa");
    }

    static Map<?, ?> mappa(Object o) {
        if (o instanceof Map<?, ?> m) {
            return m;
        }
        throw new IllegalStateException("risposta inattesa");
    }

    /** Lettore JSON minimale, per non richiedere librerie. */
    static final class Json {
        private final String s;
        private int i;

        Json(String s) {
            this.s = s;
        }

        Object valore() {
            spazi();
            char c = s.charAt(i);
            if (c == '{') {
                i++;
                Map<String, Object> m = new LinkedHashMap<>();
                spazi();
                while (s.charAt(i) != '}') {
                    String k = (String) valore();
                    spazi();
                    atteso(':');
                    m.put(k, valore());
                    spazi();
                    if (s.charAt(i) == ',') {
                        i++;
                        spazi();
                    }
                }
                i++;
                return m;
            }
            if (c == '[') {
                i++;
                List<Object> l = new ArrayList<>();
                spazi();
                while (s.charAt(i) != ']') {
                    l.add(valore());
                    spazi();
                    if (s.charAt(i) == ',') {
                        i++;
                        spazi();
                    }
                }
                i++;
                return l;
            }
            if (c == '"') {
                return stringa();
            }
            int inizio = i;
            while (i < s.length() && ",]} \n\r\t".indexOf(s.charAt(i)) < 0) {
                i++;
            }
            String parola = s.substring(inizio, i);
            return switch (parola) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "null" -> null;
                default -> Double.valueOf(parola);
            };
        }

        private String stringa() {
            StringBuilder b = new StringBuilder();
            i++;
            while (s.charAt(i) != '"') {
                char c = s.charAt(i++);
                if (c != '\\') {
                    b.append(c);
                    continue;
                }
                char e = s.charAt(i++);
                switch (e) {
                    case 'n' -> b.append('\n');
                    case 't' -> b.append('\t');
                    case 'r' -> b.append('\r');
                    case 'b' -> b.append('\b');
                    case 'f' -> b.append('\f');
                    case 'u' -> {
                        b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                    }
                    default -> b.append(e);
                }
            }
            i++;
            return b.toString();
        }

        private void atteso(char c) {
            if (s.charAt(i++) != c) {
                throw new IllegalStateException("JSON non valido alla posizione " + i);
            }
        }

        private void spazi() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }
    }
}
