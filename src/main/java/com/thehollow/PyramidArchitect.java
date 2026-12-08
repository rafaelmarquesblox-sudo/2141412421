package com.arquivo;

import net.kyori.adventure.text.Component;
import org.bukkit.Art;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.Dispenser;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Ladder;
import org.bukkit.block.sign.Side;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Painting;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Builds the fixed 13x13 Hollow Monument Pyramid (with solid backing walls behind every
 * painting so paintings never pop off, West key niche, East ladder shaft, pressure-plate
 * dispenser trap, sealed vault door, and full relic loot).
 */
public class PyramidArchitect {
    private final TheHollowPlugin plugin;
    private final CustomItemFactory itemFactory;
    private final LoreBookEngine bookEngine;
    private final PlayerRosterTracker roster;
    private final WorldPhotoRenderer photoRenderer;
    private final RelicGalleryEngine relicGallery;
    private final File file;
    private final List<String> spawnedPyramids = new ArrayList<>();
    private final Set<String> lockedSarcophagusBlocks = new HashSet<>();
    private final Random random = new Random();

    public PyramidArchitect(TheHollowPlugin plugin, CustomItemFactory itemFactory,
                            LoreBookEngine bookEngine, PlayerRosterTracker roster,
                            WorldPhotoRenderer photoRenderer, RelicGalleryEngine relicGallery) {
        this.plugin = plugin;
        this.itemFactory = itemFactory;
        this.bookEngine = bookEngine;
        this.roster = roster;
        this.photoRenderer = photoRenderer;
        this.relicGallery = relicGallery;
        this.file = new File(plugin.getDataFolder(), "world_structures.yml");
        load();
    }

    public synchronized void load() {
        spawnedPyramids.clear();
        lockedSarcophagusBlocks.clear();
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        spawnedPyramids.addAll(cfg.getStringList("pyramids"));
        lockedSarcophagusBlocks.addAll(cfg.getStringList("locked-seals"));
    }

    public synchronized void save() {
        saveSnapshots(new ArrayList<>(spawnedPyramids), new ArrayList<>(lockedSarcophagusBlocks));
    }

    public synchronized List<String> snapshotPyramids() { return new ArrayList<>(spawnedPyramids); }
    public synchronized List<String> snapshotSeals() { return new ArrayList<>(lockedSarcophagusBlocks); }

    public void saveSnapshots(List<String> pyrSnap, List<String> sealSnap) {
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("pyramids", pyrSnap);
        cfg.set("locked-seals", sealSnap);
        try {
            cfg.save(file);
        } catch (IOException ignored) {
        }
    }

    public synchronized int getTotalWorldPyramids() { return spawnedPyramids.size(); }

