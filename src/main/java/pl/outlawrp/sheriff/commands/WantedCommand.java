package pl.outlawrp.sheriff.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.gui.WantedGui;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Economy;

import java.util.Arrays;
import java.util.List;

public final class WantedCommand implements TabExecutor {
    private final OutlawSheriff plugin;

    public WantedCommand(OutlawSheriff plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            if (s instanceof Player p) new WantedGui(plugin).open(p);
            return true;
        }
        String city = a[0].toLowerCase();
        if (!Cities.IDS.contains(city) || a.length < 3) {
            plugin.msg(s, "usage", "usage", "/wanted <miasto> <nick> <kwota> <zywy|martwy> <powód> | "
                    + "<miasto> <trop|usun> <nick> | <miasto> <setposter|delposter> <id>");
            return true;
        }
        boolean admin = s.hasPermission("outlaw.admin");
        String action = a[1].toLowerCase();
        if (action.equals("setposter") || action.equals("delposter")) {
            if (!admin || !a[2].matches("[A-Za-z0-9_-]+")) {
                plugin.msg(s, "no-permission");
                return true;
            }
            if (action.equals("delposter")) plugin.data().setLocation(city + ".posters." + a[2], null);
            else if (s instanceof Player p) {
                var l = p.getLocation().add(0, 0.2, 0);
                l.setPitch(0);
                plugin.data().setLocation(city + ".posters." + a[2], l);
            }
            plugin.posters().clear();
        } else if (action.equals("trop") || action.equals("usun")) {
            if (!admin && !(s instanceof Player pl && plugin.items().hasJurisdiction(pl, city))) {
                plugin.msg(s, "no-permission");
                return true;
            }
            PlayerData d = plugin.data().byName(a[2]);
            if (d == null || (d.stars <= 0 && d.bounty <= 0)) {
                plugin.msg(s, "not-found");
                return true;
            }
            if (action.equals("usun")) {
                d.bounty = 0;
                plugin.data().save(d);
            } else if (s instanceof Player officer) {
                Player t = Bukkit.getPlayer(d.id);
                if (t == null) plugin.msg(s, "not-found");
                else plugin.wanted().track(officer, t);
                return true;
            }
        } else {
            return issue(s, city, a, admin);
        }
        plugin.posters().refresh();
        plugin.msg(s, "done");
        return true;
    }

    private boolean issue(CommandSender s, String city, String[] a, boolean admin) {
        boolean officer = s instanceof Player pl && plugin.items().hasJurisdiction(pl, city);
        boolean civilians = plugin.getConfig().getBoolean("bounty.players-can-issue");
        if (!admin && !officer && !civilians) {
            plugin.msg(s, "no-permission");
            return true;
        }
        int max = plugin.getConfig().getInt("bounty.max-amount", 10000);
        int min = plugin.getConfig().getInt("bounty.min-amount", 50);
        if (a.length < 5 || !a[2].matches("\\d{1,7}") || Integer.parseInt(a[2]) < min || Integer.parseInt(a[2]) > max
                || !(a[3].equals("zywy") || a[3].equals("martwy"))) {
            plugin.msg(s, "usage", "usage", "/wanted " + city + " <nick> <" + min + "-" + max + "> <zywy|martwy> <powód>");
            return true;
        }
        Player t = Bukkit.getPlayerExact(a[1]);
        PlayerData d = t != null ? plugin.data().get(t) : plugin.data().byName(a[1]);
        if (d == null || (s instanceof Player pl && pl.getUniqueId().equals(d.id))) {
            plugin.msg(s, "not-found");
            return true;
        }
        if (d.bounty > 0 && !city.equals(d.bountyCity)) {
            plugin.msg(s, "bounty-other-city", "city", Cities.name(plugin, d.bountyCity));
            return true;
        }
        int amount = Integer.parseInt(a[2]);
        // pieniądze pobierane od wystawiającego - nagroda nie bierze się z powietrza
        if (s instanceof Player pl && plugin.getConfig().getBoolean("bounty.paid-by-issuer", true)
                && !Economy.take(pl, amount)) {
            plugin.msg(s, "no-money");
            return true;
        }
        d.bounty += amount;
        d.bountyCity = city;
        d.bountyDead = a[3].equals("martwy");
        d.bountyReason = String.join(" ", Arrays.copyOfRange(a, 4, a.length)).replace("&", "");
        d.bountyExpires = System.currentTimeMillis()
                + plugin.getConfig().getLong("bounty.expire-hours", 72) * 3_600_000L;
        plugin.data().save(d);
        Bukkit.getOnlinePlayers().forEach(p -> plugin.msg(p, "bounty-set", "player", d.name, "amount",
                String.valueOf(d.bounty), "reason", d.bountyReason, "city", Cities.name(plugin, city)));
        plugin.posters().refresh();
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 1) return Cities.IDS.stream().filter(x -> x.startsWith(a[0])).toList();
        if (a.length == 4) return List.of("zywy", "martwy");
        return null;
    }
}
