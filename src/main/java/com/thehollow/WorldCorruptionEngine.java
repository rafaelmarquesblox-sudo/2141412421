package com.arquivo;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Random;

/**
 * Chronological World Alteration Engine (Caves, Sky Monoliths, Pitfall Traps & Inferno Shrines).
 * Scales strictly by Real Day so small subtle signs appear first (Days 1-2) and full
 * Universal Hell structures emerge only in later days (Days 5-9+).
 */
public class WorldCorruptionEngine {
    private final TheHollowPlugin plugin;
    private final PlayerRosterTracker roster;
    private final CustomItemFactory itemFactory;
    private final PyramidArchitect pyramidArchitect;
    private final CipherAndMorseEngine cipherEngine;
    private final Random random = new Random();

    public WorldCorruptionEngine(TheHollowPlugin plugin, PlayerRosterTracker roster,
                                 CustomItemFactory itemFactory, PyramidArchitect pyramidArchitect,
                                 CipherAndMorseEngine cipherEngine) {
        this.plugin = plugin;
        this.roster = roster;
        this.itemFactory = itemFactory;
        this.pyramidArchitect = pyramidArchitect;
        this.cipherEngine = cipherEngine;
    }

    public boolean buildChronologicalAlteration(Player player, int realDay, String forcedType) {
        if (player == null || !player.isOnline()) return false;
        String type = (forcedType != null && !forcedType.isBlank())
                ? forcedType.toLowerCase()
                : pickTypeForDay(realDay);

        return switch (type) {
            case "tunnel", "tunel" -> buildStrippedCaveTunnel(player, realDay);
            case "outpost", "mina" -> buildUndergroundMinerOutpost(player, realDay);
            case "sky", "ceu" -> buildSuspendedSkyMonolith(player, realDay);
            case "trap", "armadilha" -> buildCavePitfallTrap(player);
            case "inferno", "altar" -> buildInfernalHellShrine(player, realDay);
            default -> buildStrippedCaveTunnel(player, realDay);
        };
    }

    private String pickTypeForDay(int realDay) {
        if (realDay >= 7) {
            return switch (random.nextInt(4)) {
                case 0 -> "inferno";
                case 1 -> "sky";
                case 2 -> "trap";
                default -> "outpost";
            };
        }
        if (realDay >= 5) {
            return random.nextBoolean() ? "sky" : "trap";
        }
        if (realDay >= 3) {
            return random.nextBoolean() ? "outpost" : "trap";
        }
        return "tunnel";
    }

    // 1. Subtle 2x2 stripped cave tunnel (Days 1-2+)
    public boolean buildStrippedCaveTunnel(Player player, int realDay) {
        World w = player.getWorld();
        Vector dir = player.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 0.01) dir = new Vector(1, 0, 0);
        dir.normalize();

        Location start = player.getLocation().clone().add(dir.clone().multiply(10));
        if (start.getBlockY() > 48) start.setY(28);

        int dx = Math.abs(dir.getX()) > Math.abs(dir.getZ()) ? (dir.getX() > 0 ? 1 : -1) : 0;
        int dz = dx == 0 ? (dir.getZ() > 0 ? 1 : -1) : 0;

