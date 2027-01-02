package com.rudra.rudyreverse;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.GuardBlockUtils;
import com.rudra.rudylib.OwnedCartTracker;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import com.rudra.rudylib.RudyLibClient;
import com.rudra.rudylib.TargetingUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class ReverseCartClient implements ClientModInitializer {

    private enum Stage { IDLE, PLACE_GUARD, PLACE_RAIL, PLACE_CARTS, IGNITE }

    private static KeyMapping reverseKey;
    private static Stage stage = Stage.IDLE;
    private static float savedYaw = 0.0f;
    private static float savedPitch = 0.0f;
    private static int savedSlot = 0;
    private static BlockPos guardPos = null;
    private static BlockPos railPos = null;
    private static int targetCarts = 1;
    private static int cartsPlaced = 0;

    @Override
    public void onInitializeClient() {
        reverseKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudyreverse.trigger",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            LocalPlayer player = mc.player;
            ClientLevel level = mc.level;
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (player == null || level == null || mc.gameMode == null) {
                stage = Stage.IDLE;
                return;
            }

            while (reverseKey.consumeClick()) {
                if (mc.gui.screen() != null || !cfg.reverseCartEnabled || stage != Stage.IDLE) continue;
                startReverseCart(player, level, cfg);
            }

            if (stage == Stage.IDLE) return;

            Inventory inv = player.getInventory();
            switch (stage) {
                case PLACE_GUARD -> {
                    if (guardPos != null && GuardBlockUtils.canPlaceGuardBlock(player, level, guardPos)) {
                        int gSlot = GuardBlockUtils.findGuardBlockSlot(inv);
                        if (gSlot != -1) {
                            inv.setSelectedSlot(gSlot);
                            placeOnTop(mc.gameMode, player, guardPos);
                            RudyEvents.fireGuardBlockPlaced();
                        }
                    }
                    stage = Stage.PLACE_RAIL;
                }
                case PLACE_RAIL -> {
                    int rSlot = findRailSlot(inv);
                    if (rSlot == -1 || railPos == null || !GuardBlockUtils.canPlaceAt(player, level, railPos)) {
                        finish(player, false);
                        return;
                    }
                    inv.setSelectedSlot(rSlot);
                    placeOnTop(mc.gameMode, player, railPos);
                    cartsPlaced = 0;
                    stage = Stage.PLACE_CARTS;
                }
                case PLACE_CARTS -> {
                    int cSlot = findCartSlot(inv);
                    if (cSlot == -1 || railPos == null) {
                        stage = (cartsPlaced > 0) ? Stage.IGNITE : Stage.IDLE;
                        if (stage == Stage.IDLE) finish(player, false);
                        return;
                    }
                    inv.setSelectedSlot(cSlot);
                    Vec3 hit = Vec3.atBottomCenterOf(railPos).add(0.0, 0.08, 0.0);
                    TargetingUtils.lookAt(player, hit);
                    mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(hit, Direction.UP, railPos, false));
                    OwnedCartTracker.recordOwnCart(railPos);
                    cartsPlaced++;
                    if (cartsPlaced >= targetCarts || findCartSlot(inv) == -1) {
                        stage = Stage.IGNITE;
                    }
                }
                case IGNITE -> {
                    int ignSlot = findIgniterSlot(inv);
                    if (ignSlot != -1) {
                        inv.setSelectedSlot(ignSlot);
                        Vec3 hit = Vec3.atBottomCenterOf(railPos).add(0.0, 0.2, 0.0);
                        TargetingUtils.lookAt(player, hit);
                        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
                                new BlockHitResult(hit, Direction.UP, railPos.below(), false));
                    } else {
                        int xbowSlot = findLoadedCrossbowSlot(inv);
                        if (xbowSlot != -1) {
                            inv.setSelectedSlot(xbowSlot);
                            TargetingUtils.lookAt(player, Vec3.atBottomCenterOf(railPos).add(0.0, 0.35, 0.0));
                            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                            RudyEvents.fireShotFired();
                        }
                    }
                    if (cartsPlaced >= 2) {
                        RudyEvents.fireStackedCombo(cartsPlaced);
                    }
                    RudyEvents.fireCartPlaced("reverse");
                    finish(player, true);
                }
                default -> stage = Stage.IDLE;
            }
        });
    }

    private static void startReverseCart(LocalPlayer player, ClientLevel level, RudyConfig cfg) {
        Inventory inv = player.getInventory();
        if (findRailSlot(inv) == -1 || findCartSlot(inv) == -1) {
            player.sendOverlayMessage(Component.literal("Reverse-Cart: Need Rail + TNT Cart"));
            return;
        }

        savedYaw = player.getYRot();
        savedPitch = player.getXRot();
        savedSlot = inv.getSelectedSlot();

        float backYaw = savedYaw + 180.0f;
        Vec3 backDir = Vec3.directionFromRotation(0.0f, backYaw);
        int stepX = (int) Math.round(backDir.x);
        int stepZ = (int) Math.round(backDir.z);
        if (stepX == 0 && stepZ == 0) stepZ = 1;

        BlockPos base = player.blockPosition();
        railPos = null;
        int[] dys = {0, -1, 1};
        for (int dist : new int[]{2, 3}) {
            for (int dy : dys) {
                BlockPos cand = base.offset(stepX * dist, dy, stepZ * dist);
                if (GuardBlockUtils.canPlaceAt(player, level, cand)) {
                    railPos = cand;
                    break;
                }
            }
            if (railPos != null) break;
        }

        if (railPos == null) {
            player.sendOverlayMessage(Component.literal("Reverse-Cart: Blocked behind you"));
            return;
        }

        guardPos = cfg.blastGuardEnabled
                ? GuardBlockUtils.findInstaGuardBlockPos(player, level, railPos)
                : null;
        targetCarts = Math.max(1, Math.min(4, cfg.cartStackCount));
        cartsPlaced = 0;

        player.setYRot(backYaw);
        stage = (guardPos != null && GuardBlockUtils.findGuardBlockSlot(inv) != -1)
                ? Stage.PLACE_GUARD
                : Stage.PLACE_RAIL;
    }

    private static void finish(LocalPlayer player, boolean snapBack) {
        player.getInventory().setSelectedSlot(savedSlot);
        if (snapBack) {
            player.setYRot(savedYaw);
            player.setXRot(savedPitch);
        }
        guardPos = null;
        railPos = null;
        cartsPlaced = 0;
        stage = Stage.IDLE;
    }

    private static void placeOnTop(net.minecraft.client.multiplayer.MultiPlayerGameMode gm, LocalPlayer player, BlockPos pos) {
        Vec3 hit = GuardBlockUtils.getReachableTopFacePoint(player, pos);
        TargetingUtils.lookAt(player, hit);
        gm.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, pos.below(), false));
    }

    private static int findRailSlot(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.RAIL) || s.is(Items.POWERED_RAIL)
                    || s.is(Items.DETECTOR_RAIL) || s.is(Items.ACTIVATOR_RAIL)) {
                return i;
            }
        }
        return -1;
    }

    private static int findCartSlot(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(Items.TNT_MINECART)) return i;
        }
        return -1;
    }

    private static int findIgniterSlot(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.FLINT_AND_STEEL) || s.is(Items.FIRE_CHARGE)) return i;
        }
        return -1;
    }

    private static int findLoadedCrossbowSlot(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(s)) return i;
        }
        return -1;
    }
}
