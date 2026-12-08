package com.arquivo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

public class RealTimeClock {
    public static final DateTimeFormatter BR_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter BR_DATETIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final TheHollowPlugin plugin;

    public RealTimeClock(TheHollowPlugin plugin) {
        this.plugin = plugin;
    }

    public ZoneId getZoneId() {
        String tz = plugin.getConfig().getString("real-time.timezone", "America/Sao_Paulo");
        try {
            return ZoneId.of(tz);
        } catch (Exception e) {
            return ZoneId.systemDefault();
        }
    }

    public LocalDate today() {
        return LocalDate.now(getZoneId());
    }

    public LocalDateTime now() {
        return LocalDateTime.now(getZoneId());
    }

    public String formatBrDate(LocalDate date) {
        return date != null ? date.format(BR_DATE_FMT) : "--/--/----";
    }

    public String formatBrNow() {
        return now().format(BR_DATETIME_FMT);
    }

    public int computeRealDayNumber(PlayerData data) {
        String mode = plugin.getConfig().getString("real-time.counting-mode", "CALENDAR");
        if ("ACTIVE_DAYS".equalsIgnoreCase(mode)) {
            return Math.max(1, data.getDistinctRealDaysCount());
        }
        LocalDate firstJoin = data.getFirstJoinDate(today());
        long daysBetween = ChronoUnit.DAYS.between(firstJoin, today());
        return (int) Math.max(1L, daysBetween + 1L);
    }

    public boolean isLateNightRealTime() {
        if (!plugin.getConfig().getBoolean("real-time.late-night-atmosphere.enabled", true)) {
            return false;
        }
        int hour = now().getHour();
        int start = plugin.getConfig().getInt("real-time.late-night-atmosphere.start-hour", 0);
        int end = plugin.getConfig().getInt("real-time.late-night-atmosphere.end-hour", 4);
        if (start <= end) {
            return hour >= start && hour < end;
        }
        return hour >= start || hour < end;
    }

    public static String formatPlaytime(long totalSeconds) {
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        return hours + "h " + minutes + "m";
    }
}
