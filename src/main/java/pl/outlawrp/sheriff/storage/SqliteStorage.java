package pl.outlawrp.sheriff.storage;

import java.io.File;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SqliteStorage implements Storage {
    private final Connection db;

    public SqliteStorage(File file) throws Exception {
        Class.forName("org.sqlite.JDBC");
        db = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement s = db.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS players (id TEXT PRIMARY KEY, data TEXT NOT NULL)");
        }
    }

    @Override
    public Map<UUID, String> loadAll() throws SQLException {
        Map<UUID, String> out = new HashMap<>();
        try (Statement s = db.createStatement(); ResultSet r = s.executeQuery("SELECT id, data FROM players")) {
            while (r.next()) out.put(UUID.fromString(r.getString(1)), r.getString(2));
        }
        return out;
    }

    @Override
    public void save(UUID id, String data) throws SQLException {
        try (PreparedStatement p = db.prepareStatement("INSERT OR REPLACE INTO players (id, data) VALUES (?, ?)")) {
            p.setString(1, id.toString());
            p.setString(2, data);
            p.executeUpdate();
        }
    }

    @Override
    public void close() throws SQLException { db.close(); }
}
