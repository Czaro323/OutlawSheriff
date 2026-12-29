package pl.outlawrp.sheriff.commands;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.gui.WantedGui;
import pl.outlawrp.sheriff.storage.PlayerData;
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
        if (a.length < 2) {
            plugin.msg(s, "usage", "usage",
                    "/wanted <nick> <kwota> <zywy|martwy> <powód> | trop/usun <nick> | setposter/delposter <id>");
            return true;
        }
        boolean admin = s.hasPermission("outlaw.admin");
        boolean officer = s instanceof Player pl && plugin.items().isSheriff(pl);
        String action = a[0].toLowerCase();
        if (action.equals("setposter") || action.equals("delposter")) {
            if (!admin || !a[1].matches("[A-Za-z0-9_-]+")) {
                plugin.msg(s, "no-permission");
                return true;
            }
            if (action.equals("delposter")) {
                plugin.data().setLocation("posters." + a[1], null);
            } else if (s instanceof Player p) {
                Block block = p.getTargetBlockExact(5);
                BlockFace face = p.getTargetBlockFace(5);
                if (block == null || face == null || face.getModY() != 0) {
                    plugin.msg(p, "poster-wall");
                    return true;
                }
                // środek ściany, odrobinę przed blokiem
                var l = block.getLocation().add(0.5, 0.5, 0.5).add(face.getDirection().multiply(0.515));
                l.setDirection(face.getDirection());
                plugin.data().setLocation("posters." + a[1], l);
            }
            plugin.posters().clear();
        } else if (action.equals("trop") || action.equals("usun")) {
            if (!admin && !officer) {
                plugin.msg(s, "no-permission");
                return true;
            }
            PlayerData d = plugin.data().byName(a[1]);
            if (d == null || (d.stars <= 0 && d.bounty <= 0)) {
                plugin.msg(s, "not-found");
                return true;
            }
            if (action.equals("usun")) {
                d.bounty = 0;
                plugin.wanted().setStars(d, 0);
            } else if (s instanceof Player p) {
                Player t = Bukkit.getPlayer(d.id);
                if (t == null) plugin.msg(p, "not-found");
                else plugin.wanted().track(p, t);
                return true;
            }
        } else {
            return issue(s, a, admin || officer);
        }
        plugin.posters().refresh();
        plugin.msg(s, "done");
        return true;
    }

    private boolean issue(CommandSender s, String[] a, boolean allowed) {
        if (!allowed && !plugin.getConfig().getBoolean("bounty.players-can-issue")) {
            plugin.msg(s, "no-permission");
            return true;
        }
        int max = plugin.getConfig().getInt("bounty.max-amount", 10000);
        int min = plugin.getConfig().getInt("bounty.min-amount", 50);
        if (a.length < 4 || !a[1].matches("\\d{1,7}") || Integer.parseInt(a[1]) < min || Integer.parseInt(a[1]) > max
                || !(a[2].equals("zywy") || a[2].equals("martwy"))) {
            plugin.msg(s, "usage", "usage", "/wanted <nick> <" + min + "-" + max + "> <zywy|martwy> <powód>");
            return true;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        PlayerData d = t != null ? plugin.data().get(t) : plugin.data().byName(a[0]);
        if (d == null) {
            plugin.msg(s, "not-found");
            return true;
        }
        if (s instanceof Player pl && pl.getUniqueId().equals(d.id)) {
            plugin.msg(s, "bounty-self");
            return true;
        }
        int amount = Integer.parseInt(a[1]);
        if (s instanceof Player pl && plugin.getConfig().getBoolean("bounty.paid-by-issuer", true)
                && !Economy.take(pl, amount)) {
            plugin.msg(s, "no-money");
            return true;
        }
        long now = System.currentTimeMillis();
        d.bounty += amount;
        d.bountyDead = a[2].equals("martwy");
        d.bountyReason = String.join(" ", Arrays.copyOfRange(a, 3, a.length)).replace("&", "");
        d.bountyExpires = now + plugin.getConfig().getLong("bounty.expire-hours", 72) * 3_600_000L;
        d.lastCrime = now;
        // list gończy = maksymalne poszukiwanie aż do wygaśnięcia
        plugin.wanted().setStars(d, plugin.wanted().max());
        Bukkit.getOnlinePlayers().forEach(p -> plugin.msg(p, "wanted-global", "player", d.name, "amount",
                String.valueOf(d.bounty), "reason", d.bountyReason));
        plugin.posters().refresh();
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 3) return List.of("zywy", "martwy");
        return null;
    }
}
