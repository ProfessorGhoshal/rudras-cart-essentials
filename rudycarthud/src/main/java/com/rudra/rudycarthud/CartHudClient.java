
package com.rudra.rudycarthud;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public class CartHudClient implements ClientModInitializer {

    private static KeyMapping toggleHudKey;

    private static ItemStack cartIcon;
    private static ItemStack railIcon;
    private static ItemStack arrowIcon;
    private static ItemStack totemIcon;
    private static ItemStack flintIcon;
    private static ItemStack crossbowIcon;

    private record HudEntry(ItemStack icon, String label, int color) {
    }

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

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!RudyConfig.INSTANCE.hudEnabled) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;

        ensureIcons();

        RudyConfig cfg = RudyConfig.INSTANCE;
        List<HudEntry> entries = new ArrayList<>(6);

        int carts = InventoryUtils.countItem(player, Items.TNT_MINECART);
        int rails = InventoryUtils.countMatching(player, InventoryUtils::isAnyRail);
        int arrows = InventoryUtils.countMatching(player, InventoryUtils::isAnyArrow);

        entries.add(new HudEntry(cartIcon, String.valueOf(carts), carts > 0 ? 0xFFFFFFFF : 0xFFFF5555));
        entries.add(new HudEntry(railIcon, String.valueOf(rails), rails > 0 ? 0xFFFFFFFF : 0xFFFF5555));
        entries.add(new HudEntry(arrowIcon, String.valueOf(arrows), arrows > 0 ? 0xFFFFFFFF : 0xFFFF5555));

        if (cfg.hudShowTotems) {
            int totems = InventoryUtils.countItem(player, Items.TOTEM_OF_UNDYING);
            entries.add(new HudEntry(totemIcon, String.valueOf(totems), totems > 0 ? 0xFFFFDD55 : 0xFFFF5555));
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

        int rowHeight = 18;
        int pad = 4;
        int iconSize = 16;
        int maxTextWidth = 0;
        for (HudEntry entry : entries) {
            int w = mc.font.width(entry.label());
            if (w > maxTextWidth) maxTextWidth = w;
        }

        int boxWidth = pad + iconSize + 4 + maxTextWidth + pad;
        int boxHeight = pad + entries.size() * rowHeight + pad - 2;
        int x = graphics.guiWidth() - boxWidth - 4;
        int y = (graphics.guiHeight() - boxHeight) / 2;

        // Compact translucent panel
        graphics.fill(x, y, x + boxWidth, y + boxHeight, 0x80101010);

        int rowY = y + pad;
        for (HudEntry entry : entries) {
            graphics.fakeItem(entry.icon(), x + pad, rowY);
            int textX = x + pad + iconSize + 4;
            int textY = rowY + 4;
            graphics.text(mc.font, entry.label(), textX, textY, entry.color(), true);
            rowY += rowHeight;
        }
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
