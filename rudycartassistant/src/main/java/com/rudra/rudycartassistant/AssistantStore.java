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
    private static final int MAX_HIT_POINTS = 48;

    public static final class HitPoint {
        public float x;
        public float z;
        public int kind; // 0=xbow, 1=insta, 2=reverse, 3=webcart, 4=pearlflank, 5=stacked

        public HitPoint() {}

        public HitPoint(float x, float z, int kind) {
            this.x = x;
            this.z = z;
            this.kind = kind;
        }
    }

    public static final class SessionRecord {
        public long startedAtMs;
        public long elapsedSeconds;
        public int xbowCarts;
        public int instaCarts;
        public int reverseCarts;
        public int webCarts;
        public int pearlFlanks;
        public int shotsFired;
        public int totemReloads;
        public int totemRefillTicksTotal;
        public int totemRefillSamples;
        public int blastBlocked;
        public int guardBlockSaves;
        public int stackedCombos;
        public int enemyTotemPops;
        public int shieldBypasses;
        public int currentStreak;
        public int bestStreak;
        public List<HitPoint> hitPoints = new ArrayList<>();

        public int totalCarts() {
            return xbowCarts + instaCarts + reverseCarts + webCarts + pearlFlanks;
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
        public int allTimeGuardSaves;
        public int allTimeStackedCombos;
        public int allTimeEnemyPops;
        public int allTimeShieldBypasses;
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
                    for (SessionRecord rec : loaded.history) {
                        if (rec != null && rec.hitPoints == null) {
                            rec.hitPoints = new ArrayList<>();
                        }
                    }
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
        data.allTimeGuardSaves += finished.guardBlockSaves;
        data.allTimeStackedCombos += finished.stackedCombos;
        data.allTimeEnemyPops += finished.enemyTotemPops;
        data.allTimeShieldBypasses += finished.shieldBypasses;
        data.allTimeSeconds += finished.elapsedSeconds;

        double cpm = finished.cartsPerMinute();
        if (cpm > data.bestCartsPerMin) data.bestCartsPerMin = cpm;
        if (finished.bestStreak > data.bestStreak) data.bestStreak = finished.bestStreak;

        if (finished.totalCarts() > 0 || finished.shotsFired > 0
                || finished.blastBlocked > 0 || finished.enemyTotemPops > 0
                || finished.elapsedSeconds >= 5) {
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
        recordCartPlacedAt(mode, 0.0f, -0.45f);
    }

    public static void recordCartPlacedAt(String mode, float relX, float relZ) {
        if (!isActive()) return;
        int kind;
        if ("instacart".equalsIgnoreCase(mode)) {
            activeSession.instaCarts++;
            kind = 1;
        } else if ("reverse".equalsIgnoreCase(mode)) {
            activeSession.reverseCarts++;
            kind = 2;
        } else if ("webcart".equalsIgnoreCase(mode)) {
            activeSession.webCarts++;
            kind = 3;
        } else if ("pearlflank".equalsIgnoreCase(mode)) {
            activeSession.pearlFlanks++;
            kind = 4;
        } else {
            activeSession.xbowCarts++;
            kind = 0;
        }
        activeSession.currentStreak++;
        if (activeSession.currentStreak > activeSession.bestStreak) {
            activeSession.bestStreak = activeSession.currentStreak;
        }
        pushHitPoint(relX, relZ, kind);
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

    public static void recordGuardBlockSaved() {
        if (isActive()) activeSession.guardBlockSaves++;
    }

    public static void recordStackedCombo(int count) {
        if (!isActive()) return;
        activeSession.stackedCombos++;
        if (!activeSession.hitPoints.isEmpty()) {
            HitPoint last = activeSession.hitPoints.get(activeSession.hitPoints.size() - 1);
            pushHitPoint(last.x * 1.15f, last.z * 1.15f, 5);
        }
    }

    public static void recordEnemyTotemPop() {
        if (isActive()) activeSession.enemyTotemPops++;
    }

    public static void recordShieldBypass() {
        if (isActive()) activeSession.shieldBypasses++;
    }

    private static void pushHitPoint(float x, float z, int kind) {
        if (activeSession.hitPoints == null) activeSession.hitPoints = new ArrayList<>();
        float cx = Math.max(-0.95f, Math.min(0.95f, x));
        float cz = Math.max(-0.95f, Math.min(0.95f, z));
        activeSession.hitPoints.add(new HitPoint(cx, cz, kind));
        while (activeSession.hitPoints.size() > MAX_HIT_POINTS) {
            activeSession.hitPoints.remove(0);
        }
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
        if (focus == null || (focus.totalCarts() == 0 && focus.shotsFired == 0
                && focus.blastBlocked == 0 && focus.enemyTotemPops == 0)) {
            tips.add("Start a session and run a 30s drill for tips.");
            tips.add("Mix X-Bow, Insta, Reverse, and Flank angles.");
            return tips;
        }

        double blockRate = focus.blockRate();
        if (focus.blastBlocked >= 2 && blockRate >= 0.20) {
            tips.add(String.format(Locale.ROOT,
                    "Guard blocked %.0f%% — step back ~0.5b first.",
                    blockRate * 100.0));
        }
        if (focus.enemyTotemPops >= 2) {
            tips.add(focus.enemyTotemPops + " foe pops! Follow up fast in the 0.5s double-tap window.");
        }
        if (focus.shieldBypasses >= 1) {
            tips.add("Clean shield bypasses (" + focus.shieldBypasses + ") — keep punishing turtles.");
        }
        if (focus.guardBlockSaves >= 3 && focus.stackedCombos == 0) {
            tips.add("Guard saves on point — try 2x Stack Mode next.");
        }
        if (focus.shotsFired > focus.totalCarts() + 2 && focus.totalCarts() > 0) {
            tips.add("More shots than carts — keep rails/carts topped up.");
        }
        if (focus.totemRefillSamples >= 2 && focus.avgTotemTicks() > 16.0) {
            tips.add(String.format(Locale.ROOT,
                    "Totem refill %.0ft avg — drop delay by 2–3t.",
                    focus.avgTotemTicks()));
        }
        if (prev != null && prev.totalCarts() > 0) {
            double cpm = focus.cartsPerMinute();
            double prevCpm = prev.cartsPerMinute();
            if (cpm > prevCpm * 1.10) {
                tips.add(String.format(Locale.ROOT,
                        "Pace jumped (+%.1f/m). Keep the streak alive!",
                        cpm - prevCpm));
            } else if (cpm < prevCpm * 0.85 && focus.elapsedSeconds >= 15) {
                tips.add(String.format(Locale.ROOT,
                        "Pace dipped (-%.1f/m). Warm up flat reps.",
                        prevCpm - cpm));
            }
        }
        if (tips.isEmpty()) {
            tips.add("Clean run! Drill -1/+2 slopes or diagonals.");
            tips.add("Goal: beat your best streak (" + data.bestStreak + ").");
        }
        return tips.size() > 4 ? tips.subList(0, 4) : tips;
    }
}
