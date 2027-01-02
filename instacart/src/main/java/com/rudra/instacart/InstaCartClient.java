package com.rudra.instacart;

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
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class InstaCartClient implements ClientModInitializer {

    private static final int[] OCTANT_DX = {0, -1, -1, -1, 0, 1, 1, 1};
    private static final int[] OCTANT_DZ = {1, 1, 0, -1, -1, -1, 0, 1};

    private static KeyMapping triggerKey;

    private enum Step {
        IDLE,
        PLACE_GUARD_BLOCK,
        START_DRAW,
        DRAWING,
        PLACE_RAIL,
        PLACE_CART,
        RELOAD_CARTS
    }

    private record ShotPlan(BlockPos railPos, BlockPos guardPos, float yaw, float pitch, int drawTicks) {
    }

    private Step currentStep = Step.IDLE;
    private ShotPlan activePlan;
    private int ticksDrawn = 0;
    private int reloadWaitTicks = 0;
    private int bowSlot = -1;
    private int railSlot = -1;
    private int cartSlot = -1;
    private int guardSlot = -1;
    private int cartsToPlace = 1;
    private int cartsPlaced = 0;
    private boolean holdingUseKey = false;
    private final List<Integer> usedCartSlots = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        triggerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.instacart.trigger",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        MultiPlayerGameMode gameMode = mc.gameMode;

        if (player == null || level == null || gameMode == null) {
            reset(mc);
            return;
        }

        while (triggerKey.consumeClick()) {
            if (currentStep == Step.IDLE && mc.gui.screen() == null && RudyConfig.INSTANCE.instaCartEnabled) {
                startSequence(player, level);
            }
        }

        if (currentStep == Step.IDLE) {
            return;
        }

        switch (currentStep) {
            case PLACE_GUARD_BLOCK -> {
                BlockPos gp = activePlan.guardPos();
                if (gp != null && guardSlot >= 0 && guardSlot < 9
                        && GuardBlockUtils.isValidGuardBlock(player.getInventory().getItem(guardSlot))
                        && GuardBlockUtils.canPlaceGuardBlock(player, level, gp)) {
                    Vec3 guardTarget = GuardBlockUtils.getReachableTopFacePoint(player, gp);
                    TargetingUtils.lookAt(player, guardTarget);
                    player.getInventory().setSelectedSlot(guardSlot);
                    gameMode.useItemOn(
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(guardTarget, Direction.UP, gp.below(), false)
                    );
                }
                currentStep = Step.START_DRAW;
            }

            case START_DRAW -> {
                player.getInventory().setSelectedSlot(bowSlot);
                player.setYRot(activePlan.yaw());
                player.setXRot(activePlan.pitch());

                mc.options.keyUse.setDown(true);
                holdingUseKey = true;
                gameMode.useItem(player, InteractionHand.MAIN_HAND);
                ticksDrawn = 0;
                currentStep = Step.DRAWING;
            }

            case DRAWING -> {
                if (mc.gui.screen() != null || !player.getInventory().getItem(bowSlot).is(Items.BOW)) {
                    reset(mc);
                    return;
                }

                player.getInventory().setSelectedSlot(bowSlot);
                player.setYRot(activePlan.yaw());
                player.setXRot(activePlan.pitch());
                ticksDrawn++;

                if (ticksDrawn >= activePlan.drawTicks()) {
                    mc.options.keyUse.setDown(false);
                    holdingUseKey = false;
                    gameMode.releaseUsingItem(player);
                    RudyEvents.fireShotFired();
                    currentStep = Step.PLACE_RAIL;
                }
            }

            case PLACE_RAIL -> {
                BlockPos railPos = activePlan.railPos();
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
                BlockPos railPos = activePlan.railPos();
                if (!(level.getBlockState(railPos).getBlock() instanceof BaseRailBlock)) {
                    reset(mc);
                    return;
                }

                Inventory inv = player.getInventory();
                int activeCartSlot = (cartSlot >= 0 && cartSlot < 9 && inv.getItem(cartSlot).is(Items.TNT_MINECART))
                        ? cartSlot
                        : InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.TNT_MINECART));

                if (activeCartSlot != -1) {
                    Vec3 railTarget = GuardBlockUtils.getReachableTopFacePoint(player, railPos).add(0.0, 0.0625, 0.0);
                    TargetingUtils.lookAt(player, railTarget);
                    inv.setSelectedSlot(activeCartSlot);
                    gameMode.useItemOn(
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(railTarget, Direction.UP, railPos, false)
                    );
                    OwnedCartTracker.recordOwnCart(railPos);
                    RudyEvents.fireCartPlaced("instacart");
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
                }

                if (RudyConfig.INSTANCE.autoReloadEnabled) {
                    reloadWaitTicks = Math.max(0, RudyConfig.INSTANCE.autoReloadDelayTicks - 1);
                    currentStep = Step.RELOAD_CARTS;
                } else {
                    reset(mc);
                }
            }

            case RELOAD_CARTS -> {
                if (mc.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
                    reset(mc);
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
                reset(mc);
            }

            case IDLE -> {
            }
        }
    }

    private void startSequence(LocalPlayer player, ClientLevel level) {
        Inventory inv = player.getInventory();
        bowSlot = InventoryUtils.findHotbarSlot(inv, InstaCartClient::isFlameBow);
        railSlot = InventoryUtils.findHotbarSlot(inv, InventoryUtils::isAnyRail);
        cartSlot = InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.TNT_MINECART));

        if (bowSlot == -1 || railSlot == -1 || cartSlot == -1) {
            return;
        }

        boolean hasArrows = player.isCreative()
                || InventoryUtils.countMatching(player, InventoryUtils::isAnyArrow) > 0;
        if (!hasArrows) {
            return;
        }

        RudyConfig cfg = RudyConfig.INSTANCE;
        guardSlot = cfg.guardBlockEnabled ? GuardBlockUtils.findGuardBlockSlot(inv) : -1;
        cartsToPlace = Math.max(1, Math.min(4, cfg.cartStackCount));

        ShotPlan plan = findBestShotPlan(player, level, guardSlot != -1, cartsToPlace);
        if (plan == null) {
            return;
        }

        if (!TargetingUtils.passesBlastGuard(player, plan.railPos())) {
            RudyEvents.fireBlastBlocked();
            return;
        }
        if (cfg.blastGuardEnabled && cfg.stackBlastBuffer && cartsToPlace >= 2) {
            double minD = cfg.effectiveBlastGuardDist();
            if (player.position().distanceToSqr(Vec3.atBottomCenterOf(plan.railPos())) < minD * minD) {
                RudyEvents.fireBlastBlocked();
                return;
            }
        }

        this.activePlan = plan;
        this.cartsPlaced = 0;
        this.usedCartSlots.clear();
        this.currentStep = (plan.guardPos() != null && guardSlot != -1)
                ? Step.PLACE_GUARD_BLOCK
                : Step.START_DRAW;
    }

    private ShotPlan findBestShotPlan(LocalPlayer player, ClientLevel level, boolean allowGuardBlock, int stackCount) {
        double wrappedYaw = Mth.wrapDegrees(player.getYRot());
        int octant = Math.floorMod(Math.round(wrappedYaw / 45.0f), 8);
        int dx = OCTANT_DX[octant];
        int dz = OCTANT_DZ[octant];
        boolean isDiagonal = (dx != 0 && dz != 0);

        BlockPos base = player.blockPosition();
        Vec3 eyePos = player.getEyePosition();
        double maxReach = Math.max(1.0, player.blockInteractionRange() - 0.05);
        double maxReachSq = maxReach * maxReach;

        int desiredDy = getDesiredDy(player, level, base, eyePos, maxReach, isDiagonal);
        int[] dyOrder = buildDyOrder(desiredDy);
        int[] railSteps = isDiagonal ? new int[]{2, 1} : new int[]{2, 3};

        // Insta-Cart Arrow Sync: give extra flight ticks so every stacked cart spawns before detonation
        int minFlightTick = 2 + stackCount;

        for (int dy : dyOrder) {
            for (int railStep : railSteps) {
                BlockPos candidateRail = base.offset(dx * railStep, dy, dz * railStep);
                if (!TargetingUtils.isPlaceable(level, candidateRail)
                        || !level.getBlockState(candidateRail.above()).canBeReplaced()) {
                    continue;
                }

                Vec3 railClick = GuardBlockUtils.getReachableTopFacePoint(player, candidateRail);
                Vec3 cartClick = railClick.add(0.0, 0.0625, 0.0);
                if (eyePos.distanceToSqr(railClick) > maxReachSq
                        || eyePos.distanceToSqr(cartClick) > maxReachSq) {
                    continue;
                }

                BlockPos guardPos = allowGuardBlock
                        ? GuardBlockUtils.findInstaGuardBlockPos(player, level, candidateRail)
                        : null;

                ShotPlan solved = solveBallistics(player, level, eyePos, candidateRail, guardPos, minFlightTick);
                if (solved != null) {
                    return solved;
                }
                if (guardPos != null) {
                    solved = solveBallistics(player, level, eyePos, candidateRail, null, minFlightTick);
                    if (solved != null) {
                        return solved;
                    }
                }
            }
        }
        return null;
    }

    private ShotPlan solveBallistics(
            LocalPlayer player,
            ClientLevel level,
            Vec3 eyePos,
            BlockPos railPos,
            BlockPos guardPos,
            int minFlightTick
    ) {
        Vec3 spawn = new Vec3(eyePos.x, eyePos.y - 0.1, eyePos.z);
        Vec3 center = Vec3.atBottomCenterOf(railPos);
        double toX = center.x - spawn.x;
        double toZ = center.z - spawn.z;
        double horizTarget = Math.sqrt(toX * toX + toZ * toZ);
        if (horizTarget < 0.5) return null;

        double dirX = toX / horizTarget;
        double dirZ = toZ / horizTarget;
        float yaw = (float) (Mth.atan2(toZ, toX) * (180.0 / Math.PI)) - 90.0f;

        double cartMinY = railPos.getY() + 0.05;
        double cartMaxY = railPos.getY() + 0.72;
        double hitMinH = horizTarget - 0.42;
        double hitMaxH = horizTarget + 0.42;

        int minDrawTicks = Math.max(3, Math.min(9, RudyConfig.INSTANCE.instaCartPowerTicks));
        for (int drawTicks = minDrawTicks; drawTicks <= 9; drawTicks++) {
            double power = getBowPower(drawTicks);
            if (power < 0.1) continue;
            double speed = power * 3.0;

            ShotPlan bestForTicks = null;
            int bestFlight = Integer.MAX_VALUE;

            for (int pitchDeg = -60; pitchDeg <= 45; pitchDeg += 2) {
                double pitchRad = Math.toRadians(pitchDeg);
                double vh = speed * Math.cos(pitchRad);
                double vy = speed * (-Math.sin(pitchRad));

                double h = 0.0;
                double y = spawn.y;
                Vec3 prevPos = spawn;
                boolean blocked = false;

                for (int tick = 1; tick <= 22; tick++) {
                    h += vh;
                    y += vy;
                    Vec3 nextPos = new Vec3(spawn.x + dirX * h, y, spawn.z + dirZ * h);

                    if (guardPos != null && GuardBlockUtils.segmentIntersectsBlock(prevPos, nextPos, guardPos)) {
                        blocked = true;
                        break;
                    }

                    BlockHitResult hit = level.clip(new ClipContext(
                            prevPos,
                            nextPos,
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            player
                    ));
                    if (hit.getType() != HitResult.Type.MISS && !hit.getBlockPos().equals(railPos)) {
                        blocked = true;
                        break;
                    }

                    if (tick >= minFlightTick && h >= hitMinH && h <= hitMaxH && y >= cartMinY && y <= cartMaxY) {
                        if (tick < bestFlight) {
                            bestFlight = tick;
                            bestForTicks = new ShotPlan(railPos, guardPos, yaw, (float) pitchDeg, drawTicks);
                        }
                        break;
                    }

                    if (h > hitMaxH + 0.5 || y < cartMinY - 1.5) {
                        break;
                    }

                    prevPos = nextPos;
                    vh *= 0.99;
                    vy = vy * 0.99 - 0.05;
                }

                if (blocked) continue;
            }

            if (bestForTicks != null) {
                return bestForTicks;
            }
        }
        return null;
    }

    private static double getBowPower(int useTicks) {
        double f = useTicks / 20.0;
        f = (f * f + f * 2.0) / 3.0;
        return Math.min(f, 1.0);
    }

    private static int getDesiredDy(
            LocalPlayer player,
            ClientLevel level,
            BlockPos base,
            Vec3 eyePos,
            double maxReach,
            boolean isDiagonal
    ) {
        Vec3 look = player.getLookAngle();
        Vec3 rayEnd = eyePos.add(look.x * maxReach, look.y * maxReach, look.z * maxReach);
        BlockHitResult crossHit = level.clip(new ClipContext(
                eyePos,
                rayEnd,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));

        if (crossHit.getType() == HitResult.Type.BLOCK) {
            int targetY = crossHit.getDirection() == Direction.UP
                    ? crossHit.getBlockPos().getY() + 1
                    : crossHit.getBlockPos().getY();
            return Mth.clamp(targetY - base.getY(), -1, 2);
        }

        double expectedHoriz = isDiagonal ? 2.83 : 2.0;
        double clampedPitch = Mth.clamp(player.getXRot(), -60.0f, 60.0f);
        double estimatedY = eyePos.y + expectedHoriz * Math.tan(Math.toRadians(-clampedPitch)) - 0.30;
        return Mth.clamp((int) Math.round(estimatedY - base.getY()), -1, 2);
    }

    private static int[] buildDyOrder(int desiredDy) {
        int[] order = {0, 1, -1, 2};
        for (int i = 0; i < order.length - 1; i++) {
            for (int j = i + 1; j < order.length; j++) {
                if (Math.abs(order[j] - desiredDy) < Math.abs(order[i] - desiredDy)) {
                    int tmp = order[i];
                    order[i] = order[j];
                    order[j] = tmp;
                }
            }
        }
        return order;
    }

    private static boolean isFlameBow(ItemStack stack) {
        if (!stack.is(Items.BOW)) return false;
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> holder : enchants.keySet()) {
            if (holder.is(Enchantments.FLAME) && enchants.getLevel(holder) > 0) {
                return true;
            }
        }
        return false;
    }

    private void reset(Minecraft mc) {
        if (holdingUseKey && mc != null && mc.options != null) {
            mc.options.keyUse.setDown(false);
            holdingUseKey = false;
        }
        currentStep = Step.IDLE;
        activePlan = null;
        ticksDrawn = 0;
        reloadWaitTicks = 0;
        guardSlot = -1;
        cartsToPlace = 1;
        cartsPlaced = 0;
        usedCartSlots.clear();
    }
}
