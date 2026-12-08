package com.arquivo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * Factory for all 12 custom analog-horror items with Resource Pack CustomModelData
 * (1401 to 1412) and PersistentDataContainer tags for interactive mechanics.
 */
public class CustomItemFactory {
    public static final int CMD_ENCRYPTED_BOOK    = 1401;
    public static final int CMD_HOLLOW_TOTEM      = 1402;
    public static final int CMD_SIGNAL_COMPASS    = 1403;
    public static final int CMD_DEAD_LANTERN      = 1404;
    public static final int CMD_ANALOG_TAPE       = 1405;
    public static final int CMD_SANDSTONE_KEY     = 1406;
    public static final int CMD_WORLD_PHOTO       = 1407;
    public static final int CMD_RELIC_PHOTO       = 1408;
    public static final int CMD_ILLUSTRATED_CODEX = 1409;
    public static final int CMD_FIELD_RECORDER    = 1410;
    public static final int CMD_CALM_AMULET       = 1411;
    public static final int CMD_ANALOG_CAMERA     = 1412;
    public static final int CMD_STALKER_MASK      = 1413;
    public static final int CMD_CONTAINMENT_SEAL  = 1414;
    public static final int CMD_STATIC_BLADE      = 1415;
    public static final int CMD_ENT_DEEP_STALKER    = 1416;
    public static final int CMD_ENT_POSSESSED_MINER = 1417;
    public static final int CMD_ENT_DEEPSLATE_LURKER= 1418;
    public static final int CMD_ENT_ECHO_SPECTER    = 1419;
    public static final int CMD_ENT_PALE_WRAITH     = 1420;
    public static final int CMD_ENT_STATIC_STALKER  = 1421;
    public static final int CMD_ENT_RED_MIMIC       = 1422;

    private final NamespacedKey itemTypeKey;
    private final NamespacedKey tapeNumberKey;
    private final NamespacedKey relicIdKey;

    public CustomItemFactory(TheHollowPlugin plugin) {
        this.itemTypeKey = new NamespacedKey(plugin, "hollow_item_id");
        this.tapeNumberKey = new NamespacedKey(plugin, "hollow_tape_num");
        this.relicIdKey = new NamespacedKey(plugin, "hollow_relic_id");
    }

    public NamespacedKey getItemTypeKey() { return itemTypeKey; }
    public NamespacedKey getRelicIdKey() { return relicIdKey; }

    public String getHollowItemId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return null;
        return meta.getPersistentDataContainer().get(itemTypeKey, PersistentDataType.STRING);
    }

    public boolean isHollowItem(ItemStack stack) {
        return getHollowItemId(stack) != null;
    }

    public int getTapeNumber(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return 1;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return 1;
        Integer val = meta.getPersistentDataContainer().get(tapeNumberKey, PersistentDataType.INTEGER);
        return val != null ? val : 1;
    }

    public int getRelicId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return -1;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return -1;
        Integer val = meta.getPersistentDataContainer().get(relicIdKey, PersistentDataType.INTEGER);
        return val != null ? val : -1;
    }

    public ItemStack createHollowTotem(String bearerName) {
        ItemStack item = new ItemStack(Material.TOTEM_OF_UNDYING);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Totem do Vazio", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Vinculado a: " + bearerName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Pulsa perto de anomalias e protege contra a morte.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Clique direito para emitir pulso de ressonancia.", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_HOLLOW_TOTEM);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "hollow_totem");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createSignalCompass(String targetPlayerName) {
        ItemStack item = new ItemStack(Material.COMPASS);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Bussola de Interferencia", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Frequencia calibrada em: " + targetPlayerName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Clique direito para apontar a agulha para sinais.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_SIGNAL_COMPASS);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "signal_compass");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createDeadLantern() {
        ItemStack item = new ItemStack(Material.SOUL_LANTERN);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Lanterna Estatica", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("A chama fria estabiliza a paranoia em cavernas.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Segure na mao secundaria (nao pode ser colocada no chao).", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_DEAD_LANTERN);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "dead_lantern");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createAnalogTape(int tapeNumber, String recordedPlayer) {
        int clamped = Math.max(1, Math.min(5, tapeNumber));
        ItemStack item = new ItemStack(Material.MUSIC_DISC_11);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Fita Magnetica #0" + clamped, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Gravacao recuperada de: " + recordedPlayer, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Clique direito para reproduzir o audio residual.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_ANALOG_TAPE);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "analog_tape");
            meta.getPersistentDataContainer().set(tapeNumberKey, PersistentDataType.INTEGER, clamped);
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createSandstoneKey(String discovererName) {
        ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Chave de Arenito Antigo", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Gravada com as iniciais de " + discovererName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Use no bloco selado da Piramide para abrir o sarcofago.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_SANDSTONE_KEY);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "sandstone_key");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createFieldRecorder(String ownerName) {
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Gravador de Campo [SCANNER]", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Calibrado para: " + ownerName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Clique direito para escanear Fase, Piramides e Reliquias.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_FIELD_RECORDER);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "field_recorder");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createCalmAmulet(String bearerName) {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Amuleto de Calma", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Sintonizado em: " + bearerName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Clique direito: reduz 25% da paranoia e protege por 5 min.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_CALM_AMULET);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "calm_amulet");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createAnalogCamera(String ownerName) {
        ItemStack item = new ItemStack(Material.SPYGLASS);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Camera Analogica Quebrada", NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Pertence a: " + ownerName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Clique direito para fotografar o lugar onde voce esta.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_ANALOG_CAMERA);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "analog_camera");
            item.setItemMeta(meta);
        }
        return item;
    }


    public ItemStack createContainmentSeal(String ownerName) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Selo de Contencao [INCOMPLETO]", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Vinculado a: " + ownerName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Falta o 4o componente [DADO CORROMPIDO].", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false),
                    Component.text("Clique direito perto do Observador para bani-lo temporariamente.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_CONTAINMENT_SEAL);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "containment_seal");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createStaticBlade(String ownerName) {
        ItemStack item = new ItemStack(Material.IRON_SWORD);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Lamina de Estatica [CORROMPIDA]", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Forjada por: " + ownerName, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Fere e expulsa temporariamente o Observador.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Nao pode destruir o que ja foi gravado.", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false)
            ));
            meta.setCustomModelData(CMD_STATIC_BLADE);
            meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, "static_blade");
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createByName(String id, String playerName) {
        return switch (id.toLowerCase()) {
            case "totem" -> createHollowTotem(playerName);
            case "compass", "bussola" -> createSignalCompass(playerName);
            case "lantern", "lanterna" -> createDeadLantern();
            case "tape", "fita" -> createAnalogTape(1, playerName);
            case "key", "chave" -> createSandstoneKey(playerName);
            case "scanner", "gravador", "recorder" -> createFieldRecorder(playerName);
            case "amulet", "amuleto" -> createCalmAmulet(playerName);
            case "camera", "cam" -> createAnalogCamera(playerName);
            case "seal", "selo" -> createContainmentSeal(playerName);
            case "blade", "lamina" -> createStaticBlade(playerName);
            default -> null;
        };
    }
}
