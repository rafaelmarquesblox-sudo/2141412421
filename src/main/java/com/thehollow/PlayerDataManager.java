package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDataManager {
    private final TheHollowPlugin plugin;
    private final RealTimeClock clock;
    private final File dataFolder;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    public PlayerDataManager(TheHollowPlugin plugin, RealTimeClock clock) {
        this.plugin = plugin;
        this.clock = clock;
        this.dataFolder = new File(plugin.getDataFolder(), "playerdata");
    }

    public PlayerData get(Player player) {
        return cache.computeIfAbsent(player.getUniqueId(), uuid ->
                PlayerData.load(dataFolder, uuid, player.getName(), clock.today()));
    }

    public void unload(UUID uuid) {
        PlayerData data = cache.remove(uuid);
        if (data != null) {
            YamlConfiguration snap = data.toYamlSnapshot();
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () ->
                    PlayerData.saveSnapshot(dataFolder, uuid, snap));
        }
    }

    public Map<UUID, YamlConfiguration> createSnapshots() {
        Map<UUID, YamlConfiguration> snapshots = new HashMap<>();
        for (Map.Entry<UUID, PlayerData> entry : cache.entrySet()) {
            snapshots.put(entry.getKey(), entry.getValue().toYamlSnapshot());
        }
        return snapshots;
    }

    public void saveSnapshots(Map<UUID, YamlConfiguration> snapshots) {
        for (Map.Entry<UUID, YamlConfiguration> entry : snapshots.entrySet()) {
            PlayerData.saveSnapshot(dataFolder, entry.getKey(), entry.getValue());
        }
    }

    public void saveAllSync() {
        saveSnapshots(createSnapshots());
    }

    public Collection<PlayerData> getAllLoaded() {
        return cache.values();
    }
}
