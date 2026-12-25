package com.rudra.rudycartstats;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import com.rudra.rudylib.RudyHudBridge;
import com.rudra.rudylib.RudyLibClient;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class CartStatsClient implements ClientModInitializer {

    private static KeyMapping toggleKey;
    private static KeyMapping resetKey;

    private static int cartsPlaced = 0;
    private static int shotsFired = 0;
    private static int totemsReloaded = 0;
    private static long activeTicks = 0;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudycartstats.toggle",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        resetKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudycartstats.reset",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        RudyEvents.onCartPlaced(() -> cartsPlaced++);
        RudyEvents.onShotFired(() -> shotsFired++);
        RudyEvents.onTotemReloaded(() -> totemsReloaded++);
        RudyHudBridge.setStatsResetAction(CartStatsClient::reset);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (RudyConfig.INSTANCE.statsAutoResetOnJoin) {
                reset();
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleKey.consumeClick()) {
                RudyConfig.INSTANCE.statsEnabled = !RudyConfig.INSTANCE.statsEnabled;
                RudyConfig.save();
            }
            while (resetKey.consumeClick()) {
                reset();
            }
            if (mc.player != null && mc.level != null && !mc.isPaused() && cartsPlaced > 0) {
                activeTicks++;
            }
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudycartstats", "cart_stats"),
                CartStatsClient::renderStats
        );
    }

    public static void reset() {
        cartsPlaced = 0;
        shotsFired = 0;
        totemsReloaded = 0;
        activeTicks = 0;
    }

    private static void renderStats(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        RudyConfig cfg = RudyConfig.INSTANCE;
        if (!cfg.statsEnabled) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (cfg.hudHideInCreative && mc.player.getAbilities().instabuild) return;

        String line = "C:" + cartsPlaced + "  S:" + shotsFired + "  T:" + totemsReloaded;
        if (cfg.statsShowPace && activeTicks >= 20) {
            double cpm = cartsPlaced / (activeTicks / 1200.0);
            line += String.format(Locale.ROOT, "  %.1f/m", cpm);
        }

        int pad = 4;
        int boxWidth = mc.font.width(line) + pad * 2;
        int boxHeight = 16;

        boolean isRight = cfg.hudAnchor == 0 || cfg.hudAnchor == 2;
        boolean isBottom = cfg.hudAnchor == 2 || cfg.hudAnchor == 3;
        int x = isRight ? (graphics.guiWidth() - boxWidth - cfg.hudOffsetX) : cfg.hudOffsetX;

        int y;
        if (RudyHudBridge.isHudVisible()) {
            y = isBottom
                    ? (RudyHudBridge.getHudY() - boxHeight - 3)
                    : (RudyHudBridge.getHudY() + RudyHudBridge.getHudH() + 3);
        } else {
            y = isBottom
                    ? (graphics.guiHeight() - boxHeight - cfg.hudOffsetY)
                    : cfg.hudOffsetY;
        }

        if (cfg.hudShowBackground) {
            graphics.fill(x, y, x + boxWidth, y + boxHeight, 0x80101010);
        }
        graphics.text(mc.font, line, x + pad, y + 4, 0xFFE6E6E6, true);
    }
}
