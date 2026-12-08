package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chronological Slim Humanoid & Arachnid Evolution Engine (v23 SLIM HELL):
 *  - Stage 2 (Days 3-4): 01. O Espreitador (The Deep Stalker - Slim Humanoid, CMD 1416)
 *  - Stage 3 (Days 5-6): 02. Mineiro Possuido (Possessed Miner - Slim Humanoid, CMD 1417)
 *  - Stage 4 (Days 7-8): 03. Rastreador de Deepslate (8-Legged Cave Spider, CMD 1418) / 04. Espectro do Eco (Slim Wraith, CMD 1419)
 *  - Stage 5 (Days 9+):  05. O Palido (Slim Crimson-Eyed Demon, CMD 1420) / 06. Anomalia Estatica (Slim TV Static, CMD 1421)
 */
public class EntityEvolutionEngine {
    public enum EvolvedForm {
        DEEP_STALKER("O Espreitador", CustomItemFactory.CMD_ENT_DEEP_STALKER, EntityType.HUSK, 36.0, 0.30),
        POSSESSED_MINER("Mineiro Possuido", CustomItemFactory.CMD_ENT_POSSESSED_MINER, EntityType.ZOMBIE, 46.0, 0.28),
        DEEPSLATE_LURKER("Rastreador de Deepslate", CustomItemFactory.CMD_ENT_DEEPSLATE_LURKER, EntityType.CAVE_SPIDER, 44.0, 0.36),
        ECHO_SPECTER("Espectro do Eco", CustomItemFactory.CMD_ENT_ECHO_SPECTER, EntityType.PHANTOM, 42.0, 0.31),
        PALE_WRAITH("O Palido", CustomItemFactory.CMD_ENT_PALE_WRAITH, EntityType.SKELETON, 54.0, 0.33),
        STATIC_STALKER("Anomalia Estatica", CustomItemFactory.CMD_ENT_STATIC_STALKER, EntityType.ENDERMAN, 60.0, 0.35),
        RED_MIMIC("Imitador Vermelho", CustomItemFactory.CMD_ENT_RED_MIMIC, EntityType.WITHER_SKELETON, 58.0, 0.34);

        private final String displayName;
        private final int cmd;
        private final EntityType baseType;
        private final double maxHealth;
        private final double moveSpeed;

        EvolvedForm(String displayName, int cmd, EntityType baseType, double maxHealth, double moveSpeed) {
            this.displayName = displayName;
            this.cmd = cmd;
            this.baseType = baseType;
            this.maxHealth = maxHealth;
            this.moveSpeed = moveSpeed;
        }

        public String getDisplayName() { return displayName; }
        public int getCmd() { return cmd; }
        public EntityType getBaseType() { return baseType; }
        public double getMaxHealth() { return maxHealth; }
        public double getMoveSpeed() { return moveSpeed; }
    }

    private final TheHollowPlugin plugin;
    private final NamespacedKey evolvedEntityKey;
    private final Set<LivingEntity> activeEntities = ConcurrentHashMap.newKeySet();
    private final Random random = new Random();

    public EntityEvolutionEngine(TheHollowPlugin plugin) {
        this.plugin = plugin;
        this.evolvedEntityKey = new NamespacedKey(plugin, "hollow_evolved_mob");
    }

    public boolean isEvolvedEntity(Entity e) {
        return e != null && e.getPersistentDataContainer().has(evolvedEntityKey, PersistentDataType.STRING);
    }

    public void cleanupAll() {
        for (LivingEntity le : activeEntities) {
            if (le != null && le.isValid()) le.remove();
        }
        activeEntities.clear();
    }

    public EvolvedForm selectFormForChronology(int realDay, boolean inDeepCave) {
        if (realDay >= 9) {
            int r = random.nextInt(3);
        return r == 0 ? EvolvedForm.PALE_WRAITH : (r == 1 ? EvolvedForm.STATIC_STALKER : EvolvedForm.RED_MIMIC);
        }
        if (realDay >= 7) {
            return inDeepCave ? EvolvedForm.DEEPSLATE_LURKER : EvolvedForm.ECHO_SPECTER;
        }
        if (realDay >= 5) {
            return random.nextBoolean() ? EvolvedForm.POSSESSED_MINER : EvolvedForm.DEEPSLATE_LURKER;
        }
        return EvolvedForm.DEEP_STALKER;
    }

    public boolean spawnEvolvedEntity(Player target, EvolvedForm form, int realDay) {
        if (target == null || !target.isOnline()) return false;
        World w = target.getWorld();
        Vector dir = target.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 0.01) dir = new Vector(1, 0, 0);
        dir.normalize();

        Location spawnLoc = target.getLocation().clone().add(dir.multiply(14));
        if (target.getLocation().getBlockY() >= 52 && form != EvolvedForm.ECHO_SPECTER) {
            spawnLoc.setY(w.getHighestBlockYAt(spawnLoc) + 1);
        } else if (form == EvolvedForm.ECHO_SPECTER) {
            spawnLoc.add(0, 4, 0);
        }

        Entity raw = w.spawnEntity(spawnLoc, form.getBaseType());
        if (!(raw instanceof LivingEntity living)) return false;

        living.setInvisible(true);
        living.setSilent(true);
        living.setRemoveWhenFarAway(true);
        living.customName(TextUtil.legacy("§4" + form.getDisplayName()));
        living.setCustomNameVisible(false);
        living.getPersistentDataContainer().set(evolvedEntityKey, PersistentDataType.STRING, form.name());

