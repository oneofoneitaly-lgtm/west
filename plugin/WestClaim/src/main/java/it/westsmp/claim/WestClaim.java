package it.westsmp.claim;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.Dati;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Protezione dei terreni: pala d'oro per scegliere due angoli, poi /claim conferma. */
public final class WestClaim extends WestPlugin {

    private static final class Selezione {
        String mondo;
        Integer ax;
        Integer az;
        Integer bx;
        Integer bz;
    }

    final Mappa mappa = new Mappa();
    final Set<UUID> bypass = new HashSet<>();
    private final Map<UUID, Selezione> selezioni = new HashMap<>();
    private final Map<UUID, BukkitTask> bordi = new HashMap<>();
    private Dati dati;

    @Override
    protected void avvia() {
        dati = Dati.apri(new File(getDataFolder(), "claim.yml"));
        carica();
        getServer().getPluginManager().registerEvents(new Protezione(this), this);
        comandoGiocatore("claim", this::comando, (s, a) -> {
            if (a.length == 1) {
                return List.of("qui", "conferma", "annulla", "elimina", "fidati", "togli", "info", "lista", "bordi");
            }
            return a.length == 2 && (a[0].equalsIgnoreCase("fidati") || a[0].equalsIgnoreCase("togli")) ? null
                    : List.of();
        });
        comando("westclaim", new ComandoReload(this));
    }

    private void carica() {
        ConfigurationSection s = dati.yml().getConfigurationSection("claim");
        if (s == null) {
            return;
        }
        for (String id : s.getKeys(false)) {
            ConfigurationSection v = s.getConfigurationSection(id);
            if (v == null) {
                continue;
            }
            Claim c = new Claim(id, UUID.fromString(v.getString("proprietario", "")), v.getString("nome", "?"),
                    v.getString("mondo", "world"), v.getInt("x1"), v.getInt("z1"), v.getInt("x2"), v.getInt("z2"));
            ConfigurationSection f = v.getConfigurationSection("fidati");
            if (f != null) {
                for (String chiave : f.getKeys(false)) {
                    c.fidati.put(UUID.fromString(chiave), f.getString(chiave, "?"));
                }
            }
            mappa.aggiungi(c);
        }
    }

    private boolean salva(Claim c) {
        String base = "claim." + c.id;
        dati.yml().set(base, null);
        dati.yml().set(base + ".proprietario", c.proprietario.toString());
        dati.yml().set(base + ".nome", c.nome);
        dati.yml().set(base + ".mondo", c.mondo);
        dati.yml().set(base + ".x1", c.x1);
        dati.yml().set(base + ".z1", c.z1);
        dati.yml().set(base + ".x2", c.x2);
        dati.yml().set(base + ".z2", c.z2);
        c.fidati.forEach((id, nome) -> dati.yml().set(base + ".fidati." + id, nome));
        return dati.salva();
    }

    Claim claim(Block b) {
        return mappa.in(b.getWorld().getName(), b.getX(), b.getZ());
    }

    Claim claim(Location l) {
        return mappa.in(l.getWorld().getName(), l.getBlockX(), l.getBlockZ());
    }

    /** true se il giocatore può modificare questa posizione. */
    boolean puo(Player p, Claim c) {
        return c == null || c.permesso(p.getUniqueId()) || bypass.contains(p.getUniqueId());
    }

    private int limite(Player p, String tipo, int base, int... livelli) {
        int valore = base;
        for (int n : livelli) {
            if (n > valore && p.hasPermission("westclaim." + tipo + "." + n)) {
                valore = n;
            }
        }
        return valore;
    }

    private List<Claim> di(UUID proprietario) {
        return mappa.tutti().stream().filter(c -> c.proprietario.equals(proprietario)).toList();
    }

    private int massimoClaim(Player p) {
        return limite(p, "limite", getConfig().getInt("claim-massimi", 3), 5, 10, 15, 25);
    }

    private int massimoBlocchi(Player p) {
        return limite(p, "blocchi", getConfig().getInt("blocchi-massimi", 10000), 20000, 40000, 80000, 150000);
    }

