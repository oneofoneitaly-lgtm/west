package it.westsmp.economia;

import it.westsmp.common.Gui;
import it.westsmp.common.Oggetti;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /scambia NOME: una finestra condivisa, metà per ciascuno. Ogni modifica
 * annulla le conferme e c'è un conto alla rovescia prima dello scambio.
 */
final class Scambi implements Listener {

    private record Richiesta(UUID da, long scade) {
    }

    private final WestEconomia plugin;
    /** chi ha ricevuto la richiesta -> richiesta */
    private final Map<UUID, Richiesta> richieste = new HashMap<>();
    private final Map<UUID, Tavolo> tavoli = new HashMap<>();

    Scambi(WestEconomia plugin) {
        this.plugin = plugin;
    }

    void comando(Player p, String[] args) {
        if (args.length != 1) {
            plugin.invia(p, "scambio-uso");
            return;
        }
        Player altro = plugin.getServer().getPlayerExact(args[0]);
        if (altro == null || !p.canSee(altro)) {
            plugin.invia(p, "giocatore-non-trovato");
            return;
        }
        if (altro.equals(p)) {
            plugin.invia(p, "scambio-te-stesso");
            return;
        }
        if (tavoli.containsKey(p.getUniqueId()) || tavoli.containsKey(altro.getUniqueId())) {
            plugin.invia(p, "scambio-occupato");
            return;
        }
        double massima = plugin.getConfig().getDouble("scambi.distanza-massima", 20);
        if (massima > 0 && (!p.getWorld().equals(altro.getWorld())
                || p.getLocation().distanceSquared(altro.getLocation()) > massima * massima)) {
            plugin.invia(p, "scambio-lontano");
            return;
        }
        Richiesta r = richieste.get(p.getUniqueId());
        if (r != null && r.da().equals(altro.getUniqueId()) && r.scade() > System.currentTimeMillis()) {
            richieste.remove(p.getUniqueId());
            Tavolo tavolo = new Tavolo(altro, p);
            tavoli.put(p.getUniqueId(), tavolo);
            tavoli.put(altro.getUniqueId(), tavolo);
            tavolo.apri();
            return;
        }
        richieste.put(altro.getUniqueId(), new Richiesta(p.getUniqueId(), System.currentTimeMillis() + 60_000L));
        plugin.invia(p, "scambio-inviato", WestEconomia.val("giocatore", altro.getName()));
        plugin.invia(altro, "scambio-ricevuto", WestEconomia.val("giocatore", p.getName()));
        altro.playSound(altro.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
    }

    /** Uno scambio in corso. Il lato 0 è a sinistra, il lato 1 a destra. */
    private final class Tavolo {
        private final Player[] chi;
        private final boolean[] pronto = new boolean[2];
        private final Gui gui;
        private BukkitTask conto;
        private boolean finito;

        Tavolo(Player sinistra, Player destra) {
            this.chi = new Player[]{sinistra, destra};
            this.gui = new Gui(6, plugin.testo("<gold><a> <gray>⇄ <gold><b>",
                    WestEconomia.val("a", sinistra.getName()), WestEconomia.val("b", destra.getName())));
        }

        private int lato(Player p) {
            return p.getUniqueId().equals(chi[0].getUniqueId()) ? 0 : 1;
        }

        /** Le venti caselle di un lato: 4 colonne per 5 righe. */
        private int[] caselle(int lato) {
            int[] c = new int[20];
            for (int i = 0; i < 20; i++) {
                c[i] = (i / 4) * 9 + (i % 4) + lato * 5;
            }
            return c;
        }

        void apri() {
            ItemStack vetro = Gui.vuoto(plugin);
            for (int riga = 0; riga < 5; riga++) {
                gui.metti(riga * 9 + 4, vetro);
            }
            for (int i = 45; i < 54; i++) {
                gui.metti(i, vetro);
            }
            for (int lato = 0; lato < 2; lato++) {
                for (int slot : caselle(lato)) {
                    int quale = lato;
                    gui.metti(slot, null, clic -> {
                        if (!finito && lato(clic.giocatore()) == quale) {
                            riprendi(clic.giocatore(), clic.slot());
                        }
                    });
                }
            }
            gui.metti(49, Oggetti.crea(plugin, Material.BARRIER, "<red><bold>Annulla scambio"),
                    clic -> annulla());
            gui.suInventarioProprio(this::offri);
            gui.allaChiusura(p -> annulla());
            pulsanti();
            gui.apri(chi[0]);
            gui.apri(chi[1]);
        }

        private void pulsanti() {
            for (int lato = 0; lato < 2; lato++) {
                int quale = lato;
                String stato = pronto[lato] ? "<green><bold>Confermato" : "<yellow><bold>Conferma";
                gui.metti(lato == 0 ? 46 : 52, Oggetti.crea(plugin,
                        pronto[lato] ? Material.LIME_CONCRETE : Material.YELLOW_CONCRETE, stato,
                        "<gray>Pulsante di <white>" + chi[lato].getName()), clic -> {
                    if (!finito && lato(clic.giocatore()) == quale) {
                        pronto[quale] = !pronto[quale];
                        pulsanti();
                        if (pronto[0] && pronto[1]) {
                            avviaConto();
                        } else {
                            fermaConto();
                        }
                    }
                });
            }
        }

        /** Qualcosa è cambiato: bisogna confermare di nuovo. */
        private void cambiato() {
            fermaConto();
            pronto[0] = false;
            pronto[1] = false;
            pulsanti();
        }

        private void offri(Player p, int slotProprio) {
            if (finito || slotProprio < 0 || slotProprio >= 36) {
                return;
            }
            ItemStack item = p.getInventory().getItem(slotProprio);
            if (item == null || item.getType() == Material.AIR) {
                return;
            }
            for (int slot : caselle(lato(p))) {
                if (gui.getInventory().getItem(slot) == null) {
                    gui.getInventory().setItem(slot, item.clone());
                    p.getInventory().setItem(slotProprio, null);
                    cambiato();
                    return;
                }
            }
            plugin.invia(p, "scambio-pieno");
        }

        private void riprendi(Player p, int slot) {
            ItemStack item = gui.getInventory().getItem(slot);
            if (item == null || !Oggetti.haPosto(p)) {
                return;
            }
            gui.getInventory().setItem(slot, null);
            Oggetti.dai(p, item);
            cambiato();
        }

        private void avviaConto() {
            fermaConto();
            final int[] secondi = {3};
            conto = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                if (secondi[0] <= 0) {
                    concludi();
                    return;
                }
                for (Player p : chi) {
                    p.sendActionBar(plugin.messaggio("scambio-conto", WestEconomia.val("secondi", secondi[0])));
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
                }
                secondi[0]--;
            }, 0L, 20L);
        }

