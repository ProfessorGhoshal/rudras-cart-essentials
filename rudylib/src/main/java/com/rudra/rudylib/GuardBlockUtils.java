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

    /**
     * For xbowcart: finds the empty foot-level (dy == 0) block between the player and firePos.
     * Returns null for -1/+1/+2 slopes or when there is no open gap between player and fire.
     */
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

    /**
     * For instacart: finds the foot-level (dy == 0) block directly in front of railPos.
     * Returns null for -1/+1/+2 slopes or when railPos is adjacent to the player.
     */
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
}
