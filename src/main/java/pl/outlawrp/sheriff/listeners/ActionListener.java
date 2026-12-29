package pl.outlawrp.sheriff.listeners;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.gui.Gui;
import pl.outlawrp.sheriff.gui.CuffGui;
import pl.outlawrp.sheriff.gui.LockpickGui;
import pl.outlawrp.sheriff.storage.CrimeRecord;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Economy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ActionListener implements Listener {
    private record Hit(UUID attacker, long time) {}

    private final Map<UUID, Long> badgeCooldown = new HashMap<>();
    private final Map<UUID, Hit> lastHit = new HashMap<>();
    private final OutlawSheriff plugin;

    public ActionListener(OutlawSheriff plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.LOW)
    public void onEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof Player target)) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType() == Material.SHEARS && plugin.lasso().isCaught(target)) {
            e.setCancelled(true);
            plugin.lasso().free(target);
            return;
        }
        String type = plugin.items().type(hand);
        // menu zakutego: kajdankami albo pustą ręką
        if (plugin.cuffs().isCuffed(target) && !plugin.cuffs().isCuffed(p) && !plugin.jail().isJailed(p)
                && ("cuffs".equals(type) || hand.getType().isAir()) && plugin.cuffs().mayUncuff(p, target)
                && p.getLocation().distance(target.getLocation()) <= plugin.getConfig().getDouble("cuffs.range", 3)) {
            e.setCancelled(true);
            new CuffGui(plugin, target).open(p);
            return;
        }
        if (type == null) return;
        e.setCancelled(true);
        if (plugin.jail().isJailed(p)) return;
        boolean near = p.getLocation().distance(target.getLocation()) <= plugin.getConfig().getDouble("cuffs.range", 3);
        if (type.equals("lockpick")) {
            if (near && plugin.cuffs().isCuffed(target) && !plugin.cuffs().isCuffed(p)) {
                new LockpickGui(plugin, target).open(p);
            }
            return;
        }
        if (plugin.cuffs().isCuffed(p)) return;
        switch (type) {
            case "lasso" -> plugin.lasso().throwAt(p);
            case "badge" -> showBadges(p);
            case "cuffs" -> {
                if (near) useCuffs(p, target);
            }
            default -> {}
        }
    }

    private void useCuffs(Player p, Player target) {
        if (plugin.cuffs().isCuffed(target)) {
            plugin.msg(p, "no-permission");
        } else if (!plugin.items().isSheriff(p) && !plugin.cuffs().huntable(target)) {
            plugin.msg(p, "no-permission");
        } else if (!plugin.jail().isJailed(target)) {
            plugin.cuffs().startAction(p, target, true);
        }
    }

    private void showBadges(Player p) {
        long now = System.currentTimeMillis();
        if (badgeCooldown.getOrDefault(p.getUniqueId(), 0L) > now) return;
        badgeCooldown.put(p.getUniqueId(), now + 3000);
        double range = plugin.getConfig().getDouble("sheriff.badge-range", 5);
        PlayerData own = plugin.items().officer(p);
        p.swingMainHand();
        plugin.msg(p, "badge-header");
        int found = 0;
        for (Player other : p.getWorld().getPlayers()) {
            if (other.getLocation().distance(p.getLocation()) > range) continue;
            if (!other.equals(p) && own != null) {
                // przebieraniec przedstawia się nazwiskiem z munduru
                plugin.msg(other, "badge-shown", "player", own.name, "rank", rank(own), "city",
                        Cities.name(plugin, own.officeCity));
            }
            PlayerData d = plugin.items().officer(other);
            if (d == null) continue;
            found++;
            plugin.msg(p, "badge-line", "player", d.name, "rank", rank(d), "city",
                    Cities.name(plugin, d.officeCity));
        }
        if (found == 0) plugin.msg(p, "badge-none");
    }

    private String rank(PlayerData d) {
        return "deputy".equals(d.rank) ? "Deputy Sheriff" : "Sheriff";
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType() == Material.SHEARS && plugin.lasso().isCaught(p)) {
            plugin.lasso().free(p);
            return;
        }
        String type = plugin.items().type(hand);
        if (type == null || type.equals("hat")) return;
        e.setCancelled(true);
        if (plugin.jail().isJailed(p)) return;
        if (plugin.cuffs().isCuffed(p)) {
            if ((type.equals("shackle") || type.equals("lockpick")) && plugin.items().first(p, "lockpick") != null) {
                new LockpickGui(plugin, p).open(p);
            }
        } else if (type.equals("lasso")) plugin.lasso().throwAt(p);
        else if (type.equals("badge")) showBadges(p);
    }

    /** Ostatni napastnik - także gdy inny plugin anuluje cios (nokaut). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Object source = e.getDamager() instanceof Projectile pr ? pr.getShooter() : e.getDamager();
        if (source instanceof Player attacker && !attacker.equals(victim)) {
            lastHit.put(victim.getUniqueId(), new Hit(attacker.getUniqueId(), System.currentTimeMillis()));
        }
    }

    private void payKillBounty(Player victim) {
        PlayerData d = plugin.data().get(victim);
        Hit hit = lastHit.remove(victim.getUniqueId());
        Player killer = victim.getKiller();
        if (killer == null && hit != null && System.currentTimeMillis() - hit.time() < 180_000) {
            killer = plugin.getServer().getPlayer(hit.attacker());
        }
        if (d.bounty <= 0 || !d.bountyDead || killer == null || killer.equals(victim)) return;
        if (!Economy.give(killer, d.bounty)) return;
        String amount = String.valueOf(d.bounty);
        String name = killer.getName();
        d.bounty = 0;
        d.crimes.clear();
        plugin.wanted().setStars(d, 0);
        plugin.getServer().getOnlinePlayers().forEach(x -> plugin.msg(x, "bounty-killed",
                "player", victim.getName(), "killer", name, "amount", amount));
        plugin.posters().refresh();
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking()) plugin.lasso().sneak(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.items().type(e.getItemInHand()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix()) {
            if (plugin.items().type(i) != null) e.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Gui gui)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() == e.getInventory() && e.getWhoClicked() instanceof Player p) {
            // akcja w następnym ticku - bezpieczne zamykanie GUI
            int slot = e.getRawSlot();
            var click = e.getClick();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.getOpenInventory().getTopInventory().getHolder() == gui) gui.click(p, slot, click);
            });
        } else if (e.getClickedInventory() != null && e.getWhoClicked() instanceof Player p && e.getCurrentItem() != null) {
            gui.clickOwn(p, e.getCurrentItem().clone());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Gui) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Gui gui && e.getPlayer() instanceof Player p) gui.closed(p);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (plugin.getConfig().getBoolean("hat.prevent-drop") && plugin.items().is(e.getItemDrop().getItemStack(), "hat")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        plugin.lasso().free(p);
        payKillBounty(p);
        plugin.cuffs().stopEscort(p);
        PlayerData d = plugin.data().get(p);
        if (!e.getKeepInventory() && plugin.items().first(p, "shackle") != null) {
            e.getDrops().removeIf(i -> plugin.items().is(i, "shackle"));
            if (d.held != null) {
                e.getDrops().add(ItemStack.deserializeBytes(java.util.Base64.getDecoder().decode(d.held)));
                d.held = null;
            }
        }
        if (plugin.cuffs().isCuffed(p)) plugin.cuffs().uncuff(p, null);
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent e) {
        if (plugin.cuffs().isCuffed(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        if (plugin.items().is(e.getEntity().getItemStack(), "shackle")) e.setCancelled(true);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        PlayerData d = plugin.data().get(e.getPlayer());
        var cell = plugin.jail().cell(d);
        if (d.jailLeft > 0 && cell != null) e.setRespawnLocation(cell);
        else if (d.releasePending) {
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.jail().release(d));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            if (plugin.cuffs().consumeCrashPenalty(p)) punish(p);
            else plugin.jail().onJoin(p);
            if (plugin.cuffs().isCuffed(p)) plugin.cuffs().shackle(p);
            else plugin.cuffs().restore(p);
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data().get(p);
        plugin.lasso().free(p);
        plugin.cuffs().stopEscort(p);
        plugin.wanted().hide(p);
        if (!plugin.getServer().isStopping()) {
            if (d.jailLeft > 0) d.jailLeft += plugin.getConfig().getInt("logout.penalty-jailed-seconds");
            else if (d.cuffed) punish(p);
        }
        d.lastSeen = System.currentTimeMillis();
        plugin.data().save(d);
    }

    private void punish(Player p) {
        var c = plugin.getConfig();
        PlayerData d = plugin.data().get(p);
        if (!c.getBoolean("logout.enabled", false) || (c.getBoolean("logout.require-crimes") && d.crimes.isEmpty())) return;
        int time = c.getInt("logout.penalty-seconds", 600);
        if (!plugin.jail().jail(d, time, Cities.nearest(plugin, p.getLocation()))) return;
        d.records.add(new CrimeRecord(System.currentTimeMillis(), "Ucieczka (wyjście w kajdankach)",
                d.stars, time, 0, "System"));
        d.crimes.clear();
        plugin.wanted().setStars(d, 0);
        plugin.msg(p, "logout-jail");
    }
}
