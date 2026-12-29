package pl.outlawrp.sheriff;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import pl.outlawrp.sheriff.commands.RecordCommand;
import pl.outlawrp.sheriff.commands.SheriffCommand;
import pl.outlawrp.sheriff.commands.WantedCommand;
import pl.outlawrp.sheriff.commands.BailCommand;
import pl.outlawrp.sheriff.integrations.Hooks;
import pl.outlawrp.sheriff.items.Items;
import pl.outlawrp.sheriff.listeners.ActionListener;
import pl.outlawrp.sheriff.listeners.RestrictionListener;
import pl.outlawrp.sheriff.managers.*;
import pl.outlawrp.sheriff.storage.DataManager;
import pl.outlawrp.sheriff.util.Text;

import java.io.File;

public final class OutlawSheriff extends JavaPlugin {
    private YamlConfiguration messages;
    private DataManager data;
    private Items items;
    private WantedManager wanted;
    private CuffManager cuffs;
    private LassoManager lasso;
    private JailManager jail;
    private PosterManager posters;
    private pl.outlawrp.sheriff.managers.ShopManager shops;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "messages.yml").exists()) saveResource("messages.yml", false);
        loadMessages();
        items = new Items(this);
        data = new DataManager(this);
        wanted = new WantedManager(this);
        jail = new JailManager(this);
        cuffs = new CuffManager(this);
        lasso = new LassoManager(this);
        posters = new PosterManager(this);
        shops = new pl.outlawrp.sheriff.managers.ShopManager(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new ActionListener(this), this);
        pm.registerEvents(new RestrictionListener(this), this);
        getCommand("szeryf").setExecutor(new SheriffCommand(this));
        getCommand("wanted").setExecutor(new WantedCommand(this));
        getCommand("kartoteka").setExecutor(new RecordCommand(this));
        getCommand("kaucja").setExecutor(new BailCommand(this));
        var menus = new pl.outlawrp.sheriff.commands.MenuCommand(this);
        for (String name : new String[]{"policja", "paser", "sklep"}) getCommand(name).setExecutor(menus);
        Hooks.register(this);

        getServer().getScheduler().runTaskTimer(this, () -> { cuffs.tick(); lasso.tick(); }, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, () -> { jail.updateVoiceCache(); cuffs.zoneTick(); }, 10L, 10L);
        getServer().getScheduler().runTaskTimer(this, () -> { jail.tickSecond(); wanted.tick(); }, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, posters::refresh, 40L, 100L);
    }

    @Override
    public void onDisable() {
        if (cuffs != null) cuffs.shutdown();
        if (lasso != null) lasso.shutdown();
        if (posters != null) posters.clear();
        if (wanted != null) Bukkit.getOnlinePlayers().forEach(wanted::hide);
        if (data != null) data.shutdown();
    }

    public void reloadAll() {
        reloadConfig();
        loadMessages();
        posters.clear();
        posters.refresh();
    }

    private void loadMessages() {
        messages = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "messages.yml"));
        var bundled = getResource("messages.yml");
        if (bundled != null) {
            messages.setDefaults(YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(bundled, java.nio.charset.StandardCharsets.UTF_8)));
        }
    }

    public String raw(String key, String... pairs) {
        String s = messages.getString(key);
        if (s == null) s = key;
        for (int i = 0; i + 1 < pairs.length; i += 2) s = s.replace("%" + pairs[i] + "%", pairs[i + 1]);
        return s;
    }

    public void msg(org.bukkit.command.CommandSender to, String key, String... pairs) {
        to.sendMessage(Text.of(messages.getString("prefix", "") + raw(key, pairs)));
    }

    public DataManager data() { return data; }
    public Items items() { return items; }
    public WantedManager wanted() { return wanted; }
    public CuffManager cuffs() { return cuffs; }
    public LassoManager lasso() { return lasso; }
    public JailManager jail() { return jail; }
    public PosterManager posters() { return posters; }
    public pl.outlawrp.sheriff.managers.ShopManager shops() { return shops; }
}
