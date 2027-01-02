package com.rudra.rudycartsnipe;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.OwnedCartTracker;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import com.rudra.rudylib.RudyLibClient;
import com.rudra.rudylib.TargetingUtils;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class CartSnipeClient implements ClientModInitializer {

    private static KeyMapping snipeKey;
    private static final List<AABB> enemyCartBoxes = new ArrayList<>();
    private static Entity closestVisibleEnemyCart = null;

    @Override
    public void onInitializeClient() {
        snipeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudycartsnipe.snipe",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            LocalPlayer player = mc.player;
            ClientLevel level = mc.level;
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (player == null || level == null || !cfg.cartSnipeEnabled) {
                enemyCartBoxes.clear();
                closestVisibleEnemyCart = null;
                return;
            }

            enemyCartBoxes.clear();
            closestVisibleEnemyCart = null;
            double bestDistSq = 24.0 * 24.0;
            Vec3 eye = player.getEyePosition();

            for (Entity entity : level.entitiesForRendering()) {
                if (!"tnt_minecart".equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath())) continue;
                if (OwnedCartTracker.isOwnCart(entity.position())) continue;
                double dSq = entity.distanceToSqr(player);
                if (dSq > 24.0 * 24.0) continue;

                enemyCartBoxes.add(entity.getBoundingBox().inflate(0.06));
                Vec3 aim = entity.getBoundingBox().getCenter();
                HitResult hit = level.clip(new ClipContext(
                        eye, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() == HitResult.Type.MISS && dSq < bestDistSq) {
                    bestDistSq = dSq;
                    closestVisibleEnemyCart = entity;
                }
            }

            while (snipeKey.consumeClick()) {
                if (mc.gui.screen() != null || mc.gameMode == null || closestVisibleEnemyCart == null) continue;
                ItemStack main = player.getMainHandItem();
                boolean loadedXbow = main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main);
                boolean flameBow = main.getItem() instanceof BowItem && hasFlame(main);
                if (!loadedXbow && !flameBow) continue;

                Vec3 target = closestVisibleEnemyCart.getBoundingBox().getCenter().add(0.0, 0.1, 0.0);
                TargetingUtils.lookAt(player, target);
                if (loadedXbow) {
                    mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                    RudyEvents.fireShotFired();
                } else {
                    mc.gameMode.releaseUsingItem(player);
                    RudyEvents.fireShotFired();
                }
            }
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            if (!RudyConfig.INSTANCE.cartSnipeEnabled || enemyCartBoxes.isEmpty()) return;
            float pulse = 0.65f + (float) (Math.sin(System.currentTimeMillis() / 90.0) * 0.30);
            GizmoStyle style = GizmoStyle.strokeAndFill(
                    RudyConfig.argb(0xFF33CC, pulse), 2.5f, RudyConfig.argb(0xFF33CC, 0.22f));
            for (AABB box : enemyCartBoxes) {
                Gizmos.cuboid(box, style).setAlwaysOnTop();
            }
        });
    }

    private static boolean hasFlame(ItemStack stack) {
        ItemEnchantments ench = stack.get(DataComponents.ENCHANTMENTS);
        if (ench == null) return false;
        for (var holder : ench.keySet()) {
            if (holder.is(Enchantments.FLAME) && ench.getLevel(holder) > 0) return true;
        }
        return false;
    }
}
