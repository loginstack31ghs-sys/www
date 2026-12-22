package com.skilecraft.woolwars.kits;

import com.skilecraft.woolwars.items.Items;
import com.skilecraft.woolwars.utilities.Settings;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** kits.yml: yeni kit eklemek icin yeni bir bolum yazmak yeterli. */
public final class Kits {
    private final Settings settings;
    private final Items items;

    public Kits(Settings settings, Items items) {
        this.settings = settings;
        this.items = items;
    }

    public Set<String> ids() {
        return settings.get("kits").getKeys(false);
    }

    public ConfigurationSection section(String id) {
        return settings.get("kits").getConfigurationSection(id);
    }

    private static ItemStack stack(String spec) {
        String[] p = spec.split(":");
        Material m = Material.matchMaterial(p[0]);
        return m == null ? null : new ItemStack(m, p.length > 1 ? Integer.parseInt(p[1]) : 1);
    }

    public void give(Player player, String id) {
        ConfigurationSection s = section(id);
        if (s == null) return;
        for (String spec : s.getStringList("items")) {
            ItemStack stack = stack(spec);
            if (stack != null) player.getInventory().addItem(stack);
        }
        ItemStack ability = items.create(s.getString("ability", ""), 1, true);
        if (ability != null) player.getInventory().addItem(ability);
        for (String spec : s.getStringList("armor")) {
            ItemStack piece = stack(spec);
            if (piece == null) continue;
            String name = piece.getType().name();
            if (name.endsWith("HELMET")) player.getInventory().setHelmet(piece);
            else if (name.endsWith("CHESTPLATE")) player.getInventory().setChestplate(piece);
            else if (name.endsWith("LEGGINGS")) player.getInventory().setLeggings(piece);
            else if (name.endsWith("BOOTS")) player.getInventory().setBoots(piece);
        }
        player.getAttribute(Attribute.MAX_HEALTH).setBaseValue(s.getDouble("health", 20));
        player.setHealth(s.getDouble("health", 20));
        for (String spec : s.getStringList("effects")) {
            String[] p = spec.split(":");
            PotionEffectType type = switch (p[0]) {
                case "SPEED" -> PotionEffectType.SPEED;
                case "SLOWNESS" -> PotionEffectType.SLOWNESS;
                case "RESISTANCE" -> PotionEffectType.RESISTANCE;
                case "WEAKNESS" -> PotionEffectType.WEAKNESS;
                case "JUMP_BOOST" -> PotionEffectType.JUMP_BOOST;
                default -> null;
            };
            if (type != null) player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION,
                    p.length > 1 ? Integer.parseInt(p[1]) : 0));
        }
    }
}
