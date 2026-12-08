package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stealthy Stalker Engine (v24 STEALTH):
 * Moves naturally behind/around corners using recorded player movement frames,
 * stays unlabelled and low-profile so players never spot a "plugin mob" immediately,
 * slips out of sight when stared at closely, and leaves subtle environmental cues.
 */
public class HollowStalkerEngine {
    private final TheHollowPlugin plugin;
    private final PlayerReplayRecorder replayRecorder;
    private final ChunkGlitchEngine chunkGlitchEngine;
    private final CipherAndMorseEngine cipherEngine;
    private final NamespacedKey stalkerTagKey;
    private final Set<ArmorStand> activeStalkers = ConcurrentHashMap.newKeySet();
    private final Random random = new Random();

    public HollowStalkerEngine(TheHollowPlugin plugin, PlayerReplayRecorder replayRecorder,
                               ChunkGlitchEngine chunkGlitchEngine, CipherAndMorseEngine cipherEngine) {
        this.plugin = plugin;
        this.replayRecorder = replayRecorder;
        this.chunkGlitchEngine = chunkGlitchEngine;
        this.cipherEngine = cipherEngine;
        this.stalkerTagKey = new NamespacedKey(plugin, "hollow_stalker_entity");
    }

    public boolean isStalkerEntity(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(stalkerTagKey, PersistentDataType.BYTE);
    }

    public void cleanupAll() {
        for (ArmorStand stand : activeStalkers) {
            if (stand != null && stand.isValid()) stand.remove();
        }
        activeStalkers.clear();
    }

