package com.rudra.rudylib;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class RudyConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("rudra_cart_essentials.json");

    public static RudyConfig INSTANCE = new RudyConfig();

    // --- X-Bow & Insta-Cart (original names preserved!) ---
    public boolean xbowCartEnabled = true;
    public boolean xbowStepFallback = true;
    public boolean autoReloadEnabled = true;
    public int autoReloadDelayTicks = 2;
    public boolean xbowReloadNotify = true;
    public boolean blastGuardEnabled = false;
    public double blastGuardMinDistance = 2.0;
    public boolean requireTotemForBlast = false;
    public boolean instaCartEnabled = true;
    public int instaCartPowerTicks = 3;
    public boolean guardBlockEnabled = true;
    public boolean guardBlockSlopeEnabled = true;
    public int guardBlockPriority = 0;       // 0=Tanky First, 1=Cheapest, 2=Right-to-Left
    public boolean doubleCartEnabled = false; // legacy mirror of cartStackCount >= 2
    public int cartStackCount = 1;            // v1.2: 1..4 stacked TNT minecarts
    public boolean stackBlastBuffer = true;   // v1.2: +0.5m blast guard on 2x+ stacks
    public boolean stackAutoTanky = true;     // v1.2: auto Tanky First block on 2x+ stacks

    // --- Auto-Totem ---
    public boolean autoTotemEnabled = true;
    public int autoTotemDelayTicks = 15;
    public boolean autoTotemNotify = true;
    public boolean autoTotemLowHpEnabled = false;
    public int autoTotemLowHpHearts = 6;

    // --- HUD (original names preserved!) ---
    public boolean hudEnabled = true;
    public float hudScale = 1.0f;
    public boolean hudShowTotems = true;
    public boolean hudShowFlintDurability = true;
    public boolean hudShowCrossbowState = true;
    public boolean hudHorizontal = true;
    public int hudAnchor = 0; // 0=Top-Right, 1=Top-Left, 2=Bot-Right, 3=Bot-Left
    public boolean hudShowBackground = true;
    public boolean hudHideInCreative = false;
    public int hudLowStockThreshold = 5;
    public int hudOffsetX = 4;
    public int hudOffsetY = 4;

    // --- Cart Sight ---
    public boolean cartSightEnabled = true;
    public boolean cartSightHoldOnly = true;
    public boolean cartSightShowRail = true;
    public boolean cartSightShowFire = true;
    public boolean cartSightShowFill = true;
    public boolean cartSightShowArc = true;
    public boolean cartSightShowSafeRing = false;
    public boolean cartSightAlwaysOnTop = false;
    public float cartSightLineWidth = 2.0f;
    public float cartSightFillOpacity = 0.18f;
    public int cartSightRailColor = 0;    // 0=Cyan, 1=Lime, 2=White, 3=Yellow
    public int cartSightBlockedColor = 0; // 0=Red, 1=Magenta, 2=Orange
    public int cartSightFireColor = 0;    // 0=Orange, 1=Gold, 2=Pink
    public boolean cartSightShowGuard = true;
    public boolean cartSightImpactDot = true;
    public boolean wetCartAlertEnabled = true; // v1.2 #11

    // --- X-Loader & Kit (original names preserved!) ---
    public boolean xLoaderEnabled = true;
    public boolean xLoaderSoundCue = true;
    public float xLoaderChimeVolume = 0.45f;
    public float xLoaderChimePitch = 1.35f;
    public boolean kitNotify = true;
    public int kitActiveSlot = 1; // 1..3

    // --- Cart Counter ---
    public boolean statsEnabled = true;
    public boolean statsShowPace = true;
    public boolean statsAutoResetOnJoin = false;

    // --- Assistant ---
    public boolean assistantEnabled = true;
    public boolean assistantAutoOpenSummary = true;

    // --- Suite Theme & Wave 3 Extras ---
    public int suiteTheme = 0; // 0=Cyan, 1=Crimson, 2=Emerald, 3=Gold, 4=Ice White
    public boolean reticleEnabled = true;
    public boolean reticleBowBar = true;
    public boolean reticleAngleTag = false;
    public boolean reticleClearIndicator = true;
    public boolean slotLockEnabled = true;
    public boolean lockCarts = true;
    public boolean lockFlameBow = true;
    public boolean lockCrossbow = true;
    public boolean lockFlint = true;
    public boolean lockTotem = true;
    public boolean seqStripEnabled = false;
    public boolean alertsEnabled = false;
    public int alertCooldownSec = 8;
    public boolean feelTickEnabled = false;
    public boolean feelFlashEnabled = false;
    public boolean feelCalmEnabled = false;
    public boolean cleanPopEnabled = false; // v1.2 #10
    public boolean lowSmokeEnabled = false; // v1.2 #10

    // --- v1.2 Combat Tech Modules ---
    public boolean blastCalcEnabled = true;  // v1.2 #1
    public boolean cartSnipeEnabled = true;  // v1.2 #3
    public boolean reverseCartEnabled = true;// v1.2 #4
    public boolean webCartEnabled = true;    // v1.2 #5
    public boolean pearlCartEnabled = true;  // v1.2 #6
    public boolean pearlFlankEnabled = true; // v1.2 #8
    public boolean popCounterEnabled = true; // v1.2 #9

    public static RudyConfig get() {
        return INSTANCE;
    }

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            INSTANCE = new RudyConfig();
            save();
            return;
        }
        try {
            String json = Files.readString(CONFIG_PATH);
            RudyConfig loaded = GSON.fromJson(json, RudyConfig.class);
            INSTANCE = (loaded != null) ? loaded : new RudyConfig();
            if (INSTANCE.cartStackCount <= 1 && INSTANCE.doubleCartEnabled) {
                INSTANCE.cartStackCount = 2;
            }
        } catch (Exception ignored) {
            INSTANCE = new RudyConfig();
        }
        INSTANCE.clamp();
        save();
    }

    public static void save() {
        INSTANCE.clamp();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException ignored) {
        }
    }

    public void clamp() {
        autoTotemDelayTicks = Math.max(1, Math.min(60, autoTotemDelayTicks));
        autoTotemLowHpHearts = Math.max(1, Math.min(10, autoTotemLowHpHearts));
        autoReloadDelayTicks = Math.max(1, Math.min(20, autoReloadDelayTicks));
        blastGuardMinDistance = Math.max(1.0, Math.min(4.0, Math.round(blastGuardMinDistance * 10.0) / 10.0));
        instaCartPowerTicks = Math.max(3, Math.min(10, instaCartPowerTicks));
        guardBlockPriority = Math.floorMod(guardBlockPriority, 3);
        cartStackCount = Math.max(1, Math.min(4, cartStackCount));
        doubleCartEnabled = cartStackCount >= 2;

        cartSightLineWidth = Math.max(1.0f, Math.min(6.0f, Math.round(cartSightLineWidth * 2.0f) / 2.0f));
        cartSightFillOpacity = Math.max(0.05f, Math.min(0.80f, Math.round(cartSightFillOpacity * 20.0f) / 20.0f));
        cartSightRailColor = Math.floorMod(cartSightRailColor, 4);
        cartSightBlockedColor = Math.floorMod(cartSightBlockedColor, 3);
        cartSightFireColor = Math.floorMod(cartSightFireColor, 3);

        xLoaderChimeVolume = Math.max(0.0f, Math.min(1.0f, Math.round(xLoaderChimeVolume * 20.0f) / 20.0f));
        xLoaderChimePitch = Math.max(0.5f, Math.min(2.0f, Math.round(xLoaderChimePitch * 20.0f) / 20.0f));
        kitActiveSlot = Math.max(1, Math.min(3, kitActiveSlot));

        hudAnchor = Math.floorMod(hudAnchor, 4);
        hudLowStockThreshold = Math.max(0, Math.min(32, hudLowStockThreshold));
        hudOffsetX = Math.max(0, Math.min(120, hudOffsetX));
        hudOffsetY = Math.max(0, Math.min(120, hudOffsetY));

        suiteTheme = Math.floorMod(suiteTheme, 5);
        alertCooldownSec = Math.max(2, Math.min(30, alertCooldownSec));
    }

    public double effectiveBlastGuardDist() {
        return blastGuardMinDistance + ((stackBlastBuffer && cartStackCount >= 2) ? 0.5 : 0.0);
    }

    public void applyPresetPractice() {
        autoTotemEnabled = true;
        autoTotemDelayTicks = 15;
        autoReloadEnabled = true;
        xbowStepFallback = true;
        blastGuardEnabled = true;
        blastGuardMinDistance = 2.5;
        cartSightEnabled = true;
        cartSightHoldOnly = false;
        cartSightShowRail = true;
        cartSightShowFire = true;
        cartSightShowArc = true;
        cartSightShowSafeRing = true;
        cartSightImpactDot = true;
        wetCartAlertEnabled = true;
        blastCalcEnabled = true;
        hudEnabled = true;
        hudHorizontal = true;
        hudAnchor = 0;
        statsEnabled = true;
        statsShowPace = true;
        save();
    }

    public void applyPresetDuel() {
        autoTotemEnabled = true;
        autoTotemDelayTicks = 10;
        autoTotemLowHpEnabled = true;
        autoTotemLowHpHearts = 6;
        autoReloadEnabled = true;
        xbowStepFallback = true;
        blastGuardEnabled = true;
        blastGuardMinDistance = 2.2;
        cartSightEnabled = true;
        cartSightHoldOnly = true;
        cartSightShowRail = true;
        cartSightShowFire = true;
        cartSightShowArc = true;
        cartSightShowSafeRing = false;
        cartSightImpactDot = true;
        wetCartAlertEnabled = true;
        blastCalcEnabled = true;
        hudEnabled = true;
        hudHorizontal = true;
        hudAnchor = 0;
        statsEnabled = true;
        statsShowPace = false;
        save();
    }

    public void applyPresetMinimal() {
        cartSightEnabled = true;
        cartSightHoldOnly = true;
        cartSightShowRail = true;
        cartSightShowFire = false;
        cartSightShowFill = false;
        cartSightShowArc = false;
        cartSightShowSafeRing = false;
        cartSightImpactDot = false;
        hudEnabled = true;
        hudHorizontal = true;
        hudShowBackground = false;
        hudAnchor = 0;
        statsEnabled = false;
        save();
    }

    public int getThemeRgb() {
        return switch (Math.floorMod(suiteTheme, 5)) {
            case 1 -> 0xFF4444;
            case 2 -> 0x44FF88;
            case 3 -> 0xFFD700;
            case 4 -> 0xE8F4FF;
            default -> 0x00E5FF;
        };
    }

    public int getRailRgb() {
        return switch (cartSightRailColor) {
            case 1 -> 0x4DFF88;
            case 2 -> 0xFFFFFF;
            case 3 -> 0xFFEE55;
            default -> 0x00E5FF;
        };
    }

    public int getBlockedRgb() {
        return switch (cartSightBlockedColor) {
            case 1 -> 0xFF33CC;
            case 2 -> 0xFF7722;
            default -> 0xFF3333;
        };
    }

    public int getFireRgb() {
        return switch (cartSightFireColor) {
            case 1 -> 0xFFD700;
            case 2 -> 0xFF66B2;
            default -> 0xFF8800;
        };
    }

    public static int argb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static String themeName(int idx) {
        return switch (Math.floorMod(idx, 5)) {
            case 1 -> "Crimson";
            case 2 -> "Emerald";
            case 3 -> "Gold";
            case 4 -> "Ice White";
            default -> "Cyber Cyan";
        };
    }

    public static String anchorName(int idx) {
        return switch (Math.floorMod(idx, 4)) {
            case 1 -> "Top-Left";
            case 2 -> "Bot-Right";
            case 3 -> "Bot-Left";
            default -> "Top-Right";
        };
    }

    public static String railColorName(int idx) {
        return switch (Math.floorMod(idx, 4)) {
            case 1 -> "Lime";
            case 2 -> "White";
            case 3 -> "Yellow";
            default -> "Cyan";
        };
    }

    public static String blockedColorName(int idx) {
        return switch (Math.floorMod(idx, 3)) {
            case 1 -> "Magenta";
            case 2 -> "Orange";
            default -> "Red";
        };
    }

    public static String fireColorName(int idx) {
        return switch (Math.floorMod(idx, 3)) {
            case 1 -> "Gold";
            case 2 -> "Pink";
            default -> "Orange";
        };
    }

    public static String guardPriorityName(int idx) {
        return switch (Math.floorMod(idx, 3)) {
            case 1 -> "Cheapest";
            case 2 -> "Right-to-Left";
            default -> "Tanky First";
        };
    }
}
