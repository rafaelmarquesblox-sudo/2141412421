package com.arquivo;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adaptive Psychological Horror Director v20 (Q-Learning + 4 Sanity Phases + 12 Anomaly Categories
 * + Black-Dyed Cave/Surface Watchers + Sleep Nightmares + Mimic Chat Echoes + Clean Shutdown).
 */
public class HollowBrain {
    // Categories (0..11):
    // 0: 3D Spatial Audio (4 real custom OGGs + eerie vanilla cues)
    // 1: Line-of-Sight Black Watcher (cave-aware + vanishes in smoke + hollow_laugh.ogg)
    // 2: Cave Torch Flicker / Cryptic Player-Named Sign Trace
    // 3: Player-Name Mimic Whisper (ActionBar + close-ear whisper_cant_take_it.ogg)
    // 4: Capped Monumental Pyramid Discovery (Real Day >= 3, max 1/player, 2/world)
    // 5: Silent Fake Disconnect / Coordinate Echo
    // 6: Directional Footsteps From Another Real Player
    // 7: Real World Surveillance Photograph (captures actual base/sector on map)
    // 8: Rupture Ash Eclipse (Phase 2+/3)
    // 9: Rare Intruder Memory Painting on Wall (hangs one of the 9 rare memoria_01..09 paintings)
    // 10: Bed / Shadow Nightmare (silhouette appears close + whisper + brief blindness)
    // 11: Corrupted Player Chat Mimic (private glitched message seemingly from another real player)
    public static final int ACTION_COUNT = 20;

    private final TheHollowPlugin plugin;
    private final RealTimeClock clock;
    private final SanityStageEngine stageEngine;
    private final PlayerRosterTracker roster;
    private final PyramidArchitect pyramidArchitect;
    private final LoreBookEngine bookEngine;
    private final WorldPhotoRenderer photoRenderer;
    private final RelicGalleryEngine relicGallery;
    private ChunkGlitchEngine chunkGlitchEngine;
    private HollowStalkerEngine stalkerEngine;
    private EntityEvolutionEngine entityEvolutionEngine;
    private FakePlayerMimicEngine fakePlayerMimicEngine;
    private WorldCorruptionEngine worldCorruptionEngine;
    private VoiceAndChatMimicEngine voiceAndChatMimicEngine;
    private final Random random = new Random();
    private final Set<ArmorStand> activeWatchers = ConcurrentHashMap.newKeySet();

    public HollowBrain(TheHollowPlugin plugin, RealTimeClock clock, SanityStageEngine stageEngine,
                       PlayerRosterTracker roster, PyramidArchitect pyramidArchitect,
                       LoreBookEngine bookEngine, WorldPhotoRenderer photoRenderer,
                       RelicGalleryEngine relicGallery) {
        this.plugin = plugin;
        this.clock = clock;
        this.stageEngine = stageEngine;
        this.roster = roster;
        this.pyramidArchitect = pyramidArchitect;
        this.bookEngine = bookEngine;
        this.photoRenderer = photoRenderer;
        this.relicGallery = relicGallery;
    }

    public void attachSpecialEngines(ChunkGlitchEngine chunkGlitchEngine, HollowStalkerEngine stalkerEngine,
                                     EntityEvolutionEngine entityEvolutionEngine, FakePlayerMimicEngine fakePlayerMimicEngine,
                                     WorldCorruptionEngine worldCorruptionEngine, VoiceAndChatMimicEngine voiceAndChatMimicEngine) {
        this.chunkGlitchEngine = chunkGlitchEngine;
        this.stalkerEngine = stalkerEngine;
        this.entityEvolutionEngine = entityEvolutionEngine;
        this.fakePlayerMimicEngine = fakePlayerMimicEngine;
        this.worldCorruptionEngine = worldCorruptionEngine;
        this.voiceAndChatMimicEngine = voiceAndChatMimicEngine;
    }

    public void cleanupActiveWatchers() {
        for (ArmorStand stand : activeWatchers) {
            if (stand != null && stand.isValid()) {
                stand.remove();
            }
        }
        activeWatchers.clear();
    }

