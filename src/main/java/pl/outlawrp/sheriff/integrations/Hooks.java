package pl.outlawrp.sheriff.integrations;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import pl.outlawrp.sheriff.OutlawSheriff;

import java.util.*;
import java.util.logging.Level;

public final class Hooks {
    private static final Map<UUID, Long> RECENT = new HashMap<>();

    private Hooks() {}

    public static void register(OutlawSheriff plugin) {
        var pm = Bukkit.getPluginManager();
        if (pm.isPluginEnabled("voicechat")) VoiceHook.register(plugin);
        if (pm.isPluginEnabled("PlaceholderAPI")) new PapiHook(plugin).register();
        Plugin koya = pm.getPlugin("KoyaRobbery");
        if (koya == null) return;
        for (String name : plugin.getConfig().getStringList("koyarobbery.events")) {
            try {
                Class<? extends Event> type = Class.forName(name, true, koya.getClass().getClassLoader())
                        .asSubclass(Event.class);
                pm.registerEvent(type, new Listener() {}, EventPriority.MONITOR, (l, e) -> {
                    if (type.isInstance(e)) robbery(plugin, e);
                }, plugin);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Nie znaleziono eventu KoyaRobbery: " + name, ex);
            }
        }
    }

    private static void robbery(OutlawSheriff plugin, Event event) {
        for (String getter : List.of("getPlayer", "getPlayers", "getParticipants", "getRobbers")) {
            try {
                Object value = event.getClass().getMethod(getter).invoke(event);
                Collection<?> all = value instanceof Collection<?> c ? c : value == null ? List.of() : List.of(value);
                for (Object o : all) {
                    Player p = o instanceof Player pl ? pl : o instanceof UUID id ? Bukkit.getPlayer(id) : null;
                    if (p == null || RECENT.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) continue;
                    RECENT.put(p.getUniqueId(), System.currentTimeMillis() + 60_000);
                    Runnable add = () -> plugin.wanted().addCrime(plugin.data().get(p),
                            plugin.getConfig().getString("koyarobbery.crime", "napad"));
                    if (Bukkit.isPrimaryThread()) add.run();
                    else Bukkit.getScheduler().runTask(plugin, add);
                }
            } catch (NoSuchMethodException ignored) {
                // ten event nie ma takiej metody
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Błąd integracji KoyaRobbery", ex);
            }
        }
    }
}
