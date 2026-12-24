package com.rudra.rudycartstats;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import com.rudra.rudylib.RudyLibClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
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

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleKey.consumeClick()) {
                RudyConfig.INSTANCE.statsEnabled = !RudyConfig.INSTANCE.statsEnabled;
                RudyConfig.save();
            }
            while (resetKey.consumeClick()) {
                cartsPlaced = 0;
                shotsFired = 0;
                totemsReloaded = 0;
            }
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudycartstats", "cart_stats"),
                CartStatsClient::renderStats
        );
    }

    private static void renderStats(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!RudyConfig.INSTANCE.statsEnabled) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        String line = "C:" + cartsPlaced + "  S:" + shotsFired + "  T:" + totemsReloaded;
        int pad = 4;
        int textWidth = mc.font.width(line);
        int boxWidth = textWidth + pad * 2;
        int boxHeight = 16;
        int x = graphics.guiWidth() - boxWidth - 4;
        int y = 4;

        graphics.fill(x, y, x + boxWidth, y + boxHeight, 0x80101010);
        graphics.text(mc.font, line, x + pad, y + 4, 0xFFE6E6E6, true);
    }
}
