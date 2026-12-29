package pl.outlawrp.sheriff.gui;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;

public final class PoliceGui extends Gui {
    private final OutlawSheriff plugin;

    public PoliceGui(OutlawSheriff plugin) {
        super(27, "&8Biuro szeryfa");
        this.plugin = plugin;
    }

    @Override
    protected void render() {
        inv.setItem(10, icon(Material.MAP, "&4Poszukiwani"));
        inv.setItem(12, icon(Material.EMERALD, "&aKaucje"));
        inv.setItem(14, icon(Material.LEAD, "&6Sklep z lassami"));
        inv.setItem(16, icon(Material.BOOK, "&eMoja kartoteka"));
    }

    @Override
    public void click(Player p, int slot) {
        if (slot == 10) new WantedGui(plugin).open(p);
        else if (slot == 12) new BailGui(plugin).open(p);
        else if (slot == 14) new ShopGui(plugin, "policja", false).open(p);
        else if (slot == 16) new RecordGui(plugin, plugin.data().get(p)).open(p);
    }
}
