package pl.outlawrp.sheriff.managers;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Text;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class WantedManager {
    private record Track(UUID target, long end) {}

    private final OutlawSheriff plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Track> tracking = new HashMap<>();
    private final Map<UUID, String> tags = new HashMap<>();

    public WantedManager(OutlawSheriff plugin) { this.plugin = plugin; }

    public int max() { return plugin.getConfig().getInt("wanted.max-stars", 5); }

    public void setStars(PlayerData d, int stars) {
        d.stars = Math.max(0, Math.min(max(), stars));
        plugin.data().save(d);
        Player p = Bukkit.getPlayer(d.id);
        if (p != null && d.stars == 0) hide(p);
    }

    public boolean addCrime(PlayerData d, String crime) {
        var c = plugin.getConfig();
        if (!c.isConfigurationSection("crimes." + crime)) return false;
        String name = c.getString("crimes." + crime + ".name", crime);
        d.crimes.add(crime);
        d.lastCrime = System.currentTimeMillis();
        setStars(d, d.stars + c.getInt("crimes." + crime + ".stars", 1));
        Player p = Bukkit.getPlayer(d.id);
        if (p == null) return true;
        plugin.msg(p, "crime-added", "crime", name, "stars", "★".repeat(d.stars));
        p.showTitle(Title.title(Text.of(plugin.raw("wanted-title")), Text.of("&6" + Text.stars(d.stars, max()))));
        p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 0.7f);
        alert(p, name);
        return true;
    }

    /** Meldunek do służb z przybliżoną pozycją. */
    private void alert(Player criminal, String crime) {
        Location l = criminal.getLocation();
        String city = Cities.nearest(plugin, l);
        for (Player officer : Bukkit.getOnlinePlayers()) {
            if (officer.equals(criminal) || !plugin.items().hasJurisdiction(officer, city)) continue;
            plugin.msg(officer, "alert", "player", criminal.getName(), "crime", crime,
                    "city", Cities.name(plugin, city),
                    "x", String.valueOf(Math.round(l.getX() / 50) * 50), "z", String.valueOf(Math.round(l.getZ() / 50) * 50));
            officer.playSound(officer.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1f);
        }
    }

    public void track(Player officer, Player target) {
        long seconds = plugin.getConfig().getLong("wanted.track-seconds", 300);
        tracking.put(officer.getUniqueId(), new Track(target.getUniqueId(), System.currentTimeMillis() + seconds * 1000));
        plugin.msg(officer, "track", "player", target.getName());
    }

    /** Co sekundę: paski, gaśnięcie gwiazdek i tropienie. */
    public void tick() {
        String mode = plugin.getConfig().getString("wanted.display", "bossbar");
        long decay = plugin.getConfig().getLong("wanted.decay-minutes", 30) * 60_000;
        long now = System.currentTimeMillis();
        for (PlayerData d : plugin.data().all()) {
            if (d.bounty > 0 && d.bountyExpires < now) {
                d.bounty = 0;
                d.crimes.clear();
                setStars(d, 0);
            }
        }
        tags.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = plugin.data().get(p);
            updateTag(p);
            if (decay > 0 && d.bounty <= 0 && d.stars > 0 && d.jailLeft <= 0 && now - d.lastCrime > decay) {
                d.lastCrime = now;
                setStars(d, d.stars - 1);
                if (d.stars == 0) {
                    d.crimes.clear();
                    plugin.data().save(d);
                }
                plugin.msg(p, "star-decay");
            }
            if (d.stars <= 0 || d.jailLeft > 0 || mode.equals("none")) {
                hide(p);
                continue;
            }
            var text = Text.of(plugin.raw("wanted-bar", "stars", Text.stars(d.stars, max()),
                    "bounty", String.valueOf(d.bounty)));
            if (mode.equals("actionbar")) {
                p.sendActionBar(text);
            } else {
                BossBar bar = bars.computeIfAbsent(p.getUniqueId(),
                        k -> BossBar.bossBar(text, 1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS));
                bar.name(text);
                bar.progress(Math.min(1f, d.stars / (float) max()));
                p.showBossBar(bar);
            }
        }
        for (var e : new java.util.ArrayList<>(tracking.entrySet())) {
            Player officer = Bukkit.getPlayer(e.getKey());
            Player target = Bukkit.getPlayer(e.getValue().target());
            if (officer == null || target == null || now > e.getValue().end()
                    || !officer.getWorld().equals(target.getWorld())) {
                tracking.remove(e.getKey());
                continue;
            }
            officer.setCompassTarget(target.getLocation());
            officer.sendActionBar(Text.of(plugin.raw("track-bar", "player", target.getName(),
                    "distance", String.valueOf(Math.round(officer.getLocation().distance(target.getLocation()) / 10) * 10))));
        }
    }

    /** Ranga w TAB i nad głową - tylko gdy gracz nosi mundur. */
    private void updateTag(Player p) {
        if (!plugin.getConfig().getBoolean("tab.enabled", true)) return;
        PlayerData officer = plugin.items().officer(p);
        String suffix = officer == null ? "" : " &6★ " + ("deputy".equals(officer.rank) ? "Deputy" : "Sheriff")
                + " &7" + Cities.name(plugin, officer.officeCity);
        if (suffix.equals(tags.put(p.getUniqueId(), suffix))) return;
        for (String property : new String[]{"tabsuffix", "tagsuffix"}) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    ("tab player " + p.getName() + " " + property + " " + suffix).trim());
        }
    }

    public void hide(Player p) {
        BossBar bar = bars.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
    }
}
