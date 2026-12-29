package pl.outlawrp.sheriff.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.managers.ShopManager;
import pl.outlawrp.sheriff.util.Economy;
import pl.outlawrp.sheriff.util.Text;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class ShopGui extends Gui {
    private final OutlawSheriff plugin;
    private final String shop;
    private final boolean edit;

    public ShopGui(OutlawSheriff plugin, String shop, boolean edit) {
        super(54, (edit ? "&cEdycja: " : "&8Sklep: ") + shop);
        this.plugin = plugin;
        this.shop = shop;
        this.edit = edit;
    }

    private ItemStack product(ShopManager.Offer o) {
        return switch (o.kind()) {
            case "item" -> ItemStack.deserializeBytes(Base64.getDecoder().decode(o.data()));
            case "mask" -> icon(Material.PAPER, "&4Maska Bandyty");
            default -> plugin.items().create(o.kind());
        };
    }

    @Override
    protected void render() {
        inv.clear();
        List<ShopManager.Offer> offers = plugin.shops().offers(shop);
        for (int i = 0; i < offers.size() && i < 45; i++) {
            ItemStack item = product(offers.get(i));
            var meta = item.getItemMeta();
            var lore = new ArrayList<>(meta.lore() == null
                    ? List.<net.kyori.adventure.text.Component>of() : meta.lore());
            lore.add(Text.of("&7Cena: &a" + offers.get(i).price() + "$"));
            if (edit) lore.add(Text.of("&7LPM +50 | PPM -50 | Shift+LPM +500 | Shift+PPM usuń"));
            meta.lore(lore);
            item.setItemMeta(meta);
            inv.setItem(i, item);
        }
        if (edit) inv.setItem(49, icon(Material.HOPPER, "&eKliknij przedmiot w swoim ekwipunku, aby go dodać"));
    }

    @Override
    public void click(Player p, int slot) {}

    @Override
    public void click(Player p, int slot, ClickType type) {
        List<ShopManager.Offer> offers = plugin.shops().offers(shop);
        if (slot < 0 || slot >= offers.size()) return;
        ShopManager.Offer o = offers.get(slot);
        if (edit) {
            if (!p.hasPermission("outlaw.admin")) return;
            if (type == ClickType.SHIFT_RIGHT) plugin.shops().remove(shop, slot);
            else if (type == ClickType.SHIFT_LEFT) plugin.shops().setPrice(shop, slot, o.price() + 500);
            else if (type == ClickType.RIGHT) plugin.shops().setPrice(shop, slot, o.price() - 50);
            else if (type == ClickType.LEFT) plugin.shops().setPrice(shop, slot, o.price() + 50);
            render();
        } else {
            buy(p, o);
        }
    }

    private void buy(Player p, ShopManager.Offer o) {
        if (plugin.jail().isJailed(p) || plugin.cuffs().isCuffed(p)) {
            plugin.msg(p, "blocked");
            return;
        }
        // lasso i kajdanki można mieć tylko po jednej sztuce
        if ((o.kind().equals("lasso") || o.kind().equals("cuffs")) && plugin.items().has(p, o.kind())) {
            plugin.msg(p, "have-item");
            return;
        }
        if (p.getInventory().firstEmpty() < 0) {
            plugin.msg(p, "no-space");
            return;
        }
        if (!Economy.take(p, o.price())) {
            plugin.msg(p, "no-money");
            return;
        }
        if (o.kind().equals("mask")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    plugin.getConfig().getString("shop.mask-command", "maska %player%").replace("%player%", p.getName()));
        } else {
            p.getInventory().addItem(product(o));
        }
        plugin.msg(p, "bought", "amount", String.valueOf(o.price()));
    }

    @Override
    public void clickOwn(Player p, ItemStack item) {
        if (!edit || !p.hasPermission("outlaw.admin")) return;
        plugin.shops().add(shop, item);
        render();
    }
}