    private ItemStack createStalkerMask() {
        ItemStack mask = new ItemStack(Material.CARVED_PUMPKIN);
        ItemMeta meta = mask.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(CustomItemFactory.CMD_STALKER_MASK);
            mask.setItemMeta(meta);
        }
        return mask;
    }

    private ItemStack dyedVoidArmor(Material mat) {
        ItemStack stack = new ItemStack(mat);
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(16, 16, 20));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Location findStealthySpot(Player target, int dist) {
        World w = target.getWorld();
        Vector forward = target.getLocation().getDirection().setY(0);
        if (forward.lengthSquared() < 0.01) forward = new Vector(1, 0, 0);
        forward.normalize();

        // Prefer behind or slightly to the side so it doesn't pop right in front of the player's nose
        double angle = Math.toRadians(135 + (random.nextDouble() * 90.0 - 45.0));
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double rx = forward.getX() * cos - forward.getZ() * sin;
        double rz = forward.getX() * sin + forward.getZ() * cos;

        Location spot = target.getLocation().clone().add(rx * dist, 0, rz * dist);
        if (target.getLocation().getBlockY() >= 52) {
            spot.setY(w.getHighestBlockYAt(spot) + 1);
        } else {
            Block feet = spot.getBlock();
            if (!feet.isPassable()) {
                spot.setY(target.getLocation().getY());
            }
        }
        return spot;
    }

    public boolean spawnReplayStalker(Player target, int realDay, boolean forceDayBypass) {
        if (!forceDayBypass && realDay < 3) return false;
        World w = target.getWorld();

        List<PlayerReplayRecorder.Frame> frames = replayRecorder.getReplayFor(target.getUniqueId());
        if (frames.size() < 4) {
            frames = replayRecorder.getAnyReplayInWorld(w.getName());
        }

        Location spawnLoc = findStealthySpot(target, 15 + random.nextInt(6));
        if (spawnLoc == null) return false;

        ArmorStand stalker = (ArmorStand) w.spawnEntity(spawnLoc, EntityType.ARMOR_STAND);
        stalker.setVisible(true);
        stalker.setBasePlate(false);
        stalker.setArms(true);
        stalker.setGravity(false);
        stalker.setInvulnerable(false);
        stalker.setCustomNameVisible(false);
        stalker.setHeadPose(new EulerAngle(0.05, 0.0, 0.08));
        stalker.getEquipment().setHelmet(createStalkerMask());
        stalker.getEquipment().setChestplate(dyedVoidArmor(Material.LEATHER_CHESTPLATE));
        stalker.getEquipment().setLeggings(dyedVoidArmor(Material.LEATHER_LEGGINGS));
        stalker.getEquipment().setBoots(dyedVoidArmor(Material.LEATHER_BOOTS));
        stalker.getPersistentDataContainer().set(stalkerTagKey, PersistentDataType.BYTE, (byte) 1);
        activeStalkers.add(stalker);

        final List<PlayerReplayRecorder.Frame> replayPath = frames;
        final int[] index = {0};
        final int[] ticksAlive = {0};

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            ticksAlive[0] += 6;
            if (!stalker.isValid() || !target.isOnline() || ticksAlive[0] > 320) {
                if (stalker.isValid()) {
                    w.spawnParticle(Particle.SMOKE, stalker.getLocation().add(0, 1, 0), 12, 0.25, 0.5, 0.25, 0.015);
                    stalker.remove();
                }
                activeStalkers.remove(stalker);
                task.cancel();
                return;
            }

            // If the player looks directly at the stalker up close, slip away quietly like a real stalker
            Vector toStalker = stalker.getEyeLocation().toVector().subtract(target.getEyeLocation().toVector());
            double distSq = toStalker.lengthSquared();
            if (distSq > 0.01) {
                double dot = target.getEyeLocation().getDirection().normalize().dot(toStalker.normalize());
                if (dot > 0.96 && distSq < 144.0) {
                    w.spawnParticle(Particle.SMOKE, stalker.getLocation().add(0, 1, 0), 14, 0.25, 0.5, 0.25, 0.015);
                    target.playSound(stalker.getLocation(), Sound.BLOCK_STONE_STEP, 0.45f, 0.65f);
                    stalker.remove();
                    activeStalkers.remove(stalker);
                    task.cancel();
                    return;
                }
            }

            Location current = stalker.getLocation();
            if (index[0] < replayPath.size()) {
                PlayerReplayRecorder.Frame f = replayPath.get(index[0]++);
                double relX = f.x() - replayPath.get(0).x();
                double relZ = f.z() - replayPath.get(0).z();
                Location stepLoc = current.clone().add(relX * 0.25, 0.0, relZ * 0.25);
                if (target.getLocation().getBlockY() >= 52) {
                    stepLoc.setY(w.getHighestBlockYAt(stepLoc) + 1);
                }
                stepLoc.setDirection(target.getLocation().toVector().subtract(stepLoc.toVector()));
                stalker.teleport(stepLoc);
                double swing = Math.sin(index[0] * 0.6) * 0.35;
                stalker.setLeftLegPose(new EulerAngle(swing, 0, 0));
                stalker.setRightLegPose(new EulerAngle(-swing, 0, 0));
                stalker.setLeftArmPose(new EulerAngle(-swing * 0.7, 0, 0));
                stalker.setRightArmPose(new EulerAngle(swing * 0.7, 0, 0));
            } else {
                // Step smoothly closer when player isn't looking directly
                Vector toward = target.getLocation().toVector().subtract(current.toVector()).setY(0);
                if (toward.length() > 5.5) {
                    toward.normalize().multiply(0.75);
                    Location next = current.clone().add(toward);
                    if (target.getLocation().getBlockY() >= 52) {
                        next.setY(w.getHighestBlockYAt(next) + 1);
                    }
                    next.setDirection(target.getLocation().toVector().subtract(next.toVector()));
                    stalker.teleport(next);
                }
            }

            // Occasional subtle footstep sound
            if (ticksAlive[0] % 36 == 0) {
                target.playSound(stalker.getLocation(), Sound.BLOCK_GRASS_STEP, 0.35f, 0.62f);
            }
        }, 6L, 6L);

        target.playSound(spawnLoc, Sound.AMBIENT_CAVE, 0.55f, 0.65f);
        return true;
    }

    public void banishStalkerTemporarily(Player player, Entity stalker, int realDay) {
        Location loc = stalker.getLocation();
        World w = loc.getWorld();
        if (w != null) {
            w.spawnParticle(Particle.SMOKE, loc.add(0, 1, 0), 28, 0.6, 0.8, 0.6, 0.03);
        }
        stalker.remove();
        if (stalker instanceof ArmorStand as) activeStalkers.remove(as);

        chunkGlitchEngine.triggerClientChunkGlitch(player, true);
        player.playSound(player.getLocation(), "arquivo:anomaly.laugh", SoundCategory.AMBIENT, 0.85f, 0.85f);
        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, false, false));

        String morse = cipherEngine.randomMorseTransmission();
        player.sendMessage(morse);
        Block b = player.getLocation().getBlock().getRelative(BlockFace.NORTH, 2);
        if (b.getType() == Material.AIR && b.getRelative(BlockFace.DOWN).getType().isSolid()) {
            b.setType(Material.REDSTONE_TORCH);
        }
    }

    public boolean tryBanishNearestStalker(Player player, int realDay) {
        for (ArmorStand stand : activeStalkers) {
            if (stand.isValid() && stand.getWorld().equals(player.getWorld())
                    && stand.getLocation().distanceSquared(player.getLocation()) <= 400.0) {
                banishStalkerTemporarily(player, stand, realDay);
                return true;
            }
        }
        return false;
    }
}
