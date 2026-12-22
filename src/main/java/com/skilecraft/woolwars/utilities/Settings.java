package com.skilecraft.woolwars.utilities;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Duzenlenebilir yml dosyalari; /ww reload ile yeniden okunur. */
public final class Settings {
    private static final String[] FILES =
            {"messages", "kits", "items", "recipes", "loot", "scoreboard", "npc", "rewards"};
    private final JavaPlugin plugin;
    private final Map<String, YamlConfiguration> configs = new HashMap<>();

    public Settings(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        for (String name : FILES) {
            File file = new File(plugin.getDataFolder(), name + ".yml");
            if (!file.exists()) plugin.saveResource(name + ".yml", false);
            configs.put(name, YamlConfiguration.loadConfiguration(file));
        }
    }

    public YamlConfiguration get(String name) {
        return configs.get(name);
    }

    public String msg(String key, Object... replacements) {
        String raw = configs.get("messages").getString(key, key);
        return Text.color(configs.get("messages").getString("prefix", "") + Text.fill(raw, replacements));
    }
}
