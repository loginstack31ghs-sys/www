package com.skilecraft.woolwars.npc;

import com.skilecraft.woolwars.game.GameManager;
import com.skilecraft.woolwars.utilities.Settings;
import com.skilecraft.woolwars.utilities.Text;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;
import org.bukkit.plugin.java.JavaPlugin;

/** Eklentinin kendi NPC'si (hareketsiz koylu) ve hologrami. Harici eklenti gerekmez. */
public final class NpcManager {
    private static final String TAG = "ww_npc";

    private final JavaPlugin plugin;
    private final Settings settings;
    private final GameManager games;
    private final File file;
    private final List<ArmorStand> stands = new ArrayList<>();
    private Villager villager;

    public NpcManager(JavaPlugin plugin, Settings settings, GameManager games) {
        this.plugin = plugin;
        this.settings = settings;
        this.games = games;
        this.file = new File(plugin.getDataFolder(), "npc.yml");
        Bukkit.getScheduler().runTaskTimer(plugin, this::update, 40L, 40L);
    }

    public boolean isNpc(Entity entity) {
        return entity.getScoreboardTags().contains(TAG);
    }

    /** NPC hic kurulmadiysa true; elle silindiyse tekrar kurulmaz. */
    public boolean needsSetup() {
        var y = settings.get("npc");
        return y.getString("world") == null && !y.getBoolean("removed");
    }

    public void create(Location at) {
        despawn();
        var y = settings.get("npc");
        y.set("removed", false);
        y.set("world", at.getWorld().getName());
        y.set("x", at.getX());
        y.set("y", at.getY());
        y.set("z", at.getZ());
        y.set("yaw", at.getYaw());
        save();
        update();
    }

    public void remove() {
        despawn();
        settings.get("npc").set("world", null);
        settings.get("npc").set("removed", true);
        save();
    }

    public void setName(String name) {
        settings.get("npc").set("name", name);
        save();
        despawn();
    }

    public void setHologram(String text) {
        settings.get("npc").set("hologram", List.of(text.split("\\|")));
        save();
        despawn();
    }

    public Location location() {
        var y = settings.get("npc");
        String name = y.getString("world");
        World w = name == null ? null : Bukkit.getWorld(name);
        return w == null ? null : new Location(w, y.getDouble("x"), y.getDouble("y"), y.getDouble("z"),
                (float) y.getDouble("yaw"), 0f);
    }

    public String info() {
        Location l = location();
        return "NPC: " + (l == null ? "yok" : l.getWorld().getName() + " " + l.getBlockX() + " "
                + l.getBlockY() + " " + l.getBlockZ());
    }

    private void update() {
        Location base = location();
        if (base == null || !base.getWorld().isChunkLoaded(base.getBlockX() >> 4, base.getBlockZ() >> 4)) return;
        List<String> lines = settings.get("npc").getStringList("hologram");
        if (villager == null || !villager.isValid() || stands.size() != lines.size()
                || stands.stream().anyMatch(s -> !s.isValid())) spawn(base, lines.size());
        long playing = games.playing();
        for (int i = 0; i < lines.size(); i++)
            stands.get(i).setCustomName(Text.color(Text.fill(lines.get(i), "%players%", playing,
                    "%status%", playing > 0 ? "Oyun acik" : "Bekleniyor")));
    }

    private void spawn(Location base, int lines) {
        despawn();
        villager = base.getWorld().spawn(base, Villager.class, v -> {
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setCollidable(false);
            v.setPersistent(false);
            v.setRemoveWhenFarAway(false);
            v.setProfession(Villager.Profession.WEAPONSMITH);
            v.addScoreboardTag(TAG);
            v.setCustomName(Text.color(settings.get("npc").getString("name", "&b&lWOOL WARS")));
        });
        for (int i = 0; i < lines; i++) {
            Location at = base.clone().add(0, 2.3 + (lines - 1 - i) * 0.27, 0);
            stands.add(base.getWorld().spawn(at, ArmorStand.class, stand -> {
                stand.setVisible(false);
                stand.setMarker(true);
                stand.setGravity(false);
                stand.setPersistent(false);
                stand.setCustomNameVisible(true);
            }));
        }
    }

    public void despawn() {
        if (villager != null) villager.remove();
        villager = null;
        stands.forEach(Entity::remove);
        stands.clear();
    }

    private void save() {
        try {
            settings.get("npc").save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "npc.yml kaydedilemedi", e);
        }
    }
}
