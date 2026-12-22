package com.skilecraft.woolwars.items;

import com.skilecraft.woolwars.game.Game;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Yetenek turleri. LIFESTEAL ve VENOM vurusta, digerleri sag tikta calisir. */
public final class Abilities {
    private Abilities() {}

    public static boolean onHit(String type) {
        return type.equals("LIFESTEAL") || type.equals("VENOM");
    }

    private static void effect(Player p, PotionEffectType type, double seconds, int level) {
        p.addPotionEffect(new PotionEffect(type, (int) (seconds * 20), level));
    }

    public static void hit(Game game, Player user, Player victim, ConfigurationSection s, double damage) {
        double power = s.getDouble("power", 1);
        if ("LIFESTEAL".equals(s.getString("ability"))) {
            double max = user.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
            user.setHealth(Math.min(max, user.getHealth() + damage * power));
        } else {
            effect(victim, PotionEffectType.POISON, power, 0);
        }
        feedback(user, victim.getLocation(), s);
    }

    private static List<Player> near(Game game, Player user, Location at, double radius) {
        List<Player> result = new ArrayList<>();
        if (!game.pvp()) return result;
        for (Player p : game.alivePlayers())
            if (!p.equals(user) && p.getWorld().equals(at.getWorld()) && p.getLocation().distance(at) <= radius)
                result.add(p);
        return result;
    }

    private static Player aimed(Game game, Player user, double range) {
        Player best = null;
        double bestDot = 0.95;
        Vector look = user.getEyeLocation().getDirection();
        for (Player p : near(game, user, user.getLocation(), range)) {
            Vector to = p.getEyeLocation().toVector().subtract(user.getEyeLocation().toVector()).normalize();
            if (to.dot(look) > bestDot && user.hasLineOfSight(p)) {
                best = p;
                bestDot = to.dot(look);
            }
        }
        return best;
    }

    private static Vector away(Location from, Location to, double strength) {
        Vector v = to.toVector().subtract(from.toVector()).setY(0);
        if (v.lengthSquared() < 0.01) v = new Vector(1, 0, 0);
        return v.normalize().multiply(strength).setY(0.5);
    }

    /** false donerse bekleme suresi baslamaz ve esya harcanmaz. */
    public static boolean use(Game game, Player user, ConfigurationSection s) {
        double power = s.getDouble("power", 1);
        Location at = user.getLocation();
        Block target = user.getTargetBlockExact(30);
        switch (s.getString("ability", "")) {
            case "TELEPORT" -> {
                if (target == null) return false;
                Location to = target.getLocation().add(0.5, 1, 0.5);
                if (!to.getBlock().isPassable() || !to.clone().add(0, 1, 0).getBlock().isPassable()) return false;
                if (!game.inside(to)) return false;
                to.setDirection(at.getDirection());
                user.setFallDistance(0);
                user.teleport(to);
            }
            case "EXPLOSION" -> {
                at = target == null ? at.clone().add(at.getDirection().multiply(6)) : target.getLocation();
                for (Player p : near(game, user, at, 5)) {
                    p.damage(power, user);
                    p.setVelocity(away(at, p.getLocation(), 1.4));
                }
            }
            case "PUSH" -> near(game, user, at, 7).forEach(p -> p.setVelocity(away(user.getLocation(), p.getLocation(), power)));
            case "PULL" -> near(game, user, at, 10).forEach(p -> p.setVelocity(away(p.getLocation(), user.getLocation(), power)));
            case "SHIELD" -> {
                effect(user, PotionEffectType.RESISTANCE, power, 1);
                effect(user, PotionEffectType.ABSORPTION, power, 1);
            }
            case "FROST" -> near(game, user, at, 7).forEach(p -> effect(p, PotionEffectType.SLOWNESS, power, 2));
            case "LIGHTNING" -> {
                Player v = aimed(game, user, 30);
                if (v == null) return false;
                v.getWorld().strikeLightningEffect(v.getLocation());
                v.damage(power, user);
                at = v.getLocation();
            }
            case "LEAP" -> {
                user.setVelocity(at.getDirection().multiply(power).setY(0.8));
                effect(user, PotionEffectType.SLOW_FALLING, 3, 0);
            }
            case "INVISIBILITY" -> effect(user, PotionEffectType.INVISIBILITY, power, 0);
            case "HEAL" -> effect(user, PotionEffectType.REGENERATION, power, 2);
            case "SWAP" -> {
                Player v = aimed(game, user, 25);
                if (v == null) return false;
                Location other = v.getLocation();
                v.teleport(at);
                user.teleport(other);
            }
            case "GRAPPLE" -> {
                if (target == null) return false;
                Vector v = target.getLocation().toVector().subtract(at.toVector());
                user.setVelocity(v.normalize().multiply(power).add(new Vector(0, 0.4, 0)));
                effect(user, PotionEffectType.SLOW_FALLING, 3, 0);
            }
            case "LEVITATE" -> near(game, user, at, 8).forEach(p -> effect(p, PotionEffectType.LEVITATION, power, 1));
            case "BERSERK" -> {
                effect(user, PotionEffectType.STRENGTH, power, 0);
                effect(user, PotionEffectType.SPEED, power, 1);
            }
            case "FIRE" -> {
                Player v = aimed(game, user, 20);
                if (v == null) return false;
                v.setFireTicks((int) (power * 20));
                at = v.getLocation();
            }
            case "BRIDGE" -> {
                Vector dir = at.getDirection().setY(0).normalize();
                int placed = 0;
                for (int i = 1; i <= power; i++) {
                    Block b = at.clone().add(dir.clone().multiply(i)).add(0, -1, 0).getBlock();
                    if (b.getType().isAir() && game.inside(b.getLocation())) {
                        b.setType(Material.WHITE_WOOL);
                        placed++;
                    }
                }
                if (placed == 0) return false;
            }
            default -> {
                return false;
            }
        }
        feedback(user, at, s);
        return true;
    }

    private static void feedback(Player user, Location at, ConfigurationSection s) {
        try {
            at.getWorld().spawnParticle(Particle.valueOf(s.getString("particle", "CLOUD")),
                    at.clone().add(0, 1, 0), 30, 0.6, 0.6, 0.6, 0.02);
        } catch (IllegalArgumentException ignored) {
            // items.yml'de gecersiz veya veri isteyen partikul: efekt atlanir
        }
        at.getWorld().playSound(at, s.getString("sound", "minecraft:entity.experience_orb.pickup"), 1f, 1f);
    }
}
