package com.arquivo;

/**
 * Evaluates a player's current psychological horror phase based on Real-Life Day,
 * accumulated paranoia, and late-night real-world hours without breaking anti-spam rules.
 */
public class SanityStageEngine {
    public enum Stage {
        SILENCIO(0, "FASE 0 // SILENCIO", "§8", 0.5),
        ECOS(1, "FASE 1 // ECOS", "§7", 1.0),
        VIGILANCIA(2, "FASE 2 // VIGILANCIA", "§c", 1.25),
        RUPTURA(3, "FASE 3 // RUPTURA", "§4", 1.5);

        private final int tier;
        private final String label;
        private final String colorCode;
        private final double intensityMultiplier;

        Stage(int tier, String label, String colorCode, double intensityMultiplier) {
            this.tier = tier;
            this.label = label;
            this.colorCode = colorCode;
            this.intensityMultiplier = intensityMultiplier;
        }

        public int getTier() { return tier; }
        public String getLabel() { return label; }
        public String getColorCode() { return colorCode; }
        public double getIntensityMultiplier() { return intensityMultiplier; }
    }

    private final TheHollowPlugin plugin;
    private final RealTimeClock clock;

    public SanityStageEngine(TheHollowPlugin plugin, RealTimeClock clock) {
        this.plugin = plugin;
        this.clock = clock;
    }

    public Stage evaluate(PlayerData data) {
        int realDay = clock.computeRealDayNumber(data);
        long day1SilentSec = plugin.getConfig().getLong("anti-spam.day-1-silent-seconds", 3600);
        if (realDay <= 1 && data.getPlaytimeSeconds() < day1SilentSec) {
            return Stage.SILENCIO;
        }
        double paranoia = data.getParanoia();
        boolean lateNight = clock.isLateNightRealTime();

        if ((realDay >= 5 && paranoia >= 55.0) || (realDay >= 3 && lateNight && paranoia >= 65.0)) {
            return Stage.RUPTURA;
        }
        if (realDay >= 2 || paranoia >= 25.0) {
            return Stage.VIGILANCIA;
        }
        return Stage.ECOS;
    }
}
