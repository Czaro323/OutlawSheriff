package pl.outlawrp.sheriff.managers;

import org.bukkit.*;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.util.Text;

import java.util.*;

public final class LassoManager {
    private static final class Flight {
        final UUID thrower;
        final Vector velocity;
        final ItemDisplay loop;
        int age;
        Flight(UUID thrower, Vector velocity, ItemDisplay loop) {
            this.thrower = thrower;
            this.velocity = velocity;
            this.loop = loop;
        }
    }

    private static final class Catch {
        final UUID thrower;
        final long end;
        final ItemDisplay loop;
        int sneaks;
        int age;
        Catch(UUID thrower, long end, ItemDisplay loop) {
            this.thrower = thrower;
            this.end = end;
            this.loop = loop;
        }
    }

    private final OutlawSheriff plugin;
    private final List<Flight> flights = new ArrayList<>();
    private final Map<UUID, Catch> caught = new HashMap<>();
    private final Map<UUID, Long> cooldown = new HashMap<>();

    public LassoManager(OutlawSheriff plugin) { this.plugin = plugin; }

    public boolean isCaught(Player p) { return caught.containsKey(p.getUniqueId()); }

    public void throwAt(Player thrower) {
        long now = System.currentTimeMillis();
        UUID me = thrower.getUniqueId();
        if (flights.stream().anyMatch(f -> f.thrower.equals(me))
                || caught.values().stream().anyMatch(c -> c.thrower.equals(me))) {
            plugin.msg(thrower, "lasso-busy");
            return;
        }
        if (cooldown.getOrDefault(thrower.getUniqueId(), 0L) > now) {
            plugin.msg(thrower, "lasso-cooldown");
            return;
        }
        cooldown.put(thrower.getUniqueId(), now + plugin.getConfig().getLong("lasso.cooldown-seconds", 12) * 1000);
        Vector velocity = thrower.getEyeLocation().getDirection()
                .multiply(plugin.getConfig().getDouble("lasso.speed", 1.1)).add(new Vector(0, 0.15, 0));
        flights.add(new Flight(thrower.getUniqueId(), velocity, spawnLoop(thrower.getEyeLocation().subtract(0, 0.3, 0))));
        thrower.swingMainHand();
        thrower.getWorld().playSound(thrower.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 1f, 0.6f);
    }

    private ItemDisplay spawnLoop(Location l) {
        l.setYaw(0);
        l.setPitch(0);
        return l.getWorld().spawn(l, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(plugin.items().create("lasso_loop"));
            e.setTeleportDuration(2);
        });
    }

    private void spin(ItemDisplay loop, int age, float scale) {
        loop.setInterpolationDelay(0);
        loop.setInterpolationDuration(2);
        loop.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(age * 0.5f, 0, 1, 0),
                new Vector3f(scale, 1f, scale), new AxisAngle4f()));
    }

    private void rope(Player thrower, Location to) {
        Location from = thrower.getLocation().add(0, 1.1, 0);
        Vector line = to.toVector().subtract(from.toVector());
        int points = Math.max(2, (int) (line.length() * 5));
        for (int i = 0; i < points; i++) {
            double t = i / (double) points;
            // zwis liny
            Location at = from.clone().add(line.clone().multiply(t)).subtract(0, Math.sin(Math.PI * t) * 0.25, 0);
            thrower.getWorld().spawnParticle(Particle.DUST, at, 1, new Particle.DustOptions(Color.fromRGB(150, 105, 55), 0.6f));
        }
    }

    public void sneak(Player p) {
        Catch c = caught.get(p.getUniqueId());
        if (c == null) return;
        int needed = plugin.getConfig().getInt("lasso.escape-sneaks", 8);
        p.sendActionBar(Text.of("&eWyrywasz się: " + ++c.sneaks + "/" + needed));
        if (c.sneaks >= needed) {
            free(p);
            plugin.msg(p, "lasso-escaped");
        }
    }

    public void free(Player p) {
        Catch c = caught.remove(p.getUniqueId());
        if (c != null) {
            c.loop.remove();
            p.getWorld().playSound(p.getLocation(), Sound.ITEM_LEAD_UNTIED, 1f, 1f);
        }
    }

    private void tickFlights() {
        double range = plugin.getConfig().getDouble("lasso.range", 14);
        for (Flight f : new ArrayList<>(flights)) {
            Player thrower = Bukkit.getPlayer(f.thrower);
            Location at = f.loop.getLocation().add(f.velocity);
            f.velocity.setY(f.velocity.getY() - 0.035);
            if (thrower == null || !thrower.getWorld().equals(at.getWorld()) || ++f.age > 30
                    || at.distance(thrower.getLocation()) > range || at.getBlock().getType().isSolid()) {
                f.loop.remove();
                flights.remove(f);
                continue;
            }
            f.loop.teleport(at);
            spin(f.loop, f.age, 1.4f);
            rope(thrower, at);
            for (Player target : at.getWorld().getPlayers()) {
                if (target.equals(thrower) || target.getGameMode() == GameMode.SPECTATOR
                        || target.getGameMode() == GameMode.CREATIVE || isCaught(target)
                        || !target.getBoundingBox().expand(0.6).contains(at.toVector())) continue;
                flights.remove(f);
                caught.put(target.getUniqueId(), new Catch(f.thrower, System.currentTimeMillis()
                        + plugin.getConfig().getLong("lasso.duration-seconds", 15) * 1000, f.loop));
                target.leaveVehicle();
                target.getWorld().playSound(target.getLocation(), Sound.ITEM_LEAD_TIED, 1f, 0.8f);
                plugin.msg(target, "lassoed", "player", thrower.getName());
                plugin.msg(thrower, "lasso-hit", "player", target.getName());
                break;
            }
        }
    }

    /** Wywoływane co tick. */
    public void tick() {
        tickFlights();
        long now = System.currentTimeMillis();
        double range = plugin.getConfig().getDouble("lasso.range", 14);
        double strength = plugin.getConfig().getDouble("lasso.pull-strength", 0.3);
        for (var e : new ArrayList<>(caught.entrySet())) {
            Player target = Bukkit.getPlayer(e.getKey());
            Catch c = e.getValue();
            Player thrower = Bukkit.getPlayer(c.thrower);
            if (target == null || thrower == null || now > c.end || target.isDead() || thrower.isDead()
                    || !target.getWorld().equals(thrower.getWorld())
                    || target.getLocation().distance(thrower.getLocation()) > range + 5
                    || !plugin.items().has(thrower, "lasso")) {
                c.loop.remove();
                caught.remove(e.getKey());
                continue;
            }
            Vector diff = thrower.getLocation().toVector().subtract(target.getLocation().toVector());
            if (diff.length() > 3 && ++c.age % 3 == 0) {
                Vector v = diff.normalize().multiply(strength);
                v.setY(Math.max(-0.4, Math.min(0.2, v.getY())));
                target.setVelocity(v);
            }
            Location waist = target.getLocation().add(0, target.isSneaking() ? 0.7 : 0.95, 0);
            waist.setYaw(0);
            waist.setPitch(0);
            c.loop.teleport(waist);
            c.age++;
            spin(c.loop, 0, 1f);
            if (c.age % 2 == 0) rope(thrower, waist);
        }
    }

    public void shutdown() {
        flights.forEach(f -> f.loop.remove());
        caught.values().forEach(c -> c.loop.remove());
        flights.clear();
        caught.clear();
    }
}
