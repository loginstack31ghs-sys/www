package com.skilecraft.woolwars.loot;

import com.skilecraft.woolwars.items.Items;
import com.skilecraft.woolwars.utilities.Settings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** loot.yml: agirlikli kategoriler. Girdi: "MALZEME:min-max" veya "special:kimlik". */
public final class Loot {
    private final Settings settings;
    private final Items items;

    public Loot(Settings settings, Items items) {
        this.settings = settings;
        this.items = items;
    }

    public void fill(Inventory inventory) {
        inventory.clear();
        ConfigurationSection categories = settings.get("loot").getConfigurationSection("categories");
        if (categories == null) return;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inventory.getSize(); i++) slots.add(i);
        Collections.shuffle(slots);
        int total = 0;
        for (String key : categories.getKeys(false)) total += categories.getInt(key + ".weight");
        int count = Math.min(slots.size(), settings.get("loot").getInt("items-per-chest", 7));
        for (int i = 0; i < count && total > 0; i++) {
            int roll = random.nextInt(total);
            for (String key : categories.getKeys(false)) {
                roll -= categories.getInt(key + ".weight");
                if (roll >= 0) continue;
                List<String> entries = categories.getStringList(key + ".items");
                if (!entries.isEmpty()) {
                    ItemStack stack = parse(entries.get(random.nextInt(entries.size())));
                    if (stack != null) inventory.setItem(slots.get(i), stack);
                }
                break;
            }
        }
    }

    private ItemStack parse(String entry) {
        String[] p = entry.split(":");
        if (p[0].equals("special")) return items.create(p[1], 1, false);
        Material m = Material.matchMaterial(p[0]);
        if (m == null) return null;
        String[] range = (p.length > 1 ? p[1] : "1").split("-");
        int min = Integer.parseInt(range[0]);
        int max = range.length > 1 ? Integer.parseInt(range[1]) : min;
        return new ItemStack(m, ThreadLocalRandom.current().nextInt(min, max + 1));
    }
}
