package com.skilecraft.woolwars.crafting;

import com.skilecraft.woolwars.items.Items;
import com.skilecraft.woolwars.kits.Kits;
import com.skilecraft.woolwars.utilities.Settings;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Kit ve ozel uretim arayuzleri. */
public final class Menus {
    public static final class Holder implements InventoryHolder {
        public final boolean crafting;
        public final List<String> entries = new ArrayList<>();
        private Inventory inventory;

        Holder(boolean crafting) {
            this.crafting = crafting;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final Settings settings;
    private final Items items;
    private final Kits kits;

    public Menus(Settings settings, Items items, Kits kits) {
        this.settings = settings;
        this.items = items;
        this.kits = kits;
    }

    private Holder holder(boolean crafting, int size, String title) {
        Holder h = new Holder(crafting);
        h.inventory = Bukkit.createInventory(h, size, title);
        return h;
    }

    public void openKits(Player player) {
        Holder h = holder(false, 27, "Kit Sec");
        for (String id : kits.ids()) {
            if (h.entries.size() >= 27) break;
            ConfigurationSection s = kits.section(id);
            Material icon = Material.matchMaterial(s.getString("icon", "CHEST"));
            h.inventory.setItem(h.entries.size(), Items.named(icon == null ? Material.CHEST : icon,
                    s.getString("name", id), s.getStringList("description")));
            h.entries.add(id);
        }
        player.openInventory(h.inventory);
    }

    public void openCrafting(Player player) {
        Holder h = holder(true, 54, "Ozel Uretim");
        ConfigurationSection recipes = settings.get("recipes");
        for (String id : recipes.getKeys(false)) {
            ItemStack icon = items.create(id, 1, false);
            if (icon == null || h.entries.size() >= 54) continue;
            var meta = icon.getItemMeta();
            List<String> lore = new ArrayList<>(meta.getLore());
            lore.add("§7Gerekenler:");
            ConfigurationSection need = recipes.getConfigurationSection(id);
            for (String material : need.getKeys(false)) lore.add("§f- " + need.getInt(material) + "x " + material);
            meta.setLore(lore);
            icon.setItemMeta(meta);
            h.inventory.setItem(h.entries.size(), icon);
            h.entries.add(id);
        }
        player.openInventory(h.inventory);
    }

    /** Once tum malzemeler dogrulanir, sonra eksiltilir. Ozel esyalar malzeme sayilmaz. */
    public boolean craft(Player player, String id) {
        ConfigurationSection need = settings.get("recipes").getConfigurationSection(id);
        ItemStack result = items.create(id, 1, false);
        if (need == null || result == null) return false;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (String key : need.getKeys(false)) {
            Material m = Material.matchMaterial(key);
            int remaining = need.getInt(key);
            for (ItemStack stack : contents)
                if (stack != null && stack.getType() == m && items.idOf(stack) == null) remaining -= stack.getAmount();
            if (m == null || remaining > 0) return false;
        }
        for (String key : need.getKeys(false)) {
            Material m = Material.matchMaterial(key);
            int remaining = need.getInt(key);
            for (int i = 0; i < contents.length && remaining > 0; i++) {
                ItemStack stack = contents[i];
                if (stack == null || stack.getType() != m || items.idOf(stack) != null) continue;
                int take = Math.min(remaining, stack.getAmount());
                remaining -= take;
                if (take == stack.getAmount()) contents[i] = null;
                else stack.setAmount(stack.getAmount() - take);
            }
        }
        player.getInventory().setStorageContents(contents);
        player.getInventory().addItem(result).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        return true;
    }
}
