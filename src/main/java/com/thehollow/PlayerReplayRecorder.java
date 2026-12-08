package com.arquivo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight Replay-Mod style recorder that captures recent player movement frames
 * (x, y, z, yaw, pitch, sneaking) so the Villain / Mimic can replay real player paths.
 */
public class PlayerReplayRecorder {
    public record Frame(String worldName, double x, double y, double z, float yaw, float pitch, boolean sneaking) {
        public Location toLocation() {
            World w = Bukkit.getWorld(worldName);
            return w != null ? new Location(w, x, y, z, yaw, pitch) : null;
        }
    }

    private static final int MAX_FRAMES_PER_PLAYER = 36; // 18 seconds at 0.5s intervals
    private final Map<UUID, Deque<Frame>> recordings = new ConcurrentHashMap<>();
    private final Map<UUID, String> ownerNames = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public void sampleOnlinePlayers() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Location loc = p.getLocation();
            if (loc.getWorld() == null) continue;
            Deque<Frame> q = recordings.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
            ownerNames.put(p.getUniqueId(), p.getName());
            synchronized (q) {
                q.addLast(new Frame(loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ(),
                        loc.getYaw(), loc.getPitch(), p.isSneaking()));
                while (q.size() > MAX_FRAMES_PER_PLAYER) {
                    q.removeFirst();
                }
            }
        }
    }

    public List<Frame> getReplayFor(UUID uuid) {
        Deque<Frame> q = recordings.get(uuid);
        if (q == null) return List.of();
        synchronized (q) {
            return new ArrayList<>(q);
        }
    }

    public List<Frame> getAnyReplayInWorld(String worldName) {
        List<List<Frame>> valid = new ArrayList<>();
        for (Deque<Frame> q : recordings.values()) {
            synchronized (q) {
                if (q.size() >= 6 && q.peekFirst() != null && q.peekFirst().worldName().equals(worldName)) {
                    valid.add(new ArrayList<>(q));
                }
            }
        }
        if (valid.isEmpty()) return List.of();
        return valid.get(random.nextInt(valid.size()));
    }
}
