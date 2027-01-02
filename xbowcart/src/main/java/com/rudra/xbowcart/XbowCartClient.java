package com.rudra.xbowcart;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.GuardBlockUtils;
import com.rudra.rudylib.InventoryUtils;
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
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class XbowCartClient implements ClientModInitializer {

    private static KeyMapping triggerKey;
    private static KeyMapping toggleReloadKey;

    private enum Step {
        IDLE,
        PLACE_RAIL,
        PLACE_CART,
        IGNITE_FRONT,
        PLACE_GUARD_BLOCK,
        FIRE_CROSSBOW,
        RELOAD_CARTS
    }

    private Step currentStep = Step.IDLE;
    private BlockPos firePos;
    private BlockPos railPos;
    private BlockPos guardPos;
    private Vec3 cartAim;
    private Vec3 guardShotTarget;
    private int railSlot = -1;
    private int cartSlot = -1;
    private int flintSlot = -1;
    private int crossbowSlot = -1;
    private int guardSlot = -1;
    private int cartsToPlace = 1;
    private int cartsPlaced = 0;
    private int reloadWaitTicks = 0;
    private final List<Integer> usedCartSlots = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        triggerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.xbowcart.trigger",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_LALT,
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        toggleReloadKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.xbowcart.toggle_reload",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_RALT,
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        MultiPlayerGameMode gameMode = mc.gameMode;

        if (player == null || level == null || gameMode == null) {
            reset();
            return;
        }

        while (toggleReloadKey.consumeClick()) {
            RudyConfig.INSTANCE.autoReloadEnabled = !RudyConfig.INSTANCE.autoReloadEnabled;
            RudyConfig.save();
            if (RudyConfig.INSTANCE.xbowReloadNotify) {
                player.sendOverlayMessage(Component.literal(
                        "Auto-Reload TNT Minecarts: " + (RudyConfig.INSTANCE.autoReloadEnabled ? "ON" : "OFF")
                ));
            }
        }

        while (triggerKey.consumeClick()) {
            if (currentStep == Step.IDLE && mc.gui.screen() == null && RudyConfig.INSTANCE.xbowCartEnabled) {
                startSequence(player, level);
            }
        }

        if (currentStep == Step.IDLE) {
            return;
        }

        switch (currentStep) {
            case PLACE_RAIL -> {
                Vec3 target = GuardBlockUtils.getReachableTopFacePoint(player, railPos);
                TargetingUtils.lookAt(player, target);
                player.getInventory().setSelectedSlot(railSlot);
                gameMode.useItemOn(
                        player,
                        InteractionHand.MAIN_HAND,
                        new BlockHitResult(target, Direction.UP, railPos.below(), false)
                );
                currentStep = Step.PLACE_CART;
            }

            case PLACE_CART -> {
                if (!(level.getBlockState(railPos).getBlock() instanceof BaseRailBlock)) {
                    reset();
                    return;
                }

                Inventory inv = player.getInventory();
                int activeCartSlot = (cartSlot >= 0 && cartSlot < 9 && inv.getItem(cartSlot).is(Items.TNT_MINECART))
                        ? cartSlot
                        : InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.TNT_MINECART));

                if (activeCartSlot == -1) {
                    currentStep = Step.IGNITE_FRONT;
                    return;
                }

                Vec3 railTarget = GuardBlockUtils.getReachableTopFacePoint(player, railPos).add(0.0, 0.0625, 0.0);
                TargetingUtils.lookAt(player, railTarget);
                inv.setSelectedSlot(activeCartSlot);
                gameMode.useItemOn(
                        player,
                        InteractionHand.MAIN_HAND,
                        new BlockHitResult(railTarget, Direction.UP, railPos, false)
                );
                OwnedCartTracker.recordOwnCart(railPos);
                RudyEvents.fireCartPlaced("xbow");
                if (!usedCartSlots.contains(activeCartSlot)) {
                    usedCartSlots.add(activeCartSlot);
                }
                cartsPlaced++;

                if (cartsPlaced < cartsToPlace) {
                    int nextCartSlot = (cartSlot >= 0 && cartSlot < 9 && inv.getItem(cartSlot).is(Items.TNT_MINECART))
                            ? cartSlot
                            : InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.TNT_MINECART));
                    if (nextCartSlot != -1) {
                        currentStep = Step.PLACE_CART;
                        return;
                    }
                }
                currentStep = Step.IGNITE_FRONT;
            }

            case IGNITE_FRONT -> {
                Vec3 fireTarget = GuardBlockUtils.getReachableTopFacePoint(player, firePos);
                TargetingUtils.lookAt(player, fireTarget);
                player.getInventory().setSelectedSlot(flintSlot);
                gameMode.useItemOn(
                        player,
                        InteractionHand.MAIN_HAND,
                        new BlockHitResult(fireTarget, Direction.UP, firePos.below(), false)
                );
                currentStep = (guardPos != null && guardSlot != -1)
                        ? Step.PLACE_GUARD_BLOCK
                        : Step.FIRE_CROSSBOW;
            }

            case PLACE_GUARD_BLOCK -> {
                Vec3 verifiedTarget = null;
                if (guardPos != null && guardSlot >= 0 && guardSlot < 9
                        && GuardBlockUtils.isValidGuardBlock(player.getInventory().getItem(guardSlot))
                        && GuardBlockUtils.canPlaceGuardBlock(player, level, guardPos)) {
                    verifiedTarget = GuardBlockUtils.findClearXbowLookTarget(player, railPos, firePos, guardPos);
                }

                if (verifiedTarget != null) {
                    Vec3 guardTarget = GuardBlockUtils.getReachableTopFacePoint(player, guardPos);
                    TargetingUtils.lookAt(player, guardTarget);
                    player.getInventory().setSelectedSlot(guardSlot);
                    gameMode.useItemOn(
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(guardTarget, Direction.UP, guardPos.below(), false)
                    );
                    guardShotTarget = verifiedTarget;
                } else {
                    guardShotTarget = null;
                }
                currentStep = Step.FIRE_CROSSBOW;
            }

            case FIRE_CROSSBOW -> {
                player.getInventory().setSelectedSlot(crossbowSlot);
                ItemStack held = player.getInventory().getItem(crossbowSlot);
                TargetingUtils.lookAt(player, guardShotTarget != null ? guardShotTarget : cartAim);

                if (held.is(Items.CROSSBOW) && CrossbowItem.isCharged(held)) {
                    gameMode.useItem(player, InteractionHand.MAIN_HAND);
                    RudyEvents.fireShotFired();
                }

                if (RudyConfig.INSTANCE.autoReloadEnabled) {
                    reloadWaitTicks = Math.max(0, RudyConfig.INSTANCE.autoReloadDelayTicks - 1);
                    currentStep = Step.RELOAD_CARTS;
                } else {
                    reset();
                }
            }

            case RELOAD_CARTS -> {
                if (mc.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
                    reset();
                    return;
                }
                if (reloadWaitTicks > 0) {
                    reloadWaitTicks--;
                    return;
                }

                Inventory inv = player.getInventory();
                int targetHotbarSlot = -1;
                while (!usedCartSlots.isEmpty()) {
                    int s = usedCartSlots.remove(0);
                    if (s >= 0 && s < 9 && inv.getItem(s).isEmpty()) {
                        targetHotbarSlot = s;
                        break;
                    }
                }
                if (targetHotbarSlot == -1 && usedCartSlots.isEmpty()) {
                    targetHotbarSlot = InventoryUtils.findEmptyHotbarSlot(inv);
                }

                if (targetHotbarSlot != -1) {
                    int backpackCartSlot = InventoryUtils.findBackpackSlot(inv, stack -> stack.is(Items.TNT_MINECART));
                    if (backpackCartSlot != -1) {
                        InventoryUtils.swapToHotbar(player, gameMode, backpackCartSlot, targetHotbarSlot);
                        if (!usedCartSlots.isEmpty()) {
                            return; // Refill next used slot on next tick (1 swap/tick)
                        }
                    }
                }
                reset();
            }

            case IDLE -> {
            }
        }
    }

    private void startSequence(LocalPlayer player, ClientLevel level) {
        Inventory inv = player.getInventory();
        railSlot = InventoryUtils.findHotbarSlot(inv, InventoryUtils::isAnyRail);
        cartSlot = InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.TNT_MINECART));
        flintSlot = InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.FLINT_AND_STEEL));
        crossbowSlot = InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.CROSSBOW));

        if (railSlot == -1 || cartSlot == -1 || flintSlot == -1 || crossbowSlot == -1) {
            return;
        }

        TargetingUtils.CartPlan basePlan = TargetingUtils.findCartPlan(player, level);
        if (basePlan == null) {
            return;
        }

        RudyConfig cfg = RudyConfig.INSTANCE;
        GuardBlockUtils.XbowPlanResult resolved = GuardBlockUtils.resolveXbowPlan(
                player, level, basePlan, cfg.guardBlockEnabled);
        if (resolved == null) {
            return;
        }

        if (!TargetingUtils.passesBlastGuard(player, resolved.railPos())) {
            RudyEvents.fireBlastBlocked();
            return;
        }
        if (cfg.blastGuardEnabled && cfg.stackBlastBuffer && cfg.cartStackCount >= 2) {
            double minD = cfg.effectiveBlastGuardDist();
            if (player.position().distanceToSqr(Vec3.atBottomCenterOf(resolved.railPos())) < minD * minD) {
                RudyEvents.fireBlastBlocked();
                return;
            }
        }

        this.railPos = resolved.railPos();
        this.firePos = resolved.firePos();
        this.cartAim = resolved.cartAim();
        this.guardPos = resolved.guardPos();
        this.guardShotTarget = resolved.guardShotTarget();
        this.guardSlot = (this.guardPos != null) ? GuardBlockUtils.findGuardBlockSlot(inv) : -1;
        this.cartsToPlace = Math.max(1, Math.min(4, cfg.cartStackCount));
        this.cartsPlaced = 0;
        this.usedCartSlots.clear();
        this.currentStep = Step.PLACE_RAIL;
    }

    private void reset() {
        currentStep = Step.IDLE;
        firePos = null;
        railPos = null;
        guardPos = null;
        cartAim = null;
        guardShotTarget = null;
        guardSlot = -1;
        cartsToPlace = 1;
        cartsPlaced = 0;
        reloadWaitTicks = 0;
        usedCartSlots.clear();
    }
}