    public synchronized Location findNearestPyramid(Location origin) {
        if (origin == null || origin.getWorld() == null) return null;
        String wName = origin.getWorld().getName();
        Location nearest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (String entry : spawnedPyramids) {
            String[] parts = entry.split(":");
            if (parts.length != 2 || !parts[0].equals(wName)) continue;
            String[] xyz = parts[1].split(",");
            if (xyz.length != 3) continue;
            try {
                double px = Double.parseDouble(xyz[0]);
                double py = Double.parseDouble(xyz[1]);
                double pz = Double.parseDouble(xyz[2]);
                Location loc = new Location(origin.getWorld(), px, py, pz);
                double dSq = origin.distanceSquared(loc);
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    nearest = loc;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return nearest;
    }

    public synchronized boolean isTooCloseToExistingPyramid(Location loc) {
        double minDist = plugin.getConfig().getDouble("structures.min-distance-between-pyramids", 900.0);
        if (loc.getWorld() == null) return true;
        String wName = loc.getWorld().getName();
        for (String entry : spawnedPyramids) {
            String[] parts = entry.split(":");
            if (parts.length != 2 || !parts[0].equals(wName)) continue;
            String[] xyz = parts[1].split(",");
            if (xyz.length != 3) continue;
            try {
                double px = Double.parseDouble(xyz[0]);
                double pz = Double.parseDouble(xyz[2]);
                if (Math.hypot(loc.getX() - px, loc.getZ() - pz) < minDist) {
                    return true;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return false;
    }

    public synchronized boolean isSealedSarcophagusDoor(Block block) {
        if (block == null || block.getWorld() == null) return false;
        String key = block.getWorld().getName() + ":" + block.getX() + "," + block.getY() + "," + block.getZ();
        return lockedSarcophagusBlocks.contains(key);
    }

    public synchronized boolean unlockSarcophagusDoor(Block block) {
        if (block == null || block.getWorld() == null) return false;
        String key = block.getWorld().getName() + ":" + block.getX() + "," + block.getY() + "," + block.getZ();
        if (!lockedSarcophagusBlocks.remove(key)) return false;
        block.setType(Material.AIR);
        for (BlockFace f : List.of(BlockFace.DOWN, BlockFace.UP)) {
            Block adj = block.getRelative(f);
            String adjKey = adj.getWorld().getName() + ":" + adj.getX() + "," + adj.getY() + "," + adj.getZ();
            if (lockedSarcophagusBlocks.remove(adjKey)) {
                adj.setType(Material.AIR);
            }
        }
        save();
        return true;
    }

    public boolean buildMonumentPyramid(Location center, String discovererName, int realDay, String brDate) {
        World w = center.getWorld();
        if (w == null) return false;
        int cx = center.getBlockX();
        int cz = center.getBlockZ();
        w.getChunkAt(center);

        int baseY = w.getHighestBlockYAt(cx, cz);
        if (baseY < 58 || baseY > 195) return false;

        Material groundMat = w.getBlockAt(cx, baseY, cz).getType();
        if (groundMat == Material.WATER || groundMat == Material.LAVA) return false;

        String otherPlayer = roster.getOtherPlayerName(discovererName);

        // 1. Foundation pad & full interior clearance (13x13, half = 6)
        int half = 6;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                w.getBlockAt(cx + dx, baseY - 1, cz + dz).setType(Material.SMOOTH_SANDSTONE);
                w.getBlockAt(cx + dx, baseY, cz + dz).setType(Material.CUT_SANDSTONE);
                for (int clearY = 1; clearY <= 7; clearY++) {
                    w.getBlockAt(cx + dx, baseY + clearY, cz + dz).setType(Material.AIR);
                }
            }
        }

        // 2. Stepped 13x13 Pyramid Exterior (layers 1 to 6)
        for (int layer = 1; layer <= 6; layer++) {
            int radius = half - (layer - 1);
            int y = baseY + layer;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block b = w.getBlockAt(cx + dx, y, cz + dz);
                    boolean isCorner = Math.abs(dx) == radius && Math.abs(dz) == radius;
                    boolean isEdge = Math.abs(dx) == radius || Math.abs(dz) == radius;
                    if (layer == 6 || isCorner) {
                        b.setType(Material.CHISELED_RED_SANDSTONE);
                    } else if (isEdge) {
                        b.setType((dx + dz) % 2 == 0 ? Material.CUT_SANDSTONE : Material.CHISELED_SANDSTONE);
                    }
                }
            }
        }

        // 3. South Ritual Entrance Arch
        for (int dy = 1; dy <= 3; dy++) {
            w.getBlockAt(cx, baseY + dy, cz + half).setType(Material.AIR);
            w.getBlockAt(cx, baseY + dy, cz + half - 1).setType(Material.AIR);
        }
        w.getBlockAt(cx - 1, baseY + 1, cz + half + 1).setType(Material.REDSTONE_TORCH);
        w.getBlockAt(cx + 1, baseY + 1, cz + half + 1).setType(Material.REDSTONE_TORCH);
        w.getBlockAt(cx - 2, baseY + 3, cz + half - 2).setType(Material.COBWEB);
        w.getBlockAt(cx + 2, baseY + 3, cz + half - 2).setType(Material.COBWEB);

        // 4. Dedicated Solid North Inner Gallery Wall (dz = -4, dy = 1..3) so paintings NEVER pop off!
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = 1; dy <= 3; dy++) {
                w.getBlockAt(cx + dx, baseY + dy, cz - 4).setType(Material.SMOOTH_SANDSTONE);
            }
        }

        // Upper Chamber Altar + Sign with Clue for Sandstone Key
        w.getBlockAt(cx, baseY + 1, cz - 2).setType(Material.CHISELED_RED_SANDSTONE);
        w.getBlockAt(cx, baseY + 2, cz - 2).setType(Material.SOUL_LANTERN);

