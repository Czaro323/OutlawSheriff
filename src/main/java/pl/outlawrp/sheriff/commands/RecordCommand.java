package pl.outlawrp.sheriff.commands;

import org.bukkit.command.*;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.gui.RecordGui;
import pl.outlawrp.sheriff.storage.PlayerData;

public final class RecordCommand implements CommandExecutor {
    private final OutlawSheriff plugin;

    public RecordCommand(OutlawSheriff plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) return true;
        PlayerData d = a.length == 0 ? plugin.data().get(p) : plugin.data().byName(a[0]);
        if (d == null) plugin.msg(p, "not-found");
        else if (!d.id.equals(p.getUniqueId()) && !p.hasPermission("outlaw.admin") && !plugin.items().isSheriff(p)) {
            plugin.msg(p, "no-permission");
        } else new RecordGui(plugin, d).open(p);
        return true;
    }
}
