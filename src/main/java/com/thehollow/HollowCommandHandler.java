package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Dedicated CommandExecutor + TabCompleter for /hollow so every subcommand,
 * custom item, relic ID, painting variant, sound key, and player autocompletes cleanly!
 */
public class HollowCommandHandler implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = List.of(
            "status", "album", "missoes", "crafts", "collection", "comandos", "help",
            "setday", "event", "sound", "glitch", "stalker", "entity", "mimic", "build", "voice", "morse",
            "giveitem", "giverelic", "givepainting", "photo", "pyramid", "resetlimits", "reload"
    );
    private static final List<String> ITEM_OPTIONS = List.of(
            "totem", "compass", "lantern", "tape", "key", "photo", "scanner", "amulet", "camera", "seal", "blade"
    );
    private static final List<String> RELIC_IDS = List.of("1", "2", "3", "4", "5", "6", "7", "8", "9");
    private static final List<String> RELIC_MODES = List.of("photo", "book", "painting");
    private static final List<String> SOUND_OPTIONS = List.of("sand_static", "laugh", "wail", "whisper", "evil_laugh", "death_threat", "chase_theme");
    private static final List<String> ENTITY_OPTIONS = List.of("auto", "stalker", "miner", "lurker", "specter", "pale", "static", "red");
    private static final List<String> BUILD_OPTIONS = List.of("auto", "tunnel", "outpost", "sky", "trap", "inferno");
    private static final List<String> PAINTING_OPTIONS = List.of(
            "caverna_vazia", "piramide_meia_noite", "casa_observada",
            "corredor_profundo", "clareira_neblina", "registro_estatico",
            "memoria_01", "memoria_02", "memoria_03", "memoria_04", "memoria_05",
            "memoria_06", "memoria_07", "memoria_08", "memoria_09"
    );

    private final TheHollowPlugin plugin;
    private final RealTimeClock clock;
    private final SanityStageEngine stageEngine;
    private final PlayerRosterTracker roster;
    private final CustomItemFactory itemFactory;
    private final WorldPhotoRenderer photoRenderer;
    private final RelicGalleryEngine relicGallery;
    private final PlayerDataManager playerDataManager;
    private final PyramidArchitect pyramidArchitect;
    private final HollowBrain hollowBrain;
    private final MissionEngine missionEngine = new MissionEngine();
    private final CipherAndMorseEngine cipherEngine = new CipherAndMorseEngine();
    private ChunkGlitchEngine chunkGlitchEngine;
    private HollowStalkerEngine stalkerEngine;
    private EntityEvolutionEngine entityEvolutionEngine;
    private FakePlayerMimicEngine fakePlayerMimicEngine;
    private WorldCorruptionEngine worldCorruptionEngine;
    private VoiceAndChatMimicEngine voiceAndChatMimicEngine;

    public HollowCommandHandler(TheHollowPlugin plugin, RealTimeClock clock, SanityStageEngine stageEngine,
                                PlayerRosterTracker roster, CustomItemFactory itemFactory,
                                WorldPhotoRenderer photoRenderer, RelicGalleryEngine relicGallery,
                                PlayerDataManager playerDataManager, PyramidArchitect pyramidArchitect,
                                HollowBrain hollowBrain) {
        this.plugin = plugin;
        this.clock = clock;
        this.stageEngine = stageEngine;
        this.roster = roster;
        this.itemFactory = itemFactory;
        this.photoRenderer = photoRenderer;
        this.relicGallery = relicGallery;
        this.playerDataManager = playerDataManager;
        this.pyramidArchitect = pyramidArchitect;
        this.hollowBrain = hollowBrain;
    }

    @Override
    public void attachSpecialEngines(ChunkGlitchEngine cge, HollowStalkerEngine hse,
                                     EntityEvolutionEngine eee, FakePlayerMimicEngine fpme,
                                     WorldCorruptionEngine wce, VoiceAndChatMimicEngine vcme) {
        this.chunkGlitchEngine = cge;
        this.stalkerEngine = hse;
        this.entityEvolutionEngine = eee;
        this.fakePlayerMimicEngine = fpme;
        this.worldCorruptionEngine = wce;
        this.voiceAndChatMimicEngine = vcme;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || "help".equalsIgnoreCase(args[0]) || "comandos".equalsIgnoreCase(args[0])) {
            sendHelp(sender);
            return true;
        }
        String subCmd = args[0].toLowerCase();
        boolean isPublicSub = List.of("status", "album", "missoes", "crafts", "collection", "colecao", "help", "comandos").contains(subCmd);
        if (!isPublicSub && !sender.hasPermission("arquivo.admin")) {
            sender.sendMessage(TextUtil.plain("§cApenas admins (OP) podem usar /hollow " + subCmd + "."));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "status" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                int realDay = clock.computeRealDayNumber(data);
                SanityStageEngine.Stage stage = stageEngine.evaluate(data);
                String firstDate = clock.formatBrDate(data.getFirstJoinDate(clock.today()));
                String played = RealTimeClock.formatPlaytime(data.getPlaytimeSeconds());
                long now = System.currentTimeMillis();
                long remainSec = data.getLastEventTimestampMs() == 0
                        ? 0L
                        : Math.max(0L, (plugin.getConfig().getLong("anti-spam.min-seconds-between-events", 1200) * 1000L - (now - data.getLastEventTimestampMs())) / 1000L);
                long calmSec = data.getRemainingCalmSeconds(now);

                sender.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
                sender.sendMessage(TextUtil.plain("§4§lTHE HOLLOW v23 SLIM HELL §8- §f" + target.getName()));
                sender.sendMessage(TextUtil.plain("§7Fase Atual: " + stage.getColorCode() + stage.getLabel() + " §8| §7Dia Real: §4Dia " + realDay + " §8(" + firstDate + ")"));
                sender.sendMessage(TextUtil.plain("§7Tempo Jogado: §f" + played + " §8| §7Paranoia: §c" + String.format("%.1f", data.getParanoia()) + "%"));
                sender.sendMessage(TextUtil.plain("§7Livros IA: §e" + data.getUnlockedBooksCount() + "/5 §8| §7Reliquias: §6" + data.getDiscoveredRelicsCount() + "/9 §8| §7Fotos: §b" + data.getPhotosCapturedForPlayer() + "/3"));
                sender.sendMessage(TextUtil.plain("§7Piramides: §6" + data.getPyramidsSpawnedForPlayer() + "/1 §8(Mundo: " + pyramidArchitect.getTotalWorldPyramids() + "/" + plugin.getConfig().getInt("structures.max-pyramids-per-world", 2) + ")"));
                sender.sendMessage(TextUtil.plain("§7Jogadores Mapeados: §f" + roster.getFormattedPlayerList(6)));
                sender.sendMessage(TextUtil.plain("§7Anti-Spam: §a" + (remainSec / 60) + "m " + (remainSec % 60) + "s §8| §dProtecao Calma: §f" + calmSec + "s"));
                sender.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
            }
            case "missoes" -> {
                if (!(sender instanceof Player player)) return true;
                PlayerData data = playerDataManager.get(player);
                missionEngine.sendMissionsToPlayer(player, data, clock.computeRealDayNumber(data));
            }
            case "crafts" -> {
                sender.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
                sender.sendMessage(TextUtil.plain("§4§lCRAFTS DO THE HOLLOW v21"));
                sender.sendMessage(TextUtil.plain("§bLanterna Estatica: §74 Pepitas Ferro + 4 Redstone + 1 Lanterna das Almas"));
                sender.sendMessage(TextUtil.plain("§dAmuleto de Calma: §74 Pepitas Ouro + 4 Lapis + 1 Fragmento Ametista"));
                sender.sendMessage(TextUtil.plain("§fCamera Analogica: §75 Barras Ferro + 1 Redstone + 2 Painel Vidro + 1 Luneta"));
                sender.sendMessage(TextUtil.plain("§3Lamina de Estatica: §72 Redstone + 2 Fragmentos Eco + 1 Espada Ferro"));
                sender.sendMessage(TextUtil.plain("§6Selo [INCOMPLETO]: §74 Obsidiana + 4 Barras Ouro + 1 Fragmento Ametista"));
                sender.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
            }
            case "entity", "entidade" -> {
                if (entityEvolutionEngine == null) return true;
                String formArg = args.length >= 2 ? args[1].toLowerCase() : "auto";
                Player target = resolveTarget(sender, args, 2);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                int realDay = clock.computeRealDayNumber(data);
                EntityEvolutionEngine.EvolvedForm form = switch (formArg) {
                    case "stalker", "espreitador" -> EntityEvolutionEngine.EvolvedForm.DEEP_STALKER;
                    case "miner", "mineiro" -> EntityEvolutionEngine.EvolvedForm.POSSESSED_MINER;
                    case "lurker", "rastreador" -> EntityEvolutionEngine.EvolvedForm.DEEPSLATE_LURKER;
                    case "specter", "espectro" -> EntityEvolutionEngine.EvolvedForm.ECHO_SPECTER;
                    case "pale", "palido" -> EntityEvolutionEngine.EvolvedForm.PALE_WRAITH;
                    case "static", "estatico" -> EntityEvolutionEngine.EvolvedForm.STATIC_STALKER;
                    case "red", "vermelho" -> EntityEvolutionEngine.EvolvedForm.RED_MIMIC;
                    default -> entityEvolutionEngine.selectFormForChronology(realDay, target.getLocation().getBlockY() < 32);
                };
                entityEvolutionEngine.spawnEvolvedEntity(target, form, realDay);
                sender.sendMessage(TextUtil.plain("§4Entidade 3D invocada: §c" + form.getDisplayName() + " §7perto de §f" + target.getName()));
            }
            case "mimic", "fakeplayer" -> {
                if (fakePlayerMimicEngine == null) return true;
                Player victim = resolveTarget(sender, args, 1);
                if (victim == null) return true;
                String stolenNick = args.length >= 3 ? args[2] : null;
                PlayerData data = playerDataManager.get(victim);
                fakePlayerMimicEngine.spawnSkinTheftMimic(victim, stolenNick, clock.computeRealDayNumber(data));
                sender.sendMessage(TextUtil.plain("§cFake Player com roubo de skin invocado perto de §f" + victim.getName()));
            }
            case "build", "construir" -> {
                if (worldCorruptionEngine == null) return true;
                String bType = args.length >= 2 ? args[1].toLowerCase() : "auto";
                Player target = resolveTarget(sender, args, 2);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                worldCorruptionEngine.buildChronologicalAlteration(target, clock.computeRealDayNumber(data), bType);
                sender.sendMessage(TextUtil.plain("§cAlteracao de mundo (" + bType + ") executada perto de §f" + target.getName()));
            }
            case "voice", "voz" -> {
                if (voiceAndChatMimicEngine == null) return true;
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                voiceAndChatMimicEngine.triggerVoiceAndChatMimic(target, clock.computeRealDayNumber(data));
                sender.sendMessage(TextUtil.plain("§aImitacao de Voice Chat + IA enviada para §f" + target.getName()));
            }
            case "glitch" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null || chunkGlitchEngine == null) return true;
                chunkGlitchEngine.triggerClientChunkGlitch(target, true);
                sender.sendMessage(TextUtil.plain("§cGlitch visual de chunk disparado em §f" + target.getName()));
            }
            case "stalker" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null || stalkerEngine == null) return true;
                PlayerData data = playerDataManager.get(target);
                stalkerEngine.spawnReplayStalker(target, clock.computeRealDayNumber(data), true);
                sender.sendMessage(TextUtil.plain("§4O Observador (Replay) foi invocado perto de §f" + target.getName()));
            }
            case "morse" -> {
                String morse = cipherEngine.randomMorseTransmission();
                sender.sendMessage(TextUtil.plain("§f" + morse));
            }
            case "album" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(TextUtil.plain("§cApenas jogadores podem abrir o Album GUI."));
                    return true;
                }
                PlayerData data = playerDataManager.get(player);
                relicGallery.openRelicAlbumGui(player, data, stageEngine.evaluate(data), clock.computeRealDayNumber(data));
            }
            case "collection", "colecao" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                Set<Integer> found = data.getDiscoveredRelicsSnapshot();
                StringBuilder bar = new StringBuilder();
                for (int i = 1; i <= 9; i++) {
                    bar.append(found.contains(i) ? "§6[#0" + i + "] " : "§8[??] ");
                }
                sender.sendMessage(TextUtil.plain("§f" + target.getName() + " §7(" + found.size() + "/9):"));
                sender.sendMessage(TextUtil.plain(bar.toString().trim()));
            }
            case "setday" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.plain("§cUse: /hollow setday <1-365> [jogador]"));
                    return true;
                }
                int day;
                try {
                    day = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(TextUtil.plain("§cDia invalido."));
                    return true;
                }
                Player target = resolveTarget(sender, args, 2);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                data.setRealDayDirectly(clock.today(), day);
                data.setHollowLevel(Math.min(10, day - 1));
                hollowBrain.checkAndDeliverUniqueBooks(target, data);
                sender.sendMessage(TextUtil.plain("§7Dia Real de §f" + target.getName() + " §7ajustado para §4Dia " + clock.computeRealDayNumber(data)));
            }
            case "event" -> {
                int forcedCat = -1;
                Player target;
                if (args.length >= 2 && isInteger(args[1])) {
                    forcedCat = Integer.parseInt(args[1]);
                    target = resolveTarget(sender, args, 2);
                } else {
                    target = resolveTarget(sender, args, 1);
                    if (args.length >= 3 && isInteger(args[2])) {
                        forcedCat = Integer.parseInt(args[2]);
                    }
                }
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                String res = hollowBrain.triggerAnomaly(target, data, forcedCat, true);
                sender.sendMessage(TextUtil.plain("§7Teste manual em §f" + target.getName() + "§7: §c" + res));
            }
            case "sound", "som" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.plain("§cUse: /hollow sound <sand_static|laugh|wail|whisper> [jogador]"));
                    return true;
                }
                Player target = resolveTarget(sender, args, 2);
                if (target == null) return true;
                String soundKey = switch (args[1].toLowerCase()) {
                    case "sand_static", "areia", "static" -> "arquivo:anomaly.sand_static";
                    case "laugh", "risada" -> "arquivo:anomaly.laugh";
                    case "wail", "lamento" -> "arquivo:anomaly.wail";
                    case "whisper", "sussurro", "voz" -> "arquivo:anomaly.whisper_voice";
                    case "evil_laugh", "risada_maligna" -> "arquivo:inferno.evil_laugh";
                    case "death_threat", "ameaca", "vai_morrer" -> "arquivo:inferno.death_threat";
                    case "chase_theme", "musica", "perseguicao" -> "arquivo:inferno.chase_theme";
                    default -> null;
                };
                if (soundKey == null) {
                    sender.sendMessage(TextUtil.plain("§cSom invalido. Opcoes: sand_static, laugh, wail, whisper, evil_laugh, death_threat, chase_theme"));
                    return true;
                }
                target.playSound(target.getLocation(), soundKey, SoundCategory.AMBIENT, 1.0f, 1.0f);
                sender.sendMessage(TextUtil.plain("§aTocando som §f" + soundKey + " §apara §f" + target.getName()));
            }
            case "giveitem" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.plain("§cUse: /hollow giveitem <totem|compass|lantern|tape|key|photo|scanner|amulet|camera> [jogador]"));
                    return true;
                }
                Player target = resolveTarget(sender, args, 2);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                if ("photo".equalsIgnoreCase(args[1]) || "foto".equalsIgnoreCase(args[1])) {
                    int realDay = clock.computeRealDayNumber(data);
                    ItemStack photo = photoRenderer.captureWorldPhotograph(target.getLocation(), target.getName(), "CAPTURA_DIRETA", realDay);
                    if (photo != null) target.getInventory().addItem(photo);
                    sender.sendMessage(TextUtil.plain("§aFotografia do mundo entregue para §f" + target.getName()));
                    return true;
                }
                String other = roster.getOtherPlayerName(target.getName());
                ItemStack stack = itemFactory.createByName(args[1], other);
                if (stack == null) {
                    sender.sendMessage(TextUtil.plain("§cItem invalido. Opcoes: totem, compass, lantern, tape, key, photo, scanner, amulet, camera"));
                    return true;
                }
                target.getInventory().addItem(stack);
                sender.sendMessage(TextUtil.plain("§aItem entregue para §f" + target.getName()));
            }
            case "giverelic" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.plain("§cUse: /hollow giverelic <1-9> <photo|book|painting> [jogador]"));
                    return true;
                }
                int relicId;
                try {
                    relicId = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(TextUtil.plain("§cInforme um numero de 1 a 9."));
                    return true;
                }
                if (relicId < 1 || relicId > 9) {
                    sender.sendMessage(TextUtil.plain("§cInforme um numero de 1 a 9."));
                    return true;
                }
                String mode = args[2].toLowerCase();
                Player target = resolveTarget(sender, args, 3);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                int realDay = clock.computeRealDayNumber(data);

                switch (mode) {
                    case "photo", "foto" -> {
                        ItemStack stack = photoRenderer.renderRareRelicPhoto(target.getWorld(), relicId, target.getName(), realDay);
                        if (stack != null) target.getInventory().addItem(stack);
                        data.markRelicDiscovered(relicId);
                        sender.sendMessage(TextUtil.plain("§6Fotografia Perdida #0" + relicId + " entregue para §f" + target.getName()));
                    }
                    case "book", "livro" -> {
                        ItemStack stack = relicGallery.createIllustratedCodex(relicId, target.getName(), realDay);
                        target.getInventory().addItem(stack);
                        data.markRelicDiscovered(relicId);
                        sender.sendMessage(TextUtil.plain("§6Codice Ilustrado #0" + relicId + " entregue para §f" + target.getName()));
                    }
                    case "painting", "quadro" -> {
                        Block targetBlock = target.getTargetBlockExact(6);
                        if (targetBlock == null) {
                            sender.sendMessage(TextUtil.plain("§cOlhe para uma parede solida a ate 6 blocos."));
                            return true;
                        }
                        BlockFace face = target.getFacing().getOppositeFace();
                        Block placeAt = targetBlock.getRelative(face);
                        boolean ok = pyramidArchitect.trySpawnCustomPainting(target.getWorld(), placeAt.getX(), placeAt.getY(), placeAt.getZ(), face, relicGallery.getPaintingKey(relicId));
                        if (ok) data.markRelicDiscovered(relicId);
                        sender.sendMessage(TextUtil.plain(ok
                                ? "§6Quadro Raro memoria_0" + relicId + " fixado na parede!"
                                : "§cEspaco insuficiente na parede (precisa de parede 2x2 livre)."));
                    }
                    default -> sender.sendMessage(TextUtil.plain("§cModo invalido. Use: photo, book ou painting"));
                }
            }
            case "givepainting" -> {
                if (!(sender instanceof Player player)) return true;
                String artId = args.length >= 2 ? args[1].toLowerCase() : "caverna_vazia";
                if (!artId.contains(":")) artId = "arquivo:" + artId;
                Block targetBlock = player.getTargetBlockExact(6);
                if (targetBlock == null) {
                    sender.sendMessage(TextUtil.plain("§cOlhe para uma parede solida a ate 6 blocos."));
                    return true;
                }
                BlockFace face = player.getFacing().getOppositeFace();
                Block placeAt = targetBlock.getRelative(face);
                boolean ok = pyramidArchitect.trySpawnCustomPainting(player.getWorld(), placeAt.getX(), placeAt.getY(), placeAt.getZ(), face, artId);
                sender.sendMessage(TextUtil.plain(ok
                        ? "§aQuadro fixado (" + artId + ")!"
                        : "§cEspaco insuficiente na parede (precisa de parede 2x2 ou 3x2 livre)."));
            }
            case "photo" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                PlayerData data = playerDataManager.get(target);
                int realDay = clock.computeRealDayNumber(data);
                hollowBrain.deliverWorldSurveillancePhoto(target, data, realDay);
                sender.sendMessage(TextUtil.plain("§aFotografia de vigilancia do mundo gerada para §f" + target.getName()));
            }
            case "pyramid" -> {
                if (!(sender instanceof Player player)) return true;
                PlayerData data = playerDataManager.get(player);
                int realDay = clock.computeRealDayNumber(data);
                boolean built = pyramidArchitect.buildMonumentPyramid(
                        player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(20)),
                        player.getName(), realDay, clock.formatBrDate(clock.today()));
                sender.sendMessage(TextUtil.plain(built
                        ? "§aPiramide Monumental construida a 20 blocos a frente!"
                        : "§cTerreno invalido aqui (agua/lava/altura)."));
            }
            case "resetlimits" -> {
                Player target = resolveTarget(sender, args, 1);
                if (target != null) {
                    playerDataManager.get(target).resetLimits(clock.today());
                }
                pyramidArchitect.clearAll();
                sender.sendMessage(TextUtil.plain("§aDias reais, livros, reliquias, fotos, piramides e cooldowns resetados."));
            }
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage(TextUtil.plain("§aConfiguracao recarregada."));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
        sender.sendMessage(TextUtil.plain("§4§lTHE HOLLOW v23 SLIM HELL §8- §7Comandos"));
        sender.sendMessage(TextUtil.plain("§c/hollow status §8- §7Painel de fase, dia real e paranoia"));
        sender.sendMessage(TextUtil.plain("§c/hollow album §8| §c/hollow missoes §8| §c/hollow crafts"));
        sender.sendMessage(TextUtil.plain("§c/hollow entity <stalker|miner|lurker|specter|pale|static> §8| §c/hollow mimic [alvo] [nick]"));
        sender.sendMessage(TextUtil.plain("§c/hollow build <tunnel|outpost|sky|trap|inferno> §8| §c/hollow voice §8| §c/hollow glitch §8| §c/hollow morse"));
        sender.sendMessage(TextUtil.plain("§c/hollow giverelic <1-9> <photo|book|painting> §8- §7Testa reliquias"));
        sender.sendMessage(TextUtil.plain("§c/hollow giveitem <item> §8- §7totem, compass, lantern, tape, key, scanner, amulet, camera"));
        sender.sendMessage(TextUtil.plain("§c/hollow givepainting <nome> §8- §7Fixa um dos 15 quadros na parede"));
        sender.sendMessage(TextUtil.plain("§c/hollow photo §8- §7Tira fotografia granulada do seu mundo"));
        sender.sendMessage(TextUtil.plain("§c/hollow sound <sand_static|laugh|wail|whisper> §8- §7Testa os 4 sons"));
        sender.sendMessage(TextUtil.plain("§c/hollow event [0-11] §8- §7Forca uma anomalia (0 a 11)"));
        sender.sendMessage(TextUtil.plain("§c/hollow pyramid §8| §c/hollow setday <dia> §8| §c/hollow reload"));
        sender.sendMessage(TextUtil.plain("§8§m----------------------------------------"));
    }

    private Player resolveTarget(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            Player found = Bukkit.getPlayer(args[index]);
            if (found == null) {
                sender.sendMessage(TextUtil.plain("§cJogador '" + args[index] + "' nao encontrado."));
            }
            return found;
        }
        if (sender instanceof Player p) return p;
        sender.sendMessage(TextUtil.plain("§cInforme o nome de um jogador online."));
        return null;
    }

    private boolean isInteger(String s) {
        try {
            Integer.parseInt(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> visible = sender.hasPermission("arquivo.admin")
                    ? SUBCOMMANDS
                    : List.of("status", "album", "missoes", "crafts", "collection", "comandos", "help");
            return filterPrefix(visible, args[0]);
        }
        if (!sender.hasPermission("arquivo.admin")) return List.of();
        String sub = args[0].toLowerCase();
        if (args.length == 2) {
            return switch (sub) {
                case "giveitem" -> filterPrefix(ITEM_OPTIONS, args[1]);
                case "giverelic" -> filterPrefix(RELIC_IDS, args[1]);
                case "givepainting" -> filterPrefix(PAINTING_OPTIONS, args[1]);
                case "sound", "som" -> filterPrefix(SOUND_OPTIONS, args[1]);
                case "entity", "entidade" -> filterPrefix(ENTITY_OPTIONS, args[1]);
                case "build", "construir" -> filterPrefix(BUILD_OPTIONS, args[1]);
                case "event" -> {
                    List<String> opts = new ArrayList<>();
                    for (int i = 0; i < HollowBrain.ACTION_COUNT; i++) opts.add(String.valueOf(i));
                    opts.addAll(getOnlinePlayerNames());
                    yield filterPrefix(opts, args[1]);
                }
                case "setday" -> filterPrefix(List.of("1", "3", "5", "8", "12"), args[1]);
                case "status", "collection", "colecao", "photo", "resetlimits" -> filterPrefix(getOnlinePlayerNames(), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            if ("giverelic".equals(sub)) return filterPrefix(RELIC_MODES, args[2]);
            if (List.of("giveitem", "sound", "som", "entity", "entidade", "build", "construir", "mimic", "fakeplayer", "setday", "event").contains(sub)) {
                return filterPrefix(getOnlinePlayerNames(), args[2]);
            }
        }
        if (args.length == 4 && "giverelic".equals(sub)) {
            return filterPrefix(getOnlinePlayerNames(), args[3]);
        }
        return List.of();
    }

    private List<String> getOnlinePlayerNames() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        return names;
    }

    private List<String> filterPrefix(List<String> options, String prefix) {
        String lower = prefix.toLowerCase();
        List<String> out = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase().startsWith(lower)) out.add(opt);
        }
        return out;
    }
}
