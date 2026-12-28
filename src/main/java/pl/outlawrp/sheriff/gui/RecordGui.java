package pl.outlawrp.sheriff.gui;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.storage.CrimeRecord;
import pl.outlawrp.sheriff.storage.PlayerData;
import pl.outlawrp.sheriff.util.Text;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class RecordGui extends Gui {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Europe/Warsaw"));
    private final OutlawSheriff plugin;
    private final PlayerData data;
    private int page;

    public RecordGui(OutlawSheriff plugin, PlayerData data) {
        super(54, "&8Kartoteka: " + data.name);
        this.plugin = plugin;
        this.data = data;
    }

    @Override
    protected void render() {
        inv.clear();
        List<CrimeRecord> list = new ArrayList<>(data.records);
        Collections.reverse(list);
        for (int i = 0; i < 45 && page * 45 + i < list.size(); i++) {
            CrimeRecord r = list.get(page * 45 + i);
            inv.setItem(i, icon(Material.PAPER, "&e" + r.crime(),
                    "&7Data: &f" + DATE.format(Instant.ofEpochMilli(r.date())),
                    "&7Gwiazdki: &6" + "★".repeat(r.stars()),
                    "&7Wyrok: &f" + Text.time(r.jailSeconds()),
                    "&7Grzywna: &f" + r.fine() + "$",
                    "&7Aresztował: &f" + r.by()));
        }
        String status = data.jailLeft > 0 ? "&cW więzieniu" : data.stars > 0 || data.bounty > 0 ? "&6Poszukiwany" : "&aCzysty";
        inv.setItem(45, icon(Material.ARROW, "&7Poprzednia strona"));
        inv.setItem(49, icon(Material.BOOK, "&f" + data.name, "&7Status: " + status,
                "&7Gwiazdki: &6" + "★".repeat(data.stars), "&7Niezamknięte czyny: &f" + data.crimes.size()));
        inv.setItem(53, icon(Material.ARROW, "&7Następna strona"));
    }

    @Override
    public void click(Player p, int slot) {
        if (slot == 45 && page > 0) page--;
        if (slot == 53 && (page + 1) * 45 < data.records.size()) page++;
        render();
    }
}
