package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ShapedRecipe;

/**
 * Registers survival crafting recipes for custom TheHollow tools and the
 * Incomplete Containment Protocol items.
 */
public class HollowRecipeRegistry {
    private final TheHollowPlugin plugin;
    private final CustomItemFactory itemFactory;

    public HollowRecipeRegistry(TheHollowPlugin plugin, CustomItemFactory itemFactory) {
        this.plugin = plugin;
        this.itemFactory = itemFactory;
    }

    public void registerAll() {
        // 1. Lanterna Estatica
        ShapedRecipe lantern = new ShapedRecipe(new NamespacedKey(plugin, "craft_dead_lantern"), itemFactory.createDeadLantern());
        lantern.shape("NRN", "RLR", "NRN");
        lantern.setIngredient('N', Material.IRON_NUGGET);
        lantern.setIngredient('R', Material.REDSTONE);
        lantern.setIngredient('L', Material.SOUL_LANTERN);
        Bukkit.addRecipe(lantern);

        // 2. Amuleto de Calma
        ShapedRecipe amulet = new ShapedRecipe(new NamespacedKey(plugin, "craft_calm_amulet"), itemFactory.createCalmAmulet("Sobrevivente"));
        amulet.shape("GLG", "LAL", "GLG");
        amulet.setIngredient('G', Material.GOLD_NUGGET);
        amulet.setIngredient('L', Material.LAPIS_LAZULI);
        amulet.setIngredient('A', Material.AMETHYST_SHARD);
        Bukkit.addRecipe(amulet);

        // 3. Camera Analogica Quebrada
        ShapedRecipe camera = new ShapedRecipe(new NamespacedKey(plugin, "craft_analog_camera"), itemFactory.createAnalogCamera("Sobrevivente"));
        camera.shape("IRI", "GSG", "III");
        camera.setIngredient('I', Material.IRON_INGOT);
        camera.setIngredient('R', Material.REDSTONE);
        camera.setIngredient('G', Material.GLASS_PANE);
        camera.setIngredient('S', Material.SPYGLASS);
        Bukkit.addRecipe(camera);

        // 4. Lamina de Estatica [CORROMPIDA]
        ShapedRecipe blade = new ShapedRecipe(new NamespacedKey(plugin, "craft_static_blade"), itemFactory.createStaticBlade("Sobrevivente"));
        blade.shape(" R ", "ESE", " R ");
        blade.setIngredient('R', Material.REDSTONE);
        blade.setIngredient('E', Material.ECHO_SHARD);
        blade.setIngredient('S', Material.IRON_SWORD);
        Bukkit.addRecipe(blade);

        // 5. Selo de Contencao [INCOMPLETO]
        ShapedRecipe seal = new ShapedRecipe(new NamespacedKey(plugin, "craft_containment_seal"), itemFactory.createContainmentSeal("Sobrevivente"));
        seal.shape("OGO", "GAG", "OGO");
        seal.setIngredient('O', Material.OBSIDIAN);
        seal.setIngredient('G', Material.GOLD_INGOT);
        seal.setIngredient('A', Material.AMETHYST_SHARD);
        Bukkit.addRecipe(seal);
    }
}
