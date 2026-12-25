package com.rudra.rudycartassistant;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;

public final class AssistantStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path STORE_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("rudycartassistant_stats.json");
    private static final int MAX_HISTORY = 20;

    public static final class SessionRecord {
        public long startedAtMs;
        public long elapsedSeconds;
        public int xbowCarts;
        public int instaCarts;
        public int shotsFired;
        public int totemReloads;
        public int totemRefillTicksTotal;
        public int totemRefillSamples;
        public int blastBlocked;
        public int currentStreak;
        public int bestStreak;

        public int totalCarts() {
            return xbowCarts + instaCarts;
        }

        public double cartsPerMinute() {
            if (elapsedSeconds <= 0) return 0.0;
            return totalCarts() / (elapsedSeconds / 60.0);
        }

        public double avgTotemTicks() {
            if (totemRefillSamples <= 0) return 0.0;
            return (double) totemRefillTicksTotal / totemRefillSamples;
        }

        public double blockRate() {
            int attempts = totalCarts() + blastBlocked;
            if (attempts <= 0) return 0.0;
            return (double) blastBlocked / attempts;
        }
    }

    public static final class SaveData {
        public int allTimeCarts;
        public int allTimeXbow;
        public int allTimeInsta;
        public int allTimeShots;
        public int allTimeTotems;
        public int allTimeBlastBlocked;
        public long allTimeSeconds;
        public double bestCartsPerMin;
        public int bestStreak;
        public List<SessionRecord> history = new ArrayList<>();
    }

    private static SaveData data = new SaveData();
    private static SessionRecord activeSession = null;
    private static boolean active = false;

    private AssistantStore() {}

    public static void load() {
        if (Files.exists(STORE_PATH)) {
            try {
                SaveData loaded = GSON.fromJson(Files.readString(STORE_PATH), SaveData.class);
                if (loaded != null) {
                    if (loaded.history == null) loaded.history = new ArrayList<>();
                    data = loaded;
                }
            } catch (Exception ignored) {
                data = new SaveData();
            }
        }
    }

    public static void save() {
        try {
            Files.createDirectories(STORE_PATH.getParent());
            Files.writeString(STORE_PATH, GSON.toJson(data));
        } catch (IOException ignored) {
        }
    }

    public static SaveData getData() { return data; }
    public static boolean isActive() { return active && activeSession != null; }

    public static SessionRecord getFocusSession() {
        if (activeSession != null) return activeSession;
        if (!data.history.isEmpty()) return data.history.get(data.history.size() - 1);
        return null;
    }

    public static SessionRecord getPreviousSession() {
        int size = data.history.size();
        if (activeSession != null) return size >= 1 ? data.history.get(size - 1) : null;
        return size >= 2 ? data.history.get(size - 2) : null;
    }

    public static boolean hasAnyData() {
        return activeSession != null || !data.history.isEmpty() || data.allTimeCarts > 0;
    }

    public static void startSession() {
        activeSession = new SessionRecord();
        activeSession.startedAtMs = System.currentTimeMillis();
        active = true;
    }

    public static void endSession() {
        if (!isActive()) return;
        SessionRecord finished = activeSession;
        active = false;

        data.allTimeCarts += finished.totalCarts();
        data.allTimeXbow += finished.xbowCarts;
        data.allTimeInsta += finished.instaCarts;
        data.allTimeShots += finished.shotsFired;
        data.allTimeTotems += finished.totemReloads;
        data.allTimeBlastBlocked += finished.blastBlocked;
        data.allTimeSeconds += finished.elapsedSeconds;

        double cpm = finished.cartsPerMinute();
        if (cpm > data.bestCartsPerMin) data.bestCartsPerMin = cpm;
        if (finished.bestStreak > data.bestStreak) data.bestStreak = finished.bestStreak;

        if (finished.totalCarts() > 0 || finished.shotsFired > 0 || finished.blastBlocked > 0 || finished.elapsedSeconds >= 5) {
            data.history.add(finished);
            while (data.history.size() > MAX_HISTORY) data.history.remove(0);
        }

        activeSession = null;
        save();
    }

    public static void tickOneSecond() {
        if (isActive()) activeSession.elapsedSeconds++;
    }

    public static void recordCartPlaced(String mode) {
        if (!isActive()) return;
        if ("instacart".equalsIgnoreCase(mode)) activeSession.instaCarts++;
        else activeSession.xbowCarts++;
        activeSession.currentStreak++;
        if (activeSession.currentStreak > activeSession.bestStreak) {
            activeSession.bestStreak = activeSession.currentStreak;
        }
    }

    public static void recordShotFired() {
        if (isActive()) activeSession.shotsFired++;
    }

    public static void recordTotemReloaded() {
        if (isActive()) activeSession.totemReloads++;
    }

    public static void recordTotemRefillTicks(int ticks) {
        if (!isActive() || ticks <= 0) return;
        activeSession.totemRefillTicksTotal += ticks;
        activeSession.totemRefillSamples++;
    }

    public static void recordBlastBlocked() {
        if (!isActive()) return;
        activeSession.blastBlocked++;
        activeSession.currentStreak = 0;
    }

    public static void resetAll() {
        data = new SaveData();
        activeSession = null;
        active = false;
        save();
    }

    public static String formatDuration(long totalSeconds) {
        return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    public static List<String> generateTips(SessionRecord focus, SessionRecord prev) {
        List<String> tips = new ArrayList<>();
        if (focus == null || (focus.totalCarts() == 0 && focus.shotsFired == 0 && focus.blastBlocked == 0)) {
            tips.add("Start a session and run a 30-second drill to unlock tailored tips.");
            tips.add("Mix X-Bow Cart and Insta-Cart reps across cardinal and diagonal angles.");
            return tips;
        }

        double blockRate = focus.blockRate();
        if (focus.blastBlocked >= 2 && blockRate >= 0.20) {
            tips.add(String.format(Locale.ROOT,
                    "Blast Guard blocked %.0f%% of tries — step back ~0.5 blocks before triggering.",
                    blockRate * 100.0));
        }
        if (focus.shotsFired > focus.totalCarts() + 2 && focus.totalCarts() > 0) {
            tips.add("More shots than carts placed — keep rails/carts topped up before firing.");
        } else if (focus.totalCarts() > focus.shotsFired + 2 && focus.xbowCarts > 0) {
            tips.add("Unfired carts left behind — check your crossbow reload chime or hotbar slot.");
        }
        if (focus.totemRefillSamples >= 2 && focus.avgTotemTicks() > 16.0) {
            tips.add(String.format(Locale.ROOT,
                    "Totem refill averaged %.0ft — try lowering Auto-Totem delay by 2–3 ticks.",
                    focus.avgTotemTicks()));
        }
        if (focus.instaCarts == 0 && focus.xbowCarts >= 5) {
            tips.add("Zero Insta-Cart reps this run — drill 5 Flame bow reps next session.");
        }
        if (prev != null && prev.totalCarts() > 0) {
            double cpm = focus.cartsPerMinute();
            double prevCpm = prev.cartsPerMinute();
            if (cpm > prevCpm * 1.10) {
                tips.add(String.format(Locale.ROOT,
                        "Pace jumped (+%.1f carts/min vs last). Push streak consistency next!",
                        cpm - prevCpm));
            } else if (cpm < prevCpm * 0.85 && focus.elapsedSeconds >= 15) {
                tips.add(String.format(Locale.ROOT,
                        "Pace dipped (-%.1f carts/min vs last). Warm up with flat straight-line reps.",
                        prevCpm - cpm));
            }
        }
        if (tips.isEmpty()) {
            tips.add("Clean session! Try -1/+2 elevation shots or diagonal angles next time.");
            tips.add("Aim to beat your best streak (" + data.bestStreak + ") in your next run.");
        }
        return tips.size() > 4 ? tips.subList(0, 4) : tips;
    }
}
