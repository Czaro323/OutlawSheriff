package pl.outlawrp.sheriff.integrations;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Text;

public final class PapiHook extends PlaceholderExpansion {
    private final OutlawSheriff plugin;

    public PapiHook(OutlawSheriff plugin) { this.plugin = plugin; }

    @Override public String getIdentifier() { return "outlawsheriff"; }
    @Override public String getAuthor() { return "OutlawRP"; }
    @Override public String getVersion() { return "1.0.0"; }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer p, String params) {
        if (p == null) return "";
        PlayerData d = plugin.data().all().stream().filter(x -> x.id.equals(p.getUniqueId())).findFirst().orElse(null);
        return switch (params) {
            case "stars" -> String.valueOf(d == null ? 0 : d.stars);
            case "rank" -> {
                var online = p.getPlayer();
                var officer = online == null ? null : plugin.items().officer(online);
                yield officer == null ? "" : ("deputy".equals(officer.rank) ? "Deputy Sheriff" : "Sheriff")
                        + " " + pl.outlawrp.sheriff.util.Cities.name(plugin, officer.officeCity);
            }
            case "bounty" -> String.valueOf(d == null ? 0 : d.bounty);
            case "jailtime" -> Text.time(d == null ? 0 : d.jailLeft);
            default -> null;
        };
    }
}
