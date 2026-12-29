package pl.outlawrp.sheriff.storage;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.*;

public final class PlayerData {
    public final UUID id;
    public String name;
    public int stars;
    public final List<String> crimes = new ArrayList<>();
    public final List<CrimeRecord> records = new ArrayList<>();
    public int jailLeft;
    public String cell;
    public long lastSeen;
    public boolean cuffed;
    public boolean releasePending;
    public int bounty;
    public String bountyCity;
    public boolean bountyDead;
    public String rank;
    public String officeCity;
    public String jailCity;
    public int bail;
    public long lastCrime;
    public String held;
    public int heldSlot;
    public String bountyReason = "";
    public long bountyExpires;

    public PlayerData(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    public String serialize() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("name", name);
        y.set("stars", stars);
        y.set("crimes", crimes);
        y.set("jailLeft", jailLeft);
        y.set("cell", cell);
        y.set("lastSeen", lastSeen);
        y.set("cuffed", cuffed);
        y.set("releasePending", releasePending);
        y.set("bounty", bounty);
        y.set("bountyCity", bountyCity);
        y.set("bountyDead", bountyDead);
        y.set("rank", rank);
        y.set("officeCity", officeCity);
        y.set("jailCity", jailCity);
        y.set("bail", bail);
        y.set("lastCrime", lastCrime);
        y.set("held", held);
        y.set("heldSlot", heldSlot);
        y.set("bountyReason", bountyReason);
        y.set("bountyExpires", bountyExpires);
        List<Map<String, Object>> list = new ArrayList<>();
        for (CrimeRecord r : records) {
            list.add(Map.of("date", r.date(), "crime", r.crime(), "stars", r.stars(),
                    "jail", r.jailSeconds(), "fine", r.fine(), "by", r.by()));
        }
        y.set("records", list);
        return y.saveToString();
    }

    public static PlayerData deserialize(UUID id, String text) throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(text);
        PlayerData d = new PlayerData(id, y.getString("name", "?"));
        d.stars = y.getInt("stars");
        d.crimes.addAll(y.getStringList("crimes"));
        d.jailLeft = y.getInt("jailLeft");
        d.cell = y.getString("cell");
        d.lastSeen = y.getLong("lastSeen");
        d.cuffed = y.getBoolean("cuffed");
        d.releasePending = y.getBoolean("releasePending");
        d.bounty = y.getInt("bounty");
        d.bountyCity = y.getString("bountyCity");
        d.bountyDead = y.getBoolean("bountyDead");
        d.rank = y.getString("rank");
        d.officeCity = y.getString("officeCity");
        d.jailCity = y.getString("jailCity");
        d.bail = y.getInt("bail");
        d.lastCrime = y.getLong("lastCrime");
        d.held = y.getString("held");
        d.heldSlot = y.getInt("heldSlot");
        d.bountyReason = y.getString("bountyReason", "");
        d.bountyExpires = y.getLong("bountyExpires");
        for (Map<?, ?> m : y.getMapList("records")) {
            d.records.add(new CrimeRecord(((Number) m.get("date")).longValue(), String.valueOf(m.get("crime")),
                    ((Number) m.get("stars")).intValue(), ((Number) m.get("jail")).intValue(),
                    ((Number) m.get("fine")).intValue(), String.valueOf(m.get("by"))));
        }
        return d;
    }
}
