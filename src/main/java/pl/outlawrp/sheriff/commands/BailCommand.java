package pl.outlawrp.sheriff.commands;

import org.bukkit.command.*;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Economy;

public final class BailCommand implements CommandExecutor {
    private final OutlawSheriff plugin;

    public BailCommand(OutlawSheriff plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            plugin.data().all().stream().filter(d -> d.jailLeft > 0 && d.bail > 0)
                    .forEach(d -> plugin.msg(s, "bail-line", "player", d.name, "amount", String.valueOf(d.bail),
                            "city", Cities.name(plugin, d.jailCity)));
            plugin.msg(s, "usage", "usage", "/kaucja <nick>");
            return true;
        }
        if (!(s instanceof Player p)) return true;
        pay(plugin, p, plugin.data().byName(a[0]));
        return true;
    }

    public static void pay(OutlawSheriff plugin, Player p, PlayerData d) {
        if (d == null || d.jailLeft <= 0 || d.bail <= 0 || d.id.equals(p.getUniqueId())
                || plugin.jail().isJailed(p) || plugin.cuffs().isCuffed(p)) {
            plugin.msg(p, "bail-no");
            return;
        }
        int amount = d.bail;
        if (!Economy.take(p, amount)) {
            plugin.msg(p, "no-money");
            return;
        }
        String name = d.name;
        plugin.jail().release(d);
        plugin.msg(p, "bail-paid", "player", name, "amount", String.valueOf(amount));
    }
}
