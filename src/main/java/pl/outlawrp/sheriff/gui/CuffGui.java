package pl.outlawrp.sheriff.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;

import java.util.UUID;

public final class CuffGui extends Gui {
    private final OutlawSheriff plugin;
    private final UUID target;

    public CuffGui(OutlawSheriff plugin, Player target) {
        super(27, "&8Zakuty: " + target.getName());
        this.plugin = plugin;
        this.target = target.getUniqueId();
    }

    @Override
    protected void render() {
        inv.setItem(11, icon(Material.LEAD, "&eProwadź / puść"));
        inv.setItem(15, icon(Material.SHEARS, "&aRozkuj", "&7Zostań obok przez chwilę"));
    }

    @Override
    public void click(Player p, int slot) {
        if (slot != 11 && slot != 15) return;
        Player t = Bukkit.getPlayer(target);
        p.closeInventory();
        if (t == null || !plugin.cuffs().isCuffed(t) || plugin.cuffs().isCuffed(p) || !plugin.cuffs().mayUncuff(p, t)
                || !t.getWorld().equals(p.getWorld()) || t.getLocation().distance(p.getLocation()) > 4) return;
        if (slot == 11) plugin.cuffs().toggleEscort(p, t);
        else plugin.cuffs().startAction(p, t, false);
    }
}
