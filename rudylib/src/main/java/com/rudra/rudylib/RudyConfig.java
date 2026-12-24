package com.rudra.rudylib;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RudyConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("rudra_cart_essentials.json");

    public static RudyConfig INSTANCE = new RudyConfig();

    // X-Bow & Insta-Cart
    public boolean autoReloadEnabled = true;
    public boolean blastGuardEnabled = false;
    public double blastGuardMinDistance = 2.0;
    public boolean requireTotemForBlast = false;

    // Auto-Totem
    public boolean autoTotemEnabled = true;
    public int autoTotemDelayTicks = 15;

    // HUD
    public boolean hudEnabled = true;
    public float hudScale = 1.0f;
    public boolean hudShowTotems = true;
    public boolean hudShowFlintDurability = true;
    public boolean hudShowCrossbowState = true;

    // Cart Sight
    public boolean cartSightEnabled = true;

    // X-Loader
    public boolean xLoaderEnabled = true;
    public boolean xLoaderSoundCue = true;

    // Cart Counter
    public boolean statsEnabled = true;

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
        } catch (Exception ignored) {
            INSTANCE = new RudyConfig();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException ignored) {
        }
    }
}
