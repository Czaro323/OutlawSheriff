package pl.outlawrp.sheriff.managers;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Text;

import java.util.*;

/** Plakaty: n-ty plakat pokazuje n-ty najwyższy list gończy. Encje nie są zapisywane w świecie. */
public final class PosterManager {
    private record Poster(String content, List<Entity> parts) {}

    private final OutlawSheriff plugin;
    private final Map<String, Poster> shown = new HashMap<>();

    public PosterManager(OutlawSheriff plugin) { this.plugin = plugin; }

    public void refresh() {
        long now = System.currentTimeMillis();
        for (PlayerData d : plugin.data().all()) {
            if (d.bounty > 0 && d.bountyExpires < now) {
                d.bounty = 0;
                plugin.data().save(d);
            }
        }
        // Saint Denver wiesza wszystkie listy, pozostałe miasta tylko swoje
        Map<String, PlayerData> slots = new LinkedHashMap<>();
        for (String city : Cities.IDS) {
            List<PlayerData> wanted = plugin.data().all().stream()
                    .filter(d -> d.bounty > 0 && d.jailLeft <= 0)
                    .filter(d -> city.equals(Cities.IDS.get(0)) || city.equals(d.bountyCity))
                    .sorted(Comparator.comparingInt((PlayerData d) -> d.bounty).reversed()).toList();
            List<String> ids = new ArrayList<>(plugin.data().keys(city + ".posters"));
            Collections.sort(ids);
            for (int i = 0; i < ids.size(); i++) {
                slots.put(city + ".posters." + ids.get(i), i < wanted.size() ? wanted.get(i) : null);
            }
        }
        new ArrayList<>(shown.keySet()).stream().filter(k -> !slots.containsKey(k)).forEach(this::remove);
        for (var e : slots.entrySet()) {
            String path = e.getKey();
            PlayerData d = e.getValue();
            if (d == null) {
                remove(path);
                continue;
            }
            String content = "&4&lWANTED\n&0" + d.name + "\n&4" + d.bounty + "$\n&6" + "★".repeat(d.stars)
                    + "\n&0" + (d.bountyDead ? "ŻYWY LUB MARTWY" : "TYLKO ŻYWY")
                    + "\n&8" + Cities.name(plugin, d.bountyCity);
            Poster old = shown.get(path);
            if (old != null && old.content().equals(content) && old.parts().stream().allMatch(Entity::isValid)) continue;
            remove(path);
            Location l = plugin.data().getLocation(path);
            if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
            shown.put(path, new Poster(content, spawn(l, d, content)));
        }
    }

    private List<Entity> spawn(Location l, PlayerData d, String content) {
        double yaw = Math.toRadians(l.getYaw());
        Location boardAt = l.clone().add(Math.sin(yaw) * 0.04, 1.1, -Math.cos(yaw) * 0.04);
        boardAt.setYaw(l.getYaw() + 180);
        ItemDisplay board = l.getWorld().spawn(boardAt, ItemDisplay.class, b -> {
            b.setPersistent(false);
            b.setItemStack(plugin.items().create("poster"));
            b.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(1.4f, 1.6f, 1f), new AxisAngle4f()));
        });
        TextDisplay text = l.getWorld().spawn(l.clone().add(0, 0.1, 0), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.text(Text.of(content));
            t.setBillboard(Display.Billboard.FIXED);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setShadowed(false);
            t.setLineWidth(120);
            t.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(0.7f, 0.7f, 0.7f), new AxisAngle4f()));
        });
        Location headAt = l.clone().add(0, 1.7, 0);
        headAt.setYaw(l.getYaw() + 180);
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(d.id));
        head.setItemMeta(meta);
        ItemDisplay image = l.getWorld().spawn(headAt, ItemDisplay.class, h -> {
            h.setPersistent(false);
            h.setItemStack(head);
            h.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(0.9f, 0.9f, 0.1f), new AxisAngle4f()));
        });
        return List.of(board, text, image);
    }

    private void remove(String id) {
        Poster p = shown.remove(id);
        if (p != null) p.parts().forEach(Entity::remove);
    }

    public void clear() { new ArrayList<>(shown.keySet()).forEach(this::remove); }
}
