package com.skilecraft.woolwars.player;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;

/** Oyuncunun esyalarini diske yazar; cokme sonrasi giriste geri verilir. */
public final class Snapshots {
    private final JavaPlugin plugin;

    public Snapshots(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private File file(Player p) {
        return new File(plugin.getDataFolder(), "players/" + p.getUniqueId() + ".yml");
    }

    /** false ise oyuncu oyuna alinmamalidir. */
    public boolean save(Player p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("inventory", java.util.Arrays.asList(p.getInventory().getContents()));
        y.set("gamemode", p.getGameMode().name());
        y.set("health", p.getHealth());
        y.set("max-health", p.getAttribute(Attribute.MAX_HEALTH).getBaseValue());
        y.set("food", p.getFoodLevel());
        y.set("level", p.getLevel());
        y.set("exp", p.getExp());
        try {
            y.save(file(p));
            return true;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Envanter kaydedilemedi: " + p.getName(), e);
            return false;
        }
    }

    public static void clear(Player p) {
        p.closeInventory();
        p.getInventory().clear();
        for (PotionEffect effect : p.getActivePotionEffects()) p.removePotionEffect(effect.getType());
        p.getAttribute(Attribute.MAX_HEALTH).setBaseValue(20);
        p.setHealth(20);
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setLevel(0);
        p.setExp(0);
    }

    public void restore(Player p, Location to) {
        File f = file(p);
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        clear(p);
        p.setGameMode(GameMode.valueOf(y.getString("gamemode", "SURVIVAL")));
        p.teleport(to);
        List<?> list = y.getList("inventory");
        if (list != null) p.getInventory().setContents(list.toArray(new ItemStack[0]));
        p.getAttribute(Attribute.MAX_HEALTH).setBaseValue(y.getDouble("max-health", 20));
        p.setHealth(Math.max(1, Math.min(y.getDouble("health", 20), y.getDouble("max-health", 20))));
        p.setFoodLevel(y.getInt("food", 20));
        p.setLevel(y.getInt("level"));
        p.setExp((float) y.getDouble("exp"));
        p.setFallDistance(0);
        if (!f.delete()) plugin.getLogger().warning("Kayit silinemedi: " + f);
    }
}
