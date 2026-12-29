package pl.outlawrp.sheriff.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.items.Items;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;

import java.util.Arrays;
import java.util.List;

public final class SheriffCommand implements TabExecutor {
    private static final List<String> ACTIONS = List.of("mianuj", "setzone", "setrelease", "setcell", "delcell",
            "release", "uncuff", "stars", "crime");
    private final OutlawSheriff plugin;

    public SheriffCommand(OutlawSheriff plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        boolean admin = s.hasPermission("outlaw.admin");
        String first = a.length == 0 ? "" : a[0].toLowerCase();
        if (first.equals("służba") || first.equals("sluzba")) {
            duty(s);
        } else if (first.equals("reload") && admin) {
            plugin.reloadAll();
            plugin.msg(s, "done");
        } else if (first.equals("give") && admin) {
            Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : null;
            if (t == null || !Arrays.asList(Items.TYPES).contains(a[1])) {
                return usage(s, "/szeryf give <badge|hat|cuffs|lockpick|lasso> <nick>");
            }
            give(t, plugin.items().create(a[1]));
            plugin.msg(s, "done");
        } else if (first.equals("odblokuj") && admin && a.length > 1) {
            PlayerData d = find(a[1]);
            if (d == null) {
                plugin.msg(s, "not-found");
                return true;
            }
            d.jailLeft = 0;
            d.cuffed = false;
            d.releasePending = false;
            d.crimes.clear();
            Player t = Bukkit.getPlayer(d.id);
            if (t != null) plugin.cuffs().restore(t);
            plugin.data().save(d);
            plugin.msg(s, "done");
        } else if (first.equals("zwolnij") && a.length > 1) {
            dismiss(s, a[1], admin);
        } else if (Cities.IDS.contains(first) && a.length > 1) {
            city(s, first, a[1].toLowerCase(), a, admin);
        } else {
            return usage(s, "/szeryf służba | zwolnij <nick> | <" + String.join("|", Cities.IDS) + "> <"
                    + String.join("|", ACTIONS) + ">");
        }
        return true;
    }

    private void give(Player t, ItemStack item) {
        t.getInventory().addItem(item).values().forEach(rest -> t.getWorld().dropItem(t.getLocation(), rest));
    }

    /** Wydaje tylko brakujące części wyposażenia. */
    private void duty(CommandSender s) {
        if (!(s instanceof Player p) || plugin.data().get(p).rank == null
                || plugin.jail().isJailed(p) || plugin.cuffs().isCuffed(p)) {
            plugin.msg(s, "no-permission");
            return;
        }
        int given = 0;
        for (String type : List.of("badge", "hat", "cuffs")) {
            // sprawdza też kursor i siatkę craftingu, żeby nie mnożyć sprzętu
            if (plugin.items().has(p, type) || plugin.items().is(p.getItemOnCursor(), type)) continue;
            ItemStack item = plugin.items().create(type);
            if (!type.equals("cuffs")) plugin.items().stamp(item, p);
            if (type.equals("hat") && p.getInventory().getHelmet() == null) p.getInventory().setHelmet(item);
            else give(p, item);
            given++;
        }
        plugin.msg(p, given > 0 ? "duty-given" : "duty-have");
    }

    private PlayerData find(String name) {
        Player t = Bukkit.getPlayerExact(name);
        return t != null ? plugin.data().get(t) : plugin.data().byName(name);
    }

    private boolean isChief(CommandSender s, String city) {
        if (!(s instanceof Player p)) return false;
        PlayerData d = plugin.data().get(p);
        if (!plugin.items().isSheriff(p)) return false;
        return "sheriff".equals(d.rank) && (Cities.IDS.get(0).equals(d.officeCity) || city.equals(d.officeCity));
    }

    private void dismiss(CommandSender s, String name, boolean admin) {
        PlayerData d = find(name);
        if (d == null || d.rank == null) {
            plugin.msg(s, "not-found");
            return;
        }
        boolean allowed = admin || (isChief(s, d.officeCity) && "deputy".equals(d.rank));
        if (!allowed) {
            plugin.msg(s, "no-permission");
            return;
        }
        d.rank = null;
        d.officeCity = null;
        plugin.data().save(d);
        plugin.msg(s, "done");
    }

