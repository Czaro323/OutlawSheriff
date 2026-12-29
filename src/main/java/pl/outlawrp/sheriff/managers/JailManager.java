package pl.outlawrp.sheriff.managers;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Text;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class JailManager {
    /** Pozycje dla wątku voice chatu (nie wolno tam czytać świata). */
    public record Pos(UUID world, double x, double y, double z, boolean jailed) {}

    private final OutlawSheriff plugin;
    private final Set<UUID> allowedTeleport = new HashSet<>();
    public final Map<UUID, Pos> voiceCache = new ConcurrentHashMap<>();

    public JailManager(OutlawSheriff plugin) { this.plugin = plugin; }

    public boolean isJailed(Player p) { return plugin.data().get(p).jailLeft > 0; }

    public boolean teleportAllowed(Player p) { return allowedTeleport.contains(p.getUniqueId()); }

    public void teleport(Player p, Location to) {
        allowedTeleport.add(p.getUniqueId());
        try {
            p.leaveVehicle();
            p.teleport(to);
        } finally {
            allowedTeleport.remove(p.getUniqueId());
        }
    }

    public Location cell(PlayerData d) { return d.cell == null ? null : plugin.data().getLocation(d.jailCity + ".cells." + d.cell); }

    private String freeCell(String city) {
        List<String> ids = new ArrayList<>(plugin.data().keys(city + ".cells"));
        ids.sort(Comparator.comparingLong((String id) -> plugin.data().all().stream()
                .filter(d -> d.jailLeft > 0 && city.equals(d.jailCity) && id.equals(d.cell)).count()));
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Zwraca false, gdy miasto nie ma celi lub punktu wyjścia. */
    public boolean jail(PlayerData d, int seconds, String city) {
        String cell = freeCell(city);
        if (cell == null || plugin.data().getLocation(city + ".release") == null) return false;
        d.jailCity = city;
        d.bail = 0;
        d.cell = cell;
        d.jailLeft = Math.max(1, Math.min(seconds, plugin.getConfig().getInt("jail.max-seconds", 3600)));
        d.cuffed = false;
        d.releasePending = false;
        Player prisoner = Bukkit.getPlayer(d.id);
        if (prisoner != null) plugin.cuffs().restore(prisoner);
        d.lastSeen = System.currentTimeMillis();
        plugin.data().save(d);
        Player p = Bukkit.getPlayer(d.id);
        if (p != null && !p.isDead()) {
            p.closeInventory();
            teleport(p, cell(d));
            plugin.msg(p, "jailed", "time", Text.time(d.jailLeft));
        }
        return true;
    }

    public void release(PlayerData d) {
        d.jailLeft = 0;
        d.cell = null;
        d.bail = 0;
        Player p = Bukkit.getPlayer(d.id);
        Location out = plugin.data().getLocation(d.jailCity + ".release");
        d.releasePending = p == null || out == null || p.isDead();
        if (!d.releasePending) {
            teleport(p, out);
            plugin.msg(p, "released");
        }
        plugin.data().save(d);
    }

    public void onJoin(Player p) {
        PlayerData d = plugin.data().get(p);
        if (d.jailLeft > 0 && plugin.getConfig().getBoolean("jail.count-offline") && d.lastSeen > 0) {
            d.jailLeft -= (int) ((System.currentTimeMillis() - d.lastSeen) / 1000);
            if (d.jailLeft <= 0) {
                release(d);
                return;
            }
        }
        Location cell = cell(d);
        if (d.jailLeft > 0 && cell != null) teleport(p, cell);
        else if (d.releasePending) release(d);
    }

    public void tickSecond() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = plugin.data().get(p);
            if (d.jailLeft <= 0 || p.isDead()) continue;
            d.jailLeft--;
            d.lastSeen = System.currentTimeMillis();
            if (d.jailLeft == 0) {
                release(d);
                continue;
            }
            p.sendActionBar(Text.of(plugin.raw("jail-time", "time", Text.time(d.jailLeft))));
            contain(p, p.getLocation());
            if (d.jailLeft % 30 == 0) plugin.data().save(d);
        }
    }

    /** Cofa do celi, gdy gracz jest poza jej promieniem. */
    public void contain(Player p, Location at) {
        Location cell = cell(plugin.data().get(p));
        if (cell == null) return;
        double r = plugin.getConfig().getDouble("jail.cell-radius", 2.5);
        if (!cell.getWorld().equals(at.getWorld()) || cell.distanceSquared(at) > r * r) teleport(p, cell);
    }

    public void updateVoiceCache() {
        voiceCache.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        for (Player p : Bukkit.getOnlinePlayers()) {
            Location l = p.getEyeLocation();
            voiceCache.put(p.getUniqueId(), new Pos(l.getWorld().getUID(), l.getX(), l.getY(), l.getZ(), isJailed(p)));
        }
    }
}