    public boolean canTriggerForPlayer(Player player, PlayerData data, boolean bypassAntiSpam) {
        if (bypassAntiSpam) return true;
        long now = System.currentTimeMillis();

        // 0. Calm Amulet protection
        if (data.isCalmProtected(now)) return false;

        // 1. Grace period after joining server (default 25 min = 1500s)
        long graceSec = plugin.getConfig().getLong("anti-spam.grace-period-on-join-seconds", 1500);
        if ((now - data.getSessionJoinTimestampMs()) < graceSec * 1000L) return false;

        // 2. Minimum cooldown between ANY two events for this player (default 20 min = 1200s)
        long minCooldownSec = plugin.getConfig().getLong("anti-spam.min-seconds-between-events", 1200);
        if (data.getLastEventTimestampMs() > 0 && (now - data.getLastEventTimestampMs()) < minCooldownSec * 1000L) {
            return false;
        }

        // 3. Hourly event cap per player (default max 2/hour)
        int maxPerHour = plugin.getConfig().getInt("anti-spam.max-events-per-hour", 2);
        if (data.getEventsInLastHour(now) >= maxPerHour) return false;

        // 4. Phase 0 Silence check (first hour of Real Day 1)
        return stageEngine.evaluate(data) != SanityStageEngine.Stage.SILENCIO;
    }

    public void checkAndDeliverUniqueBooks(Player player, PlayerData data) {
        if (!plugin.getConfig().getBoolean("books.enabled", true)) return;
        int maxBooks = plugin.getConfig().getInt("books.max-books-per-player-total", 5);
        if (data.getUnlockedBooksCount() >= maxBooks) return;

        long playedMinutes = data.getPlaytimeSeconds() / 60L;
        int realDay = clock.computeRealDayNumber(data);

        int[] reqDays = {
                1,
                plugin.getConfig().getInt("books.book-2-real-day", 3),
                plugin.getConfig().getInt("books.book-3-real-day", 5),
                plugin.getConfig().getInt("books.book-4-real-day", 8),
                plugin.getConfig().getInt("books.book-5-real-day", 12)
        };
        int[] reqMins = {
                plugin.getConfig().getInt("books.book-1-playtime-minutes", 120),
                plugin.getConfig().getInt("books.book-2-playtime-minutes", 240),
                plugin.getConfig().getInt("books.book-3-playtime-minutes", 420),
                plugin.getConfig().getInt("books.book-4-playtime-minutes", 660),
                plugin.getConfig().getInt("books.book-5-playtime-minutes", 960)
        };

        for (int i = 0; i < 5; i++) {
            int bookNumber = i + 1;
            if (realDay >= reqDays[i] && playedMinutes >= reqMins[i] && !data.hasUnlockedBook(bookNumber)) {
                data.markBookUnlocked(bookNumber);
                data.setLastBookSummary("Registro #00" + bookNumber + " entregue no Dia Real " + realDay);
                data.queueBookForChest(bookNumber);
                break;
            }
        }
    }

    public String getEnvironmentState(Player player, int realDay) {
        Location loc = player.getLocation();
        String zone = loc.getBlockY() < 35 ? "CAVE" : (loc.getWorld().getTime() > 13000 ? "NIGHT" : "DAY");
        return zone + "_RD" + Math.min(15, realDay);
    }

    public int selectAction(PlayerData data, String state, SanityStageEngine.Stage stage,
                            boolean allowPyramid, boolean allowPhoto) {
        List<Integer> candidates = new ArrayList<>();
        int lastCat = data.getLastCategoryUsed();
        boolean preventDup = plugin.getConfig().getBoolean("anti-spam.prevent-consecutive-duplicates", true);

        for (int i = 0; i < ACTION_COUNT; i++) {
            if (i == 4 && !allowPyramid) continue;
            if (i == 7 && !allowPhoto) continue;
            if ((i == 8 || i == 9 || i == 10 || i == 11 || i == 12) && stage.getTier() < 2) continue;
            if ((i == 13 || i == 14 || i == 15) && clock.computeRealDayNumber(data) < 3) continue;
            if (i == 17 && clock.computeRealDayNumber(data) < 2) continue;
            if (preventDup && i == lastCat && ACTION_COUNT > 2) continue;
            candidates.add(i);
        }

        double epsilon = plugin.getConfig().getDouble("hollow-brain-ai.q-learning.exploration-rate", 0.18);
        if (random.nextDouble() < epsilon) {
            return candidates.get(random.nextInt(candidates.size()));
        }

        double[] qValues = data.getQValues(state, ACTION_COUNT);
        int best = candidates.get(0);
        for (int c : candidates) {
            if (qValues[c] > qValues[best]) best = c;
        }
        return best;
    }

