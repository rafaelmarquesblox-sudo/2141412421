package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.MapInitializeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class TheHollowPlugin extends JavaPlugin implements Listener {
    private RealTimeClock realTimeClock;
    private SanityStageEngine sanityStageEngine;
    private PlayerRosterTracker rosterTracker;
    private CustomItemFactory itemFactory;
    private WorldPhotoRenderer photoRenderer;
    private RelicGalleryEngine relicGallery;
    private LoreBookEngine bookEngine;
    private PlayerDataManager playerDataManager;
    private PyramidArchitect pyramidArchitect;
    private HollowBrain hollowBrain;
    private PlayerReplayRecorder replayRecorder;
    private ChunkGlitchEngine chunkGlitchEngine;
    private CipherAndMorseEngine cipherEngine;
    private HollowStalkerEngine stalkerEngine;
    private EntityEvolutionEngine entityEvolutionEngine;
    private FakePlayerMimicEngine fakePlayerMimicEngine;
    private WorldCorruptionEngine worldCorruptionEngine;
    private VoiceAndChatMimicEngine voiceAndChatMimicEngine;
    private final Map<UUID, Long> itemUseCooldownMs = new HashMap<>();
    private final Map<UUID, Long> cameraCooldownMs = new HashMap<>();
    private final Random random = new Random();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.realTimeClock = new RealTimeClock(this);
        this.sanityStageEngine = new SanityStageEngine(this, realTimeClock);
        this.rosterTracker = new PlayerRosterTracker(this);
        this.itemFactory = new CustomItemFactory(this);
        this.photoRenderer = new WorldPhotoRenderer(this, realTimeClock, itemFactory);
        this.relicGallery = new RelicGalleryEngine(this, realTimeClock, rosterTracker, itemFactory, photoRenderer);
        this.bookEngine = new LoreBookEngine(this, realTimeClock, rosterTracker, relicGallery);
        this.playerDataManager = new PlayerDataManager(this, realTimeClock);
        this.pyramidArchitect = new PyramidArchitect(this, itemFactory, bookEngine, rosterTracker, photoRenderer, relicGallery);
        this.hollowBrain = new HollowBrain(this, realTimeClock, sanityStageEngine, rosterTracker, pyramidArchitect, bookEngine, photoRenderer, relicGallery);

        HollowCommandHandler commandHandler = new HollowCommandHandler(
                this, realTimeClock, sanityStageEngine, rosterTracker, itemFactory,
                photoRenderer, relicGallery, playerDataManager, pyramidArchitect, hollowBrain
        );
        PluginCommand hollowCmd = getCommand("hollow");
        if (hollowCmd != null) {
            hollowCmd.setExecutor(commandHandler);
            hollowCmd.setTabCompleter(commandHandler);
        }

        this.replayRecorder = new PlayerReplayRecorder();
        this.chunkGlitchEngine = new ChunkGlitchEngine(this);
        this.cipherEngine = new CipherAndMorseEngine();
        this.stalkerEngine = new HollowStalkerEngine(this, replayRecorder, chunkGlitchEngine, cipherEngine);
        this.entityEvolutionEngine = new EntityEvolutionEngine(this);
        this.fakePlayerMimicEngine = new FakePlayerMimicEngine(this, rosterTracker, replayRecorder);
        this.worldCorruptionEngine = new WorldCorruptionEngine(this, rosterTracker, itemFactory, pyramidArchitect, cipherEngine);
        this.voiceAndChatMimicEngine = new VoiceAndChatMimicEngine(this, rosterTracker);
        this.hollowBrain.attachSpecialEngines(chunkGlitchEngine, stalkerEngine, entityEvolutionEngine, fakePlayerMimicEngine, worldCorruptionEngine, voiceAndChatMimicEngine);
        commandHandler.attachSpecialEngines(chunkGlitchEngine, stalkerEngine, entityEvolutionEngine, fakePlayerMimicEngine, worldCorruptionEngine, voiceAndChatMimicEngine);
        new HollowRecipeRegistry(this, itemFactory).registerAll();
        Bukkit.getScheduler().runTaskTimer(this, () -> replayRecorder.sampleOnlinePlayers(), 20L, 10L);
        new EmbeddedPackManager(this).deployEmbeddedPack();
        Bukkit.getPluginManager().registerEvents(this, this);

        long checkTicks = Math.max(100L, getConfig().getLong("anomalies.check-interval-seconds", 150) * 20L);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            long stepSec = checkTicks / 20L;
            LocalDate today = realTimeClock.today();

            for (Player player : Bukkit.getOnlinePlayers()) {
                PlayerData data = playerDataManager.get(player);
                data.addPlaytimeSeconds(stepSec);
                data.registerRealLoginDate(today);

                int realDay = realTimeClock.computeRealDayNumber(data);
                int computedLevel = Math.min(10, realDay - 1);
                if (computedLevel > data.getHollowLevel()) {
                    data.setHollowLevel(computedLevel);
                }

                // Natural paranoia decay when safely on surface in bright daylight
                if (player.getLocation().getBlockY() >= 60
                        && player.getWorld().getTime() < 12000
                        && player.getLocation().getBlock().getLightFromSky() >= 12) {
                    data.addParanoia(-1.0);
                }

                // 1. Unique one-time AI books (Book 1 at 2h played, 50% illustrated page chance!)
                hollowBrain.checkAndDeliverUniqueBooks(player, data);

                // 2. Atmospheric anomaly ONLY if anti-spam cooldowns & Calm Amulet allow
                if (getConfig().getBoolean("anomalies.enabled", true)) {
                    hollowBrain.triggerAnomaly(player, data, -1, false);
                }
            }
        }, checkTicks, checkTicks);

        long saveTicks = Math.max(200L, getConfig().getLong("hollow-brain-ai.q-learning.save-interval-seconds", 300) * 20L);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            Map<UUID, YamlConfiguration> playerSnaps = playerDataManager.createSnapshots();
            List<String> pyrSnap = pyramidArchitect.snapshotPyramids();
            List<String> sealSnap = pyramidArchitect.snapshotSeals();
            List<String> rosterSnap = rosterTracker.snapshotPlayers();

            Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
                playerDataManager.saveSnapshots(playerSnaps);
                pyramidArchitect.saveSnapshots(pyrSnap, sealSnap);
                rosterTracker.saveSnapshot(rosterSnap);
            });
        }, saveTicks, saveTicks);
    }

    @Override
    public void onDisable() {
        if (hollowBrain != null) hollowBrain.cleanupActiveWatchers();
        if (stalkerEngine != null) stalkerEngine.cleanupAll();
        if (entityEvolutionEngine != null) entityEvolutionEngine.cleanupAll();
        if (fakePlayerMimicEngine != null) fakePlayerMimicEngine.cleanupAll();
        if (playerDataManager != null) playerDataManager.saveAllSync();
        if (pyramidArchitect != null) pyramidArchitect.save();
        if (rosterTracker != null) rosterTracker.save();
    }

    @EventHandler
    public void onMapInitialize(MapInitializeEvent event) {
        if (photoRenderer != null) photoRenderer.attachSavedRendererIfPresent(event.getMap());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        rosterTracker.registerPlayer(player.getName());
        PlayerData data = playerDataManager.get(player);
        data.setPlayerName(player.getName());
        data.registerRealLoginDate(realTimeClock.today());
        data.resetSessionJoinTimestamp();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        playerDataManager.unload(event.getPlayer().getUniqueId());
    }

    // Protect all custom Hollow items (dead_lantern, sandstone_key, etc.) from being placed as vanilla blocks!
    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (itemFactory.isHollowItem(event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(TextUtil.plain("§7Este item customizado nao pode ser colocado como bloco."));
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (pyramidArchitect.isSealedSarcophagusDoor(block)) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(TextUtil.plain("§7A pedra nao cede sem a Chave de Arenito Antigo."));
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = playerDataManager.get(player);
        data.incrementBlocksBroken();
        if (block.getY() < 35) data.incrementCavesVisited();
        if (block.getType() == Material.BOOKSHELF) {
            relicGallery.tryRollExplorationDiscovery(player, data, block.getLocation(), "Estante");
        }
    }

    @EventHandler
    public void onChestOpen(InventoryOpenEvent event) {
        if (event.getInventory().getType() == InventoryType.CHEST && event.getPlayer() instanceof Player player) {
            PlayerData data = playerDataManager.get(player);
            data.incrementChestsOpened();
            data.updateBaseLocation(player.getLocation());
            Integer pendingBook = data.pollNextPendingChestBook();
            if (pendingBook != null) {
                bookEngine.generateMilestoneBookForChest(player, data, pendingBook, realTimeClock.computeRealDayNumber(data), event.getInventory());
            }
            Location chestLoc = event.getInventory().getLocation();
            if (chestLoc != null) {
                relicGallery.tryRollExplorationDiscovery(player, data, chestLoc, "Bau");
            }
        }
    }

    @EventHandler
    public void onAlbumGuiClick(InventoryClickEvent event) {
        if (!relicGallery.isAlbumGui(event.getView().getTopInventory())) return;
        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player && event.getRawSlot() >= 9 && event.getRawSlot() <= 17) {
            int relicId = event.getRawSlot() - 8;
            PlayerData data = playerDataManager.get(player);
            if (data.hasDiscoveredRelic(relicId)) {
                player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.05f);
                player.sendMessage(TextUtil.plain("§6Arquivo Perdido #0" + relicId + " §7ja esta desbloqueado na sua colecao!"));
            } else {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.6f);
            }
        }
    }

    @EventHandler
    public void onAlbumGuiClose(InventoryCloseEvent event) {
        relicGallery.untrackAlbumGui(event.getInventory());
    }

    @EventHandler
    public void onBedEnter(PlayerBedEnterEvent event) {
        if (event.getBedEnterResult() != PlayerBedEnterEvent.BedEnterResult.OK) return;
        Player player = event.getPlayer();
        PlayerData data = playerDataManager.get(player);
        SanityStageEngine.Stage stage = sanityStageEngine.evaluate(data);
        int realDay = realTimeClock.computeRealDayNumber(data);

        // Rare nightmare if high paranoia in Phase 2+ and not calm-protected
        if (stage.getTier() >= 2 && data.getParanoia() >= 45.0
                && !data.isCalmProtected(System.currentTimeMillis())
                && random.nextDouble() < 0.18) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                if (player.isOnline()) hollowBrain.triggerBedNightmare(player, realDay);
            }, 35L);
        } else {
            data.addParanoia(-15.0);
        }
    }


    @EventHandler
    public void onStalkerHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (entityEvolutionEngine != null && entityEvolutionEngine.isEvolvedEntity(event.getEntity())) {
            String id = itemFactory.getHollowItemId(player.getInventory().getItemInMainHand());
            if ("static_blade".equals(id)) {
                event.setCancelled(true);
                PlayerData data = playerDataManager.get(player);
                stalkerEngine.banishStalkerTemporarily(player, event.getEntity(), realTimeClock.computeRealDayNumber(data));
            }
            return;
        }
        if (!stalkerEngine.isStalkerEntity(event.getEntity())) return;
        event.setCancelled(true);
        String id = itemFactory.getHollowItemId(player.getInventory().getItemInMainHand());
        if ("static_blade".equals(id)) {
            PlayerData data = playerDataManager.get(player);
            stalkerEngine.banishStalkerTemporarily(player, event.getEntity(), realTimeClock.computeRealDayNumber(data));
        } else {
            player.playSound(player.getLocation(), "arquivo:anomaly.laugh", SoundCategory.AMBIENT, 0.9f, 0.85f);
            player.sendActionBar(TextUtil.plain("§8...armas comuns atravessam a sombra... use a Lamina de Estatica ou o Selo..."));
        }
    }

    @EventHandler
    public void onHollowTotemResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        ItemStack usedStack = null;
        if (event.getHand() != null) {
            ItemStack handItem = player.getInventory().getItem(event.getHand());
            if ("hollow_totem".equals(itemFactory.getHollowItemId(handItem))) {
                usedStack = handItem;
            }
        }

        if (usedStack == null && event.isCancelled()) {
            for (int i = 0; i < player.getInventory().getSize(); i++) {
                ItemStack slot = player.getInventory().getItem(i);
                if ("hollow_totem".equals(itemFactory.getHollowItemId(slot))) {
                    slot.setAmount(slot.getAmount() - 1);
                    event.setCancelled(false);
                    usedStack = slot;
                    break;
                }
            }
        }

        if (usedStack != null && !event.isCancelled()) {
            PlayerData data = playerDataManager.get(player);
            data.addParanoia(12.0);
            player.getWorld().spawnParticle(Particle.SOUL, player.getLocation().add(0, 1, 0), 28, 0.5, 0.7, 0.5, 0.04);
            player.playSound(player.getLocation(), "arquivo:anomaly.laugh", SoundCategory.AMBIENT, 1.0f, 0.85f);
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false));
            player.sendActionBar(TextUtil.plain("§7Ele ainda nao terminou com voce..."));
        }
    }

    @EventHandler
    public void onCustomItemInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        String id = itemFactory.getHollowItemId(item);
        if (id == null) return;

        Player player = event.getPlayer();
        PlayerData data = playerDataManager.get(player);
        String otherPlayer = rosterTracker.getOtherPlayerName(player.getName());

        // 1. Shift + Right-Click with Rare Relic Photo mounts the 2x2 Rare Painting onto a solid wall!
        if ("relic_photo".equals(id) && player.isSneaking() && event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block clicked = event.getClickedBlock();
            BlockFace face = event.getBlockFace();
            if (clicked != null && clicked.getType().isSolid() && face != BlockFace.UP && face != BlockFace.DOWN) {
                int relicId = itemFactory.getRelicId(item);
                if (relicId >= 1 && relicId <= 9) {
                    event.setCancelled(true);
                    Block targetAir = clicked.getRelative(face);
                    boolean mounted = pyramidArchitect.trySpawnCustomPainting(
                            player.getWorld(), targetAir.getX(), targetAir.getY(), targetAir.getZ(),
                            face, relicGallery.getPaintingKey(relicId));
                    if (mounted) {
                        item.setAmount(item.getAmount() - 1);
                        player.playSound(targetAir.getLocation(), Sound.ENTITY_PAINTING_PLACE, 1.0f, 0.85f);
                        player.sendActionBar(TextUtil.plain("§7Arquivo Perdido #0" + relicId + " montado na parede!"));
                    } else {
                        player.sendActionBar(TextUtil.plain("§cEspaco insuficiente na parede (precisa de parede 2x2 livre)."));
                    }
                }
            }
            return;
        }

        // 2. Sandstone Key unlocks the sealed subterranean sarcophagus immediately
        if ("sandstone_key".equals(id)) {
            event.setCancelled(true);
            Block clicked = event.getClickedBlock();
            if (clicked != null && pyramidArchitect.isSealedSarcophagusDoor(clicked)) {
                pyramidArchitect.unlockSarcophagusDoor(clicked);
                item.setAmount(item.getAmount() - 1);
                player.getWorld().spawnParticle(Particle.ASH, clicked.getLocation().add(0.5, 0.5, 0.5), 25, 0.4, 0.6, 0.4, 0.02);
                player.playSound(clicked.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 1.0f, 0.85f);
                player.playSound(clicked.getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.8f, 0.55f);
                player.sendActionBar(TextUtil.plain("§7O selo antigo cedeu..."));
            } else {
                player.sendActionBar(TextUtil.plain("§7Procure o bloco selado na camara subterranea da Piramide."));
            }
            return;
        }

        // 3. Calm Amulet (reduces paranoia by 25% and grants 5 min anomaly protection)
        if ("calm_amulet".equals(id)) {
            event.setCancelled(true);
            item.setAmount(item.getAmount() - 1);
            data.addParanoia(-25.0);
            data.setCalmProtectionSeconds(300L);
            player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1.2, 0), 20, 0.5, 0.5, 0.5, 0.03);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.8f);
            player.sendActionBar(TextUtil.plain("§7Paranoia reduzida para §f" + String.format("%.1f", data.getParanoia()) + "% §8(Protegido por 5m)"));
            return;
        }

        // 3b. Incomplete Containment Seal banishes nearest Stalker temporarily
        if ("containment_seal".equals(id)) {
            event.setCancelled(true);
            int realDay = realTimeClock.computeRealDayNumber(data);
            boolean banished = stalkerEngine.tryBanishNearestStalker(player, realDay);
            if (banished) {
                item.setAmount(item.getAmount() - 1);
            } else {
                player.playSound(player.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.8f, 0.85f);
                player.sendActionBar(TextUtil.plain("§6[selo_incompleto] §7Nenhuma presenca do Observador detectada em 20m. §8(" + cipherEngine.randomMorseTransmission() + ")"));
            }
            return;
        }

        // 4. Analog Camera (manually captures a live grainy world photo every 2 minutes)
        if ("analog_camera".equals(id)) {
            event.setCancelled(true);
            long now = System.currentTimeMillis();
            long lastCam = cameraCooldownMs.getOrDefault(player.getUniqueId(), 0L);
            if (now - lastCam < 120_000L) {
                long rem = (120_000L - (now - lastCam)) / 1000L;
                player.sendActionBar(TextUtil.plain("§7Recarregando filme... aguarde §f" + rem + "s"));
                return;
            }
            cameraCooldownMs.put(player.getUniqueId(), now);
            int realDay = realTimeClock.computeRealDayNumber(data);
            Location loc = player.getLocation();
            String label = "CAM_" + loc.getBlockX() + "_" + loc.getBlockZ();
            ItemStack photo = photoRenderer.captureWorldPhotograph(loc, player.getName(), label, realDay);
            if (photo != null) {
                player.getInventory().addItem(photo);
                player.playSound(loc, Sound.UI_BUTTON_CLICK, 1.0f, 1.6f);
                player.playSound(loc, "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.75f, 1.0f);
                player.sendActionBar(TextUtil.plain("§7Foto revelada no seu inventario."));
            }
            return;
        }

        long now = System.currentTimeMillis();
        long lastUse = itemUseCooldownMs.getOrDefault(player.getUniqueId(), 0L);
        if (now - lastUse < 6000L) return;
        itemUseCooldownMs.put(player.getUniqueId(), now);

        if ("field_recorder".equals(id)) {
            event.setCancelled(true);
            SanityStageEngine.Stage stage = sanityStageEngine.evaluate(data);
            int realDay = realTimeClock.computeRealDayNumber(data);
            Location pyr = pyramidArchitect.findNearestPyramid(player.getLocation());
            String pyrStr = pyr != null ? ((int) player.getLocation().distance(pyr) + "m") : "nenhuma";
            player.playSound(player.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.85f, 1.05f);
            player.sendActionBar(TextUtil.plain("" + stage.getColorCode() + stage.getLabel()
                    + " §8| §7Dia §f" + realDay
                    + " §8| §7Piramide: §e" + pyrStr
                    + " §8| §7Reliquias: §6" + data.getDiscoveredRelicsCount() + "/9"));
        } else if ("hollow_totem".equals(id)) {
            Location pyramidLoc = pyramidArchitect.findNearestPyramid(player.getLocation());
            player.playSound(player.getLocation(), "arquivo:anomaly.laugh", SoundCategory.AMBIENT, 0.72f, 0.90f);
            if (pyramidLoc != null) {
                int dist = (int) player.getLocation().distance(pyramidLoc);
                player.sendActionBar(TextUtil.plain("§7Ressonancia detectada a §c" + dist + "m §7(X:" + pyramidLoc.getBlockX() + " Z:" + pyramidLoc.getBlockZ() + ")"));
            } else {
                player.sendActionBar(TextUtil.plain("§7O vazio observa... Paranoia atual: §c" + String.format("%.1f", data.getParanoia()) + "%"));
            }
        } else if ("signal_compass".equals(id)) {
            Location pyramidLoc = pyramidArchitect.findNearestPyramid(player.getLocation());
            if (pyramidLoc != null && item.getItemMeta() instanceof CompassMeta cm) {
                cm.setLodestone(pyramidLoc);
                cm.setLodestoneTracked(false);
                item.setItemMeta(cm);
            }
            player.playSound(player.getLocation(), "arquivo:anomaly.sand_static", SoundCategory.AMBIENT, 0.85f, 0.95f);
            String targetHint = pyramidLoc != null
                    ? ("Sinal a " + (int) player.getLocation().distance(pyramidLoc) + "m")
                    : ("Frequencia cruzada com " + otherPlayer);
            player.sendActionBar(TextUtil.plain("§7Paranoia: §c" + String.format("%.1f", data.getParanoia()) + "% §8| §7" + targetHint));
        } else if ("analog_tape".equals(id)) {
            event.setCancelled(true);
            int tapeNum = itemFactory.getTapeNumber(item);
            String soundKey = switch (tapeNum) {
                case 2 -> "arquivo:anomaly.laugh";
                case 3 -> "arquivo:anomaly.wail";
                case 4 -> "arquivo:anomaly.sand_static";
                default -> "arquivo:anomaly.whisper_voice";
            };
            String transcript = switch (tapeNum) {
                case 2 -> "§8[fita_02] §7\"...eu ouvi aquela risada atras da porta de " + otherPlayer + "...\"";
                case 3 -> "§8[fita_03] §7\"...o lamento vinha debaixo da piramide de arenito...\"";
                case 4 -> "§8[fita_04] §7\"...a fotografia mostra alguem parado fora da base...\"";
                default -> "§8[fita_01] §7\"...eu nao aguento mais... nao deixe " + otherPlayer + " descer sozinho...\"";
            };
            player.playSound(player.getLocation(), soundKey, SoundCategory.AMBIENT, 0.95f, 1.0f);
            player.sendActionBar(TextUtil.plain(transcript));
        }
    }
}
