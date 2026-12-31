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