    public String triggerAnomaly(Player player, PlayerData data, int forcedAction, boolean bypassAntiSpam) {
        if (!canTriggerForPlayer(player, data, bypassAntiSpam)) {
            return "BLOQUEADO_ANTISPAM";
        }

        int realDay = clock.computeRealDayNumber(data);
        SanityStageEngine.Stage stage = stageEngine.evaluate(data);
        boolean pyramidEligible = canSpawnPyramidForPlayer(player, data, realDay);
        boolean photoEligible = canCaptureWorldPhotoForPlayer(data, realDay);
        String state = getEnvironmentState(player, realDay);

        double alpha = plugin.getConfig().getDouble("hollow-brain-ai.q-learning.learning-rate", 0.15);
        double gamma = plugin.getConfig().getDouble("hollow-brain-ai.q-learning.discount-factor", 0.90);
        data.rewardLastDecision(data.getParanoia() >= 25.0 ? 1.0 : 0.35, state, ACTION_COUNT, alpha, gamma);

        int action = forcedAction >= 0 ? (forcedAction % ACTION_COUNT) : selectAction(data, state, stage, pyramidEligible, photoEligible);

        if (action == 4 && !pyramidEligible && !bypassAntiSpam) action = 0;
        if (action == 7 && !photoEligible && !bypassAntiSpam) action = 3;

        boolean executed = switch (action) {
            case 0 -> play3DSpatialAudio(player, realDay);
            case 1 -> spawnLineOfSightWatcher(player, 22);
            case 2 -> leavePlayerNamedTraceOrTorchFlicker(player, realDay);
            case 3 -> sendPlayerNamedWhisper(player, data);
            case 4 -> trySpawnLimitedPyramid(player, data, realDay);
            case 5 -> triggerSilentFakeDisconnect(player, realDay);
            case 6 -> playDirectionalPlayerFootsteps(player);
            case 7 -> deliverWorldSurveillancePhoto(player, data, realDay);
            case 8 -> triggerRuptureAshEclipse(player, realDay);
            case 9 -> hangRareIntruderMemoryPainting(player, data);
            case 10 -> triggerBedNightmare(player, realDay);
            case 11 -> triggerMimicChatEcho(player, realDay);
            case 12 -> chunkGlitchEngine != null && chunkGlitchEngine.triggerClientChunkGlitch(player, random.nextBoolean());
            case 13 -> stalkerEngine != null && stalkerEngine.spawnReplayStalker(player, realDay, bypassAntiSpam);
            case 14 -> entityEvolutionEngine != null && entityEvolutionEngine.spawnEvolvedEntity(player, entityEvolutionEngine.selectFormForChronology(realDay, player.getLocation().getBlockY() < 32), realDay);
            case 15 -> fakePlayerMimicEngine != null && fakePlayerMimicEngine.spawnSkinTheftMimic(player, null, realDay);
            case 16 -> worldCorruptionEngine != null && worldCorruptionEngine.buildChronologicalAlteration(player, realDay, null);
            case 17 -> voiceAndChatMimicEngine != null && voiceAndChatMimicEngine.triggerVoiceAndChatMimic(player, realDay);
            case 18 -> triggerFakePlayerDeathMessage(player, realDay);
            case 19 -> triggerCursedInventoryAndCrimsonSky(player, realDay);
            default -> false;
        };

        if (!executed) {
            play3DSpatialAudio(player, realDay);
            action = 0;
        }

        long now = System.currentTimeMillis();
        data.recordEventTimestamp(now);
        data.setLastCategoryUsed(action);
        data.recordQDecision(state, action);

        boolean hasLantern = isHoldingDeadLantern(player);
        double gain = (3.0 + (realDay * 0.6) + (clock.isLateNightRealTime() ? 2.0 : 0.0))
                * stage.getIntensityMultiplier() * (hasLantern ? 0.5 : 1.0);
        data.addParanoia(gain);

        int anomalyId = 1 + random.nextInt(100);
        return "Anomalia #" + anomalyId + " (cat=" + action + ", " + stage.name() + ", DiaReal=" + realDay + ")";
    }

