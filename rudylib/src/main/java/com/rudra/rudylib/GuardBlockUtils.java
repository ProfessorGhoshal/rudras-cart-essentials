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

    public record XbowShot(Vec3 lookTarget, Vec3 impactPoint) {}

    public record XbowPlanResult(
            BlockPos railPos,
            BlockPos firePos,
            Vec3 cartAim,
            BlockPos guardPos,
            Vec3 guardShotTarget,
            Vec3 impactPoint
    ) {}

    private GuardBlockUtils() {}

    /**
     * Picks a hotbar Guard Block slot according to RudyConfig.INSTANCE.guardBlockPriority:
     * 0 = Tanky First (highest blast resistance), 1 = Cheapest First, 2 = Right-to-Left.
     */
    public static int findGuardBlockSlot(Inventory inv) {
        int mode = Math.floorMod(RudyConfig.INSTANCE.guardBlockPriority, 3);

        if (mode == 2) {
            for (int i = 8; i >= 0; i--) {
                if (isValidGuardBlock(inv.getItem(i))) {
                    return i;
                }
            }
            return -1;
        }

        int bestSlot = -1;
        float bestRes = (mode == 0) ? -1.0f : Float.MAX_VALUE;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getItem(i);
            if (!isValidGuardBlock(stack)) continue;
            float res = getBlockBlastResistance(stack);
            if (mode == 0) {
                if (res > bestRes) {
                    bestRes = res;
                    bestSlot = i;
                }
            } else {
                if (res < bestRes) {
                    bestRes = res;
                    bestSlot = i;
                }
            }
        }
        return bestSlot;
    }

    public static float getBlockBlastResistance(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return 0.0f;
        }
        return blockItem.getBlock().getExplosionResistance();
    }

    /**
     * True when the block has weak blast resistance (e.g. dirt, wool, wood planks, glass),
     * so Cart Sight can color the shield amber instead of lime.
     */
    public static boolean isFragileGuardBlock(ItemStack stack) {
        return getBlockBlastResistance(stack) < 4.0f;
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
     * Resolves the xbowcart placement plan with Guard Block support for BOTH
     * cardinal and ordinal (diagonal) directions, plus optional -1/+1/+2 slopes.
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
        Vec3 baseImpact = findDirectImpactPoint(player, railPos, firePos);

        if (!guardEnabled || findGuardBlockSlot(player.getInventory()) == -1) {
            return new XbowPlanResult(railPos, firePos, cartAim, null, null, baseImpact);
        }

        BlockPos base = player.blockPosition();
        int dy = railPos.getY() - base.getY();
        boolean allowSlope = RudyConfig.INSTANCE.guardBlockSlopeEnabled;
        if (allowSlope ? (dy < -1 || dy > 2) : (dy != 0)) {
            return new XbowPlanResult(railPos, firePos, cartAim, null, null, baseImpact);
        }

        int stepX = Integer.signum(firePos.getX() - base.getX());
        int stepZ = Integer.signum(firePos.getZ() - base.getZ());
        int[] yCandidates = getGuardYCandidates(base.getY(), dy);

        // Diagonal (ordinal) shot: try pushing out to step 3 so guard fits at step 1
        if (stepX != 0 && stepZ != 0) {
            if (firePos.equals(base.offset(stepX, dy, stepZ))
                    && railPos.equals(base.offset(stepX * 2, dy, stepZ * 2))) {
                BlockPos extFire = base.offset(stepX * 2, dy, stepZ * 2);
                BlockPos extRail = base.offset(stepX * 3, dy, stepZ * 3);

                if (canPlaceAt(player, level, extRail) && canPlaceAt(player, level, extFire)) {
                    for (int gy : yCandidates) {
                        BlockPos extGuard = new BlockPos(base.getX() + stepX, gy, base.getZ() + stepZ);
                        if (extGuard.equals(extRail) || extGuard.equals(extFire)) continue;
                        if (!canPlaceGuardBlock(player, level, extGuard)) continue;

                        XbowShot shot = findClearXbowShot(player, extRail, extFire, extGuard);
                        if (shot != null) {
                            Vec3 extCartAim = Vec3.atBottomCenterOf(extRail).add(0.0, 0.35, 0.0);
                            return new XbowPlanResult(extRail, extFire, extCartAim, extGuard, shot.lookTarget(), shot.impactPoint());
                        }
                    }
                }
            }
            return new XbowPlanResult(railPos, firePos, cartAim, null, null, baseImpact);
        }

        // Cardinal shot: try preferred guard Y candidate(s) with verified bolt clearance
        if (stepX != 0 || stepZ != 0) {
            for (int gy : yCandidates) {
                BlockPos guardPos = new BlockPos(base.getX() + stepX, gy, base.getZ() + stepZ);
                if (guardPos.equals(railPos) || guardPos.equals(firePos)) continue;
                if (!canPlaceGuardBlock(player, level, guardPos)) continue;

                XbowShot shot = findClearXbowShot(player, railPos, firePos, guardPos);
                if (shot != null) {
                    return new XbowPlanResult(railPos, firePos, cartAim, guardPos, shot.lookTarget(), shot.impactPoint());
                }
            }
        }

        return new XbowPlanResult(railPos, firePos, cartAim, null, null, baseImpact);
    }

    public static BlockPos findXbowGuardBlockPos(
            LocalPlayer player,
            ClientLevel level,
            BlockPos railPos,
            BlockPos firePos
    ) {
        if (railPos == null || firePos == null) return null;
        BlockPos base = player.blockPosition();
        int dy = railPos.getY() - base.getY();
        boolean allowSlope = RudyConfig.INSTANCE.guardBlockSlopeEnabled;
        if (allowSlope ? (dy < -1 || dy > 2) : (dy != 0)) {
            return null;
        }
        int stepX = Integer.signum(firePos.getX() - base.getX());
        int stepZ = Integer.signum(firePos.getZ() - base.getZ());
        if (stepX == 0 && stepZ == 0) return null;

        for (int gy : getGuardYCandidates(base.getY(), dy)) {
            BlockPos candidate = new BlockPos(base.getX() + stepX, gy, base.getZ() + stepZ);
            if (candidate.equals(railPos) || candidate.equals(firePos)) continue;
            if (canPlaceGuardBlock(player, level, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static BlockPos findInstaGuardBlockPos(
            LocalPlayer player,
            ClientLevel level,
            BlockPos railPos
    ) {
        if (railPos == null) return null;
        BlockPos base = player.blockPosition();
        int dy = railPos.getY() - base.getY();
        boolean allowSlope = RudyConfig.INSTANCE.guardBlockSlopeEnabled;
        if (allowSlope ? (dy < -1 || dy > 2) : (dy != 0)) {
            return null;
        }
        int stepX = Integer.signum(railPos.getX() - base.getX());
        int stepZ = Integer.signum(railPos.getZ() - base.getZ());
        if (stepX == 0 && stepZ == 0) return null;

        for (int gy : getGuardYCandidates(base.getY(), dy)) {
            BlockPos candidate = new BlockPos(base.getX() + stepX, gy, base.getZ() + stepZ);
            if (candidate.equals(railPos)) continue;
            if (canPlaceGuardBlock(player, level, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static int[] getGuardYCandidates(int baseY, int dy) {
        return switch (dy) {
            case -1 -> new int[]{baseY - 1, baseY};
            case 1 -> new int[]{baseY, baseY + 1};
            case 2 -> new int[]{baseY + 1, baseY};
            default -> new int[]{baseY};
        };
    }

    /**
     * Returns the nearest point on the top face of pos.below() (clamped inward
     * by 0.1 so clicks always land squarely on the intended block face).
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
        Vec3 hitPoint = getReachableTopFacePoint(player, pos);
        return player.getEyePosition().distanceToSqr(hitPoint) <= maxReach * maxReach;
    }

    public static boolean segmentIntersectsBlock(Vec3 start, Vec3 end, BlockPos blockPos) {
        return new AABB(blockPos).clip(start, end).isPresent();
    }

    /**
     * Backwards-compatible helper returning just the eye-relative look target.
     */
    public static Vec3 findClearXbowLookTarget(
            LocalPlayer player,
            BlockPos railPos,
            BlockPos firePos,
            BlockPos guardPos
    ) {
        XbowShot shot = findClearXbowShot(player, railPos, firePos, guardPos);
        return (shot != null) ? shot.lookTarget() : null;
    }

    /**
     * Simulates a real crossbow bolt spawning at (eyeY - 0.1) at 3.15 blocks/tick.
     * Returns both the look target and predicted cart impact point.
     */
    public static XbowShot findClearXbowShot(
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

        AABB guardBox = new AABB(
                guardPos.getX() - 0.02, guardPos.getY(), guardPos.getZ() - 0.02,
                guardPos.getX() + 1.02, guardPos.getY() + 1.04, guardPos.getZ() + 1.02
        );
        AABB fireBox = new AABB(
                firePos.getX(), firePos.getY(), firePos.getZ(),
                firePos.getX() + 1.0, firePos.getY() + 1.0, firePos.getZ() + 1.0
        );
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
                Vec3 impact = simBoltImpact(spawn, dir, guardBox, fireBox, cartBox);
                if (impact != null) {
                    return new XbowShot(eye.add(dir.scale(3.0)), impact);
                }
            }
        }
        return null;
    }

    private static Vec3 findDirectImpactPoint(LocalPlayer player, BlockPos railPos, BlockPos firePos) {
        if (player == null || railPos == null || firePos == null) return null;
        Vec3 eye = player.getEyePosition();
        Vec3 spawn = new Vec3(eye.x, eye.y - 0.1, eye.z);
        Vec3 aimPoint = Vec3.atBottomCenterOf(railPos).add(0.0, 0.35, 0.0);
        Vec3 dir = aimPoint.subtract(spawn).normalize();
        AABB fireBox = new AABB(
                firePos.getX(), firePos.getY(), firePos.getZ(),
                firePos.getX() + 1.0, firePos.getY() + 1.0, firePos.getZ() + 1.0
        );
        AABB cartBox = new AABB(
                railPos.getX() + 0.02, railPos.getY() + 0.06, railPos.getZ() + 0.02,
                railPos.getX() + 0.98, railPos.getY() + 0.76, railPos.getZ() + 0.98
        );
        return simBoltImpact(spawn, dir, null, fireBox, cartBox);
    }

    private static Vec3 simBoltImpact(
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

        for (int tick = 0; tick < 6; tick++) {
            Vec3 next = pos.add(vel);
            int subSteps = 6;
            Vec3 prevSub = pos;
            for (int s = 1; s <= subSteps; s++) {
                Vec3 curSub = pos.lerp(next, (double) s / subSteps);
                if (guardBox != null && guardBox.clip(prevSub, curSub).isPresent()) {
                    return null;
                }
                if (fireBox.clip(prevSub, curSub).isPresent() || fireBox.contains(curSub)) {
                    touchedFire = true;
                }
                var cartHit = cartBox.clip(prevSub, curSub);
                if (cartHit.isPresent()) {
                    return touchedFire ? cartHit.get() : null;
                }
                if (cartBox.contains(curSub)) {
                    return touchedFire ? curSub : null;
                }
                prevSub = curSub;
            }
            pos = next;
            vel = new Vec3(vel.x * 0.99, vel.y * 0.99 - 0.05, vel.z * 0.99);
        }
        return null;
    }
}
