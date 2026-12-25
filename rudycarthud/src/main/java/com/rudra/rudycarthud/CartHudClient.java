package com.rudra.rudycarthud;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyHudBridge;
import com.rudra.rudylib.RudyLibClient;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class CartHudClient implements ClientModInitializer {

    private static KeyMapping toggleHudKey;

    private static ItemStack cartIcon;
    private static ItemStack railIcon;
    private static ItemStack arrowIcon;
    private static ItemStack totemIcon;
    private static ItemStack flintIcon;
    private static ItemStack crossbowIcon;

    private record HudEntry(ItemStack icon, String label, int color) {}

    @Override
    public void onInitializeClient() {
        toggleHudKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudycarthud.toggle",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleHudKey.consumeClick()) {
                RudyConfig.INSTANCE.hudEnabled = !RudyConfig.INSTANCE.hudEnabled;
                RudyConfig.save();
            }
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudycarthud", "cart_hud"),
                CartHudClient::renderHud
        );
    }

    private static void ensureIcons() {
        if (cartIcon != null) return;
        cartIcon = new ItemStack(Items.TNT_MINECART);
        railIcon = new ItemStack(Items.RAIL);
        arrowIcon = new ItemStack(Items.ARROW);
        totemIcon = new ItemStack(Items.TOTEM_OF_UNDYING);
        flintIcon = new ItemStack(Items.FLINT_AND_STEEL);
        crossbowIcon = new ItemStack(Items.CROSSBOW);
    }

    private static int stockColor(int count, int lowThreshold, int normalColor) {
        if (count <= 0) return 0xFFFF5555;
        if (lowThreshold > 0 && count <= lowThreshold) return 0xFFFFAA00;
        return normalColor;
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        RudyConfig cfg = RudyConfig.INSTANCE;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (!cfg.hudEnabled || player == null || mc.level == null
                || (cfg.hudHideInCreative && player.getAbilities().instabuild)) {
            RudyHudBridge.setHudBounds(cfg.hudOffsetX, cfg.hudOffsetY, 0, 0, false);
            return;
        }

        ensureIcons();

        int low = cfg.hudLowStockThreshold;
        List<HudEntry> entries = new ArrayList<>(6);

        int carts = InventoryUtils.countItem(player, Items.TNT_MINECART);
        int rails = InventoryUtils.countMatching(player, InventoryUtils::isAnyRail);
        int arrows = InventoryUtils.countMatching(player, InventoryUtils::isAnyArrow);

        entries.add(new HudEntry(cartIcon, String.valueOf(carts), stockColor(carts, low, 0xFFFFFFFF)));
        entries.add(new HudEntry(railIcon, String.valueOf(rails), stockColor(rails, low, 0xFFFFFFFF)));
        entries.add(new HudEntry(arrowIcon, String.valueOf(arrows), stockColor(arrows, low, 0xFFFFFFFF)));

        if (cfg.hudShowTotems) {
            int totems = InventoryUtils.countItem(player, Items.TOTEM_OF_UNDYING);
            entries.add(new HudEntry(totemIcon, String.valueOf(totems), stockColor(totems, Math.max(0, low / 2), 0xFFFFDD55)));
        }

        if (cfg.hudShowFlintDurability) {
            ItemStack bestFlint = findBestFlint(player);
            if (!bestFlint.isEmpty()) {
                int max = bestFlint.getMaxDamage();
                int left = Math.max(0, max - bestFlint.getDamageValue());
                float pct = max > 0 ? (float) left / max : 0.0f;
                int color = pct > 0.5f ? 0xFF55FF55 : (pct > 0.2f ? 0xFFFFAA00 : 0xFFFF5555);
                entries.add(new HudEntry(flintIcon, String.valueOf(left), color));
            }
        }

        if (cfg.hudShowCrossbowState) {
            ItemStack crossbow = findLoadedOrAnyCrossbow(player);
            if (!crossbow.isEmpty()) {
                boolean charged = CrossbowItem.isCharged(crossbow);
                entries.add(new HudEntry(crossbowIcon, charged ? "RDY" : "---", charged ? 0xFF55FF55 : 0xFFAAAAAA));
            }
        }

        int padX = 4;
        int padY = 3;
        int iconSize = 16;
        int gap = 6;

        int boxWidth;
        int boxHeight;
        int[] entryWidths = new int[entries.size()];

        if (cfg.hudHorizontal) {
            boxWidth = padX * 2;
            for (int i = 0; i < entries.size(); i++) {
                entryWidths[i] = iconSize + 2 + mc.font.width(entries.get(i).label());
                boxWidth += entryWidths[i] + (i < entries.size() - 1 ? gap : 0);
            }
            boxHeight = iconSize + padY * 2;
        } else {
            int maxTextWidth = 0;
            for (HudEntry entry : entries) {
                maxTextWidth = Math.max(maxTextWidth, mc.font.width(entry.label()));
            }
            boxWidth = padX + iconSize + 4 + maxTextWidth + padX;
            boxHeight = padY + entries.size() * 18 + padY - 2;
        }

        boolean isRight = cfg.hudAnchor == 0 || cfg.hudAnchor == 2;
        boolean isBottom = cfg.hudAnchor == 2 || cfg.hudAnchor == 3;
        int x = isRight ? (graphics.guiWidth() - boxWidth - cfg.hudOffsetX) : cfg.hudOffsetX;
        int y = isBottom ? (graphics.guiHeight() - boxHeight - cfg.hudOffsetY) : cfg.hudOffsetY;

        if (cfg.hudShowBackground) {
            graphics.fill(x, y, x + boxWidth, y + boxHeight, 0x80101010);
        }

        if (cfg.hudHorizontal) {
            int cursorX = x + padX;
            int textY = y + padY + 4;
            for (int i = 0; i < entries.size(); i++) {
                HudEntry entry = entries.get(i);
                graphics.fakeItem(entry.icon(), cursorX, y + padY);
                graphics.text(mc.font, entry.label(), cursorX + iconSize + 2, textY, entry.color(), true);
                cursorX += entryWidths[i] + gap;
            }
        } else {
            int rowY = y + padY;
            for (HudEntry entry : entries) {
                graphics.fakeItem(entry.icon(), x + padX, rowY);
                graphics.text(mc.font, entry.label(), x + padX + iconSize + 4, rowY + 4, entry.color(), true);
                rowY += 18;
            }
        }

        RudyHudBridge.setHudBounds(x, y, boxWidth, boxHeight, true);
    }

    private static ItemStack findBestFlint(LocalPlayer player) {
        ItemStack best = ItemStack.EMPTY;
        int bestLeft = -1;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Items.FLINT_AND_STEEL)) {
                int left = stack.getMaxDamage() - stack.getDamageValue();
                if (left > bestLeft) {
                    bestLeft = left;
                    best = stack;
                }
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(Items.FLINT_AND_STEEL)) {
            int left = offhand.getMaxDamage() - offhand.getDamageValue();
            if (left > bestLeft) {
                best = offhand;
            }
        }
        return best;
    }

    private static ItemStack findLoadedOrAnyCrossbow(LocalPlayer player) {
        ItemStack fallback = ItemStack.EMPTY;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Items.CROSSBOW)) {
                if (CrossbowItem.isCharged(stack)) return stack;
                if (fallback.isEmpty()) fallback = stack;
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(Items.CROSSBOW)) {
            if (CrossbowItem.isCharged(offhand)) return offhand;
            if (fallback.isEmpty()) fallback = offhand;
        }
        return fallback;
    }
}
