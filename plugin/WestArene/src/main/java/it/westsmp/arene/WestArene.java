package it.westsmp.arene;

import it.westsmp.common.Dati;
import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import it.westsmp.common.WestPlugin;
import net.kyori.adventure.title.Title;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.io.File;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Duelli, corse di cavalli, miniere abbandonate e parkour. */
public final class WestArene extends WestPlugin {

    static final String MONDO = "westsmp_arene";
    /** cambia quando cambiano i disegni: le arene vengono ricostruite */
    private static final int DISEGNI = 1;
    /** come sopra, per la sola cripta */
    private static final int CRIPTA = 1;

    private Dati dati;
    private Sessioni sessioni;
    private Duelli duelli;
    private Corse corse;
    private Miniere miniere;
    private Parkour parkour;
    private Torneo torneo;
    private Dungeon dungeon;
    private World mondo;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "arene.yml"));
        sessioni = new Sessioni(this);
        duelli = new Duelli(this, sessioni, dati);
        corse = new Corse(this, sessioni, dati);
        miniere = new Miniere(this, sessioni, dati);
        parkour = new Parkour(this, dati);
        torneo = new Torneo(this, sessioni, duelli);
        dungeon = new Dungeon(this, sessioni, dati);
        for (org.bukkit.event.Listener l : List.of(sessioni, corse, miniere, parkour, dungeon,
                new Gui.Gestore(this))) {
            getServer().getPluginManager().registerEvents(l, this);
        }
        comandoGiocatore("duello", duelli::comando, (s, a) -> a.length == 1 ? null : List.of());
        comandoGiocatore("corsa", corse::comando,
                (s, a) -> a.length == 1 ? List.of("classifica", "esci") : List.of());
        comandoGiocatore("miniere", miniere::comando, (s, a) -> a.length == 1 ? List.of("esci") : List.of());
        comandoGiocatore("parkour", parkour::comando,
                (s, a) -> a.length == 1 ? List.of("classifica", "esci") : List.of());
        comandoGiocatore("attivita", (p, a) -> menu(p), (s, a) -> List.of());
        comandoGiocatore("torneo", torneo::comando, (s, a) -> a.length != 1 ? List.of()
                : s.hasPermission("westarene.admin") ? List.of("entra", "esci", "stato", "apri", "annulla")
                : List.of("entra", "esci", "stato"));
        comandoGiocatore("dungeon", dungeon::comando,
                (s, a) -> a.length == 1 ? List.of("classifica", "esci") : List.of());
        comando("westarene", this::amministra,
                (s, a) -> a.length == 1 ? List.of("reload", "ricostruisci", "parkour") : List.of());
        // dopo che WestLobby ha creato la lobby
        getServer().getScheduler().runTaskLater(this, this::prepara, 40L);
        getServer().getScheduler().runTaskTimer(this, () -> {
            duelli.tic();
            corse.secondo();
            miniere.secondo();
            torneo.tic();
            dungeon.secondo();
        }, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, corse::tic, 20L, 2L);
        getServer().getScheduler().runTaskTimer(this, this::cura, 100L, 100L);
    }

    @Override
    public void onDisable() {
        if (sessioni == null) {
            return;
        }
        torneo.ferma();
        corse.ferma();
        miniere.ferma();
        dungeon.ferma();
        sessioni.chiudiTutto();
        parkour.spegni();
        Gui.chiudiTutti();
    }

    World mondo() {
        return mondo;
    }

    Sessioni sessioni() {
        return sessioni;
    }

    Location posto(Piante.Punto origine, Piante.Posto p) {
        return new Location(mondo, origine.x() + p.x(), origine.y() + p.y(), origine.z() + p.z(), p.guarda(), 0f);
    }

    Title titolo(String sopra, String sotto, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver valori) {
        return Title.title(messaggio(sopra, valori),
                sotto.isEmpty() ? net.kyori.adventure.text.Component.empty() : messaggio(sotto, valori),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(200)));
    }

    private void prepara() {
        mondo = getServer().getWorld(MONDO);
        if (mondo == null) {
            mondo = new WorldCreator(MONDO).generator(new Vuoto()).generateStructures(false).createWorld();
        }
        if (mondo == null) {
            getLogger().severe("Impossibile creare il mondo delle arene.");
            return;
        }
        mondo.setDifficulty(Difficulty.NORMAL);
        if (dati.yml().getInt("disegni") != DISEGNI) {
            costruisci();
        }
        if (dati.yml().getInt("cripta-disegni") != CRIPTA) {
            costruisciCripte();
        }
        parkour.costruisci(false);
    }

    @Override
    protected void ricarica() {
        torneo.programma();
    }

    private void costruisciCripte() {
        for (int i = 0; i < Piante.CRIPTE; i++) {
            posa(Piante.origineCripta(i), Piante.cripta());
        }
        dati.yml().set("cripta-disegni", CRIPTA);
        dati.salva();
    }

    private void costruisci() {
        long inizio = System.currentTimeMillis();
        for (int i = 0; i < Piante.ARENE; i++) {
            posa(Piante.origineArena(i), Piante.arena());
        }
        posa(Piante.PISTA, Piante.pista());
        for (int i = 0; i < Piante.MINIERE; i++) {
            posa(Piante.origineMiniera(i), Piante.miniera());
        }
        dati.yml().set("disegni", DISEGNI);
        dati.salva();
        getLogger().info("Arene costruite in " + (System.currentTimeMillis() - inizio) + " ms");
    }

    private void posa(Piante.Punto o, Map<Piante.Punto, String> blocchi) {
        blocchi.forEach((p, nome) -> mondo.getBlockAt(o.x() + p.x(), o.y() + p.y(), o.z() + p.z())
                .setBlockData(getServer().createBlockData("minecraft:" + nome), false));
    }

    private void cura() {
        if (mondo != null) {
            mondo.setTime(6000);
            mondo.setStorm(false);
        }
        parkour.aggiorna();
    }

    private void menu(Player p) {
        ConfigurationSection voci = getConfig().getConfigurationSection("attivita.voci");
        int righe = Math.max(1, Math.min(6, getConfig().getInt("attivita.righe", 4)));
        Gui gui = new Gui(righe, testo(getConfig().getString("attivita.titolo", "Attività")));
        Map<String, ConfigurationSection> tutte = new LinkedHashMap<>();
        if (voci != null) {
            voci.getKeys(false).forEach(k -> tutte.put(k, voci.getConfigurationSection(k)));
        }
        // le voci nuove compaiono anche con un config creato prima
        ConfigurationSection nuove = getConfig().getDefaults() == null ? null
                : getConfig().getDefaults().getConfigurationSection("attivita.voci");
        for (String k : List.of("torneo", "dungeon")) {
            if (nuove != null && !tutte.containsKey(k) && nuove.getConfigurationSection(k) != null) {
                tutte.put(k, nuove.getConfigurationSection(k));
            }
        }
        for (String chiave : tutte.keySet()) {
            ConfigurationSection v = tutte.get(chiave);
            int slot = v.getInt("slot", -1);
            Material materiale = Material.matchMaterial(v.getString("materiale", "PAPER"));
            if (slot < 0 || slot >= righe * 9 || materiale == null) {
                continue;
            }
            String comando = v.getString("comando", "");
            gui.metti(slot, Oggetti.crea(this, materiale, v.getString("nome", chiave),
                    v.getStringList("descrizione").toArray(new String[0])), clic -> {
                clic.giocatore().closeInventory();
                clic.giocatore().performCommand(comando);
            });
        }
        gui.apri(p);
    }

    private void amministra(CommandSender sender, String[] args) {
        // /westarene parkour X Z: sposta il percorso (usata da WestLobby)
        if (args.length == 3 && args[0].equalsIgnoreCase("parkour")) {
            int x = it.westsmp.common.Cifre.intero(args[1], Integer.MIN_VALUE);
            int z = it.westsmp.common.Cifre.intero(args[2], Integer.MIN_VALUE);
            if (x != Integer.MIN_VALUE && z != Integer.MIN_VALUE) {
                parkour.sposta(x, z);
                invia(sender, "ricostruito");
                return;
            }
        }
        String azione = args.length == 1 ? args[0].toLowerCase(java.util.Locale.ROOT) : "";
        if (azione.equals("reload")) {
            ricaricaTutto();
            sender.sendMessage(testo("<prefisso><green>Configurazione ricaricata!"));
        } else if (azione.equals("ricostruisci") && mondo != null) {
            corse.ferma();
            miniere.ferma();
            torneo.ferma();
            dungeon.ferma();
            sessioni.chiudiTutto();
            costruisci();
            costruisciCripte();
            invia(sender, "ricostruito");
        } else if (azione.equals("parkour")) {
            parkour.costruisci(true);
            invia(sender, "ricostruito");
        } else {
            invia(sender, "uso-admin");
        }
    }
}
