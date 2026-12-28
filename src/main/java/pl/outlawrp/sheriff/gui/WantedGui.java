package pl.outlawrp.sheriff.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Text;

import java.util.Comparator;
import java.util.List;

public final class WantedGui extends Gui {
    private final OutlawSheriff plugin;
    private int page;

    public WantedGui(OutlawSheriff plugin) {
        super(54, "&4&lPoszukiwani");
        this.plugin = plugin;
    }

    private List<PlayerData> list() {
        return plugin.data().all().stream().filter(d -> d.bounty > 0 || d.stars > 0)
                .sorted(Comparator.comparingInt((PlayerData d) -> d.bounty).thenComparingInt(d -> d.stars).reversed())
                .toList();
    }

    @Override
    protected void render() {
        inv.clear();
        List<PlayerData> all = list();
        for (int i = 0; i < 45 && page * 45 + i < all.size(); i++) {
            PlayerData d = all.get(page * 45 + i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(d.id));
            meta.displayName(Text.of("&c" + d.name));
            meta.lore(List.of(
                    Text.of("&7Gwiazdki: &6" + "★".repeat(d.stars)),
                    Text.of("&7Nagroda: &e" + d.bounty + "$"),
                    Text.of("&7Miasto: &f" + Cities.name(plugin, d.bountyCity)),
                    Text.of("&7Warunek: &f" + (d.bountyDead ? "żywy lub martwy" : "tylko żywy")),
                    Text.of("&7Powód: &f" + d.bountyReason),
                    Text.of(Bukkit.getPlayer(d.id) != null ? "&aW mieście" : "&8Poza miastem")));
            head.setItemMeta(meta);
            inv.setItem(i, head);
        }
        inv.setItem(45, icon(Material.ARROW, "&7Poprzednia strona"));
        inv.setItem(53, icon(Material.ARROW, "&7Następna strona"));
    }

    @Override
    public void click(Player p, int slot) {
        if (slot == 45 && page > 0) page--;
        if (slot == 53 && (page + 1) * 45 < list().size()) page++;
        render();
    }
}