    private boolean isHoldingDeadLantern(Player player) {
        ItemStack offHand = player.getInventory().getItemInOffHand();
        return offHand.getType() == Material.SOUL_LANTERN && offHand.hasItemMeta()
                && offHand.getItemMeta().hasCustomModelData()
                && offHand.getItemMeta().getCustomModelData() == CustomItemFactory.CMD_DEAD_LANTERN;
    }

    public boolean canSpawnPyramidForPlayer(Player player, PlayerData data, int realDay) {
        if (!plugin.getConfig().getBoolean("structures.enabled", true)) return false;
        int minDay = plugin.getConfig().getInt("structures.min-real-day-for-pyramid", 3);
        if (realDay < minDay) return false;

        long minMins = plugin.getConfig().getLong("structures.min-playtime-minutes-for-pyramid", 180);
        if ((data.getPlaytimeSeconds() / 60L) < minMins) return false;

        int maxWorld = plugin.getConfig().getInt("structures.max-pyramids-per-world", 2);
        if (pyramidArchitect.getTotalWorldPyramids() >= maxWorld) return false;

        int maxPlayer = plugin.getConfig().getInt("structures.max-pyramids-per-player", 1);
        if (data.getPyramidsSpawnedForPlayer() >= maxPlayer) return false;

        if (random.nextDouble() > plugin.getConfig().getDouble("structures.pyramid-spawn-chance", 0.10)) return false;

        return !isNearSpawnOrBase(player.getLocation(), data);
    }

    private boolean canCaptureWorldPhotoForPlayer(PlayerData data, int realDay) {
        if (!plugin.getConfig().getBoolean("world-photos.enabled", true)) return false;
        int minDay = plugin.getConfig().getInt("world-photos.min-real-day", 2);
        if (realDay < minDay) return false;
        int maxPhotos = plugin.getConfig().getInt("world-photos.max-photos-per-player", 3);
        return data.getPhotosCapturedForPlayer() < maxPhotos && random.nextDouble() < 0.28;
    }

    private boolean isNearSpawnOrBase(Location loc, PlayerData data) {
        World w = loc.getWorld();
        if (w == null) return true;
        double safeSpawn = plugin.getConfig().getDouble("anti-spam.safe-spawn-radius", 100.0);
        if (loc.distanceSquared(w.getSpawnLocation()) < (safeSpawn * safeSpawn)) return true;
        if (data != null && data.hasKnownBase()) {
            double safeBase = plugin.getConfig().getDouble("structures.min-distance-from-player-base", 80.0);
            double distBase = Math.hypot(loc.getX() - data.getBaseX(), loc.getZ() - data.getBaseZ());
            if (distBase < safeBase) return true;
        }
        return false;
    }