        Block upperSign = w.getBlockAt(cx, baseY + 1, cz - 1);
        upperSign.setType(Material.OAK_SIGN);
        if (upperSign.getState() instanceof Sign sign) {
            sign.getSide(Side.FRONT).line(0, Component.text("[MONUMENTO_D" + realDay + "]"));
            sign.getSide(Side.FRONT).line(1, Component.text(discovererName + " & " + otherPlayer));
            sign.getSide(Side.FRONT).line(2, Component.text("A chave dorme"));
            sign.getSide(Side.FRONT).line(3, Component.text("na parede oeste"));
            sign.update();
        }

        // Hidden West Niche containing the Sandstone Key
        Block nicheChest = w.getBlockAt(cx - 4, baseY + 1, cz);
        nicheChest.setType(Material.CHEST);
        if (nicheChest.getState() instanceof Chest chest) {
            chest.getBlockInventory().setItem(13, itemFactory.createSandstoneKey(discovererName));
            chest.getBlockInventory().setItem(11, itemFactory.createAnalogTape(realDay, otherPlayer));
        }

        // Hang Custom Haunted World Paintings cleanly on the solid dz = -4 backing wall
        trySpawnCustomPainting(w, cx - 2, baseY + 1, cz - 3, BlockFace.SOUTH, "arquivo:caverna_vazia");
        trySpawnCustomPainting(w, cx + 2, baseY + 1, cz - 3, BlockFace.SOUTH, "arquivo:casa_observada");

