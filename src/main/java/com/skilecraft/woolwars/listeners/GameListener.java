package com.skilecraft.woolwars.listeners;

import com.skilecraft.woolwars.crafting.Menus;
import com.skilecraft.woolwars.game.Game;
import com.skilecraft.woolwars.game.GameManager;
import com.skilecraft.woolwars.items.Abilities;
import com.skilecraft.woolwars.items.Items;
import com.skilecraft.woolwars.npc.NpcManager;
import com.skilecraft.woolwars.player.Snapshots;
import com.skilecraft.woolwars.arena.ArenaManager;
import com.skilecraft.woolwars.utilities.Settings;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class GameListener implements Listener {
    private final GameManager games;
    private final Items items;
    private final Menus menus;
    private final Settings settings;
    private final Snapshots snapshots;
    private final ArenaManager arenas;
    private final NpcManager npc;

    public GameListener(GameManager games, Items items, Menus menus, Settings settings, Snapshots snapshots,
                        ArenaManager arenas, NpcManager npc) {
        this.games = games;
        this.items = items;
        this.menus = menus;
        this.settings = settings;
        this.snapshots = snapshots;
        this.arenas = arenas;
        this.npc = npc;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        snapshots.restore(e.getPlayer(), arenas.location("lobby"));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        games.leave(e.getPlayer());
    }

    @EventHandler
    public void onNpcClick(PlayerInteractEntityEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && npc.isNpc(e.getRightClicked())) {
            e.setCancelled(true);
            games.join(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent e) {
        Game g = games.gameOf(e.getPlayer());
        if (g == null) return;
        // Sandiklar korunur; zemin blogu kazilamaz
        if (!g.running() || !g.inside(e.getBlock().getLocation()) || e.getBlock().getState() instanceof Container)
            e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent e) {
        Game g = games.gameOf(e.getPlayer());
        if (g != null && (!g.running() || !g.inside(e.getBlock().getLocation()))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Game g = games.gameOf(victim);
        if (g == null) return;
        if (g.state != Game.State.IN_GAME) {
            e.setCancelled(true);
            return;
        }
        Player attacker = null;
        if (e instanceof EntityDamageByEntityEvent by) {
            if (by.getDamager() instanceof Player p) attacker = p;
            else if (by.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p) attacker = p;
        }
        if (attacker != null && !attacker.equals(victim)) {
            if (!g.pvp() || games.gameOf(attacker) != g) {
                e.setCancelled(true);
                return;
            }
            g.attacked(victim, attacker);
            ItemStack held = attacker.getInventory().getItemInMainHand();
            String id = items.idOf(held);
            ConfigurationSection s = id == null ? null : items.section(id);
            if (s != null && Abilities.onHit(s.getString("ability", "")) && ready(g, attacker, id, s))
                Abilities.hit(g, attacker, victim, s, e.getFinalDamage());
        }
        if (e.getFinalDamage() >= victim.getHealth()) {
            e.setCancelled(true);
            g.eliminate(victim, "damage");
        }
    }

    /** Bekleme suresi dolmussa baslatir. */
    private boolean ready(Game g, Player p, String id, ConfigurationSection s) {
        Game.Member m = g.members.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        long until = m.cooldowns.getOrDefault(id, 0L);
        if (now < until) return false;
        m.cooldowns.put(id, now + s.getInt("cooldown") * 1000L);
        return true;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        Game g = games.gameOf(p);
        if (g == null) return;
        ItemStack held = e.getItem();
        if (held == null) return;
        boolean waiting = g.state == Game.State.WAITING || g.state == Game.State.COUNTDOWN;
        if (waiting) {
            e.setCancelled(true);
            if (held.getType() == Material.COMPASS) menus.openKits(p);
            else if (held.getType() == Material.BARRIER) games.leave(p);
            return;
        }
        if (g.state != Game.State.IN_GAME) return;
        if (held.getType() == Material.NETHER_STAR && items.idOf(held) == null) {
            e.setCancelled(true);
            menus.openCrafting(p);
            return;
        }
        String id = items.idOf(held);
        ConfigurationSection s = id == null ? null : items.section(id);
        if (s == null || Abilities.onHit(s.getString("ability", ""))) return;
        e.setCancelled(true);
        Game.Member m = g.members.get(p.getUniqueId());
        if (!m.alive) return;
        long now = System.currentTimeMillis();
        long left = m.cooldowns.getOrDefault(id, 0L) - now;
        if (left > 0) {
            p.sendMessage(settings.msg("cooldown", "%time%", left / 1000 + 1));
            return;
        }
        if (!Abilities.use(g, p, s)) return;
        m.cooldowns.put(id, now + s.getInt("cooldown") * 1000L);
        if (!items.isKitItem(held)) held.setAmount(held.getAmount() - 1);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Game g = games.gameOf(p);
        if (e.getView().getTopInventory().getHolder() instanceof Menus.Holder h) {
            e.setCancelled(true);
            int slot = e.getRawSlot();
            if (g == null || slot < 0 || slot >= h.entries.size()) return;
            String id = h.entries.get(slot);
            Game.Member m = g.members.get(p.getUniqueId());
            if (!h.crafting && (g.state == Game.State.WAITING || g.state == Game.State.COUNTDOWN)) {
                m.kit = id;
                p.sendMessage(settings.msg("kit-selected", "%kit%", id));
                p.closeInventory();
            } else if (h.crafting && g.state == Game.State.IN_GAME && m.alive) {
                p.sendMessage(settings.msg(menus.craft(p, id) ? "crafted" : "missing-materials"));
            }
            return;
        }
        if (g != null && !g.running()) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menus.Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p) || games.gameOf(p) == null) return;
        if (e.getInventory().getType() == InventoryType.ENDER_CHEST
                || p.getGameMode() == GameMode.SPECTATOR) e.setCancelled(true);
        // Bir sandigi ayni anda tek oyuncu acabilir
        else if (e.getInventory().getHolder() instanceof Container && !e.getInventory().getViewers().isEmpty())
            e.setCancelled(true);
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack stack : e.getInventory().getMatrix())
            if (items.idOf(stack) != null) e.getInventory().setResult(null);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        Game g = games.gameOf(e.getPlayer());
        if (g == null) return;
        ItemStack s = e.getItemDrop().getItemStack();
        if (!g.running() || s.getType() == Material.NETHER_STAR || items.isKitItem(s)) e.setCancelled(true);
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Game g = games.gameOf(p);
        if (g != null && !g.running()) e.setCancelled(true);
    }

    @EventHandler
    public void onFood(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Game g = games.gameOf(p);
        if (g != null && g.state != Game.State.IN_GAME) e.setCancelled(true);
    }

    /** Izleyici, mac dunyasinin disina isinlanamaz. */
    @EventHandler(ignoreCancelled = true)
    public void onSpectate(PlayerTeleportEvent e) {
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && games.gameOf(e.getPlayer()) != null
                && e.getTo() != null && !e.getFrom().getWorld().equals(e.getTo().getWorld())) e.setCancelled(true);
    }

    @EventHandler
    public void onPortal(PlayerPortalEvent e) {
        if (games.gameOf(e.getPlayer()) != null) e.setCancelled(true);
    }
}
