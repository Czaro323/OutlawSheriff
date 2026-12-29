package pl.outlawrp.sheriff.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.commands.BailCommand;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Text;

import java.util.List;

public final class BailGui extends Gui {
    private final OutlawSheriff plugin;
    private List<PlayerData> shown = List.of();

    public BailGui(OutlawSheriff plugin) {
        super(54, "&8Kaucje");
        this.plugin = plugin;
    }

    @Override
    protected void render() {
        inv.clear();
        shown = plugin.data().all().stream().filter(d -> d.jailLeft > 0 && d.bail > 0).limit(54).toList();
        for (int i = 0; i < shown.size(); i++) {
            PlayerData d = shown.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(d.id));
            meta.displayName(Text.of("&e" + d.name));
            meta.lore(List.of(Text.of("&7Kaucja: &a" + d.bail + "$"),
                    Text.of("&7Zostało: &f" + Text.time(d.jailLeft)), Text.of("&7Kliknij, aby zapłacić")));
            head.setItemMeta(meta);
            inv.setItem(i, head);
        }
        if (shown.isEmpty()) inv.setItem(22, icon(Material.BARRIER, "&7Nikt nie czeka na kaucję"));
    }

    @Override
    public void click(Player p, int slot) {
        if (slot < 0 || slot >= shown.size()) return;
        BailCommand.pay(plugin, p, shown.get(slot));
        render();
    }
}