        private void fermaConto() {
            if (conto != null) {
                conto.cancel();
                conto = null;
            }
        }

        private List<ItemStack> prendi(int lato) {
            List<ItemStack> lista = new ArrayList<>();
            for (int slot : caselle(lato)) {
                ItemStack item = gui.getInventory().getItem(slot);
                if (item != null && item.getType() != Material.AIR) {
                    lista.add(item.clone());
                    gui.getInventory().setItem(slot, null);
                }
            }
            return lista;
        }

        private long offerti(int lato) {
            long n = 0;
            for (int slot : caselle(lato)) {
                if (gui.getInventory().getItem(slot) != null) {
                    n++;
                }
            }
            return n;
        }

        private void concludi() {
            if (finito || !pronto[0] || !pronto[1]) {
                fermaConto();
                return;
            }
            for (int lato = 0; lato < 2; lato++) {
                if (!chi[lato].isOnline() || !gui.aperta(chi[lato])) {
                    annulla();
                    return;
                }
                long liberi = 0;
                for (ItemStack s : chi[lato].getInventory().getStorageContents()) {
                    if (s == null || s.getType() == Material.AIR) {
                        liberi++;
                    }
                }
                if (liberi < offerti(1 - lato)) {
                    for (Player p : chi) {
                        plugin.invia(p, "scambio-senza-posto",
                                WestEconomia.val("giocatore", chi[lato].getName()));
                    }
                    cambiato();
                    return;
                }
            }
            finito = true;
            fermaConto();
            List<ItemStack> daSinistra = prendi(0);
            List<ItemStack> daDestra = prendi(1);
            daSinistra.forEach(i -> Oggetti.dai(chi[1], i));
            daDestra.forEach(i -> Oggetti.dai(chi[0], i));
            chi[0].saveData();
            chi[1].saveData();
            plugin.getLogger().info("Scambio tra " + chi[0].getName() + " " + daSinistra
                    + " e " + chi[1].getName() + " " + daDestra);
            termina("scambio-fatto");
        }

        void annulla() {
            if (finito) {
                return;
            }
            finito = true;
            fermaConto();
            for (int lato = 0; lato < 2; lato++) {
                Player p = chi[lato];
                prendi(lato).forEach(i -> Oggetti.dai(p, i));
            }
            termina("scambio-annullato");
        }

        private void termina(String esito) {
            for (Player p : chi) {
                tavoli.remove(p.getUniqueId());
                plugin.invia(p, esito);
                if (plugin.isEnabled()) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (gui.aperta(p)) {
                            p.closeInventory();
                        }
                    });
                }
            }
        }
    }

    private void annulla(Player p) {
        Tavolo t = tavoli.get(p.getUniqueId());
        if (t != null) {
            t.annulla();
        }
    }

    void annullaTutti() {
        new ArrayList<>(tavoli.values()).forEach(Tavolo::annulla);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void danno(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) {
            annulla(p);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void esce(PlayerQuitEvent event) {
        annulla(event.getPlayer());
        richieste.remove(event.getPlayer().getUniqueId());
    }
}
