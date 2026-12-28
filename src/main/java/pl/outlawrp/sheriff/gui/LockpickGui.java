package pl.outlawrp.sheriff.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import pl.outlawrp.sheriff.OutlawSheriff;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Kliknij, gdy biały kursor stoi na zielonym polu. */
public final class LockpickGui extends Gui {
    private final OutlawSheriff plugin;
    private final UUID target;
    private BukkitTask task;
    private int cursor = 0, step = 1, goal, hits;

    public LockpickGui(OutlawSheriff plugin, Player target) {
        super(27, "&8Otwieranie kajdanek");
        this.plugin = plugin;
        this.target = target.getUniqueId();
        newGoal();
    }

    private void newGoal() { goal = ThreadLocalRandom.current().nextInt(9); }

    @Override
    public void open(Player p) {
        super.open(p);
        long speed = Math.max(2, plugin.getConfig().getLong("lockpick.cursor-ticks", 6));
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            cursor += step;
            if (cursor == 8 || cursor == 0) step = -step;
            render();
        }, speed, speed);
    }

    @Override
    protected void render() {
        for (int i = 0; i < 9; i++) {
            Material m = i == cursor ? Material.WHITE_STAINED_GLASS_PANE
                    : i == goal ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
            inv.setItem(9 + i, icon(m, i == goal ? "&aZapadka" : " "));
        }
        inv.setItem(4, icon(Material.TRIPWIRE_HOOK, "&eTrafienia: " + hits + "/"
                + plugin.getConfig().getInt("lockpick.successes-needed", 3), "&7Kliknij, gdy kursor jest na zapadce"));
    }

    @Override
    public void click(Player p, int slot) {
        Player t = Bukkit.getPlayer(target);
        ItemStack pick = p.getInventory().getItemInMainHand();
        if (t == null || !plugin.cuffs().isCuffed(t) || !plugin.items().is(pick, "lockpick")
                || !t.getWorld().equals(p.getWorld()) || t.getLocation().distance(p.getLocation()) > 4) {
            p.closeInventory();
            return;
        }
        if (cursor == goal) {
            p.playSound(p.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_OPEN, 1f, 1.6f);
            if (++hits >= plugin.getConfig().getInt("lockpick.successes-needed", 3)) {
                pick.setAmount(pick.getAmount() - 1);
                p.closeInventory();
                plugin.cuffs().uncuff(t, p);
                return;
            }
            newGoal();
        } else {
            plugin.msg(p, "lockpick-fail");
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.6f, 1f);
            hits = 0;
            if (ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("lockpick.break-chance", 0.5)) {
                pick.setAmount(pick.getAmount() - 1);
                p.closeInventory();
                plugin.msg(p, "lockpick-broke");
                return;
            }
        }
        render();
    }

    @Override
    public void closed(Player p) {
        if (task != null) task.cancel();
    }
}
