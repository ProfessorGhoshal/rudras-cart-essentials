package com.rudra.rudycartsight;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyLibClient;
import com.rudra.rudylib.TargetingUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

public class CartSightClient implements ClientModInitializer {

    private static KeyMapping toggleKey;

    private static TargetingUtils.CartPlan cachedPlan = null;
    private static boolean cachedSafe = true;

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
            if (player == null || mc.level == null || !RudyConfig.INSTANCE.cartSightEnabled) {
                cachedPlan = null;
                return;
            }

            boolean hasCarts = InventoryUtils.findHotbarSlot(
                    player.getInventory(), stack -> stack.is(Items.TNT_MINECART)) != -1;
            if (!hasCarts) {
                cachedPlan = null;
                return;
            }

            cachedPlan = TargetingUtils.findCartPlan(player, mc.level);
            if (cachedPlan != null) {
                cachedSafe = TargetingUtils.passesBlastGuard(player, cachedPlan.railPos());
            }
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            TargetingUtils.CartPlan plan = cachedPlan;
            if (!RudyConfig.INSTANCE.cartSightEnabled || plan == null) return;

            BlockPos rail = plan.railPos();
            int railStroke = cachedSafe ? 0xFF00E5FF : 0xFFFF3333;
            int railFill = cachedSafe ? 0x2600E5FF : 0x30FF3333;
            AABB railBox = new AABB(
                    rail.getX() + 0.02, rail.getY() + 0.01, rail.getZ() + 0.02,
                    rail.getX() + 0.98, rail.getY() + 0.22, rail.getZ() + 0.98
            );
            Gizmos.cuboid(railBox, GizmoStyle.strokeAndFill(railStroke, 2.0f, railFill));

            BlockPos fire = plan.firePos();
            AABB fireBox = new AABB(
                    fire.getX() + 0.12, fire.getY() + 0.01, fire.getZ() + 0.12,
                    fire.getX() + 0.88, fire.getY() + 0.14, fire.getZ() + 0.88
            );
            Gizmos.cuboid(fireBox, GizmoStyle.strokeAndFill(0xFFFFAA00, 1.8f, 0x26FFAA00));
        });
    }
}
