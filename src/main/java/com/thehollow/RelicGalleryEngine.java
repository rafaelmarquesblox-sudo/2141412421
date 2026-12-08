package com.arquivo;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages the 9 Rare Secret Images (#01..#09) AND the interactive 27-slot Relic Album GUI.
 */
public class RelicGalleryEngine {
    public static final Key RELIC_FONT_KEY = Key.key("arquivo", "relics");

    private final TheHollowPlugin plugin;
    private final RealTimeClock clock;
    private final PlayerRosterTracker roster;
    private final CustomItemFactory itemFactory;
    private final WorldPhotoRenderer photoRenderer;
    private final Random random = new Random();

    private final Set<String> rolledBlockKeys = ConcurrentHashMap.newKeySet();
    private final Set<Inventory> openAlbumGuis = ConcurrentHashMap.newKeySet();

    public RelicGalleryEngine(TheHollowPlugin plugin, RealTimeClock clock, PlayerRosterTracker roster,
                              CustomItemFactory itemFactory, WorldPhotoRenderer photoRenderer) {
        this.plugin = plugin;
        this.clock = clock;
        this.roster = roster;
        this.itemFactory = itemFactory;
        this.photoRenderer = photoRenderer;
    }

    public boolean isAlbumGui(Inventory inv) {
        return inv != null && openAlbumGuis.contains(inv);
    }

    public void untrackAlbumGui(Inventory inv) {
        if (inv != null) openAlbumGuis.remove(inv);
    }

    public void openRelicAlbumGui(Player player, PlayerData data, SanityStageEngine.Stage stage, int realDay) {
        Inventory gui = Bukkit.createInventory(null, 27,
                TextUtil.legacy("§4§lARQUIVO OCULTO §8// §6" + data.getDiscoveredRelicsCount() + "/9"));

        // Dark background glass
        ItemStack filler = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta fm = filler.getItemMeta();
        if (fm != null) {
            fm.displayName(Component.text(" "));
            filler.setItemMeta(fm);
        }
        for (int i = 0; i < 27; i++) {
            gui.setItem(i, filler);
        }

        // Top summary icons
        gui.setItem(4, makeInfoItem(Material.CLOCK,
                "§4Dia Real " + realDay + " §8| " + stage.getColorCode() + stage.getLabel(),
                List.of(
                        "§7Tempo jogado: §f" + RealTimeClock.formatPlaytime(data.getPlaytimeSeconds()),
                        "§7Paranoia atual: §c" + String.format("%.1f", data.getParanoia()) + "%",
                        "§7Livros IA: §e" + data.getUnlockedBooksCount() + "/5"
                )));

        // Slots 9..17 = The 9 Rare Collectible Images (#01 to #09)
        for (int i = 1; i <= 9; i++) {
            int slot = 8 + i;
            if (data.hasDiscoveredRelic(i)) {
                ItemStack found = new ItemStack(Material.FILLED_MAP);
                ItemMeta meta = found.getItemMeta();
                if (meta != null) {
                    meta.displayName(TextUtil.legacy("§6Arquivo Perdido #0" + i + " §a[DESBLOQUEADO]").decoration(TextDecoration.ITALIC, false));
                    meta.setCustomModelData(CustomItemFactory.CMD_RELIC_PHOTO);
                    meta.lore(List.of(
                            TextUtil.legacy("§7Imagem rara #" + i + " catalogada no seu arquivo.").decoration(TextDecoration.ITALIC, false),
                            TextUtil.legacy("§8Clique para visualizar o status da reliquia.").decoration(TextDecoration.ITALIC, false)
                    ));
                    found.setItemMeta(meta);
                }
                gui.setItem(slot, found);
            } else {
                ItemStack locked = new ItemStack(Material.GRAY_DYE);
                ItemMeta meta = locked.getItemMeta();
                if (meta != null) {
                    meta.displayName(TextUtil.legacy("§8[???] Arquivo Bloqueado #0" + i).decoration(TextDecoration.ITALIC, false));
                    meta.lore(List.of(
                            TextUtil.legacy("§7Encontrado raramente em estantes, baus,").decoration(TextDecoration.ITALIC, false),
                            TextUtil.legacy("§7livros de marco ou sarcofagos de Piramides.").decoration(TextDecoration.ITALIC, false)
                    ));
                    locked.setItemMeta(meta);
                }
                gui.setItem(slot, locked);
            }
        }

        gui.setItem(22, makeInfoItem(Material.BOOK,
                "§eDica de Exploracao",
                List.of(
                        "§7Quebrar estantes ou abrir baus naturais",
                        "§7tem chance §61 em 190 §7de revelar um fragmento.",
                        "§7Livros de marco tem §650% §7de pagina ilustrada."
                )));

        openAlbumGuis.add(gui);
        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 0.85f);
    }

    private ItemStack makeInfoItem(Material mat, String title, List<String> loreLines) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.legacy(title).decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            for (String l : loreLines) {
                lore.add(TextUtil.legacy(l).decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public int pickRelicIdForPlayer(PlayerData data) {
        List<Integer> undiscovered = new ArrayList<>();
        for (int i = 1; i <= 9; i++) {
            if (!data.hasDiscoveredRelic(i)) undiscovered.add(i);
        }
        if (!undiscovered.isEmpty()) {
            return undiscovered.get(random.nextInt(undiscovered.size()));
        }
        return 1 + random.nextInt(9);
    }

    public boolean shouldAttachImageToMilestoneBook() {
        if (!plugin.getConfig().getBoolean("rare-relics.enabled", true)) return false;
        double chance = plugin.getConfig().getDouble("rare-relics.milestone-book-image-chance", 0.50);
        return random.nextDouble() < chance;
    }

    public Component buildInlineImageBookPage(int relicId, String discoverer, String otherPlayer, int realDay) {
        int clamped = Math.max(1, Math.min(9, relicId));
        char glyphChar = (char) (0xE100 + clamped);

        return Component.text("ARQUIVO PERDIDO #0" + clamped + "\n", NamedTextColor.DARK_RED)
                .append(Component.text("Dia Real " + realDay + " | " + clock.formatBrNow() + "\n\n", NamedTextColor.DARK_GRAY))
                .append(Component.text("   "))
                .append(Component.text(String.valueOf(glyphChar)).font(RELIC_FONT_KEY))
                .append(Component.text("\n\n"))
                .append(Component.text("...encontrado perto de " + otherPlayer + "...", NamedTextColor.GRAY));
    }

    public ItemStack createIllustratedCodex(int relicId, String finderName, int realDay) {
        int clamped = Math.max(1, Math.min(9, relicId));
        String otherPlayer = roster.getOtherPlayerName(finderName);

        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        if (meta != null) {
            meta.title(Component.text(String.format("CODICE_ILUSTRADO_0%d", clamped)));
            meta.author(Component.text("Arquivo_Oculto"));
            meta.setCustomModelData(CustomItemFactory.CMD_ILLUSTRATED_CODEX);
            meta.getPersistentDataContainer().set(itemFactory.getItemTypeKey(), PersistentDataType.STRING, "illustrated_codex");
            meta.getPersistentDataContainer().set(itemFactory.getRelicIdKey(), PersistentDataType.INTEGER, clamped);

            Component page1 = Component.text("FRAGMENTO SECRETO #0" + clamped + "\n\n", NamedTextColor.DARK_RED)
                    .append(Component.text("Esta pagina foi arrancada de um diario antigo antes de " + finderName + " entrar no servidor.\n\n", NamedTextColor.BLACK))
                    .append(Component.text("No verso, ha uma imagem revelada em papel fotografico.\n\n", NamedTextColor.DARK_GRAY))
                    .append(Component.text("Anotacao a lapis: \"Nao mostre isto para " + otherPlayer + ".\"", NamedTextColor.DARK_RED));

            Component page2 = buildInlineImageBookPage(clamped, finderName, otherPlayer, realDay);
            meta.addPages(page1, page2);
            book.setItemMeta(meta);
        }
        return book;
    }

    public void tryRollExplorationDiscovery(Player player, PlayerData data, Location blockLoc, String sourceLabel) {
        if (!plugin.getConfig().getBoolean("rare-relics.enabled", true)) return;
        if (blockLoc == null || blockLoc.getWorld() == null) return;

        String blockKey = blockLoc.getWorld().getName() + ":" + blockLoc.getBlockX() + "," + blockLoc.getBlockY() + "," + blockLoc.getBlockZ();
        if (!rolledBlockKeys.add(blockKey)) return;
        if (rolledBlockKeys.size() > 8000) rolledBlockKeys.clear();

        long now = System.currentTimeMillis();
        long minCooldownSec = plugin.getConfig().getLong("rare-relics.min-seconds-between-drops", 600);
        if (data.getLastRelicDropTimestampMs() > 0 && (now - data.getLastRelicDropTimestampMs()) < minCooldownSec * 1000L) {
            return;
        }

        int oneInN = Math.max(10, plugin.getConfig().getInt("rare-relics.one-in-n-books", 190));
        if (random.nextInt(oneInN) != 0) return;

        int relicId = pickRelicIdForPlayer(data);
        int realDay = clock.computeRealDayNumber(data);
        data.markRelicDiscovered(relicId);
        data.setLastRelicDropTimestampMs(now);

        double bookSplit = plugin.getConfig().getDouble("rare-relics.codex-vs-photo-split", 0.50);
        ItemStack reward = (random.nextDouble() < bookSplit)
                ? createIllustratedCodex(relicId, player.getName(), realDay)
                : photoRenderer.renderRareRelicPhoto(player.getWorld(), relicId, player.getName(), realDay);

        if (reward != null) {
            player.getInventory().addItem(reward);
            player.playSound(player.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.85f, 0.92f);
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.9f, 0.7f);
            player.sendActionBar(TextUtil.plain("§7Voce encontrou o Arquivo Perdido #0" + relicId + " (" + sourceLabel + ")"));
        }
    }

    public String getPaintingKey(int relicId) {
        int clamped = Math.max(1, Math.min(9, relicId));
        return String.format("arquivo:memoria_%02d", clamped);
    }
}