    private boolean play3DSpatialAudio(Player player, int realDay) {
        if (!plugin.getConfig().getBoolean("anomalies.3d-spatial-audio", true)) return false;
        Vector back = player.getLocation().getDirection().setY(0).normalize().multiply(-5.0);
        Location soundLoc = player.getLocation().add(back);

        int roll = random.nextInt(9);
        switch (roll) {
            case 0 -> player.playSound(soundLoc, "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.85f, 0.95f + random.nextFloat() * 0.1f);
            case 1 -> player.playSound(soundLoc, "arquivo:anomaly.laugh", SoundCategory.AMBIENT, 0.78f, 0.90f + random.nextFloat() * 0.1f);
            case 2 -> player.playSound(player.getLocation().add(back.multiply(3.0)), "arquivo:anomaly.wail", SoundCategory.AMBIENT, 0.82f, 0.92f);
            case 3 -> player.playSound(player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(-1.8)),
                    "arquivo:anomaly.whisper_voice", SoundCategory.AMBIENT, 0.90f, 1.0f);
            case 4 -> player.playSound(soundLoc, "arquivo:inferno.evil_laugh", SoundCategory.HOSTILE, 0.85f, 0.94f);
            case 5 -> {
                if (realDay >= 3) {
                    player.playSound(player.getLocation(), "arquivo:inferno.death_threat", SoundCategory.VOICE, 0.95f, 1.0f);
                } else {
                    player.playSound(soundLoc, "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.85f, 0.92f);
                }
            }
            default -> {
                Sound[] eerieSounds = realDay >= 3
                        ? new Sound[]{Sound.AMBIENT_CAVE, Sound.ENTITY_WARDEN_HEARTBEAT, Sound.BLOCK_CHEST_CLOSE}
                        : new Sound[]{Sound.AMBIENT_CAVE, Sound.BLOCK_WOODEN_DOOR_OPEN};
                Sound chosen = eerieSounds[random.nextInt(eerieSounds.length)];
                float pitch = clock.isLateNightRealTime() ? 0.52f : 0.60f;
                player.playSound(soundLoc, chosen, 0.65f, pitch + random.nextFloat() * 0.14f);
            }
        }
        return true;
    }

    private ItemStack dyedBlackArmor(Material mat) {
        ItemStack stack = new ItemStack(mat);
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(10, 10, 12));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Location findWatcherSpot(Player player, int preferredDist) {
        World w = player.getWorld();
        Vector dir = player.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 0.01) dir = new Vector(1, 0, 0);
        dir.normalize();

        // Underground cave-aware search
        if (player.getLocation().getBlockY() < 52) {
            for (int d = Math.min(14, preferredDist); d >= 5; d--) {
                Location candidate = player.getLocation().clone().add(dir.clone().multiply(d));
                Block feet = candidate.getBlock();
                Block head = feet.getRelative(BlockFace.UP);
                Block floor = feet.getRelative(BlockFace.DOWN);
                if (floor.getType().isSolid() && feet.isPassable() && head.isPassable()) {
                    return feet.getLocation().add(0.5, 0.0, 0.5);
                }
            }
            return null;
        }

        Location surfaceLoc = player.getLocation().clone().add(dir.multiply(preferredDist));
        int topY = w.getHighestBlockYAt(surfaceLoc);
        surfaceLoc.setY(topY + 1);
        return surfaceLoc;
    }

