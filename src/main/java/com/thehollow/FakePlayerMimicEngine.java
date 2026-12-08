package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Skin-Theft Fake Player Mimic Engine:
 * Steals the real Player Head skin & exact nickname of another player on the server,
 * replays recorded movement frames, places/breaks torches or blocks, and mimics voice/chat.
 */
public class FakePlayerMimicEngine {
    private final TheHollowPlugin plugin;
    private final PlayerRosterTracker roster;
    private final PlayerReplayRecorder replayRecorder;
    private final Set<ArmorStand> activeMimics = ConcurrentHashMap.newKeySet();
    private final Random random = new Random();

    public FakePlayerMimicEngine(TheHollowPlugin plugin, PlayerRosterTracker roster, PlayerReplayRecorder replayRecorder) {
        this.plugin = plugin;
        this.roster = roster;
        this.replayRecorder = replayRecorder;
    }

    public void cleanupAll() {
        for (ArmorStand as : activeMimics) {
            if (as != null && as.isValid()) as.remove();
        }
        activeMimics.clear();
    }

    private ItemStack createStolenPlayerHead(String stolenName) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        if (head.getItemMeta() instanceof SkullMeta sm) {
            Player online = Bukkit.getPlayerExact(stolenName);
            if (online != null) {
                sm.setOwningPlayer(online);
            } else {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(stolenName);
                sm.setOwningPlayer(offline);
            }
            head.setItemMeta(sm);
        }
        return head;
    }

    private ItemStack dyedTunic(Material mat, int r, int g, int b) {
        ItemStack stack = new ItemStack(mat);
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(r, g, b));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public boolean spawnSkinTheftMimic(Player victim, String forcedStolenName, int realDay) {
        if (victim == null || !victim.isOnline()) return false;
        String stolenNick = (forcedStolenName != null && !forcedStolenName.isBlank())
                ? forcedStolenName
                : roster.getOtherPlayerName(victim.getName());

        World w = victim.getWorld();
        List<PlayerReplayRecorder.Frame> frames = replayRecorder.getAnyReplayInWorld(w.getName());

        Location spawnLoc;
        if (!frames.isEmpty() && frames.get(0).toLocation() != null) {
            spawnLoc = frames.get(0).toLocation();
        } else {
            Vector dir = victim.getLocation().getDirection().setY(0).normalize();
            spawnLoc = victim.getLocation().clone().add(dir.multiply(12));
            spawnLoc.setY(w.getHighestBlockYAt(spawnLoc) + 1);
        }

        ArmorStand mimic = (ArmorStand) w.spawnEntity(spawnLoc, EntityType.ARMOR_STAND);
        mimic.setVisible(true);
        mimic.setBasePlate(false);
        mimic.setArms(true);
        mimic.setGravity(false);
        mimic.setInvulnerable(true);
        mimic.customName(TextUtil.legacy("§f" + stolenNick));
        mimic.setCustomNameVisible(true);

        mimic.getEquipment().setHelmet(createStolenPlayerHead(stolenNick));
        mimic.getEquipment().setChestplate(dyedTunic(Material.LEATHER_CHESTPLATE, 32, 96, 112));
        mimic.getEquipment().setLeggings(dyedTunic(Material.LEATHER_LEGGINGS, 42, 42, 78));
        mimic.getEquipment().setBoots(dyedTunic(Material.LEATHER_BOOTS, 48, 48, 52));
        mimic.getEquipment().setItemInMainHand(new ItemStack(random.nextBoolean() ? Material.IRON_PICKAXE : Material.TORCH));

        activeMimics.add(mimic);

        final List<PlayerReplayRecorder.Frame> path = frames;
        final int[] step = {0};

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!mimic.isValid() || !victim.isOnline()) {
                mimic.remove();
                activeMimics.remove(mimic);
                task.cancel();
                return;
            }

            if (step[0] < path.size()) {
                PlayerReplayRecorder.Frame f = path.get(step[0]++);
                Location next = f.toLocation();
                if (next != null && next.getWorld().equals(w)) {
                    mimic.teleport(next);
                    mimic.setRightArmPose(new EulerAngle(-0.4 + Math.sin(step[0]) * 0.5, 0, 0));
                }
            } else if (step[0] < 16) {
                step[0]++;
                // Slowly turn head toward victim
                Location look = mimic.getLocation();
                look.setDirection(victim.getLocation().toVector().subtract(look.toVector()));
                mimic.teleport(look);
            } else {
                // Interact with world (place a redstone torch or break a nearby torch) before vanishing!
                Block feet = mimic.getLocation().getBlock();
                if (feet.getType() == Material.AIR && feet.getRelative(0, -1, 0).getType().isSolid()) {
                    feet.setType(Material.REDSTONE_TORCH);
                }
                w.spawnParticle(Particle.SMOKE, mimic.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
                victim.playSound(mimic.getLocation(), "arquivo:inferno.evil_laugh", SoundCategory.AMBIENT, 0.85f, 0.92f);
                mimic.remove();
                activeMimics.remove(mimic);
                task.cancel();
            }
        }, 5L, 7L);

        // Simulated Voice Chat proximity indicator
        victim.playSound(spawnLoc, "arquivo:anomaly.whisper_voice", SoundCategory.VOICE, 0.95f, 1.0f);
        victim.sendActionBar(TextUtil.plain("§f" + stolenNick + " §7▂▅▇█▅▂ §8\"...ei, vem aqui ver isso...\""));
        return true;
    }
}
