package pl.outlawrp.sheriff.managers;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.gui.ArrestGui;
import pl.outlawrp.sheriff.storage.CrimeRecord;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Economy;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Text;

import java.util.*;

public final class CuffManager {
    /** Trwające zakuwanie lub rozkuwanie. */
    private static final class Action {
        final UUID target;
        final boolean cuff;
        int ticks;
        Action(UUID target, boolean cuff) { this.target = target; this.cuff = cuff; }
    }

    private final OutlawSheriff plugin;
    private final Map<UUID, UUID> escort = new HashMap<>();
    private final Map<UUID, UUID> cuffedBy = new HashMap<>();
    private final Map<UUID, Action> actions = new HashMap<>();
    private final Set<UUID> inZone = new HashSet<>();
    private final Set<UUID> crashed = new HashSet<>();

    public CuffManager(OutlawSheriff plugin) {
        this.plugin = plugin;
        boolean punish = plugin.getConfig().getBoolean("logout.punish-after-server-crash");
        plugin.data().all().stream().filter(d -> d.cuffed).forEach(d -> {
            if (punish) crashed.add(d.id);
            else d.cuffed = false;
        });
    }

    public boolean consumeCrashPenalty(Player p) { return crashed.remove(p.getUniqueId()); }

    public boolean isCuffed(Player p) { return plugin.data().get(p).cuffed; }

    public void startAction(Player actor, Player target, boolean cuff) {
        if (actions.containsKey(actor.getUniqueId())
                || actions.values().stream().anyMatch(a -> a.target.equals(target.getUniqueId()))) return;
        actions.put(actor.getUniqueId(), new Action(target.getUniqueId(), cuff));
        plugin.msg(target, cuff ? "cuffing-you" : "uncuffing-you", "player", actor.getName());
    }

    public boolean mayUncuff(Player actor, Player target) {
        return actor.getUniqueId().equals(cuffedBy.get(target.getUniqueId())) || plugin.items().isSheriff(actor);
    }

    /** Cywil (łowca nagród) może zakuć tylko gracza z listem gończym. */
    public boolean huntable(Player target) {
        return plugin.getConfig().getBoolean("hunter.enabled", true) && plugin.data().get(target).bounty > 0;
    }

    /** Oddanie poszukiwanego na komisariacie przez łowcę. */
    private void deliver(Player hunter, Player prisoner, String city) {
        PlayerData d = plugin.data().get(prisoner);
        int time = plugin.getConfig().getInt("hunter.jail-seconds", 600);
        int stars = d.stars;
        stopEscort(prisoner);
        if (!plugin.jail().jail(d, time, city)) {
            plugin.msg(hunter, "no-cell");
            return;
        }
        prisoner.removePotionEffect(PotionEffectType.SLOWNESS);
        cuffedBy.remove(prisoner.getUniqueId());
        d.records.add(new CrimeRecord(System.currentTimeMillis(), "List gończy: " + d.bountyReason, stars, time, 0,
                hunter.getName() + " (łowca, " + Cities.name(plugin, city) + ")"));
        if (Economy.give(hunter, d.bounty)) {
            plugin.msg(hunter, "bounty-reward", "player", prisoner.getName(), "amount", String.valueOf(d.bounty));
            d.bounty = 0;
        }
        d.crimes.clear();
        plugin.wanted().setStars(d, 0);
        plugin.posters().refresh();
    }

