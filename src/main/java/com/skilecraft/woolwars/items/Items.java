package com.skilecraft.woolwars.items;

import com.skilecraft.woolwars.utilities.Settings;
import com.skilecraft.woolwars.utilities.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** items.yml'deki ozel esyalar; kimlik PersistentDataContainer'da tutulur. */
public final class Items {
    private final Settings settings;
    private final NamespacedKey id;
    private final NamespacedKey kit;

    public Items(JavaPlugin plugin, Settings settings) {
        this.settings = settings;
        this.id = new NamespacedKey(plugin, "item");
        this.kit = new NamespacedKey(plugin, "kit");
    }

    public Set<String> ids() {
        return settings.get("items").getKeys(false);
    }

    public ConfigurationSection section(String itemId) {
        return settings.get("items").getConfigurationSection(itemId);
    }

    public static ItemStack named(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(Text.color(name));
        List<String> lines = new ArrayList<>();
        for (String line : lore) lines.add(Text.color(line));
        meta.setLore(lines);
        stack.setItemMeta(meta);
        return stack;
    }

    /** kitItem: tukenmeyen kit yetenegi. */
    public ItemStack create(String itemId, int amount, boolean kitItem) {
        ConfigurationSection s = section(itemId);
        if (s == null) return null;
        Material material = Material.matchMaterial(s.getString("material", "PAPER"));
        List<String> lore = new ArrayList<>(s.getStringList("lore"));
        lore.add("&8" + s.getString("rarity", "Nadir") + " | Bekleme: " + s.getInt("cooldown") + " sn");
        ItemStack stack = named(material == null ? Material.PAPER : material, s.getString("name", itemId), lore);
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(id, PersistentDataType.STRING, itemId);
        if (kitItem) meta.getPersistentDataContainer().set(kit, PersistentDataType.STRING, "1");
        stack.setItemMeta(meta);
        stack.setAmount(Math.max(1, Math.min(amount, stack.getMaxStackSize())));
        return stack;
    }

    public String idOf(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        return stack.getItemMeta().getPersistentDataContainer().get(id, PersistentDataType.STRING);
    }

    public boolean isKitItem(ItemStack stack) {
        return stack != null && stack.hasItemMeta()
                && stack.getItemMeta().getPersistentDataContainer().has(kit, PersistentDataType.STRING);
    }
}
