package com.rudra.rudylib;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class TargetingUtils {

    // Octant 0..7 mapped from wrapped yaw: S, SW, W, NW, N, NE, E, SE
    private static final int[] OCTANT_DX = {0, -1, -1, -1, 0, 1, 1, 1};
    private static final int[] OCTANT_DZ = {1, 1, 0, -1, -1, -1, 0, 1};

    public record CartPlan(BlockPos firePos, BlockPos railPos, Vec3 cartAim, int dy) {
    }

    private TargetingUtils() {
    }

    public static CartPlan findCartPlan(LocalPlayer player, ClientLevel level) {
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
        int[] railSteps = isDiagonal ? new int[]{2} : new int[]{3, 2};

        for (int dy : dyOrder) {
            for (int railStep : railSteps) {
                BlockPos candidateRail = base.offset(dx * railStep, dy, dz * railStep);
                if (!isPlaceable(level, candidateRail)
                        || !level.getBlockState(candidateRail.above()).canBeReplaced()) {
                    continue;
                }

                Vec3 railClick = Vec3.atBottomCenterOf(candidateRail);
                Vec3 cartClick = railClick.add(0.0, 0.0625, 0.0);
                if (eyePos.distanceToSqr(railClick) > maxReachSq
                        || eyePos.distanceToSqr(cartClick) > maxReachSq) {
                    continue;
                }

                Vec3 cartAim = railClick.add(0.0, 0.30, 0.0);
                BlockHitResult los = level.clip(new ClipContext(
                        eyePos,
                        cartAim,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        player
                ));
                if (los.getType() != HitResult.Type.MISS && !los.getBlockPos().equals(candidateRail)) {
                    continue;
                }

                BlockPos candidateFire = findFirePos(
                        level, base, candidateRail, eyePos, cartAim, maxReachSq
                );
                if (candidateFire == null) {
                    continue;
                }

                return new CartPlan(candidateFire, candidateRail, cartAim, dy);
            }
        }
        return null;
    }

    public static boolean passesBlastGuard(LocalPlayer player, BlockPos railPos) {
        RudyConfig cfg = RudyConfig.INSTANCE;
        if (!cfg.blastGuardEnabled) return true;

        if (cfg.requireTotemForBlast
                && !player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            return false;
        }

        double minDistSq = cfg.blastGuardMinDistance * cfg.blastGuardMinDistance;
        return player.position().distanceToSqr(Vec3.atBottomCenterOf(railPos)) >= minDistSq;
    }

    public static boolean isPlaceable(ClientLevel level, BlockPos pos) {
        BlockPos support = pos.below();
        return level.getBlockState(pos).canBeReplaced()
                && level.getBlockState(support).isFaceSturdy(level, support, Direction.UP);
    }

    public static void lookAt(LocalPlayer player, Vec3 target) {
        Vec3 eyePos = player.getEyePosition();
        double dx = target.x - eyePos.x;
        double dy = target.y - eyePos.y;
        double dz = target.z - eyePos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float pitch = (float) (-(Mth.atan2(dy, horizDist) * (180.0 / Math.PI)));

        player.setYRot(yaw);
        player.setXRot(Mth.clamp(pitch, -90.0f, 90.0f));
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

        double expectedHoriz = isDiagonal ? 2.83 : 3.0;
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

    private static BlockPos findFirePos(
            ClientLevel level,
            BlockPos base,
            BlockPos railPos,
            Vec3 eyePos,
            Vec3 cartAim,
            double maxReachSq
    ) {
        BlockPos lastChecked = null;
        for (int i = 15; i >= 4; i--) {
            double t = i / 20.0;
            Vec3 sample = new Vec3(
                    eyePos.x + (cartAim.x - eyePos.x) * t,
                    eyePos.y + (cartAim.y - eyePos.y) * t,
                    eyePos.z + (cartAim.z - eyePos.z) * t
            );
            BlockPos candidate = BlockPos.containing(sample);
            if (candidate.equals(lastChecked)) continue;
            lastChecked = candidate;

            if (candidate.equals(railPos)
                    || candidate.equals(base)
                    || candidate.equals(base.above())) {
                continue;
            }

            if (!isPlaceable(level, candidate)) continue;
            if (sample.y - candidate.getY() < 0.05) continue;

            Vec3 fireClick = Vec3.atBottomCenterOf(candidate);
            if (eyePos.distanceToSqr(fireClick) > maxReachSq) continue;

            return candidate;
        }
        return null;
    }
}
