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
import pl.outlawrp.sheriff.util.Text;

import java.util.*;

/** Plakaty: n-ty plakat pokazuje n-ty najwyższy list gończy. Encje nie są zapisywane w świecie. */
public final class PosterManager {
    private record Poster(String content, List<Entity> parts) {}

    private final OutlawSheriff plugin;
    private final Map<String, Poster> shown = new HashMap<>();

    public PosterManager(OutlawSheriff plugin) { this.plugin = plugin; }

    public void refresh() {
        List<PlayerData> wanted = plugin.data().all().stream()
                .filter(d -> d.bounty > 0 && d.jailLeft <= 0)
                .sorted(Comparator.comparingInt((PlayerData d) -> d.bounty).reversed()).toList();
        List<String> ids = new ArrayList<>(plugin.data().keys("posters"));
        Collections.sort(ids);
        Map<String, PlayerData> slots = new LinkedHashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            slots.put("posters." + ids.get(i), i < wanted.size() ? wanted.get(i) : null);
        }
        new ArrayList<>(shown.keySet()).stream().filter(k -> !slots.containsKey(k)).forEach(this::remove);
        for (var e : slots.entrySet()) {
            String path = e.getKey();
            PlayerData d = e.getValue();
            if (d == null) {
                remove(path);
                continue;
            }
            String content = "&4&lWANTED\n&0" + d.name + "\n&4" + d.bounty + "$\n&8"
                    + (d.bountyDead ? "ŻYWY LUB MARTWY" : "TYLKO ŻYWY");
            Poster old = shown.get(path);
            if (old != null && old.content().equals(content) && old.parts().stream().allMatch(Entity::isValid)) continue;
            remove(path);
            Location l = plugin.data().getLocation(path);
            if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
            shown.put(path, new Poster(content, spawn(l, d, content)));
        }
    }

    private List<Entity> spawn(Location l, PlayerData d, String content) {
        // l = środek ściany, yaw na zewnątrz; plakat ok. 1,1 x 1,3 bloku
        double yaw = Math.toRadians(l.getYaw());
        double ox = -Math.sin(yaw), oz = Math.cos(yaw);
        Location boardAt = l.clone();
        boardAt.setYaw(l.getYaw() + 180);
        boardAt.setPitch(0);
        ItemDisplay board = l.getWorld().spawn(boardAt, ItemDisplay.class, b -> {
            b.setPersistent(false);
            b.setItemStack(plugin.items().create("poster"));
            b.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(1.1f, 0.87f, 1f), new AxisAngle4f()));
        });
        TextDisplay text = l.getWorld().spawn(l.clone().add(ox * 0.03, -0.56, oz * 0.03), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.text(Text.of(content));
            t.setBillboard(Display.Billboard.FIXED);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setShadowed(false);
            t.setLineWidth(200);
            t.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(0.45f, 0.45f, 0.45f), new AxisAngle4f()));
        });
        Location headAt = l.clone().add(ox * 0.03, 0.26, oz * 0.03);
        headAt.setYaw(l.getYaw() + 180);
        headAt.setPitch(0);
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(d.id));
        head.setItemMeta(meta);
        ItemDisplay image = l.getWorld().spawn(headAt, ItemDisplay.class, h -> {
            h.setPersistent(false);
            h.setItemStack(head);
            h.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(0.95f, 0.95f, 0.08f), new AxisAngle4f()));
        });
        return List.of(board, text, image);
    }

    private void remove(String id) {
        Poster p = shown.remove(id);
        if (p != null) p.parts().forEach(Entity::remove);
    }

    public void clear() { new ArrayList<>(shown.keySet()).forEach(this::remove); }
}