    public void cuff(Player target, Player by) {
        PlayerData d = plugin.data().get(target);
        d.cuffed = true;
        plugin.data().save(d);
        if (by != null) cuffedBy.put(target.getUniqueId(), by.getUniqueId());
        target.closeInventory();
        target.leaveVehicle();
        shackle(target);
        applySlow(target);
        if (by != null) plugin.items().useCuffs(by.getInventory().getItemInMainHand());
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1f, 0.8f);
        plugin.msg(target, "cuffed", "player", by == null ? "-" : by.getName());
        if (by != null) plugin.msg(by, "cuffed-other", "player", target.getName());
    }

    public void uncuff(Player target, Player by) {
        PlayerData d = plugin.data().get(target);
        d.cuffed = false;
        plugin.data().save(d);
        stopEscort(target);
        cuffedBy.remove(target.getUniqueId());
        restore(target);
        target.removePotionEffect(PotionEffectType.SLOWNESS);
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_CHAIN_BREAK, 1f, 1.2f);
        plugin.msg(target, "uncuffed");
        if (by != null && !by.equals(target)) plugin.msg(by, "uncuffed-other", "player", target.getName());
    }

    private void applySlow(Player p) {
        int level = plugin.getConfig().getInt("cuffs.slowness-level", 2);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, level - 1, false, false));
    }

    public void toggleEscort(Player leader, Player prisoner) {
        if (leader.getUniqueId().equals(escort.get(prisoner.getUniqueId()))) {
            escort.remove(prisoner.getUniqueId());
            plugin.msg(leader, "escort-off", "player", prisoner.getName());
            plugin.msg(prisoner, "escorted-off", "player", leader.getName());
        } else {
            escort.put(prisoner.getUniqueId(), leader.getUniqueId());
            plugin.msg(leader, "escort-on", "player", prisoner.getName());
            plugin.msg(prisoner, "escorted-on", "player", leader.getName());
        }
    }

    /** Usuwa prowadzenie, w którym gracz uczestniczy. */
    public void stopEscort(Player p) {
        escort.remove(p.getUniqueId());
        escort.values().removeIf(p.getUniqueId()::equals);
    }

    public Player prisonerOf(Player leader) {
        for (var e : escort.entrySet()) {
            if (e.getValue().equals(leader.getUniqueId())) return Bukkit.getPlayer(e.getKey());
        }
        return null;
    }

    /** Wkłada do ręki "zakute ręce"; poprzedni przedmiot jest zapisany w danych gracza. */
    public void shackle(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < 9; i++) {
            if (plugin.items().is(inv.getItem(i), "shackle")) {
                inv.setHeldItemSlot(i);
                return;
            }
        }
        PlayerData d = plugin.data().get(p);
        int slot = inv.getHeldItemSlot();
        ItemStack current = inv.getItem(slot);
        if (current != null && !current.getType().isAir()) {
            d.held = Base64.getEncoder().encodeToString(current.serializeAsBytes());
            d.heldSlot = slot;
        }
        inv.setItem(slot, plugin.items().shackle());
        plugin.data().save(d);
    }

    /** Usuwa zakute ręce i oddaje zapisany przedmiot. */
    public void restore(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (plugin.items().is(inv.getItem(i), "shackle")) inv.setItem(i, null);
        }
        PlayerData d = plugin.data().get(p);
        if (d.held == null) return;
        ItemStack old = ItemStack.deserializeBytes(Base64.getDecoder().decode(d.held));
        d.held = null;
        ItemStack there = inv.getItem(d.heldSlot);
        if (there == null || there.getType().isAir()) inv.setItem(d.heldSlot, old);
        else inv.addItem(old).values().forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
        plugin.data().save(d);
    }

    private void tickActions() {
        int total = Math.max(1, plugin.getConfig().getInt("cuffs.action-ticks", 40));
        for (var e : new ArrayList<>(actions.entrySet())) {
            Player actor = Bukkit.getPlayer(e.getKey());
            Action a = e.getValue();
            Player target = Bukkit.getPlayer(a.target);
            if (actor == null || target == null || actor.isDead() || target.isDead()
                    || !actor.getWorld().equals(target.getWorld())
                    || actor.getLocation().distance(target.getLocation()) > plugin.getConfig().getDouble("cuffs.range", 3)
                    || isCuffed(target) == a.cuff
                    || (a.cuff && !plugin.items().is(actor.getInventory().getItemInMainHand(), "cuffs"))) {
                actions.remove(e.getKey());
                if (actor != null) plugin.msg(actor, "action-cancel");
                continue;
            }
            a.ticks++;
            int filled = a.ticks * 20 / total;
            var bar = Text.of((a.cuff ? "&eZakuwanie " : "&eRozkuwanie ") + "&a" + "|".repeat(Math.min(20, filled))
                    + "&8" + "|".repeat(Math.max(0, 20 - filled)));
            actor.sendActionBar(bar);
            target.sendActionBar(bar);
            double angle = a.ticks * 0.5;
            target.getWorld().spawnParticle(Particle.DUST,
                    target.getLocation().add(Math.cos(angle) * 0.5, 0.6 + 0.5 * a.ticks / total, Math.sin(angle) * 0.5),
                    2, new Particle.DustOptions(Color.SILVER, 0.8f));
            if (a.ticks % 8 == 0) {
                actor.swingMainHand();
                target.getWorld().playSound(target.getLocation(), Sound.BLOCK_CHAIN_HIT, 1f, 1f);
            }
            if (a.ticks >= total) {
                actions.remove(e.getKey());
                if (a.cuff) cuff(target, actor);
                else uncuff(target, actor);
            }
        }
    }

    /** Wywoływane co tick. */
    public void tick() {
        tickActions();
        for (Player p : Bukkit.getOnlinePlayers()) if (isCuffed(p) && !p.isDead()) applySlow(p);
        double keep = plugin.getConfig().getDouble("cuffs.escort-distance", 2.0);
        for (var e : new ArrayList<>(escort.entrySet())) {
            Player prisoner = Bukkit.getPlayer(e.getKey());
            Player leader = Bukkit.getPlayer(e.getValue());
            if (prisoner == null || leader == null || leader.isDead() || prisoner.isDead() || !isCuffed(prisoner)) {
                escort.remove(e.getKey());
                continue;
            }
            Location a = prisoner.getLocation(), b = leader.getLocation();
            if (!a.getWorld().equals(b.getWorld()) || a.distance(b) > 8) {
                prisoner.teleport(b);
            } else if (a.distance(b) > keep) {
                Vector v = b.toVector().subtract(a.toVector()).normalize().multiply(0.3);
                if (b.getY() > a.getY() + 0.5) v.setY(0.4);
                else v.setY(Math.min(v.getY(), prisoner.getVelocity().getY()));
                prisoner.setVelocity(v);
            }
        }
    }

    /** Okrąg i menu aresztu w strefie każdego miasta. */
    public void zoneTick() {
        double radius = plugin.getConfig().getDouble("arrest.zone-radius", 1.5);
        double show = plugin.getConfig().getDouble("arrest.show-distance", 15);
        for (Player officer : Bukkit.getOnlinePlayers()) {
            Player prisoner = prisonerOf(officer);
            String city = prisoner == null ? null : Cities.nearest(plugin, officer.getLocation());
            Location zone = city == null ? null : plugin.data().getLocation(city + ".zone");
            boolean law = city != null && plugin.items().hasJurisdiction(officer, city);
            // listy są globalne - łowca oddaje w dowolnym mieście
            boolean hunter = !law && city != null && huntable(prisoner);
            if (zone == null || !officer.getWorld().equals(zone.getWorld())
                    || officer.getLocation().distance(zone) > show || (!law && !hunter)) {
                inZone.remove(officer.getUniqueId());
                continue;
            }
            for (int i = 0; i < 32; i++) {
                double angle = Math.PI * 2 * i / 32;
                officer.spawnParticle(Particle.DUST, zone.clone().add(Math.cos(angle) * radius, 0.1, Math.sin(angle) * radius),
                        1, new Particle.DustOptions(Color.ORANGE, 1f));
            }
            if (officer.getLocation().distance(zone) > radius) {
                inZone.remove(officer.getUniqueId());
            } else if (prisoner.getLocation().distance(officer.getLocation()) <= 5 && inZone.add(officer.getUniqueId())) {
                if (law) new ArrestGui(plugin, prisoner, city).open(officer);
                else deliver(officer, prisoner, city);
            }
        }
    }

    public void shutdown() {
        for (Player p : Bukkit.getOnlinePlayers()) if (isCuffed(p)) uncuff(p, null);
        actions.clear();
        escort.clear();
    }
}