    private void city(CommandSender s, String city, String action, String[] a, boolean admin) {
        String usage = "/szeryf " + city + " " + action + " ...";
        boolean officer = admin || (s instanceof Player pl && plugin.items().hasJurisdiction(pl, city));
        switch (action) {
            case "setzone", "setrelease" -> {
                if (!admin || !(s instanceof Player p)) {
                    plugin.msg(s, "no-permission");
                    return;
                }
                plugin.data().setLocation(city + (action.equals("setzone") ? ".zone" : ".release"), p.getLocation());
            }
            case "setcell", "delcell" -> {
                if (!admin) {
                    plugin.msg(s, "no-permission");
                    return;
                }
                if (a.length < 3 || !a[2].matches("[A-Za-z0-9_-]+")) {
                    usage(s, "/szeryf " + city + " " + action + " <id>");
                    return;
                }
                if (action.equals("delcell")) plugin.data().setLocation(city + ".cells." + a[2], null);
                else if (s instanceof Player p) plugin.data().setLocation(city + ".cells." + a[2], p.getLocation());
                else return;
            }
            case "mianuj" -> {
                if (a.length < 4 || !(a[3].equals("sheriff") || a[3].equals("deputy"))) {
                    usage(s, "/szeryf " + city + " mianuj <nick> <sheriff|deputy>");
                    return;
                }
                PlayerData d = find(a[2]);
                if (d == null) {
                    plugin.msg(s, "not-found");
                    return;
                }
                boolean saintDenverChief = isChief(s, Cities.IDS.get(0));
                // szeryf miasta mianuje tylko deputy, Saint Denver także szeryfów
                if (!admin && !saintDenverChief && !(isChief(s, city) && a[3].equals("deputy") && !"sheriff".equals(d.rank))) {
                    plugin.msg(s, "no-permission");
                    return;
                }
                d.rank = a[3];
                d.officeCity = city;
                plugin.data().save(d);
                Player t = Bukkit.getPlayer(d.id);
                if (t != null) {
                    plugin.msg(t, "appointed", "rank", a[3].equals("deputy") ? "Deputy Sheriff" : "Sheriff",
                            "city", Cities.name(plugin, city));
                }
            }
            case "release", "uncuff", "stars", "crime" -> {
                if (!officer) {
                    plugin.msg(s, "no-permission");
                    return;
                }
                if (a.length < 3) {
                    usage(s, usage);
                    return;
                }
                PlayerData d = find(a[2]);
                if (d == null) {
                    plugin.msg(s, "not-found");
                    return;
                }
                Player t = Bukkit.getPlayer(d.id);
                switch (action) {
                    case "release" -> {
                        if (d.jailLeft <= 0 || (!admin && !city.equals(d.jailCity))) {
                            plugin.msg(s, "not-found");
                            return;
                        }
                        plugin.jail().release(d);
                    }
                    case "uncuff" -> {
                        if (t != null && plugin.cuffs().isCuffed(t)) {
                            plugin.cuffs().uncuff(t, s instanceof Player p ? p : null);
                        }
                    }
                    case "crime" -> {
                        if (a.length < 4 || !plugin.wanted().addCrime(d, a[3])) {
                            usage(s, "/szeryf " + city + " crime <nick> <id>");
                            return;
                        }
                    }
                    default -> {
                        if (a.length < 5 || !a[4].matches("\\d{1,2}")) {
                            usage(s, "/szeryf " + city + " stars <nick> <add|remove|set> <liczba>");
                            return;
                        }
                        int n = Integer.parseInt(a[4]);
                        d.lastCrime = System.currentTimeMillis();
                        if (a[3].equals("add")) plugin.wanted().setStars(d, d.stars + n);
                        else if (a[3].equals("remove")) plugin.wanted().setStars(d, d.stars - n);
                        else plugin.wanted().setStars(d, n);
                    }
                }
            }
            default -> {
                usage(s, "/szeryf " + city + " <" + String.join("|", ACTIONS) + ">");
                return;
            }
        }
        plugin.msg(s, "done");
    }

    private boolean usage(CommandSender s, String text) {
        plugin.msg(s, "usage", "usage", text);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 1) {
            return java.util.stream.Stream.concat(java.util.stream.Stream.of("służba", "zwolnij", "give", "reload"),
                    Cities.IDS.stream()).filter(x -> x.startsWith(a[0])).toList();
        }
        if (a.length == 2 && a[0].equals("give")) return Arrays.asList(Items.TYPES);
        if (a.length == 2 && Cities.IDS.contains(a[0])) return ACTIONS.stream().filter(x -> x.startsWith(a[1])).toList();
        return null;
    }
}
