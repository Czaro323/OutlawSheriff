package pl.outlawrp.sheriff.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import pl.outlawrp.sheriff.util.Text;

import java.util.Arrays;

public abstract class Gui implements InventoryHolder {
    protected final Inventory inv;

    protected Gui(int size, String title) {
        inv = Bukkit.createInventory(this, size, Text.of(title));
    }

    @Override
    public Inventory getInventory() { return inv; }

    public void open(Player p) {
        render();
        p.openInventory(inv);
    }

    protected abstract void render();
    public abstract void click(Player p, int slot);
    public void click(Player p, int slot, org.bukkit.event.inventory.ClickType type) { click(p, slot); }
    public void clickOwn(Player p, ItemStack item) {}
    public void closed(Player p) {}

    protected static ItemStack icon(Material m, String name, String... lore) {
        ItemStack i = new ItemStack(m);
        var meta = i.getItemMeta();
        meta.displayName(Text.of(name));
        meta.lore(Arrays.stream(lore).map(Text::of).toList());
        i.setItemMeta(meta);
        return i;
    }
}
