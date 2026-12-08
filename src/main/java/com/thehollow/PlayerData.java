package com.arquivo;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public class PlayerData {
    private final UUID uuid;
    private String playerName;

    // Real-Life Calendar Tracking
    private LocalDate firstJoinDate;
    private final Set<String> distinctLoginDates = new HashSet<>();

    // Progression & Tension
    private int hollowLevel;
    private double paranoia;
    private long playtimeSeconds;

    // Anti-spam & Calm Amulet protection
    private long sessionJoinTimestampMs;
    private long lastEventTimestampMs;
    private long lastRelicDropTimestampMs;
    private long calmProtectedUntilMs;
    private int lastCategoryUsed;
    private final List<Long> recentEventTimestampsMs = new ArrayList<>();

    // One-time milestones, 9 Rare Relics collection & strict structure limits
    private final Set<Integer> unlockedBooks = new HashSet<>();
    private final List<Integer> pendingChestBooks = new ArrayList<>();
    private final Set<Integer> discoveredRelics = new TreeSet<>();
    private int pyramidsSpawnedForPlayer;
    private int photosCapturedForPlayer;
    private String lastBookSummary;

    // Behavioral mapping & Q-Learning state
    private int chestsOpened;
    private int blocksBroken;
    private int cavesVisited;
    private String lastBaseCoords;
    private String baseWorldName;
    private int baseX;
    private int baseY;
    private int baseZ;
    private boolean hasKnownBase;
    private String lastQState;
    private int lastQAction;
    private final Map<String, double[]> qTable = new HashMap<>();

    public PlayerData(UUID uuid, String playerName, LocalDate today) {
        this.uuid = uuid;
        this.playerName = playerName;
        this.firstJoinDate = today;
        this.distinctLoginDates.add(today.toString());
        this.hollowLevel = 0;
        this.paranoia = 0.0;
        this.playtimeSeconds = 0L;
        this.sessionJoinTimestampMs = System.currentTimeMillis();
        this.lastEventTimestampMs = 0L;
        this.lastRelicDropTimestampMs = 0L;
        this.calmProtectedUntilMs = 0L;
        this.lastCategoryUsed = -1;
        this.pyramidsSpawnedForPlayer = 0;
        this.photosCapturedForPlayer = 0;
        this.lastBookSummary = "nenhum registro anterior";
        this.chestsOpened = 0;
        this.blocksBroken = 0;
        this.cavesVisited = 0;
        this.lastBaseCoords = "desconhecida";
        this.baseWorldName = "world";
        this.hasKnownBase = false;
        this.lastQState = null;
        this.lastQAction = -1;
    }

    public UUID getUuid() { return uuid; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }

    public LocalDate getFirstJoinDate(LocalDate fallback) {
        if (firstJoinDate == null) firstJoinDate = fallback;
        return firstJoinDate;
    }

    public void setRealDayDirectly(LocalDate today, int targetDay) {
        int clamped = Math.max(1, Math.min(365, targetDay));
        this.firstJoinDate = today.minusDays(clamped - 1L);
        while (this.distinctLoginDates.size() < clamped) {
            this.distinctLoginDates.add(today.minusDays(this.distinctLoginDates.size()).toString());
        }
    }

    public void registerRealLoginDate(LocalDate date) {
        if (firstJoinDate == null) firstJoinDate = date;
        distinctLoginDates.add(date.toString());
    }

    public int getDistinctRealDaysCount() { return Math.max(1, distinctLoginDates.size()); }

    public int getHollowLevel() { return hollowLevel; }
    public void setHollowLevel(int level) { this.hollowLevel = Math.max(0, Math.min(10, level)); }

    public double getParanoia() { return paranoia; }
    public void addParanoia(double amount) {
        this.paranoia = Math.max(0.0, Math.min(100.0, this.paranoia + amount));
    }

    public long getPlaytimeSeconds() { return playtimeSeconds; }
    public void addPlaytimeSeconds(long seconds) { this.playtimeSeconds += seconds; }

    public long getSessionJoinTimestampMs() { return sessionJoinTimestampMs; }
    public void resetSessionJoinTimestamp() { this.sessionJoinTimestampMs = System.currentTimeMillis(); }

    public long getLastEventTimestampMs() { return lastEventTimestampMs; }
    public void setLastEventTimestampMs(long ts) { this.lastEventTimestampMs = ts; }

    public long getLastRelicDropTimestampMs() { return lastRelicDropTimestampMs; }
    public void setLastRelicDropTimestampMs(long ts) { this.lastRelicDropTimestampMs = ts; }

    public boolean isCalmProtected(long nowMs) { return nowMs < calmProtectedUntilMs; }
    public void setCalmProtectionSeconds(long durationSeconds) {
        this.calmProtectedUntilMs = System.currentTimeMillis() + (durationSeconds * 1000L);
    }
    public long getRemainingCalmSeconds(long nowMs) {
        return Math.max(0L, (calmProtectedUntilMs - nowMs) / 1000L);
    }

    public int getLastCategoryUsed() { return lastCategoryUsed; }
    public void setLastCategoryUsed(int cat) { this.lastCategoryUsed = cat; }

    public void recordEventTimestamp(long nowMs) {
        this.lastEventTimestampMs = nowMs;
        recentEventTimestampsMs.add(nowMs);
        long oneHourAgo = nowMs - 3_600_000L;
        recentEventTimestampsMs.removeIf(t -> t < oneHourAgo);
    }

    public int getEventsInLastHour(long nowMs) {
        long oneHourAgo = nowMs - 3_600_000L;
        recentEventTimestampsMs.removeIf(t -> t < oneHourAgo);
        return recentEventTimestampsMs.size();
    }

    public boolean hasUnlockedBook(int bookNumber) { return unlockedBooks.contains(bookNumber); }
    public void markBookUnlocked(int bookNumber) { unlockedBooks.add(bookNumber); }
    public int getUnlockedBooksCount() { return unlockedBooks.size(); }
    public synchronized void queueBookForChest(int bookNumber) {
        if (!pendingChestBooks.contains(bookNumber)) pendingChestBooks.add(bookNumber);
    }
    public synchronized Integer pollNextPendingChestBook() {
        return pendingChestBooks.isEmpty() ? null : pendingChestBooks.remove(0);
    }
    public synchronized int getPendingChestBooksCount() { return pendingChestBooks.size(); }

    public boolean hasDiscoveredRelic(int relicId) { return discoveredRelics.contains(relicId); }
    public void markRelicDiscovered(int relicId) {
        if (relicId >= 1 && relicId <= 9) discoveredRelics.add(relicId);
    }
    public int getDiscoveredRelicsCount() { return discoveredRelics.size(); }
    public Set<Integer> getDiscoveredRelicsSnapshot() { return new TreeSet<>(discoveredRelics); }

    public String getLastBookSummary() { return lastBookSummary; }
    public void setLastBookSummary(String summary) {
        if (summary != null && !summary.isBlank()) {
            this.lastBookSummary = summary.length() > 140 ? summary.substring(0, 140) : summary;
        }
    }

    public int getPyramidsSpawnedForPlayer() { return pyramidsSpawnedForPlayer; }
    public void incrementPyramidsSpawned() { this.pyramidsSpawnedForPlayer++; }

    public int getPhotosCapturedForPlayer() { return photosCapturedForPlayer; }
    public void incrementPhotosCaptured() { this.photosCapturedForPlayer++; }

    public void resetLimits(LocalDate today) {
        this.pyramidsSpawnedForPlayer = 0;
        this.photosCapturedForPlayer = 0;
        this.unlockedBooks.clear();
        this.pendingChestBooks.clear();
        this.discoveredRelics.clear();
        this.lastEventTimestampMs = 0L;
        this.lastRelicDropTimestampMs = 0L;
        this.calmProtectedUntilMs = 0L;
        this.recentEventTimestampsMs.clear();
        this.firstJoinDate = today;
        this.distinctLoginDates.clear();
        this.distinctLoginDates.add(today.toString());
        this.lastBookSummary = "nenhum registro anterior";
    }

    public int getChestsOpened() { return chestsOpened; }
    public void incrementChestsOpened() { this.chestsOpened++; }

    public int getBlocksBroken() { return blocksBroken; }
    public void incrementBlocksBroken() { this.blocksBroken++; }

    public int getCavesVisited() { return cavesVisited; }
    public void incrementCavesVisited() { this.cavesVisited++; }

    public String getLastBaseCoords() { return lastBaseCoords; }
    public boolean hasKnownBase() { return hasKnownBase; }
    public String getBaseWorldName() { return baseWorldName; }
    public int getBaseX() { return baseX; }
    public int getBaseY() { return baseY; }
    public int getBaseZ() { return baseZ; }

    public void updateBaseLocation(Location loc) {
        if (loc != null && loc.getWorld() != null) {
            this.baseWorldName = loc.getWorld().getName();
            this.baseX = loc.getBlockX();
            this.baseY = loc.getBlockY();
            this.baseZ = loc.getBlockZ();
            this.hasKnownBase = true;
            this.lastBaseCoords = baseWorldName + " (" + baseX + ", " + baseY + ", " + baseZ + ")";
        }
    }

    public double[] getQValues(String state, int actionCount) {
        double[] arr = qTable.computeIfAbsent(state, k -> new double[actionCount]);
        if (arr.length < actionCount) {
            double[] resized = new double[actionCount];
            System.arraycopy(arr, 0, resized, 0, arr.length);
            qTable.put(state, resized);
            return resized;
        }
        return arr;
    }

    public void recordQDecision(String state, int action) {
        this.lastQState = state;
        this.lastQAction = action;
    }

    public void rewardLastDecision(double reward, String nextState, int actionCount, double alpha, double gamma) {
        if (lastQState == null || lastQAction < 0 || lastQAction >= actionCount) return;
        double[] currentQ = getQValues(lastQState, actionCount);
        double[] nextQ = getQValues(nextState, actionCount);
        double maxNext = 0.0;
        for (double v : nextQ) {
            if (v > maxNext) maxNext = v;
        }
        currentQ[lastQAction] = currentQ[lastQAction] + alpha * (reward + gamma * maxNext - currentQ[lastQAction]);
    }

    public synchronized YamlConfiguration toYamlSnapshot() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("name", playerName);
        cfg.set("first-join-date", firstJoinDate != null ? firstJoinDate.toString() : LocalDate.now().toString());
        cfg.set("distinct-login-dates", new ArrayList<>(distinctLoginDates));
        cfg.set("hollow-level", hollowLevel);
        cfg.set("paranoia", paranoia);
        cfg.set("playtime-seconds", playtimeSeconds);
        cfg.set("last-event-ms", lastEventTimestampMs);
        cfg.set("last-relic-ms", lastRelicDropTimestampMs);
        cfg.set("calm-until-ms", calmProtectedUntilMs);
        cfg.set("last-category", lastCategoryUsed);
        cfg.set("unlocked-books", new ArrayList<>(unlockedBooks));
        cfg.set("pending-chest-books", new ArrayList<>(pendingChestBooks));
        cfg.set("discovered-relics", new ArrayList<>(discoveredRelics));
        cfg.set("last-book-summary", lastBookSummary);
        cfg.set("pyramids-spawned", pyramidsSpawnedForPlayer);
        cfg.set("photos-captured", photosCapturedForPlayer);
        cfg.set("chests-opened", chestsOpened);
        cfg.set("blocks-broken", blocksBroken);
        cfg.set("caves-visited", cavesVisited);
        cfg.set("last-base", lastBaseCoords);
        cfg.set("has-known-base", hasKnownBase);
        cfg.set("base-world", baseWorldName);
        cfg.set("base-x", baseX);
        cfg.set("base-y", baseY);
        cfg.set("base-z", baseZ);
        for (Map.Entry<String, double[]> entry : qTable.entrySet()) {
            List<Double> vals = new ArrayList<>();
            for (double d : entry.getValue()) vals.add(d);
            cfg.set("q-table." + entry.getKey(), vals);
        }
        return cfg;
    }

    public static void saveSnapshot(File folder, UUID uuid, YamlConfiguration cfg) {
        if (!folder.exists()) folder.mkdirs();
        File file = new File(folder, uuid.toString() + ".yml");
        try {
            cfg.save(file);
        } catch (IOException ignored) {
        }
    }

    public static PlayerData load(File folder, UUID uuid, String playerName, LocalDate today) {
        PlayerData data = new PlayerData(uuid, playerName, today);
        File file = new File(folder, uuid.toString() + ".yml");
        if (!file.exists()) return data;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        String savedFirst = cfg.getString("first-join-date", today.toString());
        try {
            data.firstJoinDate = LocalDate.parse(savedFirst);
        } catch (Exception e) {
            data.firstJoinDate = today;
        }
        List<String> dates = cfg.getStringList("distinct-login-dates");
        if (!dates.isEmpty()) {
            data.distinctLoginDates.clear();
            data.distinctLoginDates.addAll(dates);
        }
        data.distinctLoginDates.add(today.toString());
        data.setHollowLevel(cfg.getInt("hollow-level", 0));
        data.paranoia = cfg.getDouble("paranoia", 0.0);
        data.playtimeSeconds = cfg.getLong("playtime-seconds", 0L);
        data.lastEventTimestampMs = cfg.getLong("last-event-ms", 0L);
        data.lastRelicDropTimestampMs = cfg.getLong("last-relic-ms", 0L);
        data.calmProtectedUntilMs = cfg.getLong("calm-until-ms", 0L);
        data.lastCategoryUsed = cfg.getInt("last-category", -1);
        for (int b : cfg.getIntegerList("unlocked-books")) data.unlockedBooks.add(b);
        data.pendingChestBooks.addAll(cfg.getIntegerList("pending-chest-books"));
        for (int r : cfg.getIntegerList("discovered-relics")) {
            if (r >= 1 && r <= 9) data.discoveredRelics.add(r);
        }
        data.lastBookSummary = cfg.getString("last-book-summary", "nenhum registro anterior");
        data.pyramidsSpawnedForPlayer = cfg.getInt("pyramids-spawned", 0);
        data.photosCapturedForPlayer = cfg.getInt("photos-captured", 0);
        data.chestsOpened = cfg.getInt("chests-opened", 0);
        data.blocksBroken = cfg.getInt("blocks-broken", 0);
        data.cavesVisited = cfg.getInt("caves-visited", 0);
        data.lastBaseCoords = cfg.getString("last-base", "desconhecida");
        data.hasKnownBase = cfg.getBoolean("has-known-base", false);
        data.baseWorldName = cfg.getString("base-world", "world");
        data.baseX = cfg.getInt("base-x", 0);
        data.baseY = cfg.getInt("base-y", 64);
        data.baseZ = cfg.getInt("base-z", 0);
        ConfigurationSection qSec = cfg.getConfigurationSection("q-table");
        if (qSec != null) {
            for (String key : qSec.getKeys(false)) {
                List<Double> list = qSec.getDoubleList(key);
                if (!list.isEmpty()) {
                    double[] arr = new double[list.size()];
                    for (int i = 0; i < list.size(); i++) arr[i] = list.get(i);
                    data.qTable.put(key, arr);
                }
            }
        }
        return data;
    }
}
