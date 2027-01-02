package com.rudra.rudyfeel;

import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public class FeelClient implements ClientModInitializer {
    private static long flashUntilMs = 0;
    private static Double savedDamageTilt = null;
    private static int popPitchStreak = 0;
    private static long lastPopMs = 0;

    @Override
    public void onInitializeClient() {
        RudyEvents.onCartPlaced(() -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            Minecraft mc = Minecraft.getInstance();
            if (cfg.feelTickEnabled && mc.player != null) {
                float pitch = (cfg.cartStackCount >= 2) ? 0.65f : 1.8f;
                float vol = (cfg.cartStackCount >= 2) ? 0.35f : 0.25f;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(
                        SoundEvents.EXPERIENCE_ORB_PICKUP, pitch, vol));
            }
            if (cfg.feelFlashEnabled) {
                flashUntilMs = System.currentTimeMillis() + 140L;
            }
        });

        RudyEvents.onEnemyTotemPop(foeId -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.feelTickEnabled) return;
            long now = System.currentTimeMillis();
            if (now - lastPopMs > 8000L) {
                popPitchStreak = 0;
            }
            lastPopMs = now;
            popPitchStreak = Math.min(5, popPitchStreak + 1);
            float pitch = 1.0f + (popPitchStreak - 1) * 0.18f;
            Minecraft mc = Minecraft.getInstance();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                    SoundEvents.EXPERIENCE_ORB_PICKUP, pitch, 0.45f));
        });

        RudyEvents.onShieldBypass(() -> {
            if (!RudyConfig.INSTANCE.feelTickEnabled) return;
            Minecraft mc = Minecraft.getInstance();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                    SoundEvents.EXPERIENCE_ORB_PICKUP, 1.95f, 0.40f));
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.options == null) return;
            boolean calm = RudyConfig.INSTANCE.feelCalmEnabled;
            if (calm) {
                if (savedDamageTilt == null) savedDamageTilt = mc.options.damageTiltStrength().get();
                if (mc.options.damageTiltStrength().get() > 0.15) mc.options.damageTiltStrength().set(0.15);
            } else if (savedDamageTilt != null) {
                mc.options.damageTiltStrength().set(savedDamageTilt);
                savedDamageTilt = null;
            }
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudyfeel", "flash"),
                FeelClient::renderFlash
        );
    }

    private static void renderFlash(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        RudyConfig cfg = RudyConfig.INSTANCE;
        if (!cfg.feelFlashEnabled || System.currentTimeMillis() > flashUntilMs) return;

        int cx = graphics.guiWidth() / 2;
        int cy = graphics.guiHeight() / 2;
        int c = RudyConfig.argb(cfg.getThemeRgb(), 0.90f);

        graphics.fill(cx - 5, cy - 5, cx - 3, cy - 3, c);
        graphics.fill(cx + 3, cy - 5, cx + 5, cy - 3, c);
        graphics.fill(cx - 5, cy + 3, cx - 3, cy + 5, c);
        graphics.fill(cx + 3, cy + 3, cx + 5, cy + 5, c);
    }
}
