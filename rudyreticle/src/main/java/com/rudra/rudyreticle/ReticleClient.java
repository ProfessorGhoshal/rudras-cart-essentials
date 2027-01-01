package com.rudra.rudyreticle;

import com.rudra.rudylib.GuardBlockUtils;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.TargetingUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public class ReticleClient implements ClientModInitializer {
    private static final String[] DIRS = { "S", "SW", "W", "NW", "N", "NE", "E", "SE" };

    // 0=hidden, 1=clear/strong (lime), 2=clear/fragile or no guard block (amber), 3=blocked/unsafe (red)
    private static int clearState = 0;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.reticleEnabled || !cfg.reticleClearIndicator
                    || mc.player == null || mc.level == null) {
                clearState = 0;
                return;
            }

            ItemStack main = mc.player.getMainHandItem();
            boolean holdingXbow = main.getItem() instanceof CrossbowItem;
            boolean holdingFlameBow = main.getItem() instanceof BowItem && hasFlame(main);
            if (!holdingXbow && !holdingFlameBow) {
                clearState = 0;
                return;
            }

            boolean hasCarts = InventoryUtils.findHotbarSlot(
                    mc.player.getInventory(), s -> s.is(Items.TNT_MINECART)) != -1;
            if (!hasCarts) {
                clearState = 0;
                return;
            }

            TargetingUtils.CartPlan basePlan = TargetingUtils.findCartPlan(mc.player, mc.level);
            if (basePlan == null) {
                clearState = 3;
                return;
            }

            int guardSlot = GuardBlockUtils.findGuardBlockSlot(mc.player.getInventory());
            boolean fragile = (guardSlot != -1)
                    && GuardBlockUtils.isFragileGuardBlock(mc.player.getInventory().getItem(guardSlot));

            if (holdingXbow) {
                GuardBlockUtils.XbowPlanResult resolved = GuardBlockUtils.resolveXbowPlan(
                        mc.player, mc.level, basePlan, cfg.guardBlockEnabled);
                if (resolved == null || !TargetingUtils.passesBlastGuard(mc.player, resolved.railPos())) {
                    clearState = 3;
                } else if (cfg.guardBlockEnabled && (resolved.guardPos() == null || fragile)) {
                    clearState = 2;
                } else {
                    clearState = 1;
                }
            } else {
                if (!TargetingUtils.passesBlastGuard(mc.player, basePlan.railPos())) {
                    clearState = 3;
                } else {
                    BlockPos gp = cfg.guardBlockEnabled && guardSlot != -1
                            ? GuardBlockUtils.findInstaGuardBlockPos(mc.player, mc.level, basePlan.railPos())
                            : null;
                    clearState = (cfg.guardBlockEnabled && (gp == null || fragile)) ? 2 : 1;
                }
            }
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudyreticle", "reticle"),
                ReticleClient::render
        );
    }

    private static boolean hasFlame(ItemStack stack) {
        ItemEnchantments ench = stack.get(DataComponents.ENCHANTMENTS);
        if (ench == null) return false;
        for (var holder : ench.keySet()) {
            if (holder.is(Enchantments.FLAME) && ench.getLevel(holder) > 0) return true;
        }
        return false;
    }

    private static int getHeightOffset(float pitch) {
        if (pitch > 28f) return -1;
        if (pitch < -34f) return 2;
        if (pitch < -14f) return 1;
        return 0;
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        RudyConfig cfg = RudyConfig.INSTANCE;
        if (!cfg.reticleEnabled || mc.player == null || mc.level == null) return;

        int cx = graphics.guiWidth() / 2;
        int cy = graphics.guiHeight() / 2;
        ItemStack main = mc.player.getMainHandItem();
        int themeArgb = RudyConfig.argb(cfg.getThemeRgb(), 0.95f);

        if (main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main)) {
            graphics.fill(cx - 8, cy - 1, cx - 6, cy + 1, 0xFF55FF55);
            graphics.fill(cx + 6, cy - 1, cx + 8, cy + 1, 0xFF55FF55);
        } else if (main.getItem() instanceof BowItem && hasFlame(main)) {
            graphics.fill(cx - 8, cy - 1, cx - 6, cy + 1, 0xFFFF8800);
            graphics.fill(cx + 6, cy - 1, cx + 8, cy + 1, 0xFFFF8800);
        }

        boolean showingBowBar = false;
        if (cfg.reticleBowBar && mc.player.isUsingItem()) {
            ItemStack active = mc.player.getUseItem();
            if (active.getItem() instanceof BowItem && hasFlame(active)) {
                showingBowBar = true;
                int used = mc.player.getTicksUsingItem();
                int target = cfg.instaCartPowerTicks;
                int barW = 28;
                int bx = cx - barW / 2;
                int by = cy + 10;
                float frac = Math.min(1.0f, used / 10.0f);
                int fillColor = (used >= target && used <= target + 2) ? 0xFF55FF55
                        : (used < target ? 0xFFFFAA00 : themeArgb);

                graphics.fill(bx - 1, by - 1, bx + barW + 1, by + 3, 0x90000000);
                graphics.fill(bx, by, bx + Math.round(barW * frac), by + 2, fillColor);
            }
        }

        if (cfg.reticleClearIndicator && clearState != 0) {
            int dotY = showingBowBar ? cy + 15 : cy + 6;
            int dotColor = switch (clearState) {
                case 1 -> 0xFF33FF66; // Lime: clear shot + strong guard
                case 2 -> 0xFFFFAA00; // Amber: clear shot, fragile/no guard block
                default -> 0xFFFF3333; // Red: blocked or unsafe
            };
            graphics.fill(cx - 2, dotY - 1, cx + 2, dotY + 2, 0xB0000000);
            graphics.fill(cx - 1, dotY, cx + 1, dotY + 1, dotColor);
        }

        if (cfg.reticleAngleTag) {
            float yaw = mc.player.getYRot() % 360f;
            if (yaw < 0f) yaw += 360f;
            int oct = Math.floorMod(Math.round(yaw / 45f), 8);
            int dy = getHeightOffset(mc.player.getXRot());
            String tag = DIRS[oct] + " " + (dy > 0 ? "+" + dy : String.valueOf(dy));
            graphics.text(mc.font, tag, cx + 10, cy - 4, themeArgb, true);
        }
    }
}
