package pl.outlawrp.sheriff.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.gui.PoliceGui;
import pl.outlawrp.sheriff.gui.ShopGui;

/** /policja i /paser (konsola/NPC lub admin) oraz /sklep edytuj. */
public final class MenuCommand implements CommandExecutor {
    private final OutlawSheriff plugin;

    public MenuCommand(OutlawSheriff plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("outlaw.admin")) {
            plugin.msg(s, "no-permission");
            return true;
        }
        if (cmd.getName().equals("sklep")) {
            if (s instanceof Player p && a.length == 2 && a[0].equals("edytuj")
                    && (a[1].equals("paser") || a[1].equals("policja"))) {
                new ShopGui(plugin, a[1], true).open(p);
            } else plugin.msg(s, "usage", "usage", "/sklep edytuj <paser|policja>");
            return true;
        }
        Player target = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : s instanceof Player self ? self : null;
        if (target == null) {
            plugin.msg(s, "not-found");
        } else if (cmd.getName().equals("paser")) {
            new ShopGui(plugin, "paser", false).open(target);
        } else {
            new PoliceGui(plugin).open(target);
        }
        return true;
    }
}
