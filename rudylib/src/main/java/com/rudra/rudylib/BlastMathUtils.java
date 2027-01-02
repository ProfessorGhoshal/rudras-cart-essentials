package com.rudra.rudylib;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Client-side vanilla TNT minecart explosion exposure & damage estimator,
 * shield-cone detection, and blind-spot landing tile solver.
 */
public final class BlastMathUtils {

    private static final float CART_DIAMETER = 8.0f;
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private BlastMathUtils() {}

    /**
     * Estimates vanilla seen-percent exposure (0..1) while optionally treating
     * virtualGuardBlock as already placed solid geometry.
     */
    public static float estimateExposure(
            ClientLevel level,
            Vec3 explosionPos,
            AABB targetBox,
            BlockPos virtualGuardBlock
    ) {
        double dx = targetBox.maxX - targetBox.minX;
        double dy = targetBox.maxY - targetBox.minY;
        double dz = targetBox.maxZ - targetBox.minZ;
        if (dx <= 0 || dy <= 0 || dz <= 0) return 0.0f;

        double stepX = 1.0 / (dx * 2.0 + 1.0);
        double stepY = 1.0 / (dy * 2.0 + 1.0);
        double stepZ = 1.0 / (dz * 2.0 + 1.0);
        double offX = (1.0 - Math.floor(1.0 / stepX) * stepX) / 2.0;
        double offZ = (1.0 - Math.floor(1.0 / stepZ) * stepZ) / 2.0;

        AABB guardBox = (virtualGuardBlock != null) ? new AABB(virtualGuardBlock) : null;
        CollisionContext emptyCtx = CollisionContext.empty();
        int clear = 0;
        int total = 0;

        for (double fx = 0.0; fx <= 1.0; fx += stepX) {
            for (double fy = 0.0; fy <= 1.0; fy += stepY) {
                for (double fz = 0.0; fz <= 1.0; fz += stepZ) {
                    Vec3 sample = new Vec3(
                            targetBox.minX + dx * fx + offX,
                            targetBox.minY + dy * fy,
                            targetBox.minZ + dz * fz + offZ
                    );
                    total++;
                    if (guardBox != null && guardBox.clip(sample, explosionPos).isPresent()) {
                        continue;
                    }
                    BlockHitResult hit = level.clip(new ClipContext(
                            sample,
                            explosionPos,
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            emptyCtx
                    ));
                    if (hit.getType() == HitResult.Type.MISS) {
                        clear++;
                    }
                }
            }
        }
        return (total == 0) ? 0.0f : (float) clear / (float) total;
    }

    public static float estimateCartDamage(
            ClientLevel level,
            Vec3 explosionPos,
            LivingEntity target,
            BlockPos virtualGuardBlock,
            int stackCount,
            boolean assumeProt4Netherite
    ) {
        if (target == null) return 0.0f;
        if (isShieldBlockingExplosion(target, explosionPos)) {
            return 0.0f;
        }

        double dist = target.position().distanceTo(explosionPos);
        if (dist > CART_DIAMETER) return 0.0f;

        float exposure = estimateExposure(level, explosionPos, target.getBoundingBox(), virtualGuardBlock);
        double impact = (1.0 - dist / CART_DIAMETER) * exposure;
        if (impact <= 0.0) return 0.0f;

        double raw = Math.floor((impact * impact + impact) / 2.0 * 7.0 * CART_DIAMETER + 1.0);
        double armor = assumeProt4Netherite ? 20.0 : target.getAttributeValue(Attributes.ARMOR);
        double toughness = assumeProt4Netherite ? 12.0 : target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        int epf = assumeProt4Netherite ? 16 : getBlastEpf(target);

        double f = 2.0 + toughness / 4.0;
        double reduction = Math.max(armor / 5.0, armor - raw / f);
        reduction = Math.max(0.0, Math.min(20.0, reduction));
        double afterArmor = raw * (1.0 - reduction / 25.0);
        double afterProt = afterArmor * (1.0 - Math.min(20, epf) / 25.0);

        int stacks = Math.max(1, stackCount);
        return (float) (afterProt * (1.0 + (stacks - 1) * 0.75));
    }

    public static int getBlastEpf(LivingEntity entity) {
        int epf = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            ItemEnchantments ench = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            for (Holder<Enchantment> holder : ench.keySet()) {
                int lvl = ench.getLevel(holder);
                if (holder.is(Enchantments.BLAST_PROTECTION)) {
                    epf += lvl * 2;
                } else if (holder.is(Enchantments.PROTECTION)) {
                    epf += lvl;
                }
            }
        }
        return Math.min(20, epf);
    }

    /**
     * Vanilla shield blocks explosions originating in front of the entity's facing hemisphere.
     */
    public static boolean isShieldBlockingExplosion(LivingEntity entity, Vec3 explosionPos) {
        if (!entity.isBlocking()) return false;
        Vec3 look = entity.getLookAngle();
        double lx = look.x, lz = look.z;
        double lLen = Math.hypot(lx, lz);
        if (lLen < 1.0e-4) return false;
        lx /= lLen;
        lz /= lLen;

        double tx = explosionPos.x - entity.getX();
        double tz = explosionPos.z - entity.getZ();
        double tLen = Math.hypot(tx, tz);
        if (tLen < 1.0e-4) return false;
        tx /= tLen;
        tz /= tLen;

        return (lx * tx + lz * tz) > 0.0;
    }

    /**
     * Returns a safe solid landing tile 2-3 blocks behind a blocking enemy's back
     * (outside their 180° shield cone), or null if obstructed/unsafe.
     */
    public static BlockPos findShieldBlindSpot(LocalPlayer player, ClientLevel level, LivingEntity foe) {
        if (player == null || level == null || foe == null) return null;
        Vec3 look = foe.getLookAngle();
        double bx = -look.x;
        double bz = -look.z;
        double len = Math.hypot(bx, bz);
        if (len < 1.0e-4) return null;
        bx /= len;
        bz /= len;

        int[] dists = {2, 3};
        int[] dys = {0, 1, -1};
        BlockPos foePos = foe.blockPosition();

        for (int dist : dists) {
            int ox = (int) Math.round(bx * dist);
            int oz = (int) Math.round(bz * dist);
            if (ox == 0 && oz == 0) continue;
            for (int dy : dys) {
                BlockPos candidate = foePos.offset(ox, dy, oz);
                if (!TargetingUtils.isPlaceable(level, candidate)) continue;
                if (!TargetingUtils.isPlaceable(level, candidate.above())) continue;
                if (level.getBlockState(candidate.below()).canBeReplaced()) continue;
                if (!level.getFluidState(candidate).isEmpty()) continue;
                if (!level.getFluidState(candidate.below()).isEmpty()) continue;
                return candidate;
            }
        }
        return null;
    }
}
