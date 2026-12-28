package pl.outlawrp.sheriff.listeners;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.gui.Gui;

public final class RestrictionListener implements Listener {
    private final OutlawSheriff plugin;

    public RestrictionListener(OutlawSheriff plugin) { this.plugin = plugin; }

    private boolean cuffed(Player p) { return plugin.cuffs().isCuffed(p); }
    private boolean restricted(Player p) { return cuffed(p) || plugin.jail().isJailed(p); }

    private void block(Cancellable e, Entity who) {
        if (who instanceof Player p && restricted(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void damage(EntityDamageByEntityEvent e) {
        Object source = e.getDamager() instanceof Projectile pr ? pr.getShooter() : e.getDamager();
        if (source instanceof Player p && restricted(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!restricted(p)) return;
        if (cuffed(p) && plugin.items().is(e.getItem(), "lockpick")) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interactEntity(PlayerInteractEntityEvent e) { block(e, e.getPlayer()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Gui)) block(e, e.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void open(InventoryOpenEvent e) {
        if (!(e.getInventory().getHolder() instanceof Gui)) block(e, e.getPlayer());
    }

    @EventHandler public void drop(PlayerDropItemEvent e) { block(e, e.getPlayer()); }
    @EventHandler public void pickup(EntityPickupItemEvent e) { block(e, e.getEntity()); }
    @EventHandler public void consume(PlayerItemConsumeEvent e) { block(e, e.getPlayer()); }
    @EventHandler public void swap(PlayerSwapHandItemsEvent e) { block(e, e.getPlayer()); }
    @EventHandler public void brk(BlockBreakEvent e) { block(e, e.getPlayer()); }
    @EventHandler public void place(BlockPlaceEvent e) { block(e, e.getPlayer()); }
    @EventHandler public void vehicle(VehicleEnterEvent e) { block(e, e.getEntered()); }
    @EventHandler public void mount(EntityMountEvent e) { block(e, e.getEntity()); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void teleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (plugin.jail().isJailed(p) && !plugin.jail().teleportAllowed(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void move(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (e.hasChangedBlock() && plugin.jail().isJailed(p)) plugin.jail().contain(p, e.getTo());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void command(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("outlaw.admin")) return;
        boolean jailed = plugin.jail().isJailed(p);
        if (!jailed && !cuffed(p) && !plugin.lasso().isCaught(p)) return;
        String label = e.getMessage().substring(1).split(" ")[0].toLowerCase();
        if (plugin.getConfig().getStringList("jail.allowed-commands").contains(label)) return;
        e.setCancelled(true);
        plugin.msg(p, "blocked");
    }
}
