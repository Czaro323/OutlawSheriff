package pl.outlawrp.sheriff.util;

import org.bukkit.Location;
import pl.outlawrp.sheriff.OutlawSheriff;

import java.util.List;

public final class Cities {
    public static final List<String> IDS = List.of("saint_denver", "gold_valley", "silver_creek");

    private Cities() {}

    public static String name(OutlawSheriff plugin, String id) {
        return id == null ? "-" : plugin.getConfig().getString("cities." + id + ".name", id);
    }

    /** Miasto, którego strefa aresztu jest najbliżej; domyślnie pierwsze. */
    public static String nearest(OutlawSheriff plugin, Location l) {
        String best = IDS.get(0);
        double dist = Double.MAX_VALUE;
        for (String id : IDS) {
            Location z = plugin.data().getLocation(id + ".zone");
            if (z != null && z.getWorld().equals(l.getWorld()) && z.distanceSquared(l) < dist) {
                dist = z.distanceSquared(l);
                best = id;
            }
        }
        return best;
    }
}
