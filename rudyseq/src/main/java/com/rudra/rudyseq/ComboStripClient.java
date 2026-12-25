package com.rudra.rudyseq;

import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class ComboStripClient implements ClientModInitializer {
    private static String lastText = "";
    private static long showUntilMs = 0;

    @Override
    public void onInitializeClient() {
        RudyEvents.onTypedCartPlaced(mode -> {
            lastText = "instacart".equalsIgnoreCase(mode)
                    ? "BOW  →  RAIL  →  CART"
                    : "XBOW  →  RAIL  →  CART  →  FIRE";
            showUntilMs = System.currentTimeMillis() + 2500L;
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudyseq", "combo_strip"),
                ComboStripClient::render
        );
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        RudyConfig cfg = RudyConfig.INSTANCE;
        if (!cfg.seqStripEnabled || mc.player == null || mc.level == null) return;
        if (System.currentTimeMillis() > showUntilMs || lastText.isEmpty()) return;

        int padX = 6, padY = 3;
        int w = mc.font.width(lastText) + padX * 2;
        int h = mc.font.lineHeight + padY * 2;
        int x = (graphics.guiWidth() - w) / 2;
        int y = graphics.guiHeight() - 56;

        graphics.fill(x, y, x + w, y + h, 0x80000000);
        graphics.text(mc.font, lastText, x + padX, y + padY, RudyConfig.argb(cfg.getThemeRgb(), 1.0f), true);
    }
}