        for (int step = 0; step < 7; step++) {
            Block b0 = w.getBlockAt(start.getBlockX() + dx * step, start.getBlockY(), start.getBlockZ() + dz * step);
            Block b1 = b0.getRelative(BlockFace.UP);
            if (b0.getType() != Material.BEDROCK) b0.setType(Material.AIR);
            if (b1.getType() != Material.BEDROCK) b1.setType(Material.AIR);
        }
        Block endTorch = w.getBlockAt(start.getBlockX() + dx * 6, start.getBlockY(), start.getBlockZ() + dz * 6);
        endTorch.setType(Material.REDSTONE_TORCH);
        player.playSound(start, Sound.BLOCK_STONE_BREAK, 0.65f, 0.65f);
        return true;
    }

    // 2. Underground Miner Outpost with trapped chest & player-named sign (Days 3-4+)
    public boolean buildUndergroundMinerOutpost(Player player, int realDay) {
        World w = player.getWorld();
        String other = roster.getOtherPlayerName(player.getName());
        Location center = player.getLocation().clone().add(random.nextInt(16) - 8, -4, random.nextInt(16) - 8);
        if (center.getBlockY() > 45) center.setY(24);
        int cx = center.getBlockX(), cy = center.getBlockY(), cz = center.getBlockZ();

        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 3; y++) {
                for (int z = -2; z <= 2; z++) {
                    Block b = w.getBlockAt(cx + x, cy + y, cz + z);
                    if (Math.abs(x) == 2 || Math.abs(z) == 2 || y == 3) {
                        if (b.getType() != Material.BEDROCK) b.setType(Material.COBBLED_DEEPSLATE);
                    } else {
                        b.setType(Material.AIR);
                    }
                }
            }
        }
        w.getBlockAt(cx - 1, cy + 1, cz - 1).setType(Material.REDSTONE_TORCH);
        Block chestBlock = w.getBlockAt(cx, cy + 1, cz - 1);
        chestBlock.setType(Material.CHEST);
        if (chestBlock.getState() instanceof Chest chest) {
            chest.getBlockInventory().setItem(13, itemFactory.createAnalogTape(realDay, other));
            chest.getBlockInventory().setItem(11, new ItemStack(Material.RAW_IRON, 3));
        }
        Block signBlock = w.getBlockAt(cx, cy + 1, cz);
        signBlock.setType(Material.OAK_SIGN);
        if (signBlock.getState() instanceof Sign sign) {
            sign.getSide(Side.FRONT).line(0, Component.text("[MINA_D" + realDay + "]"));
            sign.getSide(Side.FRONT).line(1, Component.text(other + " cavou"));
            sign.getSide(Side.FRONT).line(2, Component.text("fundo demais"));
            sign.getSide(Side.FRONT).line(3, Component.text(cipherEngine.toMorse("FUJA")));
            sign.update();
        }
        player.playSound(center, Sound.AMBIENT_CAVE, 0.8f, 0.6f);
        return true;
    }

    // 3. Suspended Sky Monolith / Inverted Cross high in the air (Days 5-6+)
    public boolean buildSuspendedSkyMonolith(Player player, int realDay) {
        World w = player.getWorld();
        Vector dir = player.getLocation().getDirection().setY(0).normalize();
        Location base = player.getLocation().clone().add(dir.multiply(26));
        int topY = Math.min(w.getMaxHeight() - 12, w.getHighestBlockYAt(base) + 36);
        int cx = base.getBlockX(), cz = base.getBlockZ();

        // Inverted Cross made of Crying Obsidian & Black Concrete floating in the sky
        for (int dy = 0; dy <= 6; dy++) {
            w.getBlockAt(cx, topY + dy, cz).setType(dy % 2 == 0 ? Material.CRYING_OBSIDIAN : Material.BLACK_CONCRETE);
        }
        for (int dx = -2; dx <= 2; dx++) {
            w.getBlockAt(cx + dx, topY + 2, cz).setType(Material.CRYING_OBSIDIAN);
        }
        w.getBlockAt(cx, topY + 7, cz).setType(Material.SOUL_LANTERN);
        player.playSound(player.getLocation(), "arquivo:anomaly.wail", SoundCategory.AMBIENT, 0.85f, 0.82f);
        player.sendActionBar(TextUtil.plain("§7" + realDay + "] §7...algo esta suspenso no ceu acima de voce..."));
        return true;
    }

    // 4. Cave Pitfall Trap (Pressure Plate + False Floor + Cobweb)
    public boolean buildCavePitfallTrap(Player player) {
        World w = player.getWorld();
        Vector dir = player.getLocation().getDirection().setY(0).normalize();
        Location loc = player.getLocation().clone().add(dir.multiply(6));
        int cx = loc.getBlockX(), cy = loc.getBlockY(), cz = loc.getBlockZ();

        Block floor = w.getBlockAt(cx, cy - 1, cz);
        if (!floor.getType().isSolid()) return false;

        for (int dy = 1; dy <= 4; dy++) {
            Block shaft = w.getBlockAt(cx, cy - dy, cz);
            if (shaft.getType() != Material.BEDROCK) shaft.setType(Material.AIR);
        }
        w.getBlockAt(cx, cy - 4, cz).setType(Material.COBWEB);
        w.getBlockAt(cx, cy - 1, cz).setType(Material.GRAVEL);
        w.getBlockAt(cx, cy, cz).setType(Material.STONE_PRESSURE_PLATE);
        player.playSound(loc, Sound.BLOCK_TRIPWIRE_CLICK_ON, 0.7f, 0.6f);
        return true;
    }

    // 5. Infernal Nether-Bleed Shrine (Days 7+ Universal Hell)
    public boolean buildInfernalHellShrine(Player player, int realDay) {
        World w = player.getWorld();
        Vector dir = player.getLocation().getDirection().setY(0).normalize();
        Location center = player.getLocation().clone().add(dir.multiply(18));
        int cx = center.getBlockX();
        int cz = center.getBlockZ();
        int cy = w.getHighestBlockYAt(cx, cz);

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                w.getBlockAt(cx + dx, cy, cz + dz).setType(
                        (Math.abs(dx) == 2 || Math.abs(dz) == 2) ? Material.GILDED_BLACKSTONE : Material.NETHERRACK
                );
                for (int h = 1; h <= 4; h++) {
                    w.getBlockAt(cx + dx, cy + h, cz + dz).setType(Material.AIR);
                }
            }
        }
        // Solid North wall for custom painting
        for (int dx = -1; dx <= 1; dx++) {
            for (int h = 1; h <= 3; h++) {
                w.getBlockAt(cx + dx, cy + h, cz - 2).setType(Material.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        w.getBlockAt(cx - 2, cy + 1, cz + 2).setType(Material.SOUL_SAND);
        w.getBlockAt(cx - 2, cy + 2, cz + 2).setType(Material.SOUL_FIRE);
        w.getBlockAt(cx + 2, cy + 1, cz + 2).setType(Material.SOUL_SAND);
        w.getBlockAt(cx + 2, cy + 2, cz + 2).setType(Material.SOUL_FIRE);

        w.getBlockAt(cx, cy + 1, cz).setType(Material.CRYING_OBSIDIAN);
        w.getBlockAt(cx, cy + 2, cz).setType(Material.SOUL_LANTERN);

        pyramidArchitect.trySpawnCustomPainting(w, cx, cy + 1, cz - 1, BlockFace.SOUTH, "arquivo:piramide_meia_noite");
        player.playSound(center, "arquivo:inferno.death_threat", SoundCategory.HOSTILE, 0.95f, 0.96f);
        player.sendActionBar(TextUtil.plain("§7" + realDay + "] §8Uma fenda do submundo sangrou para a superficie..."));
        return true;
    }
}
