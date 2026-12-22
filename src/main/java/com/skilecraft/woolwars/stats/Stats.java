package com.skilecraft.woolwars.stats;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/** SQLite veya MySQL (surucular sunucuyla gelir). Tum sorgular tek arka plan is parcaciginda. */
public final class Stats {
    private final JavaPlugin plugin;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final boolean mysql;
    private final String url;
    private final String user;
    private final String password;

    private interface Query {
        List<String> run(Connection c) throws SQLException;
    }

    public Stats(JavaPlugin plugin) {
        this.plugin = plugin;
        var c = plugin.getConfig();
        this.mysql = c.getString("database.type", "sqlite").equalsIgnoreCase("mysql");
        this.url = mysql ? "jdbc:mysql://" + c.getString("database.host") + ":" + c.getInt("database.port", 3306)
                + "/" + c.getString("database.name")
                : "jdbc:sqlite:" + new File(plugin.getDataFolder(), "stats.db").getAbsolutePath();
        this.user = c.getString("database.user", "");
        this.password = c.getString("database.password", "");
        run(db -> {
            try (Statement s = db.createStatement()) {
                s.executeUpdate("CREATE TABLE IF NOT EXISTS ww_stats (uuid VARCHAR(36) PRIMARY KEY, name VARCHAR(16),"
                        + "games INT DEFAULT 0, wins INT DEFAULT 0, losses INT DEFAULT 0, kills INT DEFAULT 0,"
                        + "deaths INT DEFAULT 0, survival INT DEFAULT 0, streak INT DEFAULT 0, best INT DEFAULT 0)");
            }
            return List.of();
        }, null);
    }

    private void run(Query query, Consumer<List<String>> callback) {
        executor.execute(() -> {
            try (Connection c = mysql ? DriverManager.getConnection(url, user, password)
                    : DriverManager.getConnection(url)) {
                List<String> result = query.run(c);
                if (callback != null && plugin.isEnabled())
                    Bukkit.getScheduler().runTask(plugin, () -> callback.accept(result));
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Veritabani hatasi", e);
            }
        });
    }

    public void record(UUID id, String name, boolean won, int kills, boolean died, int seconds) {
        run(c -> {
            String insert = (mysql ? "INSERT IGNORE" : "INSERT OR IGNORE") + " INTO ww_stats (uuid,name) VALUES (?,?)";
            try (PreparedStatement s = c.prepareStatement(insert)) {
                s.setString(1, id.toString());
                s.setString(2, name);
                s.executeUpdate();
            }
            // best, streak guncellenmeden once hesaplanir (MySQL soldan saga atar)
            String update = "UPDATE ww_stats SET name=?, games=games+1, wins=wins+?, losses=losses+?,"
                    + " kills=kills+?, deaths=deaths+?, survival=survival+?,"
                    + " best=CASE WHEN ?=1 AND streak+1>best THEN streak+1 ELSE best END,"
                    + " streak=CASE WHEN ?=1 THEN streak+1 ELSE 0 END WHERE uuid=?";
            try (PreparedStatement s = c.prepareStatement(update)) {
                int[] values = {won ? 1 : 0, won ? 0 : 1, kills, died ? 1 : 0, seconds, won ? 1 : 0, won ? 1 : 0};
                s.setString(1, name);
                for (int i = 0; i < values.length; i++) s.setInt(i + 2, values[i]);
                s.setString(9, id.toString());
                s.executeUpdate();
            }
            return List.of();
        }, null);
    }

    public void show(String name, Consumer<List<String>> callback) {
        run(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT * FROM ww_stats WHERE LOWER(name)=LOWER(?)")) {
                s.setString(1, name);
                try (ResultSet r = s.executeQuery()) {
                    if (!r.next()) return List.of("§cKayit yok: " + name);
                    return List.of("§e" + r.getString("name"),
                            "§7Oyun: §f" + r.getInt("games") + " §7Galibiyet: §f" + r.getInt("wins")
                                    + " §7Maglubiyet: §f" + r.getInt("losses"),
                            "§7Oldurme: §f" + r.getInt("kills") + " §7Olum: §f" + r.getInt("deaths"),
                            "§7Hayatta kalma: §f" + r.getInt("survival") + " sn §7Seri: §f" + r.getInt("streak")
                                    + " §7En iyi: §f" + r.getInt("best"));
                }
            }
        }, callback);
    }

    public void top(Consumer<List<String>> callback) {
        run(c -> {
            List<String> lines = new ArrayList<>();
            lines.add("§b§lEN IYILER");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT name,wins,kills FROM ww_stats ORDER BY wins DESC, kills DESC LIMIT 10")) {
                while (r.next()) lines.add("§e" + lines.size() + ". §f" + r.getString(1)
                        + " §7- " + r.getInt(2) + " galibiyet, " + r.getInt(3) + " oldurme");
            }
            return lines;
        }, callback);
    }

    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) plugin.getLogger().warning("Istatistik yazimi yarim kaldi");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
