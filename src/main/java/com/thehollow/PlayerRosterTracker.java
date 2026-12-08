package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tracks all real players who have joined the server so Arquivo can weave
 * their names into whispers, signs, books, photographs, rare relics, and pyramids.
 */
public class PlayerRosterTracker {
    private final TheHollowPlugin plugin;
    private final File file;
    private final Set<String> knownPlayers = new LinkedHashSet<>();
    private final Random random = new Random();

    public PlayerRosterTracker(TheHollowPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "player_roster.yml");
        load();
    }

    public synchronized void load() {
        knownPlayers.clear();
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        knownPlayers.addAll(cfg.getStringList("players"));
    }

    public synchronized List<String> snapshotPlayers() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            knownPlayers.add(p.getName());
        }
        return new ArrayList<>(knownPlayers);
    }

    public void saveSnapshot(List<String> snapshot) {
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("players", snapshot);
        try {
            cfg.save(file);
        } catch (IOException ignored) {
        }
    }

    public void save() {
        saveSnapshot(snapshotPlayers());
    }

    public synchronized void registerPlayer(String name) {
        if (name != null && !name.isBlank() && knownPlayers.add(name)) {
            List<String> snap = new ArrayList<>(knownPlayers);
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> saveSnapshot(snap));
        }
    }

    public List<String> getAllKnownPlayers() {
        return snapshotPlayers();
    }

    public String getOtherPlayerName(String excludeName) {
        List<String> candidates = new ArrayList<>();
        for (String name : getAllKnownPlayers()) {
            if (!name.equalsIgnoreCase(excludeName)) {
                candidates.add(name);
            }
        }
        if (candidates.isEmpty()) {
            return excludeName;
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    public String getFormattedPlayerList(int maxNames) {
        List<String> all = getAllKnownPlayers();
        if (all.isEmpty()) return "nenhum";
        List<String> sub = all.subList(0, Math.min(maxNames, all.size()));
        return String.join(", ", sub);
    }
}
