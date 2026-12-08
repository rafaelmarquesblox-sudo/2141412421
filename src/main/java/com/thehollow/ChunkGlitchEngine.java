package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Safe, 100% reversible client-side Chunk Glitch Engine.
 * Uses player.sendBlockChange(...) to momentarily tear out a chunk slice into void
 * or flicker corrupted blocks, then restores the real terrain after a few seconds
 * without ever modifying or corrupting actual world saves.
 */
public class ChunkGlitchEngine {
    private final TheHollowPlugin plugin;
    private final Random random = new Random();

    public ChunkGlitchEngine(TheHollowPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean triggerClientChunkGlitch(Player player, boolean voidMode) {
        if (player == null || !player.isOnline()) return false;
        World w = player.getWorld();
        Location base = player.getLocation().clone().add(
                player.getLocation().getDirection().setY(0).normalize().multiply(12)
        );
        int cx = base.getBlockX();
        int cz = base.getBlockZ();
        int topY = Math.min(w.getHighestBlockYAt(cx, cz), player.getLocation().getBlockY() + 6);
        int minY = Math.max(w.getMinHeight() + 2, topY - 12);

        List<Block> affected = new ArrayList<>();
        BlockData airData = Material.AIR.createBlockData();
        BlockData[] glitchPalette = {
                Material.BEDROCK.createBlockData(),
                Material.BLACK_CONCRETE.createBlockData(),
                Material.DEEPSLATE.createBlockData(),
                Material.CRYING_OBSIDIAN.createBlockData()
        };

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int y = minY; y <= topY; y++) {
                    Block b = w.getBlockAt(cx + dx, y, cz + dz);
                    if (!b.getType().isAir()) {
                        affected.add(b);
                        BlockData fake = voidMode ? airData : glitchPalette[random.nextInt(glitchPalette.length)];
                        player.sendBlockChange(b.getLocation(), fake);
                    }
                }
            }
        }

        if (affected.isEmpty()) return false;

        player.playSound(base, "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.95f, 0.72f);
        player.sendActionBar(TextUtil.plain("§7" + (cx >> 4) + "_" + (cz >> 4) + "] §7...setor dessincronizado..."));

        // Restore real blocks cleanly after 3.5 seconds (70 ticks)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            for (Block b : affected) {
                player.sendBlockChange(b.getLocation(), b.getBlockData());
            }
        }, 70L);

        return true;
    }
}
