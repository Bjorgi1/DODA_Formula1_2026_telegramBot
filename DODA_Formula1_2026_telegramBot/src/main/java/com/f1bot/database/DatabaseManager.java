package com.f1bot.database;

import java.sql.*;

public class DatabaseManager {
    private final String url;

    public record DatoSalvato(String json, long timestamp) {}

    public DatabaseManager(String path) throws SQLException {
        url = "jdbc:sqlite:" + path;
        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS cache_f1 (
                        percorso TEXT PRIMARY KEY,
                        json TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """);
        }
    }

    public DatoSalvato leggi(String percorso) throws SQLException {
        try (Connection conn = DriverManager.getConnection(url);
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT json, timestamp FROM cache_f1 WHERE percorso = ?")) {
            stmt.setString(1, percorso);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return new DatoSalvato(rs.getString("json"), rs.getLong("timestamp"));
                return null;
            }
        }
    }

    public void salva(String percorso, String json, long timestamp) throws SQLException {
        try (Connection conn = DriverManager.getConnection(url);
             PreparedStatement stmt = conn.prepareStatement("""
                     INSERT INTO cache_f1 (percorso, json, timestamp) VALUES (?, ?, ?)
                     ON CONFLICT(percorso) DO UPDATE SET
                         json = excluded.json, timestamp = excluded.timestamp
                     """)) {
            stmt.setString(1, percorso);
            stmt.setString(2, json);
            stmt.setLong(3, timestamp);
            stmt.executeUpdate();
        }
    }
}
