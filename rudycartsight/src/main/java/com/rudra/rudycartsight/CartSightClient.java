package com.rudra.rudycartsight;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.GuardBlockUtils;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyLibClient;
import com.rudra.rudylib.TargetingUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class CartSightClient implements ClientModInitializer {

    private static KeyMapping toggleKey;

    private static BlockPos cachedRailPos = null;
    private static BlockPos cachedFirePos = null;
    private static BlockPos cachedGuardPos = null;
    private static Vec3 cachedImpactPoint = null;
    private static boolean cachedGuardFragile = false;
    private static boolean cachedSafe = true;
    private static boolean cachedWet = false;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudycartsight.toggle",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleKey.consumeClick()) {
                RudyConfig.INSTANCE.cartSightEnabled = !RudyConfig.INSTANCE.cartSightEnabled;
                RudyConfig.save();
            }

            LocalPlayer player = mc.player;
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (player == null || mc.level == null || !cfg.cartSightEnabled) {
                clearCache();
                return;
            }

            boolean hasCarts = InventoryUtils.findHotbarSlot(
                    player.getInventory(), stack -> stack.is(Items.TNT_MINECART)) != -1;
            if (!hasCarts) {
                clearCache();
                return;
            }

            if (cfg.cartSightHoldOnly && !isHoldingSightItem(player.getMainHandItem())) {
                clearCache();
                return;
            }

            TargetingUtils.CartPlan basePlan = TargetingUtils.findCartPlan(player, mc.level);
            if (basePlan == null) {
                clearCache();
                return;
            }

            int guardSlot = GuardBlockUtils.findGuardBlockSlot(player.getInventory());
            cachedGuardFragile = (guardSlot != -1)
                    && GuardBlockUtils.isFragileGuardBlock(player.getInventory().getItem(guardSlot));

            if (hasFlameBow(player.getMainHandItem())) {
                cachedRailPos = basePlan.railPos();
                cachedFirePos = basePlan.firePos();
                cachedSafe = TargetingUtils.passesBlastGuard(player, cachedRailPos);
                cachedWet = cfg.wetCartAlertEnabled && GuardBlockUtils.isWetRailPos(mc.level, cachedRailPos);
                cachedImpactPoint = null;
                if (cfg.guardBlockEnabled && cfg.cartSightShowGuard && guardSlot != -1) {
                    cachedGuardPos = GuardBlockUtils.findInstaGuardBlockPos(
                            player, mc.level, cachedRailPos);
                } else {
                    cachedGuardPos = null;
                }
            } else {
                GuardBlockUtils.XbowPlanResult resolved = GuardBlockUtils.resolveXbowPlan(
                        player, mc.level, basePlan, cfg.guardBlockEnabled);
                if (resolved == null) {
                    clearCache();
                    return;
                }
                cachedRailPos = resolved.railPos();
                cachedFirePos = resolved.firePos();
                cachedSafe = TargetingUtils.passesBlastGuard(player, cachedRailPos);
                cachedWet = cfg.wetCartAlertEnabled && GuardBlockUtils.isWetRailPos(mc.level, cachedRailPos);
                cachedGuardPos = cfg.cartSightShowGuard ? resolved.guardPos() : null;
                cachedImpactPoint = resolved.impactPoint();
            }
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.cartSightEnabled) return;

            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null) return;

            float lineW = cfg.cartSightLineWidth;
            float fillA = cfg.cartSightShowFill ? cfg.cartSightFillOpacity : 0.0f;

            if (cfg.cartSightShowSafeRing) {
                drawSafeRing(player, cfg);
            }

            if (cfg.cartSightShowArc && hasFlameBow(player.getMainHandItem())) {
                drawBowArc(player, cfg);
            }

            BlockPos rail = cachedRailPos;
            BlockPos fire = cachedFirePos;
            if (rail == null || fire == null) return;

            if (cfg.cartSightShowRail) {
                int rgb = cachedWet ? 0x2299FF : (cachedSafe ? cfg.getRailRgb() : cfg.getBlockedRgb());
                GizmoStyle style = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(rgb, 0.95f),
                        cachedWet ? lineW + 1.0f : lineW,
                        RudyConfig.argb(rgb, cachedWet ? Math.max(fillA, 0.28f) : fillA)
                );
                AABB railBox = new AABB(
                        rail.getX() + 0.02, rail.getY() + 0.01, rail.getZ() + 0.02,
                        rail.getX() + 0.98, rail.getY() + 0.22, rail.getZ() + 0.98
                );
                if (cfg.cartSightAlwaysOnTop) {
                    Gizmos.cuboid(railBox, style).setAlwaysOnTop();
                } else {
                    Gizmos.cuboid(railBox, style);
                }

                // Pulsing marker cube when rail tile is submerged (WET alert)
                if (cachedWet) {
                    double bob = 0.55 + Math.sin(System.currentTimeMillis() / 120.0) * 0.12;
                    double rx = rail.getX() + 0.5;
                    double rz = rail.getZ() + 0.5;
                    AABB drop = new AABB(rx - 0.10, rail.getY() + bob - 0.10, rz - 0.10,
                            rx + 0.10, rail.getY() + bob + 0.10, rz + 0.10);
                    Gizmos.cuboid(drop, GizmoStyle.strokeAndFill(
                            RudyConfig.argb(0x33CCFF, 1.0f), 2.0f, RudyConfig.argb(0x2288FF, 0.45f))).setAlwaysOnTop();
                }
            }

            if (cfg.cartSightShowFire) {
                int rgb = cfg.getFireRgb();
                GizmoStyle style = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(rgb, 0.95f),
                        Math.max(1.0f, lineW - 0.2f),
                        RudyConfig.argb(rgb, fillA)
                );
                AABB fireBox = new AABB(
                        fire.getX() + 0.12, fire.getY() + 0.01, fire.getZ() + 0.12,
                        fire.getX() + 0.88, fire.getY() + 0.14, fire.getZ() + 0.88
                );
                if (cfg.cartSightAlwaysOnTop) {
                    Gizmos.cuboid(fireBox, style).setAlwaysOnTop();
                } else {
                    Gizmos.cuboid(fireBox, style);
                }
            }

            BlockPos guard = cachedGuardPos;
            if (cfg.guardBlockEnabled && cfg.cartSightShowGuard && guard != null) {
                int guardRgb = cachedGuardFragile ? 0xFFAA00 : 0x33FF66;
                GizmoStyle style = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(guardRgb, 0.95f),
                        lineW,
                        RudyConfig.argb(guardRgb, Math.max(fillA, 0.18f))
                );
                AABB guardBox = new AABB(
                        guard.getX() + 0.02, guard.getY() + 0.02, guard.getZ() + 0.02,
                        guard.getX() + 0.98, guard.getY() + 0.98, guard.getZ() + 0.98
                );
                if (cfg.cartSightAlwaysOnTop) {
                    Gizmos.cuboid(guardBox, style).setAlwaysOnTop();
                } else {
                    Gizmos.cuboid(guardBox, style);
                }
            }

            Vec3 impact = cachedImpactPoint;
            if (cfg.cartSightImpactDot && impact != null) {
                int dotRgb = cachedSafe ? 0x33FF66 : cfg.getBlockedRgb();
                GizmoStyle dotStyle = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(dotRgb, 1.0f),
                        1.8f,
                        RudyConfig.argb(dotRgb, 0.65f)
                );
                double s = 0.055;
                AABB dot = new AABB(
                        impact.x - s, impact.y - s, impact.z - s,
                        impact.x + s, impact.y + s, impact.z + s
                );
                if (cfg.cartSightAlwaysOnTop) {
                    Gizmos.cuboid(dot, dotStyle).setAlwaysOnTop();
                } else {
                    Gizmos.cuboid(dot, dotStyle);
                }
            }
        });
    }

    private static void clearCache() {
        cachedRailPos = null;
        cachedFirePos = null;
        cachedGuardPos = null;
        cachedImpactPoint = null;
        cachedGuardFragile = false;
        cachedWet = false;
    }

    private static void drawSafeRing(LocalPlayer player, RudyConfig cfg) {
        double r = cfg.effectiveBlastGuardDist();
        int rgb = cfg.getBlockedRgb();
        GizmoStyle style = GizmoStyle.strokeAndFill(
                RudyConfig.argb(rgb, 0.65f), 1.5f, RudyConfig.argb(rgb, 0.20f));
        double py = player.getY() + 0.06;
        int segments = 20;
        for (int i = 0; i < segments; i++) {
            double ang = (Math.PI * 2.0 * i) / segments;
            double dx = player.getX() + Math.cos(ang) * r;
            double dz = player.getZ() + Math.sin(ang) * r;
            AABB dash = new AABB(dx - 0.05, py - 0.015, dz - 0.05, dx + 0.05, py + 0.015, dz + 0.05);
            Gizmos.cuboid(dash, style);
        }
    }

    private static void drawBowArc(LocalPlayer player, RudyConfig cfg) {
        float f = cfg.instaCartPowerTicks / 20.0f;
        float power = Math.min(1.0f, (f * f + f * 2.0f) / 3.0f);
        double speed = power * 3.0;

        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getLookAngle().normalize();
        double x = eye.x;
        double y = eye.y - 0.1;
        double z = eye.z;
        double vx = dir.x * speed;
        double vy = dir.y * speed;
        double vz = dir.z * speed;

        int rgb = cfg.getFireRgb();
        GizmoStyle dotStyle = GizmoStyle.strokeAndFill(
                RudyConfig.argb(rgb, 0.90f), 1.5f, RudyConfig.argb(rgb, 0.35f));

        for (int t = 0; t < 24; t++) {
            x += vx;
            y += vy;
            z += vz;
            vx *= 0.99;
            vy = vy * 0.99 - 0.05;
            vz *= 0.99;
            if (t >= 2) {
                AABB dot = new AABB(x - 0.04, y - 0.04, z - 0.04, x + 0.04, y + 0.04, z + 0.04);
                Gizmos.cuboid(dot, dotStyle);
            }
        }
    }

    private static boolean isHoldingSightItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof CrossbowItem
                || stack.is(Items.TNT_MINECART)
                || InventoryUtils.isAnyRail(stack)
                || hasFlameBow(stack);
    }

    private static boolean hasFlameBow(ItemStack stack) {
        if (!(stack.getItem() instanceof BowItem)) return false;
        ItemEnchantments ench = stack.get(DataComponents.ENCHANTMENTS);
        if (ench == null) return false;
        for (var holder : ench.keySet()) {
            if (holder.is(Enchantments.FLAME) && ench.getLevel(holder) > 0) {
                return true;
            }
        }
        return false;
    }
}
