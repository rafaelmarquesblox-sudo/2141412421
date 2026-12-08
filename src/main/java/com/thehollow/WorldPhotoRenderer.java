package com.arquivo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders both:
 * 1) Real 128x128 analog-horror surveillance photographs captured live from blocks in the world (CMD 1407)
 * 2) Rare Collectible Memory Photographs (#01 to #09) from embedded JAR pixel-art images (CMD 1408)
 * Saves rendered images as real PNG files on disk and uses Paper's full-color MapCanvas#setPixelColor API.
 */
public class WorldPhotoRenderer {
    private final TheHollowPlugin plugin;
    private final RealTimeClock clock;
    private final CustomItemFactory itemFactory;
    private final File photoFolder;
    private final Map<Integer, BufferedImage> savedImages = new ConcurrentHashMap<>();
    private final Random random = new Random();

    private static final Map<Character, String[]> FONT_3X5 = Map.ofEntries(
            Map.entry('0', new String[]{"111", "101", "101", "101", "111"}),
            Map.entry('1', new String[]{"010", "110", "010", "010", "111"}),
            Map.entry('2', new String[]{"111", "001", "111", "100", "111"}),
            Map.entry('3', new String[]{"111", "001", "111", "001", "111"}),
            Map.entry('4', new String[]{"101", "101", "111", "001", "001"}),
            Map.entry('5', new String[]{"111", "100", "111", "001", "111"}),
            Map.entry('6', new String[]{"111", "100", "111", "101", "111"}),
            Map.entry('7', new String[]{"111", "001", "001", "010", "010"}),
            Map.entry('8', new String[]{"111", "101", "111", "101", "111"}),
            Map.entry('9', new String[]{"111", "101", "111", "001", "111"}),
            Map.entry('-', new String[]{"000", "000", "111", "000", "000"}),
            Map.entry(':', new String[]{"000", "010", "000", "010", "000"}),
            Map.entry('/', new String[]{"001", "001", "010", "100", "100"}),
            Map.entry('#', new String[]{"101", "111", "101", "111", "101"}),
            Map.entry('A', new String[]{"010", "101", "111", "101", "101"}),
            Map.entry('C', new String[]{"111", "100", "100", "100", "111"}),
            Map.entry('D', new String[]{"110", "101", "101", "101", "110"}),
            Map.entry('E', new String[]{"111", "100", "110", "100", "111"}),
            Map.entry('I', new String[]{"111", "010", "010", "010", "111"}),
            Map.entry('M', new String[]{"101", "111", "111", "101", "101"}),
            Map.entry('O', new String[]{"111", "101", "101", "101", "111"}),
            Map.entry('Q', new String[]{"111", "101", "101", "111", "001"}),
            Map.entry('R', new String[]{"110", "101", "110", "101", "101"}),
            Map.entry('U', new String[]{"101", "101", "101", "101", "111"}),
            Map.entry('V', new String[]{"101", "101", "101", "101", "010"}),
            Map.entry('X', new String[]{"101", "101", "010", "101", "101"}),
            Map.entry('Z', new String[]{"111", "001", "010", "100", "111"}),
            Map.entry(' ', new String[]{"000", "000", "000", "000", "000"})
    );

    public WorldPhotoRenderer(TheHollowPlugin plugin, RealTimeClock clock, CustomItemFactory itemFactory) {
        this.plugin = plugin;
        this.clock = clock;
        this.itemFactory = itemFactory;
        this.photoFolder = new File(plugin.getDataFolder(), "photos");
        if (!photoFolder.exists()) photoFolder.mkdirs();
        loadSavedImages();
    }

    private void loadSavedImages() {
        File[] files = photoFolder.listFiles((dir, name) -> name.startsWith("map_") && name.endsWith(".png"));
        if (files == null) return;
        for (File f : files) {
            try {
                String numStr = f.getName().substring(4, f.getName().length() - 4);
                int id = Integer.parseInt(numStr);
                BufferedImage img = ImageIO.read(f);
                if (img != null && img.getWidth() == 128 && img.getHeight() == 128) {
                    savedImages.put(id, img);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public void attachSavedRendererIfPresent(MapView view) {
        if (view == null) return;
        BufferedImage img = savedImages.get(view.getId());
        if (img != null) {
            applyImageToView(view, img);
        }
    }

    private void applyImageToView(MapView view, BufferedImage img) {
        for (MapRenderer existing : List.copyOf(view.getRenderers())) {
            view.removeRenderer(existing);
        }
        view.setTrackingPosition(false);
        view.setLocked(true);
        view.addRenderer(new MapRenderer(false) {
            private boolean drawn = false;

            @Override
            public void render(MapView map, MapCanvas canvas, Player player) {
                if (drawn) return;
                for (int y = 0; y < 128; y++) {
                    for (int x = 0; x < 128; x++) {
                        canvas.setPixelColor(x, y, new Color(img.getRGB(x, y)));
                    }
                }
                drawn = true;
            }
        });
    }

    private void persistImageAsync(int mapId, BufferedImage img) {
        savedImages.put(mapId, img);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                ImageIO.write(img, "PNG", new File(photoFolder, "map_" + mapId + ".png"));
            } catch (IOException ignored) {
            }
        });
    }

    public ItemStack renderRareRelicPhoto(World world, int relicId, String finderName, int realDay) {
        if (world == null) return null;
        int clampedId = Math.max(1, Math.min(9, relicId));
        String resPath = String.format("relics/memoria_%02d.png", clampedId);
        BufferedImage canvasImg = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);

        try (InputStream is = plugin.getResource(resPath)) {
            if (is != null) {
                BufferedImage src = ImageIO.read(is);
                if (src != null) {
                    for (int y = 0; y < 128; y++) {
                        int sy = Math.min(src.getHeight() - 1, (y * src.getHeight()) / 128);
                        for (int x = 0; x < 128; x++) {
                            int sx = Math.min(src.getWidth() - 1, (x * src.getWidth()) / 128);
                            canvasImg.setRGB(x, y, src.getRGB(sx, sy));
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        fillRect(canvasImg, 0, 0, 128, 10, new Color(14, 12, 14).getRGB());
        fillRect(canvasImg, 0, 115, 128, 13, new Color(14, 12, 14).getRGB());
        fillRect(canvasImg, 4, 3, 4, 4, new Color(198, 32, 32).getRGB());
        drawPixelText(canvasImg, String.format("ARQUIVO #0%d D%d", clampedId, realDay), 11, 3, new Color(225, 200, 125).getRGB());
        drawPixelText(canvasImg, clock.formatBrNow(), 4, 119, new Color(190, 195, 190).getRGB());

        MapView view = Bukkit.createMap(world);
        applyImageToView(view, canvasImg);
        persistImageAsync(view.getId(), canvasImg);

        ItemStack photo = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) photo.getItemMeta();
        if (meta != null) {
            meta.setMapView(view);
            meta.setCustomModelData(CustomItemFactory.CMD_RELIC_PHOTO);
            meta.displayName(Component.text(String.format("Fotografia Perdida #0%d", clampedId), NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Reliquia Rara (" + clampedId + "/9) encontrada por " + finderName, NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("Shift + Clique Direito em uma parede para fixar como Quadro 2x2.", NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("Data: " + clock.formatBrNow() + " | Dia Real " + realDay, NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            meta.getPersistentDataContainer().set(itemFactory.getItemTypeKey(), PersistentDataType.STRING, "relic_photo");
            meta.getPersistentDataContainer().set(itemFactory.getRelicIdKey(), PersistentDataType.INTEGER, clampedId);
            photo.setItemMeta(meta);
        }
        return photo;
    }

    public ItemStack captureWorldPhotograph(Location targetLoc, String subjectPlayerName, String locationLabel, int realDay) {
        if (targetLoc == null || targetLoc.getWorld() == null) return null;
        World world = targetLoc.getWorld();
        int cx = targetLoc.getBlockX();
        int cz = targetLoc.getBlockZ();
        world.getChunkAt(targetLoc);

        BufferedImage canvasImg = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
        int baseHeight = world.getHighestBlockYAt(cx, cz);

        for (int bz = -32; bz < 32; bz++) {
            for (int bx = -32; bx < 32; bx++) {
                int wx = cx + bx;
                int wz = cz + bz;
                int topY = world.getHighestBlockYAt(wx, wz);
                Block surface = world.getBlockAt(wx, topY, wz);
                Material mat = surface.getType();
                if (mat == Material.AIR && topY > world.getMinHeight()) {
                    surface = world.getBlockAt(wx, topY - 1, wz);
                    mat = surface.getType();
                }

                int[] rgb = getBlockBaseRgb(mat);
                int heightDiff = Math.max(-14, Math.min(14, topY - baseHeight));
                double shade = 0.62 + (heightDiff * 0.022);

                int pxBase = (bx + 32) * 2;
                int pyBase = (bz + 32) * 2;

                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int px = pxBase + dx;
                        int py = pyBase + dy;

                        double nx = (px - 64.0) / 64.0;
                        double ny = (py - 64.0) / 64.0;
                        double distSq = nx * nx + ny * ny;
                        double vignette = Math.max(0.22, 1.0 - 0.58 * distSq);
                        double scanline = (py % 2 == 0) ? 0.88 : 1.0;
                        int grain = random.nextInt(25) - 12;

                        int r = clamp((int) (rgb[0] * shade * vignette * scanline) + grain);
                        int g = clamp((int) (rgb[1] * shade * vignette * scanline) + grain);
                        int b = clamp((int) (rgb[2] * shade * vignette * scanline) + grain);

                        int lum = (r + g + b) / 3;
                        r = clamp((int) (r * 0.55 + lum * 0.42));
                        g = clamp((int) (g * 0.60 + lum * 0.44));
                        b = clamp((int) (b * 0.55 + lum * 0.40));

                        canvasImg.setRGB(px, py, (r << 16) | (g << 8) | b);
                    }
                }
            }
        }

        int silX = 26 + random.nextInt(72);
        int silY = 26 + random.nextInt(58);
        drawSilhouette(canvasImg, silX, silY);

        fillRect(canvasImg, 0, 0, 128, 11, new Color(10, 10, 10).getRGB());
        fillRect(canvasImg, 0, 115, 128, 13, new Color(10, 10, 10).getRGB());
        fillRect(canvasImg, 4, 3, 4, 4, new Color(195, 28, 28).getRGB());

        int lightText = new Color(210, 215, 205).getRGB();
        drawPixelText(canvasImg, "REC D" + realDay + " " + clock.formatBrNow(), 11, 3, lightText);
        drawPixelText(canvasImg, "X:" + cx + " Z:" + cz, 4, 119, lightText);

        MapView view = Bukkit.createMap(world);
        applyImageToView(view, canvasImg);
        persistImageAsync(view.getId(), canvasImg);

        ItemStack photo = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) photo.getItemMeta();
        if (meta != null) {
            meta.setMapView(view);
            meta.setCustomModelData(CustomItemFactory.CMD_WORLD_PHOTO);
            meta.displayName(Component.text("Fotografia Granulada [" + locationLabel + "]", NamedTextColor.DARK_RED)
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Local capturado: " + world.getName() + " (" + cx + ", " + cz + ")", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("Sujeito monitorado: " + subjectPlayerName, NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("Data: " + clock.formatBrNow() + " | Dia Real " + realDay, NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            meta.getPersistentDataContainer().set(itemFactory.getItemTypeKey(), PersistentDataType.STRING, "world_photo");
            photo.setItemMeta(meta);
        }
        return photo;
    }

    private void drawSilhouette(BufferedImage img, int x, int y) {
        int shadow = new Color(8, 8, 10).getRGB();
        int eye = new Color(225, 225, 230).getRGB();
        for (int dy = 0; dy < 9; dy++) {
            for (int dx = -1; dx <= 2; dx++) {
                int px = x + dx;
                int py = y + dy;
                if (px >= 2 && px < 126 && py >= 12 && py < 114) {
                    img.setRGB(px, py, shadow);
                }
            }
        }
        if (x >= 2 && x + 1 < 126 && y + 2 >= 12 && y + 2 < 114) {
            img.setRGB(x, y + 2, eye);
            img.setRGB(x + 1, y + 2, eye);
        }
    }

    private void fillRect(BufferedImage img, int x0, int y0, int w, int h, int rgb) {
        for (int y = y0; y < Math.min(128, y0 + h); y++) {
            for (int x = x0; x < Math.min(128, x0 + w); x++) {
                img.setRGB(x, y, rgb);
            }
        }
    }

    private void drawPixelText(BufferedImage img, String text, int startX, int startY, int rgb) {
        int cursorX = startX;
        for (char c : text.toUpperCase().toCharArray()) {
            String[] glyph = FONT_3X5.getOrDefault(c, FONT_3X5.get(' '));
            for (int gy = 0; gy < 5; gy++) {
                for (int gx = 0; gx < 3; gx++) {
                    if (glyph[gy].charAt(gx) == '1') {
                        int px = cursorX + gx;
                        int py = startY + gy;
                        if (px >= 0 && px < 128 && py >= 0 && py < 128) {
                            img.setRGB(px, py, rgb);
                        }
                    }
                }
            }
            cursorX += 4;
            if (cursorX > 122) break;
        }
    }

    private int[] getBlockBaseRgb(Material mat) {
        String name = mat.name();
        if (name.contains("WATER")) return new int[]{38, 68, 128};
        if (name.contains("LAVA") || name.contains("FIRE")) return new int[]{215, 88, 28};
        if (name.contains("TORCH") || name.contains("LANTERN") || name.contains("GLOW")) return new int[]{235, 200, 110};
        if (name.contains("SAND")) return new int[]{192, 174, 124};
        if (name.contains("LEAVES") || name.contains("GRASS") || name.contains("MOSS")) return new int[]{58, 96, 48};
        if (name.contains("PLANKS") || name.contains("LOG") || name.contains("WOOD")) return new int[]{126, 94, 58};
        if (name.contains("SNOW") || name.contains("ICE")) return new int[]{208, 216, 224};
        if (name.contains("DEEPSLATE") || name.contains("OBSIDIAN") || name.contains("BLACKSTONE")) return new int[]{42, 44, 50};
        if (name.contains("STONE") || name.contains("COBBLESTONE") || name.contains("ANDESITE")) return new int[]{106, 108, 112};
        return new int[]{82, 92, 76};
    }

    private int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