        // 5. Subterranean Sealed Sarcophagus Chamber (baseY - 5 to baseY - 1)
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -5; dy <= -1; dy++) {
                    Block b = w.getBlockAt(cx + dx, baseY + dy, cz + dz);
                    boolean isOuterWall = Math.abs(dx) == 4 || Math.abs(dz) == 4 || dy == -5;
                    if (dy == -1) {
                        b.setType(Material.CHISELED_SANDSTONE);
                    } else if (isOuterWall) {
                        b.setType(Material.DEEPSLATE_BRICKS);
                    } else {
                        b.setType(Material.AIR);
                    }
                }
            }
        }

        // Open hatch at (cx + 3, baseY, cz) with Trapdoor & Ladder attached to East wall
        w.getBlockAt(cx + 3, baseY, cz).setType(Material.DARK_OAK_TRAPDOOR);
        for (int dy = -4; dy <= -1; dy++) {
            Block ladderBlock = w.getBlockAt(cx + 3, baseY + dy, cz);
            ladderBlock.setType(Material.LADDER);
            if (ladderBlock.getBlockData() instanceof Ladder ladderData) {
                ladderData.setFacing(BlockFace.WEST);
                ladderBlock.setBlockData(ladderData);
            }
        }

        // Subtle Redstone Pressure-Plate + Dispenser Trap at bottom of shaft
        w.getBlockAt(cx + 2, baseY - 4, cz).setType(Material.POLISHED_BLACKSTONE_PRESSURE_PLATE);
        Block dispBlock = w.getBlockAt(cx + 2, baseY - 3, cz - 3);
        dispBlock.setType(Material.DISPENSER);
        if (dispBlock.getBlockData() instanceof Directional dirData) {
            dirData.setFacing(BlockFace.SOUTH);
            dispBlock.setBlockData(dirData);
        }
        if (dispBlock.getState() instanceof Dispenser dispenser) {
            ItemStack tippedArrow = new ItemStack(Material.TIPPED_ARROW, 4);
            if (tippedArrow.getItemMeta() instanceof PotionMeta pm) {
                pm.setBasePotionType(PotionType.SLOWNESS);
                tippedArrow.setItemMeta(pm);
            }
            dispenser.getInventory().addItem(tippedArrow);
        }

        // Inner Sarcophagus Vault Wall at dx = -1
        for (int dz = -3; dz <= 3; dz++) {
            for (int dy = -4; dy <= -2; dy++) {
                w.getBlockAt(cx - 1, baseY + dy, cz + dz).setType(Material.POLISHED_DEEPSLATE);
            }
        }

        // Sealed Sandstone Lock Door
        Block sealTop = w.getBlockAt(cx - 1, baseY - 3, cz);
        Block sealBottom = w.getBlockAt(cx - 1, baseY - 4, cz);
        sealTop.setType(Material.CHISELED_RED_SANDSTONE);
        sealBottom.setType(Material.CHISELED_RED_SANDSTONE);
        synchronized (this) {
            lockedSarcophagusBlocks.add(w.getName() + ":" + sealTop.getX() + "," + sealTop.getY() + "," + sealTop.getZ());
            lockedSarcophagusBlocks.add(w.getName() + ":" + sealBottom.getX() + "," + sealBottom.getY() + "," + sealBottom.getZ());
        }

        // Subterranean lighting & 50% chance for one of the 9 Rare Memory Paintings inside vault!
        w.getBlockAt(cx - 3, baseY - 4, cz - 3).setType(Material.REDSTONE_TORCH);
        w.getBlockAt(cx - 3, baseY - 4, cz + 3).setType(Material.REDSTONE_TORCH);
        int rareRelicId = 1 + random.nextInt(9);
        String vaultArt = random.nextDouble() < 0.50 ? relicGallery.getPaintingKey(rareRelicId) : "arquivo:registro_estatico";
        trySpawnCustomPainting(w, cx - 3, baseY - 4, cz - 1, BlockFace.EAST, vaultArt);

        // Sarcophagus Chest inside sealed vault
        Block chestBlock = w.getBlockAt(cx - 3, baseY - 4, cz + 1);
        chestBlock.setType(Material.CHEST);
        if (chestBlock.getState() instanceof Chest chest) {
            chest.getBlockInventory().setItem(11, itemFactory.createHollowTotem(discovererName));
            chest.getBlockInventory().setItem(15, itemFactory.createSignalCompass(otherPlayer));
            chest.getBlockInventory().setItem(4, itemFactory.createDeadLantern());
            chest.getBlockInventory().setItem(20, itemFactory.createFieldRecorder(discovererName));
            chest.getBlockInventory().setItem(2, itemFactory.createCalmAmulet(discovererName));
            chest.getBlockInventory().setItem(6, itemFactory.createAnalogCamera(discovererName));
            chest.getBlockInventory().setItem(0, new ItemStack(Material.ECHO_SHARD, 2));

            ItemStack worldPhoto = photoRenderer.captureWorldPhotograph(
                    new Location(w, cx, baseY, cz), discovererName, "SETOR_MONUMENTO", realDay);
            if (worldPhoto != null) {
                chest.getBlockInventory().setItem(22, worldPhoto);
            }

            if (random.nextDouble() < 0.50) {
                ItemStack rarePhoto = photoRenderer.renderRareRelicPhoto(w, rareRelicId, discovererName, realDay);
                if (rarePhoto != null) {
                    chest.getBlockInventory().setItem(24, rarePhoto);
                }
            }
        }

        // Generate the AI Lore Book asynchronously (with 50% illustrated page chance!)
        bookEngine.generatePyramidLoreBookAsync(discovererName, otherPlayer, realDay, brDate, cx, cz, book -> {
            Block b = w.getBlockAt(cx - 3, baseY - 4, cz + 1);
            if (b.getState() instanceof Chest chest) {
                chest.getBlockInventory().setItem(13, book);
            }
        });

        synchronized (this) {
            spawnedPyramids.add(w.getName() + ":" + cx + "," + baseY + "," + cz);
        }
        save();
        return true;
    }

    public boolean trySpawnCustomPainting(World w, int x, int y, int z, BlockFace facing, String artKey) {
        try {
            NamespacedKey key = NamespacedKey.fromString(artKey);
            Art art = key != null ? Registry.ART.get(key) : null;
            if (art == null) art = Art.SKULL_AND_ROSES;
            final Art chosenArt = art;
            Location loc = new Location(w, x, y, z);
            Painting spawned = w.spawn(loc, Painting.class, painting -> {
                painting.setFacingDirection(facing, true);
                painting.setArt(chosenArt, true);
            });
            return spawned.isValid();
        } catch (Exception ignored) {
            return false;
        }
    }

    public synchronized void clearAll() {
        spawnedPyramids.clear();
        lockedSarcophagusBlocks.clear();
        save();
    }
}