    /** Primo o secondo angolo scelto con la pala d'oro. */
    void seleziona(Player p, Block b) {
        Selezione s = selezioni.computeIfAbsent(p.getUniqueId(), id -> new Selezione());
        boolean primo = s.ax == null || s.bx != null || !b.getWorld().getName().equals(s.mondo);
        if (primo) {
            s.mondo = b.getWorld().getName();
            s.ax = b.getX();
            s.az = b.getZ();
            s.bx = null;
            s.bz = null;
            invia(p, "angolo-uno", val("x", b.getX()), val("z", b.getZ()));
        } else {
            s.bx = b.getX();
            s.bz = b.getZ();
            Claim prova = prova(p, s);
            invia(p, "angolo-due", val("larghezza", prova.larghezza()), val("lunghezza", prova.lunghezza()),
                    val("blocchi", prova.area()));
            mostra(p, prova);
        }
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.6f);
    }

    private Claim prova(Player p, Selezione s) {
        return new Claim(UUID.randomUUID().toString(), p.getUniqueId(), p.getName(), s.mondo,
                s.ax, s.az, s.bx, s.bz);
    }

    private void conferma(Player p) {
        Selezione s = selezioni.get(p.getUniqueId());
        if (s == null || s.bx == null) {
            invia(p, "nessuna-selezione");
            return;
        }
        if (crea(p, prova(p, s))) {
            selezioni.remove(p.getUniqueId());
        }
    }

    private boolean crea(Player p, Claim nuovo) {
        if (!getConfig().getStringList("mondi-permessi").contains(nuovo.mondo)) {
            invia(p, "mondo-vietato");
            return false;
        }
        int minimo = getConfig().getInt("lato-minimo", 5);
        if (nuovo.larghezza() < minimo || nuovo.lunghezza() < minimo) {
            invia(p, "troppo-piccolo", val("minimo", minimo));
            return false;
        }
        List<Claim> miei = di(p.getUniqueId());
        if (miei.size() >= massimoClaim(p)) {
            invia(p, "troppi-claim", val("limite", massimoClaim(p)));
            return false;
        }
        long usati = miei.stream().mapToLong(Claim::area).sum();
        if (usati + nuovo.area() > massimoBlocchi(p)) {
            invia(p, "troppi-blocchi", val("disponibili", Math.max(0, massimoBlocchi(p) - usati)),
                    val("richiesti", nuovo.area()));
            return false;
        }
        World mondo = getServer().getWorld(nuovo.mondo);
        int distanza = getConfig().getInt("distanza-dallo-spawn", 100);
        if (mondo != null && distanza > 0) {
            Location spawn = mondo.getSpawnLocation();
            long dx = Math.max(0, Math.max((long) nuovo.x1 - spawn.getBlockX(), (long) spawn.getBlockX() - nuovo.x2));
            long dz = Math.max(0, Math.max((long) nuovo.z1 - spawn.getBlockZ(), (long) spawn.getBlockZ() - nuovo.z2));
            if (dx * dx + dz * dz < (long) distanza * distanza) {
                invia(p, "vicino-spawn", val("distanza", distanza));
                return false;
            }
        }
        for (Claim altro : mappa.tutti()) {
            if (altro.siSovrappone(nuovo)) {
                invia(p, "sovrapposto", val("giocatore", altro.nome));
                mostra(p, altro);
                return false;
            }
        }
        if (!salva(nuovo)) {
            invia(p, "errore-salvataggio");
            return false;
        }
        mappa.aggiungi(nuovo);
        invia(p, "creato", val("blocchi", nuovo.area()));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
        mostra(p, nuovo);
        return true;
    }

    /** Disegna il perimetro con le particelle per una decina di secondi. */
    private void mostra(Player p, Claim c) {
        BukkitTask vecchio = bordi.remove(p.getUniqueId());
        if (vecchio != null) {
            vecchio.cancel();
        }
        if (!p.getWorld().getName().equals(c.mondo)) {
            return;
        }
        final int[] volte = {0};
        bordi.put(p.getUniqueId(), getServer().getScheduler().runTaskTimer(this, () -> {
            if (++volte[0] > 20 || !p.isOnline() || !p.getWorld().getName().equals(c.mondo)) {
                BukkitTask t = bordi.remove(p.getUniqueId());
                if (t != null) {
                    t.cancel();
                }
                return;
            }
            Location qui = p.getLocation();
            double y = qui.getY() + 1;
            // solo la parte di bordo vicina al giocatore
            int daX = Math.max(c.x1, qui.getBlockX() - 40);
            int aX = Math.min(c.x2, qui.getBlockX() + 40);
            for (int x = daX; x <= aX; x += 2) {
                p.spawnParticle(Particle.HAPPY_VILLAGER, x + 0.5, y, c.z1, 1);
                p.spawnParticle(Particle.HAPPY_VILLAGER, x + 0.5, y, c.z2 + 1, 1);
            }
            int daZ = Math.max(c.z1, qui.getBlockZ() - 40);
            int aZ = Math.min(c.z2, qui.getBlockZ() + 40);
            for (int z = daZ; z <= aZ; z += 2) {
                p.spawnParticle(Particle.HAPPY_VILLAGER, c.x1, y, z + 0.5, 1);
                p.spawnParticle(Particle.HAPPY_VILLAGER, c.x2 + 1, y, z + 0.5, 1);
            }
        }, 0L, 10L));
    }

    private void comando(Player p, String[] args) {
        String azione = args.length == 0 ? "aiuto" : args[0].toLowerCase(java.util.Locale.ROOT);
        Claim qui = claim(p.getLocation());
        switch (azione) {
            case "conferma" -> conferma(p);
            case "annulla" -> {
                selezioni.remove(p.getUniqueId());
                invia(p, "annullata");
            }
            case "qui" -> {
                int raggio = args.length > 1 ? it.westsmp.common.Cifre.intero(args[1], -1) : 10;
                if (raggio < 2 || raggio > 200) {
                    invia(p, "raggio-non-valido");
                    return;
                }
                Location l = p.getLocation();
                crea(p, new Claim(UUID.randomUUID().toString(), p.getUniqueId(), p.getName(),
                        l.getWorld().getName(), l.getBlockX() - raggio, l.getBlockZ() - raggio,
                        l.getBlockX() + raggio, l.getBlockZ() + raggio));
            }
            case "elimina" -> {
                if (proprio(p, qui)) {
                    if (args.length < 2 || !args[1].equalsIgnoreCase("si")) {
                        invia(p, "conferma-elimina");
                        return;
                    }
                    dati.yml().set("claim." + qui.id, null);
                    if (dati.salva()) {
                        mappa.rimuovi(qui);
                        invia(p, "eliminato");
                    } else {
                        salva(qui);
                        invia(p, "errore-salvataggio");
                    }
                }
            }
            case "fidati", "togli" -> {
                if (args.length != 2) {
                    invia(p, "aiuto-fidati");
                } else if (proprio(p, qui)) {
                    fiducia(p, qui, args[1], azione.equals("fidati"));
                }
            }
            case "info" -> {
                if (qui == null) {
                    invia(p, "terreno-libero");
                } else {
                    invia(p, "info", val("giocatore", qui.nome), val("larghezza", qui.larghezza()),
                            val("lunghezza", qui.lunghezza()), val("fidati",
                                    qui.fidati.isEmpty() ? "-" : String.join(", ", qui.fidati.values())));
                    mostra(p, qui);
                }
            }
            case "bordi" -> {
                if (qui == null) {
                    invia(p, "terreno-libero");
                } else {
                    mostra(p, qui);
                }
            }
            case "lista" -> {
                List<Claim> miei = di(p.getUniqueId());
                invia(p, "lista-titolo", val("numero", miei.size()), val("limite", massimoClaim(p)),
                        val("blocchi", miei.stream().mapToLong(Claim::area).sum()),
                        val("massimo", massimoBlocchi(p)));
                for (Claim c : miei) {
                    invia(p, "lista-riga", val("mondo", c.mondo), val("x", (c.x1 + c.x2) / 2),
                            val("z", (c.z1 + c.z2) / 2), val("blocchi", c.area()));
                }
            }
            case "bypass" -> {
                if (!p.hasPermission("westclaim.admin")) {
                    invia(p, "senza-permesso");
                } else if (bypass.remove(p.getUniqueId())) {
                    invia(p, "bypass-spento");
                } else {
                    bypass.add(p.getUniqueId());
                    invia(p, "bypass-acceso");
                }
            }
            default -> {
                righe("aiuto").forEach(p::sendMessage);
                if (getConfig().getBoolean("regala-pala", true)
                        && !p.getInventory().contains(Material.GOLDEN_SHOVEL)
                        && !p.getPersistentDataContainer().has(chiavePala(),
                        org.bukkit.persistence.PersistentDataType.BYTE)) {
                    p.getPersistentDataContainer().set(chiavePala(),
                            org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                    it.westsmp.common.Oggetti.dai(p, new org.bukkit.inventory.ItemStack(Material.GOLDEN_SHOVEL));
                    invia(p, "pala-regalata");
                }
            }
        }
    }

    private org.bukkit.NamespacedKey chiavePala() {
        return new org.bukkit.NamespacedKey(this, "pala_ricevuta");
    }

    private boolean proprio(Player p, Claim c) {
        if (c == null) {
            invia(p, "terreno-libero");
            return false;
        }
        if (!c.proprietario.equals(p.getUniqueId()) && !bypass.contains(p.getUniqueId())) {
            invia(p, "non-tuo", val("giocatore", c.nome));
            return false;
        }
        return true;
    }

    private void fiducia(Player p, Claim qui, String nome, boolean aggiungi) {
        if (aggiungi) {
            Player altro = getServer().getPlayerExact(nome);
            if (altro == null || altro.equals(p)) {
                invia(p, "giocatore-non-trovato");
                return;
            }
            qui.fidati.put(altro.getUniqueId(), altro.getName());
            salva(qui);
            invia(p, "fidato", val("giocatore", altro.getName()));
            invia(altro, "ora-fidato", val("giocatore", qui.nome));
        } else if (qui.fidati.values().removeIf(n -> n.equalsIgnoreCase(nome))) {
            salva(qui);
            invia(p, "tolto", val("giocatore", nome));
        } else {
            invia(p, "giocatore-non-trovato");
        }
    }
}
