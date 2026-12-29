package pl.outlawrp.sheriff.items;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.CrossbowMeta;
import pl.outlawrp.sheriff.storage.PlayerData;
import org.bukkit.persistence.PersistentDataType;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Text;

public final class Items {
    public static final String[] TYPES = {"badge", "hat", "cuffs", "lockpick", "lasso"};
    private final OutlawSheriff plugin;
    private final NamespacedKey key;
    private final NamespacedKey ownerKey;
    private final NamespacedKey usesKey;

    public Items(OutlawSheriff plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "item");
        this.ownerKey = new NamespacedKey(plugin, "owner");
        this.usesKey = new NamespacedKey(plugin, "uses");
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

    /** Zakute ręce: naładowana kusza daje prawdziwą pozę obu rąk z przodu. */
    public ItemStack shackle() {
        ItemStack item = new ItemStack(Material.CROSSBOW);
        CrossbowMeta meta = (CrossbowMeta) item.getItemMeta();
        meta.displayName(Text.of("&cZakute ręce"));
        meta.lore(java.util.List.of(Text.of("&7PPM: dłub wytrychem (jeśli masz)")));
        meta.addChargedProjectile(new ItemStack(Material.ARROW));
        meta.setItemModel(NamespacedKey.fromString("outlaw:kajdanki_rece"));
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, "shackle");
        item.setItemMeta(meta);
        return item;
    }

    /** Mundur pamięta, na którego funkcjonariusza jest wystawiony. */
    public void stamp(ItemStack item, Player officer) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, officer.getUniqueId().toString());
        var lore = new java.util.ArrayList<>(meta.lore() == null ? java.util.List.<net.kyori.adventure.text.Component>of() : meta.lore());
        lore.add(Text.of("&8Wystawiono na: " + officer.getName()));
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    /** Zużywa jedno użycie kajdanek (domyślnie 2). */
    public void useCuffs(ItemStack item) {
        if (!is(item, "cuffs")) return;
        ItemMeta meta = item.getItemMeta();
        int left = meta.getPersistentDataContainer().getOrDefault(usesKey, PersistentDataType.INTEGER,
                plugin.getConfig().getInt("cuffs.uses", 2)) - 1;
        if (left <= 0) {
            item.setAmount(0);
            return;
        }
        meta.getPersistentDataContainer().set(usesKey, PersistentDataType.INTEGER, left);
        meta.lore(java.util.List.of(Text.of("&7Pozostałe użycia: &f" + left)));
        item.setItemMeta(meta);
    }

    public ItemStack first(Player p, String type) {
        for (ItemStack i : p.getInventory().getContents()) if (is(i, type)) return i;
        return null;
    }

    /**
     * Na kogo wystawiony jest mundur noszony przez gracza. Władzę daje kapelusz na głowie
     * i odznaka w ekwipunku - także zdobyte na kimś innym (przebranie).
     */
    public PlayerData officer(Player p) {
        ItemStack hat = p.getInventory().getHelmet();
        if (!is(hat, "hat") || !has(p, "badge")) return null;
        String owner = hat.getItemMeta().getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (owner == null) return null;
        PlayerData d = plugin.data().get(java.util.UUID.fromString(owner), "?");
        return d.rank == null ? null : d;
    }

    public boolean isSheriff(Player p) { return officer(p) != null; }

    /** Saint Denver ma władzę wszędzie, pozostali tylko w swoim mieście. */
    public boolean hasJurisdiction(Player p, String city) {
        PlayerData d = officer(p);
        return d != null && (Cities.IDS.get(0).equals(d.officeCity) || city.equals(d.officeCity));
    }
}
