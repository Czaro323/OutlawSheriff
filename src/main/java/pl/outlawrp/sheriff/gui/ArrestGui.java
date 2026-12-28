package pl.outlawrp.sheriff.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.CrimeRecord;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Cities;
import pl.outlawrp.sheriff.util.Economy;
import pl.outlawrp.sheriff.util.Text;

import java.util.*;

public final class ArrestGui extends Gui {
    private final OutlawSheriff plugin;
    private final UUID prisoner;
    private final List<String> ids;
    private final Set<String> selected = new LinkedHashSet<>();
    private int extraSeconds;
    private int extraFine;
    private final String city;
    private int bail = -1;

    public ArrestGui(OutlawSheriff plugin, Player target, String city) {
        super(54, "&8Areszt: " + target.getName());
        this.plugin = plugin;
        this.city = city;
        this.prisoner = target.getUniqueId();
        var section = plugin.getConfig().getConfigurationSection("crimes");
        this.ids = section == null ? List.of() : section.getKeys(false).stream().limit(27).toList();
        plugin.data().get(target).crimes.stream().filter(ids::contains).forEach(selected::add);
    }

    private int sum(String field) {
        return selected.stream().mapToInt(id -> plugin.getConfig().getInt("crimes." + id + "." + field)).sum();
    }

    private int seconds() {
        return Math.max(0, Math.min(sum("jail-seconds") + extraSeconds, plugin.getConfig().getInt("jail.max-seconds", 3600)));
    }

    private int bail() { return bail >= 0 ? bail : sum("bail"); }

    private int fine() { return Math.max(0, sum("fine") + extraFine); }

    @Override
    protected void render() {
        inv.clear();
        var c = plugin.getConfig();
        for (int i = 0; i < ids.size(); i++) {
            String path = "crimes." + ids.get(i) + ".";
            boolean on = selected.contains(ids.get(i));
            inv.setItem(i, icon(on ? Material.LIME_DYE : Material.PAPER,
                    (on ? "&a" : "&f") + c.getString(path + "name", ids.get(i)),
                    "&7" + c.getString(path + "description", ""),
                    "&7Więzienie: &f" + Text.time(c.getInt(path + "jail-seconds")),
                    "&7Grzywna: &f" + c.getInt(path + "fine") + "$"));
        }
        inv.setItem(29, icon(Material.RED_CONCRETE, "&c-1 minuta"));
        inv.setItem(31, icon(Material.CLOCK, "&eCzas: " + Text.time(seconds())));
        inv.setItem(33, icon(Material.LIME_CONCRETE, "&a+1 minuta"));
        inv.setItem(38, icon(Material.RED_CONCRETE, "&c-50$"));
        inv.setItem(40, icon(Material.GOLD_INGOT, "&eGrzywna: " + fine() + "$"));
        inv.setItem(42, icon(Material.LIME_CONCRETE, "&a+50$"));
        inv.setItem(45, icon(Material.RED_CONCRETE, "&c-100$ kaucji"));
        inv.setItem(46, icon(Material.EMERALD, "&aKaucja: " + bail() + "$", "&70 = brak kaucji"));
        inv.setItem(47, icon(Material.LIME_CONCRETE, "&a+100$ kaucji"));
        inv.setItem(53, icon(Material.IRON_BARS, "&6&lZamknij w celi", "&7" + Cities.name(plugin, city)));
    }

    @Override
    public void click(Player sheriff, int slot) {
        if (slot >= 0 && slot < ids.size()) {
            if (!selected.remove(ids.get(slot))) selected.add(ids.get(slot));
        } else if (slot == 29) extraSeconds -= 60;
        else if (slot == 33) extraSeconds += 60;
        else if (slot == 38) extraFine -= 50;
        else if (slot == 42) extraFine += 50;
        else if (slot == 45) bail = Math.max(0, bail() - 100);
        else if (slot == 47) bail = bail() + 100;
        else if (slot == 53) {
            confirm(sheriff);
            return;
        }
        render();
    }

    private void confirm(Player sheriff) {
        Player target = Bukkit.getPlayer(prisoner);
        sheriff.closeInventory();
        if (target == null || !plugin.items().hasJurisdiction(sheriff, city) || !plugin.cuffs().isCuffed(target)
                || !target.getWorld().equals(sheriff.getWorld())
                || target.getLocation().distance(sheriff.getLocation()) > 8 || seconds() <= 0) {
            plugin.msg(sheriff, "blocked");
            return;
        }
        PlayerData d = plugin.data().get(target);
        int time = seconds();
        int fine = fine();
        int bailAmount = bail();
        int stars = Math.max(d.stars, Math.min(plugin.wanted().max(), sum("stars")));
        String names = String.join(", ", selected.stream()
                .map(id -> plugin.getConfig().getString("crimes." + id + ".name", id)).toList());
        plugin.cuffs().stopEscort(target);
        if (!plugin.jail().jail(d, time, city)) {
            plugin.msg(sheriff, "no-cell");
            return;
        }
        target.removePotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS);
        d.records.add(new CrimeRecord(System.currentTimeMillis(), names.isEmpty() ? "Areszt" : names,
                stars, time, fine, sheriff.getName() + " (" + Cities.name(plugin, city) + ")"));
        d.crimes.clear();
        d.bail = bailAmount;
        if (bailAmount > 0) plugin.msg(target, "bail-set", "amount", String.valueOf(bailAmount));
        if (fine > 0) Economy.take(target, fine);
        if (d.bounty > 0 && Economy.give(sheriff, d.bounty)) {
            plugin.msg(sheriff, "bounty-reward", "player", target.getName(), "amount", String.valueOf(d.bounty));
            d.bounty = 0;
        }
        plugin.wanted().setStars(d, 0);
        plugin.posters().refresh();
        plugin.msg(sheriff, "done");
    }
}
