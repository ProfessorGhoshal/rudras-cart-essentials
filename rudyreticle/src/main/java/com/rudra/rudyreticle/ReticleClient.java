package com.rudra.rudyreticle;

import com.rudra.rudylib.BlastMathUtils;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;

public class ReticleClient implements ClientModInitializer {
    private static final String[] DIRS = { "S", "SW", "W", "NW", "N", "NE", "E", "SE" };

    // 0=hidden, 1=lime(clear+strong), 2=amber(fragile/no guard/low stack), 3=red(blocked/unsafe), 4=cyan(shield bypass!)
    private static int clearState = 0;
    private static boolean isWet = false;
    private static int hotbarCarts = 0;
    private static int guardPipState = 0; // 0=none, 1=strong(lime), 2=fragile(amber)
    private static boolean pearlReady = false;
    private static boolean showMicroPips = false;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.reticleEnabled || mc.player == null || mc.level == null) {
                clearState = 0;
                isWet = false;
                showMicroPips = false;
                return;
            }

            ItemStack main = mc.player.getMainHandItem();
            boolean holdingXbow = main.getItem() instanceof CrossbowItem;
            boolean holdingFlameBow = main.getItem() instanceof BowItem && hasFlame(main);
            boolean holdingCart = main.is(Items.TNT_MINECART);
            showMicroPips = holdingXbow || holdingFlameBow || holdingCart;

            hotbarCarts = GuardBlockUtils.countHotbarCarts(mc.player.getInventory(), Items.TNT_MINECART);
            int guardSlot = GuardBlockUtils.findGuardBlockSlot(mc.player.getInventory());
            guardPipState = (guardSlot == -1) ? 0
                    : (GuardBlockUtils.isFragileGuardBlock(mc.player.getInventory().getItem(guardSlot)) ? 2 : 1);

            int pearlSlot = InventoryUtils.findHotbarSlot(mc.player.getInventory(), s -> s.is(Items.ENDER_PEARL));
            pearlReady = pearlSlot != -1
                    && !mc.player.getCooldowns().isOnCooldown(mc.player.getInventory().getItem(pearlSlot));

            if (!cfg.reticleClearIndicator || (!holdingXbow && !holdingFlameBow) || hotbarCarts == 0) {
                clearState = 0;
                isWet = false;
                return;
            }

            TargetingUtils.CartPlan basePlan = TargetingUtils.findCartPlan(mc.player, mc.level);
            if (basePlan == null) {
                clearState = 3;
                isWet = false;
                return;
            }

            boolean fragile = (guardPipState == 2);
            boolean lowStack = hotbarCarts < cfg.cartStackCount;
            BlockPos finalRail;
            boolean guardMissing;

            if (holdingXbow) {
                GuardBlockUtils.XbowPlanResult resolved = GuardBlockUtils.resolveXbowPlan(
                        mc.player, mc.level, basePlan, cfg.guardBlockEnabled);
                if (resolved == null) {
                    clearState = 3;
                    isWet = false;
                    return;
                }
                finalRail = resolved.railPos();
                guardMissing = cfg.guardBlockEnabled && resolved.guardPos() == null;
            } else {
                finalRail = basePlan.railPos();
                BlockPos gp = cfg.guardBlockEnabled && guardSlot != -1
                        ? GuardBlockUtils.findInstaGuardBlockPos(mc.player, mc.level, finalRail)
                        : null;
                guardMissing = cfg.guardBlockEnabled && gp == null;
            }

            isWet = cfg.wetCartAlertEnabled && GuardBlockUtils.isWetRailPos(mc.level, finalRail);

            boolean safe = TargetingUtils.passesBlastGuard(mc.player, finalRail);
            if (safe && cfg.blastGuardEnabled && cfg.stackBlastBuffer && cfg.cartStackCount >= 2) {
                double minD = cfg.effectiveBlastGuardDist();
                safe = mc.player.position().distanceToSqr(Vec3.atBottomCenterOf(finalRail)) >= minD * minD;
            }

            if (!safe) {
                clearState = 3;
                return;
            }

            // Highlight cyan if previewed cart bypasses a nearby blocking enemy's shield cone!
            boolean bypassesShield = false;
            Vec3 railVec = Vec3.atBottomCenterOf(finalRail);
            for (Player other : mc.level.players()) {
                if (other == mc.player || !other.isBlocking()) continue;
                if (other.distanceToSqr(mc.player) > 100.0) continue;
                if (!BlastMathUtils.isShieldBlockingExplosion(other, railVec)) {
                    bypassesShield = true;
                    break;
                }
            }

            if (bypassesShield) {
                clearState = 4;
            } else if (guardMissing || fragile || lowStack) {
                clearState = 2;
            } else {
                clearState = 1;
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
                case 1 -> 0xFF33FF66; // Lime
                case 2 -> 0xFFFFAA00; // Amber (fragile / low stack / no guard)
                case 4 -> 0xFF00E5FF; // Cyan (bypasses enemy shield!)
                default -> 0xFFFF3333; // Red (blocked / unsafe)
            };
            graphics.fill(cx - 2, dotY - 1, cx + 2, dotY + 2, 0xB0000000);
            graphics.fill(cx - 1, dotY, cx + 1, dotY + 1, dotColor);
        }

        // Crosshair micro-pip strip: stack carts + B (guard block) + P (pearl ready)
        if (showMicroPips) {
            int pipY = showingBowBar ? cy + 20 : cy + 11;
            int totalSlots = cfg.cartStackCount + 2; // carts + block + pearl
            int pipW = 3;
            int gap = 2;
            int totalW = totalSlots * pipW + (totalSlots - 1) * gap;
            int px = cx - totalW / 2;

            for (int i = 0; i < cfg.cartStackCount; i++) {
                int col = (i < hotbarCarts) ? 0xFF55FF55 : 0xFF664422;
                graphics.fill(px - 1, pipY - 1, px + pipW + 1, pipY + 3, 0x80000000);
                graphics.fill(px, pipY, px + pipW, pipY + 2, col);
                px += pipW + gap;
            }

            // Guard Block pip
            int bCol = switch (guardPipState) {
                case 1 -> 0xFF33FF66; // Strong
                case 2 -> 0xFFFFAA00; // Fragile
                default -> 0xFFFF3333; // Missing
            };
            graphics.fill(px - 1, pipY - 1, px + pipW + 1, pipY + 3, 0x80000000);
            graphics.fill(px, pipY, px + pipW, pipY + 2, bCol);
            px += pipW + gap;

            // Ender Pearl readiness pip
            int pCol = pearlReady ? 0xFF00E5FF : 0xFF444455;
            graphics.fill(px - 1, pipY - 1, px + pipW + 1, pipY + 3, 0x80000000);
            graphics.fill(px, pipY, px + pipW, pipY + 2, pCol);
        }

        if (isWet) {
            graphics.text(mc.font, "WET", cx - mc.font.width("WET") / 2, cy - 16, 0xFF33CCFF, true);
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
