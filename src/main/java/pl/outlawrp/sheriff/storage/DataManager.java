package pl.outlawrp.sheriff.storage;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/** Cache w pamięci; zapisy w jednym wątku w tle. */
public final class DataManager {
    private final OutlawSheriff plugin;
    private final Storage storage;
    private final Map<UUID, PlayerData> players = new java.util.concurrent.ConcurrentHashMap<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final File worldFile;
    private final YamlConfiguration world;

    public DataManager(OutlawSheriff plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        worldFile = new File(plugin.getDataFolder(), "locations.yml");
        world = YamlConfiguration.loadConfiguration(worldFile);
        try {
            storage = "yaml".equalsIgnoreCase(plugin.getConfig().getString("storage"))
                    ? new YamlStorage(new File(plugin.getDataFolder(), "players"))
                    : new SqliteStorage(new File(plugin.getDataFolder(), "data.db"));
            for (var e : storage.loadAll().entrySet()) {
                players.put(e.getKey(), PlayerData.deserialize(e.getKey(), e.getValue()));
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Nie można wczytać danych", ex);
        }
    }

    public PlayerData get(Player p) {
        PlayerData d = players.computeIfAbsent(p.getUniqueId(), id -> new PlayerData(id, p.getName()));
        d.name = p.getName();
        return d;
    }

    public PlayerData get(UUID id, String name) {
        return players.computeIfAbsent(id, k -> new PlayerData(k, name));
    }

    public PlayerData byName(String name) {
        return players.values().stream().filter(d -> d.name.equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public Collection<PlayerData> all() { return players.values(); }

    public void save(PlayerData d) {
        String text = d.serialize();
        io.execute(() -> {
            try {
                storage.save(d.id, text);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Błąd zapisu " + d.name, ex);
            }
        });
    }

    public void setLocation(String path, Location l) {
        world.set(path, l);
        saveWorld();
    }

    public Location getLocation(String path) { return world.getLocation(path); }

    public Set<String> keys(String section) {
        var s = world.getConfigurationSection(section);
        return s == null ? Set.of() : s.getKeys(false);
    }

    private void saveWorld() {
        String text = world.saveToString();
        io.execute(() -> {
            try {
                File tmp = new File(worldFile.getPath() + ".tmp");
                Files.writeString(tmp.toPath(), text, StandardCharsets.UTF_8);
                Files.move(tmp.toPath(), worldFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Błąd zapisu locations.yml", ex);
            }
        });
    }

    public void shutdown() {
        players.values().forEach(this::save);
        io.shutdown();
        try {
            if (!io.awaitTermination(10, TimeUnit.SECONDS)) plugin.getLogger().warning("Zapis nie zdążył się zakończyć.");
            storage.close();
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Błąd zamykania bazy", ex);
        }
    }
}
