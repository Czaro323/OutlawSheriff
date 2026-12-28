package pl.outlawrp.sheriff.items;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Text;

public final class Items {
    public static final String[] TYPES = {"badge", "hat", "cuffs", "lockpick", "lasso"};
    private final OutlawSheriff plugin;
    private final NamespacedKey key;

    public Items(OutlawSheriff plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "item");
    }

    @SuppressWarnings("deprecation")
    public ItemStack create(String type) {
        String path = "items." + type + ".";
        var c = plugin.getConfig();
        Material material = Material.matchMaterial(c.getString(path + "material", "PAPER"));
        ItemStack item = new ItemStack(material == null ? Material.PAPER : material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.of(c.getString(path + "name", type)));
        meta.lore(c.getStringList(path + "lore").stream().map(Text::of).toList());
        String model = c.getString(path + "model", "");
        if (!model.isEmpty()) meta.setItemModel(NamespacedKey.fromString(model));
        int cmd = c.getInt(path + "custom-model-data");
        if (cmd > 0) meta.setCustomModelData(cmd);
        meta.setMaxStackSize(type.equals("lockpick") ? 16 : 1);
        if (type.equals("hat")) {
            var equippable = meta.getEquippable();
            equippable.setSlot(EquipmentSlot.HEAD);
            meta.setEquippable(equippable);
        }
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, type);
        item.setItemMeta(meta);
        return item;
    }

    public String type(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public boolean is(ItemStack item, String type) { return type.equals(type(item)); }

    public boolean has(Player p, String type) {
        for (ItemStack i : p.getInventory().getContents()) if (is(i, type)) return true;
        return false;
    }

    /** Szeryf lub Deputy z dowolnego miasta. */
    public boolean isSheriff(Player p) {
        if (plugin.data().get(p).rank == null) return false;
        return !plugin.getConfig().getBoolean("sheriff.require-badge") || has(p, "badge");
    }

    /** Saint Denver ma władzę wszędzie, pozostali tylko w swoim mieście. */
    public boolean hasJurisdiction(Player p, String city) {
        String own = plugin.data().get(p).officeCity;
        return isSheriff(p) && (Cities.IDS.get(0).equals(own) || city.equals(own));
    }
}
