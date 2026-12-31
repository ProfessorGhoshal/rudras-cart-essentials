package com.rudra.rudylib;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class GuardBlockUtils {

    public record XbowPlanResult(
            BlockPos railPos,
            BlockPos firePos,
            Vec3 cartAim,
            BlockPos guardPos,
            Vec3 guardShotTarget
    ) {}

    private GuardBlockUtils() {}

    public static int findGuardBlockSlot(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            if (isValidGuardBlock(inv.getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isValidGuardBlock(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return false;
        }
        Block block = blockItem.getBlock();
        if (block instanceof FallingBlock
                || block instanceof BaseRailBlock
                || block instanceof TntBlock
                || block instanceof CraftingTableBlock) {
            return false;
        }
        BlockState state = block.defaultBlockState();
        if (state.hasBlockEntity()) {
            return false;
        }
        return state.isSolidRender()
                && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /**
     * Resolves the xbowcart placement plan with flat (dy == 0) Guard Block support
     * for BOTH cardinal and ordinal (diagonal) directions.
     *
     * On flat diagonal shots, tries pushing the plan out one block
     * (guard = step 1, fire = step 2, rail = step 3) within Survival reach and
     * with verified crossbow bolt clearance. Falls back silently to basePlan
     * if Guard Block is off, no block is in the hotbar, step 3 is blocked/out of
     * reach, or no clear bolt trajectory exists.
     */
    public static XbowPlanResult resolveXbowPlan(
            LocalPlayer player,
            ClientLevel level,
            TargetingUtils.CartPlan basePlan,
            boolean guardEnabled
    ) {
        if (player == null || level == null || basePlan == null) {
            return null;
        }

        BlockPos railPos = basePlan.railPos();
        BlockPos firePos = basePlan.firePos();
        Vec3 cartAim = basePlan.cartAim();

        if (!guardEnabled || findGuardBlockSlot(player.getInventory()) == -1) {
            return new XbowPlanResult(railPos, firePos, cartAim, null, null);
        }

        BlockPos base = player.blockPosition();
        if (railPos.getY() != base.getY() || firePos.getY() != base.getY()) {
            return new XbowPlanResult(railPos, firePos, cartAim, null, null);
        }

        int stepX = Integer.signum(firePos.getX() - base.getX());
        int stepZ = Integer.signum(firePos.getZ() - base.getZ());

        // Flat diagonal (ordinal) shot: try pushing out to step 3 so guard fits at step 1
        if (stepX != 0 && stepZ != 0) {
            if (firePos.equals(base.offset(stepX, 0, stepZ))
                    && railPos.equals(base.offset(stepX * 2, 0, stepZ * 2))) {
                BlockPos extGuard = base.offset(stepX, 0, stepZ);
                BlockPos extFire = base.offset(stepX * 2, 0, stepZ * 2);
                BlockPos extRail = base.offset(stepX * 3, 0, stepZ * 3);

                if (canPlaceAt(player, level, extRail)
                        && canPlaceAt(player, level, extFire)
                        && canPlaceGuardBlock(player, level, extGuard)
                        && !extGuard.equals(extRail)
                        && !extGuard.equals(extFire)) {
                    Vec3 clearTarget = findClearXbowLookTarget(player, extRail, extFire, extGuard);
                    if (clearTarget != null) {
                        Vec3 extCartAim = Vec3.atBottomCenterOf(extRail).add(0.0, 0.35, 0.0);
                        return new XbowPlanResult(extRail, extFire, extCartAim, extGuard, clearTarget);
                    }
                }
            }
            return new XbowPlanResult(railPos, firePos, cartAim, null, null);
        }

        // Flat cardinal shot: existing step 1 guard logic
        BlockPos guardPos = findXbowGuardBlockPos(player, level, railPos, firePos);
        if (guardPos != null) {
            Vec3 clearTarget = findClearXbowLookTarget(player, railPos, firePos, guardPos);
            if (clearTarget != null) {
                return new XbowPlanResult(railPos, firePos, cartAim, guardPos, clearTarget);
            }
        }

        return new XbowPlanResult(railPos, firePos, cartAim, null, null);
    }

    public static BlockPos findXbowGuardBlockPos(
            LocalPlayer player,
            ClientLevel level,
            BlockPos railPos,
            BlockPos firePos
    ) {
        if (railPos == null || firePos == null) return null;
        BlockPos base = player.blockPosition();
        if (railPos.getY() != base.getY() || firePos.getY() != base.getY()) {
            return null;
        }
        int stepX = Integer.signum(firePos.getX() - base.getX());
        int stepZ = Integer.signum(firePos.getZ() - base.getZ());
        if (stepX == 0 && stepZ == 0) return null;

        BlockPos candidate = base.offset(stepX, 0, stepZ);
        if (candidate.equals(railPos) || candidate.equals(firePos)) {
            return null;
        }
        return canPlaceGuardBlock(player, level, candidate) ? candidate : null;
    }

    public static BlockPos findInstaGuardBlockPos(
            LocalPlayer player,
            ClientLevel level,
            BlockPos railPos
    ) {
        if (railPos == null) return null;
        BlockPos base = player.blockPosition();
        if (railPos.getY() != base.getY()) {
            return null;
        }
        int stepX = Integer.signum(railPos.getX() - base.getX());
        int stepZ = Integer.signum(railPos.getZ() - base.getZ());
        if (stepX == 0 && stepZ == 0) return null;

        BlockPos candidate = base.offset(stepX, 0, stepZ);
        if (candidate.equals(railPos)) {
            return null;
        }
        return canPlaceGuardBlock(player, level, candidate) ? candidate : null;
    }

    /**
     * Returns the nearest point on the top face of pos.below() (clamped inward
     * by 0.1 so clicks always land squarely on the intended block face).
     * Keeps diagonal step-3 rail placement inside Survival's 4.5-block reach.
     */
    public static Vec3 getReachableTopFacePoint(LocalPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        double x = Math.max(pos.getX() + 0.1, Math.min(pos.getX() + 0.9, eye.x));
        double z = Math.max(pos.getZ() + 0.1, Math.min(pos.getZ() + 0.9, eye.z));
        return new Vec3(x, pos.getY(), z);
    }

    public static boolean canPlaceAt(LocalPlayer player, ClientLevel level, BlockPos pos) {
        if (!TargetingUtils.isPlaceable(level, pos)) {
            return false;
        }
        if (level.getBlockState(pos.below()).canBeReplaced()) {
            return false;
        }
        double maxReach = Math.max(1.0, player.blockInteractionRange() - 0.05);
        Vec3 hitPoint = getReachableTopFacePoint(player, pos);
        return player.getEyePosition().distanceToSqr(hitPoint) <= maxReach * maxReach;
    }

    public static boolean canPlaceGuardBlock(LocalPlayer player, ClientLevel level, BlockPos pos) {
        if (!TargetingUtils.isPlaceable(level, pos)) {
            return false;
        }
        if (level.getBlockState(pos.below()).canBeReplaced()) {
            return false;
        }
        if (player.getBoundingBox().intersects(new AABB(pos))) {
            return false;
        }
        double maxReach = Math.max(1.0, player.blockInteractionRange() - 0.05);
        return player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= maxReach * maxReach;
    }

    public static boolean segmentIntersectsBlock(Vec3 start, Vec3 end, BlockPos blockPos) {
        return new AABB(blockPos).clip(start, end).isPresent();
    }

    /**
     * Simulates a real crossbow bolt spawning at (eyeY - 0.1) at 3.15 blocks/tick.
     * Returns an eye-relative look target whose bolt clears the padded guard block,
     * passes through firePos to ignite, and hits the upper face of the TNT minecart.
     * Returns null if no clear shot exists (so we never place a block that eats our bolt).
     */
    public static Vec3 findClearXbowLookTarget(
            LocalPlayer player,
            BlockPos railPos,
            BlockPos firePos,
            BlockPos guardPos
    ) {
        if (player == null || railPos == null || firePos == null || guardPos == null) {
            return null;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 spawn = new Vec3(eye.x, eye.y - 0.1, eye.z);

        // Padded guard box so the bolt never snags the top edge/corner
        AABB guardBox = new AABB(
                guardPos.getX() - 0.02, guardPos.getY(), guardPos.getZ() - 0.02,
                guardPos.getX() + 1.02, guardPos.getY() + 1.04, guardPos.getZ() + 1.02
        );
        // Full 1-block fire ignition volume
        AABB fireBox = new AABB(
                firePos.getX(), firePos.getY(), firePos.getZ(),
                firePos.getX() + 1.0, firePos.getY() + 1.0, firePos.getZ() + 1.0
        );
        // TNT minecart hitbox sits slightly above rail floor up to ~0.76
        AABB cartBox = new AABB(
                railPos.getX() + 0.02, railPos.getY() + 0.06, railPos.getZ() + 0.02,
                railPos.getX() + 0.98, railPos.getY() + 0.76, railPos.getZ() + 0.98
        );

        Vec3 center = Vec3.atBottomCenterOf(railPos);
        double[] yOffsets = { 0.70, 0.66, 0.62, 0.58, 0.54, 0.73 };
        double[] towardOffsets = { 0.0, 0.18, -0.18, 0.30 };

        Vec3 toRail = new Vec3(center.x - spawn.x, 0.0, center.z - spawn.z);
        double horizLen = toRail.length();
        if (horizLen < 0.5) return null;
        Vec3 fwd = toRail.scale(1.0 / horizLen);

        for (double yOff : yOffsets) {
            for (double along : towardOffsets) {
                Vec3 aimPoint = new Vec3(
                        center.x + fwd.x * along,
                        railPos.getY() + yOff,
                        center.z + fwd.z * along
                );
                Vec3 dir = aimPoint.subtract(spawn).normalize();
                if (simBoltClearsAndHits(spawn, dir, guardBox, fireBox, cartBox)) {
                    // Return target relative to eye position so lookAt matches exact spawn direction
                    return eye.add(dir.scale(3.0));
                }
            }
        }
        return null;
    }

    private static boolean simBoltClearsAndHits(
            Vec3 spawn,
            Vec3 dir,
            AABB guardBox,
            AABB fireBox,
            AABB cartBox
    ) {
        double speed = 3.15;
        Vec3 vel = dir.scale(speed);
        Vec3 pos = spawn;
        boolean touchedFire = false;

        // Sub-step each tick for accurate edge clipping
        for (int tick = 0; tick < 6; tick++) {
            Vec3 next = pos.add(vel);
            int subSteps = 6;
            Vec3 prevSub = pos;
            for (int s = 1; s <= subSteps; s++) {
                Vec3 curSub = pos.lerp(next, (double) s / subSteps);
                if (guardBox.clip(prevSub, curSub).isPresent()) {
                    return false;
                }
                if (fireBox.clip(prevSub, curSub).isPresent() || fireBox.contains(curSub)) {
                    touchedFire = true;
                }
                if (cartBox.clip(prevSub, curSub).isPresent() || cartBox.contains(curSub)) {
                    return touchedFire;
                }
                prevSub = curSub;
            }
            pos = next;
            vel = new Vec3(vel.x * 0.99, vel.y * 0.99 - 0.05, vel.z * 0.99);
        }
        return false;
    }
}