        AttributeInstance maxHp = living.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (maxHp != null) {
            maxHp.setBaseValue(form.getMaxHealth());
            living.setHealth(form.getMaxHealth());
        }
        AttributeInstance speed = living.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(form.getMoveSpeed());
        }

        ItemStack modelHead = new ItemStack(Material.CARVED_PUMPKIN);
        ItemMeta meta = modelHead.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(form.getCmd());
            modelHead.setItemMeta(meta);
        }

        EntityEquipment eq = living.getEquipment();
        if (eq != null) {
            eq.setHelmet(modelHead);
            eq.setHelmetDropChance(0.0f);
            eq.setItemInMainHand(new ItemStack(Material.AIR));
            eq.setItemInOffHand(new ItemStack(Material.AIR));
            if (form == EvolvedForm.POSSESSED_MINER) {
                eq.setItemInMainHand(new ItemStack(Material.IRON_PICKAXE));
                eq.setItemInMainHandDropChance(0.0f);
            }
        }

        if (living instanceof Mob mob) {
            mob.setTarget(target);
        }

        activeEntities.add(living);

        // Unique horror ability per slim/arachnid entity!
        switch (form) {
            case DEEP_STALKER -> target.playSound(spawnLoc, "arquivo:anomaly.whisper_voice", SoundCategory.HOSTILE, 0.92f, 0.92f);
            case POSSESSED_MINER -> {
                target.playSound(spawnLoc, "arquivo:anomaly.sand_static", SoundCategory.HOSTILE, 0.95f, 0.85f);
                target.playSound(spawnLoc, Sound.BLOCK_STONE_BREAK, 0.8f, 0.6f);
            }
            case DEEPSLATE_LURKER -> {
                // Spider ambush: weaves temporary cobwebs around the player's feet + hisses!
                target.playSound(spawnLoc, Sound.ENTITY_SPIDER_AMBIENT, 1.0f, 0.55f);
                target.playSound(spawnLoc, "arquivo:inferno.evil_laugh", SoundCategory.HOSTILE, 0.85f, 0.90f);
                List<Block> webs = new ArrayList<>();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if ((dx == 0 && dz == 0) || random.nextBoolean()) {
                            Block b = target.getLocation().getBlock().getRelative(dx, 0, dz);
                            if (b.getType() == Material.AIR) {
                                b.setType(Material.COBWEB);
                                webs.add(b);
                            }
                        }
                    }
                }
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    for (Block wb : webs) {
                        if (wb.getType() == Material.COBWEB) wb.setType(Material.AIR);
                    }
                }, 140L);
            }
            case ECHO_SPECTER -> {
                target.playSound(target.getLocation(), "arquivo:inferno.death_threat", SoundCategory.HOSTILE, 1.0f, 1.0f);
                target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 70, 0, false, false));
            }
            case PALE_WRAITH -> {
                target.playSound(target.getLocation(), "arquivo:inferno.evil_laugh", SoundCategory.HOSTILE, 1.0f, 0.84f);
                w.spawnParticle(Particle.CRIMSON_SPORE, spawnLoc.clone().add(0, 1.2, 0), 35, 1.2, 1.0, 1.2, 0.03);
            }
            case RED_MIMIC -> {
                target.playSound(target.getLocation(), "thehollow:inferno.death_threat", SoundCategory.HOSTILE, 1.0f, 0.92f);
                w.spawnParticle(Particle.SMOKE, spawnLoc.clone().add(0, 1.2, 0), 28, 0.7, 0.8, 0.7, 0.03);
            }
            case STATIC_STALKER -> {
                target.playSound(target.getLocation(), "arquivo:inferno.chase_theme", SoundCategory.MUSIC, 0.95f, 1.0f);
                // Teleports behind player after 3 seconds!
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (living.isValid() && target.isOnline()) {
                        Vector back = target.getLocation().getDirection().setY(0).normalize().multiply(-2.5);
                        Location behind = target.getLocation().clone().add(back);
                        living.teleport(behind);
                        target.playSound(behind, "arquivo:anomaly.sand_static", SoundCategory.HOSTILE, 1.0f, 0.8f);
                    }
                }, 60L);
            }
        }

        target.sendActionBar(TextUtil.plain("§7" + realDay + "] §8Presenca detectada: §c" + form.getDisplayName()));

        // Smooth procedural animation loop (twitching head tilt, floating hover & footsteps)
        final int[] animTick = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, animTask -> {
            if (!living.isValid() || !target.isOnline()) {
                animTask.cancel();
                return;
            }
            animTick[0] += 4;
            if (form == EvolvedForm.ECHO_SPECTER) {
                double bob = Math.sin(animTick[0] * 0.18) * 0.08;
                living.setVelocity(living.getVelocity().setY(bob));
            }
            if (animTick[0] % 20 == 0) {
                float twitchYaw = living.getLocation().getYaw() + (random.nextFloat() * 18.0f - 9.0f);
                float twitchPitch = (random.nextFloat() * 14.0f - 7.0f);
                living.setRotation(twitchYaw, twitchPitch);
            }
            if (animTick[0] % 28 == 0 && form != EvolvedForm.ECHO_SPECTER) {
                target.playSound(living.getLocation(), Sound.BLOCK_STONE_STEP, 0.35f, 0.65f);
            }
        }, 4L, 4L);

        // Auto-despawn after 35 seconds (700 ticks) in smoke
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (living.isValid()) {
                living.getWorld().spawnParticle(Particle.SMOKE, living.getLocation().add(0, 1, 0), 22, 0.4, 0.7, 0.4, 0.02);
                living.remove();
            }
            activeEntities.remove(living);
        }, 700L);

        return true;
    }
}