    private boolean spawnLineOfSightWatcher(Player player, int distance) {
        if (!plugin.getConfig().getBoolean("anomalies.line-of-sight-reactions", true)) return false;
        Location spawnLoc = findWatcherSpot(player, distance);
        if (spawnLoc == null || spawnLoc.getWorld() == null) return false;
        World w = spawnLoc.getWorld();
        spawnLoc.setDirection(player.getLocation().toVector().subtract(spawnLoc.toVector()));

        ArmorStand watcher = (ArmorStand) w.spawnEntity(spawnLoc, EntityType.ARMOR_STAND);
        watcher.setVisible(true);
        watcher.setBasePlate(false);
        watcher.setArms(true);
        watcher.setGravity(false);
        watcher.setInvulnerable(true);
        watcher.setHeadPose(new EulerAngle(0.16, 0.0, 0.22));
        watcher.getEquipment().setHelmet(new ItemStack(Material.WITHER_SKELETON_SKULL));
        watcher.getEquipment().setChestplate(dyedBlackArmor(Material.LEATHER_CHESTPLATE));
        watcher.getEquipment().setLeggings(dyedBlackArmor(Material.LEATHER_LEGGINGS));
        watcher.getEquipment().setBoots(dyedBlackArmor(Material.LEATHER_BOOTS));
        activeWatchers.add(watcher);

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!watcher.isValid() || !player.isOnline()) {
                watcher.remove();
                activeWatchers.remove(watcher);
                task.cancel();
                return;
            }
            Vector toWatcher = watcher.getEyeLocation().toVector().subtract(player.getEyeLocation().toVector()).normalize();
            double dot = player.getEyeLocation().getDirection().normalize().dot(toWatcher);
            if (dot > 0.93) {
                w.spawnParticle(Particle.SMOKE, watcher.getLocation().add(0, 1, 0), 16, 0.25, 0.5, 0.25, 0.02);
                player.playSound(watcher.getLocation(), "arquivo:anomaly.laugh", SoundCategory.AMBIENT, 0.80f, 0.92f);
                watcher.remove();
                activeWatchers.remove(watcher);
                task.cancel();
            }
        }, 5L, 5L);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (watcher.isValid()) watcher.remove();
            activeWatchers.remove(watcher);
        }, 100L);
        return true;
    }

    private boolean leavePlayerNamedTraceOrTorchFlicker(Player player, int realDay) {
        if (isNearSpawnOrBase(player.getLocation(), null)) return false;
        World w = player.getWorld();

        if (realDay >= 3 && !isHoldingDeadLantern(player) && plugin.getConfig().getBoolean("anomalies.allow-torch-flicker", true) && player.getLocation().getBlockY() < 40) {
            Location pLoc = player.getLocation();
            for (int dx = -6; dx <= 6; dx++) {
                for (int dy = -2; dy <= 3; dy++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        Block b = w.getBlockAt(pLoc.getBlockX() + dx, pLoc.getBlockY() + dy, pLoc.getBlockZ() + dz);
                        if (b.getType() == Material.TORCH || b.getType() == Material.WALL_TORCH) {
                            b.breakNaturally();
                            player.playSound(b.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.6f, 0.7f);
                            player.playSound(b.getLocation(), "arquivo:anomaly.whisper_voice", SoundCategory.AMBIENT, 0.75f, 0.96f);
                            return true;
                        }
                    }
                }
            }
        }

        if (!plugin.getConfig().getBoolean("anomalies.allow-world-traces", true)) return false;
        Location base = player.getLocation().clone().add(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
        int y = w.getHighestBlockYAt(base);
        Block ground = w.getBlockAt(base.getBlockX(), y, base.getBlockZ());
        Block above = ground.getRelative(0, 1, 0);
        if (!ground.getType().isSolid() || above.getType() != Material.AIR) return false;

        if (plugin.getConfig().getBoolean("player-names-lore.use-other-players-in-signs", true)
                && random.nextDouble() < plugin.getConfig().getDouble("player-names-lore.sign-spawn-chance", 0.22)) {
            String namedPlayer = roster.getOtherPlayerName(player.getName());
            above.setType(Material.OAK_SIGN);
            if (above.getState() instanceof Sign sign) {
                sign.getSide(Side.FRONT).line(0, Component.text("[SINAL]"));
                sign.getSide(Side.FRONT).line(1, Component.text(namedPlayer));
                sign.getSide(Side.FRONT).line(2, Component.text("passou aqui"));
                sign.getSide(Side.FRONT).line(3, Component.text("DIA REAL " + realDay));
                sign.update();
                return true;
            }
        }

        above.setType(Material.REDSTONE_TORCH);
        return true;
    }

    private boolean sendPlayerNamedWhisper(Player player, PlayerData data) {
        if (!plugin.getConfig().getBoolean("anomalies.subtle-actionbar-whispers", true)) return false;
        String otherPlayer = roster.getOtherPlayerName(player.getName());
        List<String> whispers = List.of(
                "§8...voce ouviu a voz de §7" + otherPlayer + " §8ao longe?...",
                "§8[registro] §7" + player.getName() + " §8e §7" + otherPlayer + " §8foram detectados",
                "§8...algo esta imitando os passos de §7" + otherPlayer + "§8...",
                "§8[sinal_instavel] §7coordenadas de " + player.getName() + " salvas",
                "§8...nao olhe para tras agora, §7" + player.getName() + "§8..."
        );
        player.sendActionBar(TextUtil.plain(whispers.get(random.nextInt(whispers.size()))));

        if (data.getParanoia() >= 20.0) {
            Location earLoc = player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(-1.6));
            player.playSound(earLoc, "arquivo:anomaly.whisper_voice", SoundCategory.AMBIENT, 0.88f, 1.0f);
        }
        return true;
    }

    private boolean triggerSilentFakeDisconnect(Player player, int realDay) {
        String otherPlayer = roster.getOtherPlayerName(player.getName());
        player.sendMessage(TextUtil.plain("§e" + otherPlayer + " saiu do jogo."));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            Location behind = player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(-6.0));
            player.playSound(behind, "arquivo:anomaly.wail", SoundCategory.AMBIENT, 0.72f, 0.92f);
            player.sendActionBar(TextUtil.plain("§7" + realDay + "] §7...entao quem ainda esta minerando perto de voce?..."));
        }, 55L);
        return true;
    }

    private boolean playDirectionalPlayerFootsteps(Player player) {
        String otherPlayer = roster.getOtherPlayerName(player.getName());
        Vector sideDir = new Vector(-player.getLocation().getDirection().getZ(), 0, player.getLocation().getDirection().getX()).normalize();
        if (random.nextBoolean()) sideDir.multiply(-1);

        for (int step = 0; step < 4; step++) {
            final int idx = step;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                Location stepLoc = player.getLocation().add(sideDir.clone().multiply(7.5 - idx * 1.4));
                player.playSound(stepLoc, Sound.BLOCK_STONE_STEP, 0.65f, 0.68f + (idx * 0.03f));
                if (idx == 3) {
                    player.playSound(stepLoc, "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.65f, 1.0f);
                    player.sendActionBar(TextUtil.plain("§8...passos pesados na direcao de §7" + otherPlayer + "§8..."));
                }
            }, step * 11L);
        }
        return true;
    }

    public boolean deliverWorldSurveillancePhoto(Player player, PlayerData data, int realDay) {
        Location captureLoc;
        String label;
        if (data.hasKnownBase() && Bukkit.getWorld(data.getBaseWorldName()) != null) {
            World bw = Bukkit.getWorld(data.getBaseWorldName());
            captureLoc = new Location(bw, data.getBaseX(), data.getBaseY(), data.getBaseZ());
            label = "BASE_" + player.getName().toUpperCase();
        } else {
            Vector back = player.getLocation().getDirection().setY(0).normalize().multiply(-18.0);
            captureLoc = player.getLocation().clone().add(back);
            label = "SETOR_" + captureLoc.getBlockX() + "_" + captureLoc.getBlockZ();
        }

        ItemStack photo = photoRenderer.captureWorldPhotograph(captureLoc, player.getName(), label, realDay);
        if (photo == null) return false;

        data.incrementPhotosCaptured();
        player.getInventory().addItem(photo);
        player.playSound(player.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.85f, 0.98f);
        player.sendActionBar(TextUtil.plain("§7uma fotografia do seu mundo apareceu no seu inventario..."));
        return true;
    }

    private boolean triggerRuptureAshEclipse(Player player, int realDay) {
        World w = player.getWorld();
        Location loc = player.getLocation();
        w.spawnParticle(Particle.ASH, loc.clone().add(0, 1.5, 0), 45, 5.0, 2.0, 5.0, 0.02);
        w.spawnParticle(Particle.SCULK_SOUL, loc.clone().add(loc.getDirection().setY(0).normalize().multiply(-4.0)).add(0, 1.2, 0), 8, 0.6, 0.5, 0.6, 0.02);
        player.playSound(loc, "arquivo:anomaly.wail", SoundCategory.AMBIENT, 0.78f, 0.84f);
        player.sendActionBar(TextUtil.plain("§7" + realDay + "] §8a temperatura caiu ao seu redor..."));
        return true;
    }

    private boolean hangRareIntruderMemoryPainting(Player player, PlayerData data) {
        if (isNearSpawnOrBase(player.getLocation(), null)) return false;
        World w = player.getWorld();
        int relicId = relicGallery.pickRelicIdForPlayer(data);
        String artKey = relicGallery.getPaintingKey(relicId);

        for (BlockFace face : List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST)) {
            for (int dist = 2; dist <= 5; dist++) {
                Block wall = player.getLocation().getBlock().getRelative(face, dist).getRelative(BlockFace.UP);
                Block front = wall.getRelative(face.getOppositeFace());
                if (wall.getType().isSolid() && front.getType() == Material.AIR) {
                    if (pyramidArchitect.trySpawnCustomPainting(w, front.getX(), front.getY(), front.getZ(),
                            face.getOppositeFace(), artKey)) {
                        data.markRelicDiscovered(relicId);
                        player.playSound(front.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.80f, 0.90f);
                        player.sendActionBar(TextUtil.plain("§7um quadro que nao estava ali apareceu na parede..."));
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // Anomaly Category 10: Bed / Shadow Nightmare
    public boolean triggerBedNightmare(Player player, int realDay) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 45, 0, false, false));
        player.playSound(player.getLocation(), "arquivo:anomaly.whisper_voice", SoundCategory.AMBIENT, 0.95f, 0.96f);
        spawnLineOfSightWatcher(player, 7);
        player.sendActionBar(TextUtil.plain("§7" + realDay + "] §8havia alguem parado aos pes da sua cama..."));
        return true;
    }

    // Anomaly Category 11: Corrupted Player Chat Mimic
    private boolean triggerMimicChatEcho(Player player, int realDay) {
        String otherPlayer = roster.getOtherPlayerName(player.getName());
        List<String> lines = List.of(
                "voce tambem ouviu aquela risada perto da base?",
                "nao desce naquela caverna agora, tem alguem olhando",
                "ei " + player.getName() + ", por que voce colocou aquele quadro aqui?"
        );
        String chosen = lines.get(random.nextInt(lines.size()));
        player.sendMessage(TextUtil.plain("§7<" + otherPlayer + "> §f" + chosen));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            player.playSound(player.getLocation(), "arquivo:anomaly.wail", SoundCategory.AMBIENT, 0.72f, 0.90f);
            player.sendActionBar(TextUtil.plain("§7" + realDay + "] §7..." + otherPlayer + " nao enviou essa mensagem..."));
        }, 65L);
        return true;
    }

    // Anomaly Category 18: Fake Player Death Message in Chat
    private boolean triggerFakePlayerDeathMessage(Player player, int realDay) {
        String otherPlayer = roster.getOtherPlayerName(player.getName());
        List<String> deaths = List.of(
                otherPlayer + " foi morto por [?]",
                otherPlayer + " caiu nas profundezas enquanto fugia de algo",
                otherPlayer + " sufocou dentro de uma parede de ardósia"
        );
        player.sendMessage(TextUtil.plain("§f" + deaths.get(random.nextInt(deaths.size()))));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            player.playSound(player.getLocation(), "arquivo:anomaly.wail", SoundCategory.AMBIENT, 0.85f, 0.86f);
            player.sendActionBar(TextUtil.plain("§7" + realDay + "] §8...nenhuma morte foi registrada no servidor..."));
        }, 50L);
        return true;
    }

    // Anomaly Category 19: Cursed Hotbar Swap + Crimson Sky Spores
    private boolean triggerCursedInventoryAndCrimsonSky(Player player, int realDay) {
        int slotA = random.nextInt(9);
        int slotB = (slotA + 1 + random.nextInt(8)) % 9;
        ItemStack itemA = player.getInventory().getItem(slotA);
        ItemStack itemB = player.getInventory().getItem(slotB);
        player.getInventory().setItem(slotA, itemB);
        player.getInventory().setItem(slotB, itemA);

        player.getWorld().spawnParticle(Particle.CRIMSON_SPORE, player.getLocation().add(0, 2.5, 0), 65, 6.0, 3.0, 6.0, 0.03);
        player.playSound(player.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.90f, 0.88f);
        player.sendActionBar(TextUtil.plain("§7" + realDay + "] §8...algo mexeu na sua mochila..."));
        return true;
    }

    public boolean trySpawnLimitedPyramid(Player player, PlayerData data, int realDay) {
        int maxWorld = plugin.getConfig().getInt("structures.max-pyramids-per-world", 2);
        int maxPlayer = plugin.getConfig().getInt("structures.max-pyramids-per-player", 1);
        if (pyramidArchitect.getTotalWorldPyramids() >= maxWorld || data.getPyramidsSpawnedForPlayer() >= maxPlayer) {
            return false;
        }

        Vector dir = player.getLocation().getDirection().setY(0).normalize();
        Location candidate = player.getLocation().clone().add(dir.multiply(75 + random.nextInt(35)));
        if (isNearSpawnOrBase(candidate, data) || pyramidArchitect.isTooCloseToExistingPyramid(candidate)) {
            return false;
        }

        boolean built = pyramidArchitect.buildMonumentPyramid(candidate, player.getName(), realDay, clock.formatBrDate(clock.today()));
        if (built) {
            data.incrementPyramidsSpawned();
            player.playSound(player.getLocation(), "arquivo:anomaly.wail", SoundCategory.AMBIENT, 0.85f, 0.90f);
            player.sendActionBar(TextUtil.plain("§8[sinal_localizado] §7uma estrutura antiga emergiu ao longe..."));
        }
        return built;
    }
}
