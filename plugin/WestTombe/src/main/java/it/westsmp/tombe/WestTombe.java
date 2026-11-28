package it.westsmp.tombe;

import it.westsmp.common.ComandoReload;
import it.westsmp.common.WestPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class WestTombe extends WestPlugin implements Listener, TabExecutor {

    private final Map<UUID, Location> ultimoSuolo = new HashMap<>();
    private NamespacedKey chiave;
    private Archivio archivio;

    @Override
    protected void avvia() {
        chiave = new NamespacedKey(this, "tomba");
        archivio = new Archivio(getDataFolder());
        try {
            archivio.carica();
        } catch (Exception e) {
            // Meglio spegnersi che sovrascrivere i dati delle tombe
            getLogger().log(Level.SEVERE, "tombe.yml illeggibile: WestTombe disattivato, nessun dato modificato.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        comando("tombe", this);
        comando("westtombe", new ComandoReload(this));
        for (World mondo : getServer().getWorlds()) {
            pulisci(mondo.getEntities());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void morte(PlayerDeathEvent event) {
        Player p = event.getEntity();
        if (event.getKeepInventory()
                || p.hasMetadata("westsmp_fuggito")
                || getConfig().getStringList("mondi-disattivati").contains(p.getWorld().getName())) {
            return;
        }
        if (p.getKiller() != null && p.getKiller() != p
                && !getConfig().getBoolean("tomba-anche-se-ucciso-da-giocatore", false)) {
            return;
        }

        List<ItemStack> oggetti = new ArrayList<>();
        for (ItemStack item : event.getDrops()) {
            if (item != null && item.getType() != Material.AIR) {
                oggetti.add(item.clone());
            }
        }
        int esperienza = 0;
        if (!event.getKeepLevel()) {
            int percento = Math.max(0, Math.min(100, getConfig().getInt("esperienza-salvata-percento", 70)));
            esperienza = (int) (Esperienza.totale(p.getLevel(), p.getExp()) * (percento / 100.0));
        }
        if (oggetti.isEmpty() && esperienza == 0) {
            return;
        }

        Location posto = posizione(p);
        Tomba tomba = new Tomba(UUID.randomUUID(), p.getUniqueId(), p.getName(), posto.getWorld().getName(),
                posto.getX(), posto.getY(), posto.getZ(), System.currentTimeMillis(), esperienza, oggetti);

        // Prima si salva, poi si creano le entità: se qualcosa fallisce gli oggetti cadono normalmente
        if (!archivio.aggiungi(tomba)) {
            invia(p, "errore");
            return;
        }
        if (!creaEntita(tomba, posto, p)) {
            archivio.rimuovi(tomba);
            rimuoviEntita(posto, tomba.id());
            invia(p, "errore");
            return;
        }
        event.getDrops().clear();
        if (!event.getKeepLevel()) {
            event.setDroppedExp(0);
        }
        invia(p, "creata", val("x", posto.getBlockX()), val("y", posto.getBlockY()),
                val("z", posto.getBlockZ()), val("mondo", posto.getWorld().getName()));
    }

    private Location posizione(Player p) {
        Location l = p.getLocation();
        World mondo = l.getWorld();
        if (l.getY() < mondo.getMinHeight() + 1) {
            // caduta nel vuoto: ultimo punto in cui toccava terra, altrimenti lo spawn
            Location suolo = ultimoSuolo.get(p.getUniqueId());
            l = suolo != null && suolo.getWorld() == mondo ? suolo : mondo.getSpawnLocation();
        }
        double y = Math.max(mondo.getMinHeight() + 1, Math.min(l.getY(), mondo.getMaxHeight() - 2));
        return new Location(mondo, l.getBlockX() + 0.5, y, l.getBlockZ() + 0.5);
    }

    private boolean creaEntita(Tomba tomba, Location posto, Player p) {
        try {
            String id = tomba.id().toString();
            Interaction area = posto.getWorld().spawn(posto, Interaction.class, e -> {
                e.setInteractionWidth(0.9f);
                e.setInteractionHeight(1.2f);
                e.setResponsive(true);
                segna(e, id);
            });
            ItemStack testa = new ItemStack(Material.PLAYER_HEAD);
            if (testa.getItemMeta() instanceof SkullMeta meta) {
                meta.setOwningPlayer(p);
                testa.setItemMeta(meta);
            }
            posto.getWorld().spawn(posto.clone().add(0, 0.5, 0), ItemDisplay.class, e -> {
                e.setItemStack(testa);
                segna(e, id);
            });
            posto.getWorld().spawn(posto.clone().add(0, 1.4, 0), TextDisplay.class, e -> {
                e.text(testo(getConfig().getString("nome-tomba"), val("giocatore", tomba.nome())));
                e.setBillboard(Display.Billboard.CENTER);
                segna(e, id);
            });
            return area.isValid();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Impossibile creare la tomba", e);
            return false;
        }
    }

    private void segna(Entity e, String id) {
        e.setPersistent(true);
        e.getPersistentDataContainer().set(chiave, PersistentDataType.STRING, id);
    }

    private UUID idTomba(Entity e) {
        String testo = e.getPersistentDataContainer().get(chiave, PersistentDataType.STRING);
        if (testo == null) {
            return null;
        }
        try {
            return UUID.fromString(testo);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void rimuoviEntita(Location posto, UUID id) {
        for (Entity e : posto.getWorld().getNearbyEntities(posto, 2, 3, 2)) {
            if (id.equals(idTomba(e))) {
                e.remove();
            }
        }
    }

    /** Elimina le entità rimaste di tombe già svuotate. */
    private void pulisci(List<Entity> entita) {
        for (Entity e : entita) {
            UUID id = idTomba(e);
            if (id != null && archivio.trova(id) == null) {
                e.remove();
            }
        }
    }

    @EventHandler
    public void caricate(EntitiesLoadEvent event) {
        List<Entity> lista = new ArrayList<>(event.getEntities());
        getServer().getScheduler().runTask(this, () -> pulisci(lista));
    }

    @EventHandler(ignoreCancelled = false)
    public void apri(PlayerInteractEntityEvent event) {
        Entity cliccata = event.getRightClicked();
        UUID id = idTomba(cliccata);
        if (id == null) {
            return;
        }
        event.setCancelled(true);
        Player p = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || p.isDead()) {
            return;
        }
        Tomba tomba = archivio.trova(id);
        if (tomba == null) {
            rimuoviEntita(cliccata.getLocation(), id);
            return;
        }
        long sblocco = getConfig().getLong("sblocco-per-tutti-dopo-minuti", 0);
        boolean pubblica = sblocco > 0 && System.currentTimeMillis() - tomba.creata() > sblocco * 60_000L;
        if (!p.getUniqueId().equals(tomba.proprietario()) && !p.hasPermission("westtombe.admin") && !pubblica) {
            invia(p, "non-tua", val("giocatore", tomba.nome()));
            return;
        }
        // Prima si toglie dall'archivio: così non si può duplicare
        if (!archivio.rimuovi(tomba)) {
            invia(p, "errore");
            return;
        }
        rimuoviEntita(cliccata.getLocation(), id);
        consegna(p, tomba);
    }

    private void consegna(Player p, Tomba tomba) {
        PlayerInventory inventario = p.getInventory();
        boolean pieno = false;
        for (ItemStack originale : tomba.oggetti()) {
            ItemStack item = originale.clone();
            if (indossa(inventario, item)) {
                continue;
            }
            for (ItemStack avanzo : inventario.addItem(item).values()) {
                p.getWorld().dropItem(p.getLocation(), avanzo);
                pieno = true;
            }
        }
        if (tomba.esperienza() > 0) {
            p.giveExp(tomba.esperienza());
        }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        invia(p, "recuperata");
        if (pieno) {
            invia(p, "inventario-pieno");
        }
    }

    /** Rimette l'armatura addosso se lo spazio è libero. */
    private boolean indossa(PlayerInventory inv, ItemStack item) {
        if (item.getAmount() != 1) {
            return false;
        }
        EquipmentSlot slot = item.getType().getEquipmentSlot();
        if (slot != EquipmentSlot.HEAD && slot != EquipmentSlot.CHEST
                && slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET) {
            return false;
        }
        ItemStack attuale = inv.getItem(slot);
        if (attuale != null && attuale.getType() != Material.AIR) {
            return false;
        }
        inv.setItem(slot, item);
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void movimento(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        Player p = event.getPlayer();
        Location l = event.getTo();
        if (l.clone().subtract(0, 0.2, 0).getBlock().getType().isSolid()) {
            ultimoSuolo.put(p.getUniqueId(), l.clone());
        }
    }

    @EventHandler
    public void esce(PlayerQuitEvent event) {
        ultimoSuolo.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("recupera") && sender.hasPermission("westtombe.admin")) {
            recupero(sender, args);
            return true;
        }
        if (!(sender instanceof Player p)) {
            invia(sender, "solo-giocatori");
            return true;
        }
        List<Tomba> mie = archivio.tutte().stream()
                .filter(t -> t.proprietario().equals(p.getUniqueId()))
                .toList();
        if (mie.isEmpty()) {
            invia(p, "nessuna");
            return true;
        }
        invia(p, "titolo-elenco");
        for (Tomba t : mie) {
            invia(p, "voce", val("x", (int) Math.floor(t.x())), val("y", (int) Math.floor(t.y())),
                    val("z", (int) Math.floor(t.z())), val("mondo", t.mondo()),
                    val("minuti", (System.currentTimeMillis() - t.creata()) / 60_000L));
        }
        return true;
    }

    /** Per lo staff: restituisce l'ultima tomba se non è più raggiungibile. */
    private void recupero(CommandSender sender, String[] args) {
        if (args.length < 2) {
            invia(sender, "uso-recupera");
            return;
        }
        Player bersaglio = getServer().getPlayerExact(args[1]);
        if (bersaglio == null || bersaglio.isDead()) {
            invia(sender, "giocatore-offline");
            return;
        }
        Tomba ultima = archivio.tutte().stream()
                .filter(t -> t.proprietario().equals(bersaglio.getUniqueId()))
                .reduce((a, b) -> b.creata() >= a.creata() ? b : a)
                .orElse(null);
        if (ultima == null) {
            invia(sender, "senza-tombe", val("giocatore", bersaglio.getName()));
            return;
        }
        if (!archivio.rimuovi(ultima)) {
            invia(sender, "errore");
            return;
        }
        // Le entità in zone non caricate vengono eliminate al prossimo caricamento
        World mondo = getServer().getWorld(ultima.mondo());
        if (mondo != null && mondo.isChunkLoaded(((int) Math.floor(ultima.x())) >> 4,
                ((int) Math.floor(ultima.z())) >> 4)) {
            rimuoviEntita(new Location(mondo, ultima.x(), ultima.y(), ultima.z()), ultima.id());
        }
        consegna(bersaglio, ultima);
        invia(sender, "recupero-staff", val("giocatore", bersaglio.getName()));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("westtombe.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return List.of("recupera");
        }
        if (args.length == 2) {
            return getServer().getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return List.of();
    }
}
