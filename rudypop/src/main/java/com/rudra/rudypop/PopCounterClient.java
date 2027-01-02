package com.rudra.rudypop;

import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class PopCounterClient implements ClientModInitializer {

    private static final long DOUBLE_TAP_MS = 500L;
    private static int totalEnemyPops = 0;
    private static long lastPopMs = 0L;

    @Override
    public void onInitializeClient() {
        RudyEvents.onEnemyTotemPop(foeId -> {
            if (!RudyConfig.INSTANCE.popCounterEnabled) return;
            totalEnemyPops++;
            lastPopMs = System.currentTimeMillis();
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            totalEnemyPops = 0;
            lastPopMs = 0L;
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudypop", "pop_hud"),
                PopCounterClient::render
        );
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!RudyConfig.INSTANCE.popCounterEnabled || mc.player == null || totalEnemyPops == 0) return;

        long now = System.currentTimeMillis();
        long elapsed = now - lastPopMs;
        int cx = graphics.guiWidth() / 2;
        int cy = graphics.guiHeight() / 2;

        // 0.5s post-pop Double-Tap i-frame countdown bar right above crosshair
        if (elapsed >= 0 && elapsed < DOUBLE_TAP_MS) {
            float remaining = 1.0f - (elapsed / (float) DOUBLE_TAP_MS);
            int barW = 36;
            int bx = cx - barW / 2;
            int by = cy - 10;
            int col = (remaining < 0.25f) ? 0xFF33FF66 : 0xFFFF3333;
            graphics.fill(bx - 1, by - 1, bx + barW + 1, by + 3, 0xA0000000);
            graphics.fill(bx, by, bx + Math.round(barW * remaining), by + 2, col);
        }

        // Compact badge while pops are recent (< 30s)
        if (elapsed < 30_000L) {
            String txt = String.format(Locale.ROOT, "FOE POPS: %d  ·  %.1fs", totalEnemyPops, elapsed / 1000.0);
            int x = cx - mc.font.width(txt) / 2;
            int y = cy - 26;
            graphics.fill(x - 3, y - 2, x + mc.font.width(txt) + 3, y + 10, 0x70000000);
            graphics.text(mc.font, txt, x, y, 0xFFFFD700, true);
        }
    }
}
