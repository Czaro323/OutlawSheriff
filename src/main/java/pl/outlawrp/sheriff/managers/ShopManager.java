package pl.outlawrp.sheriff.managers;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import pl.outlawrp.sheriff.OutlawSheriff;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

/** Oferty sklepów "paser" i "policja" w shops.yml, edytowane w GUI. */
public final class ShopManager {
    /** kind: cuffs, lockpick, lasso, mask albo item (data = base64). */
    public record Offer(String kind, int price, String data) {}

    private final OutlawSheriff plugin;
    private final File file;
    private final Map<String, List<Offer>> shops = new HashMap<>();

    public ShopManager(OutlawSheriff plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "shops.yml");
        if (!file.exists()) {
            shops.put("paser", new ArrayList<>(List.of(new Offer("cuffs", 500, ""),
                    new Offer("lockpick", 100, ""), new Offer("mask", 750, ""))));
            shops.put("policja", new ArrayList<>(List.of(new Offer("lasso", 300, ""))));
            save();
            return;
        }
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String shop : List.of("paser", "policja")) {
            List<Offer> list = new ArrayList<>();
            for (Map<?, ?> m : y.getMapList(shop)) {
                list.add(new Offer(String.valueOf(m.get("kind")), ((Number) m.get("price")).intValue(),
                        String.valueOf(m.get("data"))));
            }
            shops.put(shop, list);
        }
    }

    public List<Offer> offers(String shop) { return shops.computeIfAbsent(shop, k -> new ArrayList<>()); }

    public void add(String shop, ItemStack item) {
        if (offers(shop).size() >= 45) return;
        String type = plugin.items().type(item);
        if ("cuffs".equals(type) || "lockpick".equals(type) || "lasso".equals(type)) {
            offers(shop).add(new Offer(type, 100, ""));
        } else if (type == null) {
            offers(shop).add(new Offer("item", 100, Base64.getEncoder().encodeToString(item.serializeAsBytes())));
        }
        save();
    }

    public void setPrice(String shop, int index, int price) {
        Offer o = offers(shop).get(index);
        offers(shop).set(index, new Offer(o.kind(), Math.max(0, price), o.data()));
        save();
    }

    public void remove(String shop, int index) {
        offers(shop).remove(index);
        save();
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        shops.forEach((shop, list) -> y.set(shop, list.stream()
                .map(o -> Map.<String, Object>of("kind", o.kind(), "price", o.price(), "data", o.data())).toList()));
        try {
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Błąd zapisu shops.yml", ex);
        }
    }
}
