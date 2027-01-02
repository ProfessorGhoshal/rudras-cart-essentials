package com.rudra.rudypearlcart;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.BlastMathUtils;
import com.rudra.rudylib.GuardBlockUtils;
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
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public class PearlCartClient implements ClientModInitializer {

    private enum FlankStage { IDLE, WAITING_TP, PLACE_GUARD, PLACE_RAIL, PLACE_CARTS, IGNITE }

    private record PearlLanding(AABB box, int ticksToLand) {}
    private record BlindSpotMarker(AABB tileBox, AABB shieldFrontBox) {}

    private static KeyMapping flankKey;
    private static final List<PearlLanding> pearlLandings = new ArrayList<>();
    private static final List<BlindSpotMarker> blindSpots = new ArrayList<>();

    private static FlankStage flankStage = FlankStage.IDLE;
    private static Vec3 launchPos = Vec3.ZERO;
    private static Player flankTarget = null;
    private static int waitTicks = 0;
    private static int savedSlot = 0;
    private static BlockPos guardPos = null;
    private static BlockPos railPos = null;
    private static int targetCarts = 1;
    private static int cartsPlaced = 0;

    @Override
    public void onInitializeClient() {
        flankKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudypearlcart.flank",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            LocalPlayer player = mc.player;
            ClientLevel level = mc.level;
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (player == null || level == null || mc.gameMode == null) {
                pearlLandings.clear();
                blindSpots.clear();
                flankStage = FlankStage.IDLE;
                return;
            }

            updatePredictions(player, level, cfg);

            while (flankKey.consumeClick()) {
                if (mc.gui.screen() != null || !cfg.pearlFlankEnabled || flankStage != FlankStage.IDLE) continue;
                startPearlFlank(player, level, mc.gameMode, cfg);
            }

            tickFlankStateMachine(player, level, mc.gameMode, cfg);
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.pearlCartEnabled) return;

            for (PearlLanding pl : pearlLandings) {
                int color = (pl.ticksToLand() <= 8) ? 0xFF3355 : (pl.ticksToLand() <= 16 ? 0xFFAA22 : 0x33EEFF);
                float pulse = 0.60f + (float) (Math.sin(System.currentTimeMillis() / 75.0) * 0.30);
                GizmoStyle style = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(color, pulse), 2.2f, RudyConfig.argb(color, 0.20f));
                Gizmos.cuboid(pl.box(), style).setAlwaysOnTop();
            }

            for (BlindSpotMarker bs : blindSpots) {
                GizmoStyle cyanTile = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(0x00F0FF, 0.92f), 2.5f, RudyConfig.argb(0x00F0FF, 0.28f));
                GizmoStyle shieldCone = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(0xFF4444, 0.55f), 1.5f, RudyConfig.argb(0xFF4444, 0.10f));
                Gizmos.cuboid(bs.tileBox(), cyanTile).setAlwaysOnTop();
                Gizmos.cuboid(bs.shieldFrontBox(), shieldCone).setAlwaysOnTop();
            }
        });
    }

    private static void updatePredictions(LocalPlayer player, ClientLevel level, RudyConfig cfg) {
        pearlLandings.clear();
        blindSpots.clear();
        if (!cfg.pearlCartEnabled) return;

        CollisionContext emptyCtx = CollisionContext.empty();
        int soonestTicks = Integer.MAX_VALUE;

        for (Entity entity : level.entitiesForRendering()) {
            if (!"ender_pearl".equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath())) continue;
            Vec3 pos = entity.position();
            Vec3 vel = entity.getDeltaMovement();
            for (int tick = 1; tick <= 60; tick++) {
                Vec3 next = pos.add(vel);
                HitResult hit = level.clip(new ClipContext(
                        pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, emptyCtx));
                if (hit.getType() != HitResult.Type.MISS) {
                    Vec3 land = hit.getLocation();
                    if (land.distanceToSqr(player.position()) <= 36.0 * 36.0) {
                        AABB box = new AABB(land.x - 0.38, land.y, land.z - 0.38,
                                land.x + 0.38, land.y + 0.30, land.z + 0.38);
                        pearlLandings.add(new PearlLanding(box, tick));
                        if (land.distanceToSqr(player.position()) <= 10.0 * 10.0 && tick < soonestTicks) {
                            soonestTicks = tick;
                        }
                    }
                    break;
                }
                pos = next;
                vel = new Vec3(vel.x * 0.99, vel.y * 0.99 - 0.03, vel.z * 0.99);
            }
        }

        if (soonestTicks <= 20 && flankStage == FlankStage.IDLE) {
            player.sendOverlayMessage(Component.literal(
                    String.format("PEARL LANDING: %.1fs", soonestTicks / 20.0)));
        }

        for (Player foe : level.players()) {
            if (foe == player || !foe.isAlive() || foe.isSpectator()) continue;
            if (!foe.isBlocking()) continue;
            if (foe.distanceToSqr(player) > 24.0 * 24.0) continue;

            BlockPos spot = BlastMathUtils.findShieldBlindSpot(player, level, foe);
            if (spot == null) continue;
            AABB tile = new AABB(spot.getX() + 0.05, spot.getY() + 0.02, spot.getZ() + 0.05,
                    spot.getX() + 0.95, spot.getY() + 0.22, spot.getZ() + 0.95);
            Vec3 look = foe.getLookAngle();
            Vec3 front = foe.position().add(look.x * 1.15, 0.9, look.z * 1.15);
            AABB cone = new AABB(front.x - 0.75, front.y - 0.7, front.z - 0.75,
                    front.x + 0.75, front.y + 0.7, front.z + 0.75);
            blindSpots.add(new BlindSpotMarker(tile, cone));
        }
    }

    private static void startPearlFlank(LocalPlayer player, ClientLevel level, MultiPlayerGameMode gm, RudyConfig cfg) {
        Inventory inv = player.getInventory();
        int pearlSlot = findItemSlot(inv, Items.ENDER_PEARL);
        if (pearlSlot == -1) {
            player.sendOverlayMessage(Component.literal("Pearl-Flank: No Ender Pearl in hotbar"));
            return;
        }
        if (player.getCooldowns().isOnCooldown(inv.getItem(pearlSlot))) {
            player.sendOverlayMessage(Component.literal("Pearl-Flank: Pearl on cooldown"));
            return;
        }

        Player target = null;
        BlockPos bestSpot = null;
        double bestSq = 20.0 * 20.0;
        for (Player foe : level.players()) {
            if (foe == player || !foe.isAlive() || foe.isSpectator() || !foe.isBlocking()) continue;
            double dSq = foe.distanceToSqr(player);
            if (dSq > bestSq) continue;
            BlockPos spot = BlastMathUtils.findShieldBlindSpot(player, level, foe);
            if (spot != null) {
                bestSq = dSq;
                target = foe;
                bestSpot = spot;
            }
        }

        if (target == null || bestSpot == null) {
            player.sendOverlayMessage(Component.literal("Pearl-Flank: No blocking foe blind-spot"));
            return;
        }

        Vec3 aimTarget = Vec3.atBottomCenterOf(bestSpot).add(0.0, 0.25, 0.0);
        Vec3 launchDir = solvePearlDirection(level, player.getEyePosition(), aimTarget);
        if (launchDir == null) {
            player.sendOverlayMessage(Component.literal("Pearl-Flank: Trajectory blocked"));
            return;
        }

        savedSlot = inv.getSelectedSlot();
        inv.setSelectedSlot(pearlSlot);
        TargetingUtils.lookAt(player, player.getEyePosition().add(launchDir.scale(8.0)));
        gm.useItem(player, InteractionHand.MAIN_HAND);
        inv.setSelectedSlot(savedSlot);

        launchPos = player.position();
        flankTarget = target;
        waitTicks = 45;
        targetCarts = Math.max(1, Math.min(4, cfg.cartStackCount));
        cartsPlaced = 0;
        flankStage = FlankStage.WAITING_TP;
    }

    private static void tickFlankStateMachine(LocalPlayer player, ClientLevel level, MultiPlayerGameMode gm, RudyConfig cfg) {
        if (flankStage == FlankStage.IDLE) return;
        Inventory inv = player.getInventory();

        switch (flankStage) {
            case WAITING_TP -> {
                waitTicks--;
                if (player.position().distanceToSqr(launchPos) >= 2.0 * 2.0) {
                    if (flankTarget == null || !flankTarget.isAlive()) {
                        resetFlank(player);
                        return;
                    }
                    savedSlot = inv.getSelectedSlot();
                    TargetingUtils.lookAt(player, flankTarget.getBoundingBox().getCenter());
                    railPos = findBestRailBehindFoe(player, level, flankTarget);
                    if (railPos == null || findRailSlot(inv) == -1 || findItemSlot(inv, Items.TNT_MINECART) == -1) {
                        resetFlank(player);
                        return;
                    }
                    guardPos = (cfg.blastGuardEnabled && GuardBlockUtils.findGuardBlockSlot(inv) != -1)
                            ? GuardBlockUtils.findInstaGuardBlockPos(player, level, railPos)
                            : null;
                    flankStage = (guardPos != null) ? FlankStage.PLACE_GUARD : FlankStage.PLACE_RAIL;
                } else if (waitTicks <= 0) {
                    resetFlank(player);
                }
            }
            case PLACE_GUARD -> {
                if (guardPos != null && GuardBlockUtils.canPlaceGuardBlock(player, level, guardPos)) {
                    int gSlot = GuardBlockUtils.findGuardBlockSlot(inv);
                    if (gSlot != -1) {
                        inv.setSelectedSlot(gSlot);
                        placeOnTop(gm, player, guardPos);
                        RudyEvents.fireGuardBlockPlaced();
                    }
                }
                flankStage = FlankStage.PLACE_RAIL;
            }
            case PLACE_RAIL -> {
                int rSlot = findRailSlot(inv);
                if (rSlot == -1 || railPos == null || !GuardBlockUtils.canPlaceAt(player, level, railPos)) {
                    resetFlank(player);
                    return;
                }
                inv.setSelectedSlot(rSlot);
                placeOnTop(gm, player, railPos);
                cartsPlaced = 0;
                flankStage = FlankStage.PLACE_CARTS;
            }
            case PLACE_CARTS -> {
                int cSlot = findItemSlot(inv, Items.TNT_MINECART);
                if (cSlot == -1 || railPos == null) {
                    flankStage = (cartsPlaced > 0) ? FlankStage.IGNITE : FlankStage.IDLE;
                    if (flankStage == FlankStage.IDLE) resetFlank(player);
                    return;
                }
                inv.setSelectedSlot(cSlot);
                Vec3 hit = Vec3.atBottomCenterOf(railPos).add(0.0, 0.08, 0.0);
                TargetingUtils.lookAt(player, hit);
                gm.useItemOn(player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(hit, Direction.UP, railPos, false));
                OwnedCartTracker.recordOwnCart(railPos);
                cartsPlaced++;
                if (cartsPlaced >= targetCarts || findItemSlot(inv, Items.TNT_MINECART) == -1) {
                    flankStage = FlankStage.IGNITE;
                }
            }
            case IGNITE -> {
                int ignSlot = findIgniterSlot(inv);
                if (ignSlot != -1) {
                    inv.setSelectedSlot(ignSlot);
                    Vec3 hit = Vec3.atBottomCenterOf(railPos).add(0.0, 0.2, 0.0);
                    TargetingUtils.lookAt(player, hit);
                    gm.useItemOn(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(hit, Direction.UP, railPos.below(), false));
                } else {
                    int xbowSlot = findLoadedCrossbowSlot(inv);
                    if (xbowSlot != -1) {
                        inv.setSelectedSlot(xbowSlot);
                        TargetingUtils.lookAt(player, Vec3.atBottomCenterOf(railPos).add(0.0, 0.35, 0.0));
                        gm.useItem(player, InteractionHand.MAIN_HAND);
                        RudyEvents.fireShotFired();
                    }
                }
                if (cartsPlaced >= 2) {
                    RudyEvents.fireStackedCombo(cartsPlaced);
                }
                RudyEvents.fireShieldBypass();
                RudyEvents.fireCartPlaced("pearlflank");
                resetFlank(player);
            }
            default -> flankStage = FlankStage.IDLE;
        }
    }

    private static Vec3 solvePearlDirection(ClientLevel level, Vec3 eye, Vec3 target) {
        double dx = target.x - eye.x;
        double dz = target.z - eye.z;
        double horiz = Math.hypot(dx, dz);
        if (horiz < 1.0) return null;

        double ux = dx / horiz;
        double uz = dz / horiz;
        CollisionContext emptyCtx = CollisionContext.empty();
        Vec3 bestDir = null;
        double bestErrSq = 2.0 * 2.0;

        for (double pitchDeg = -65.0; pitchDeg <= 35.0; pitchDeg += 2.0) {
            double pitchRad = Math.toRadians(-pitchDeg);
            double cos = Math.cos(pitchRad);
            Vec3 dir = new Vec3(ux * cos, Math.sin(pitchRad), uz * cos).normalize();
            Vec3 pos = new Vec3(eye.x, eye.y - 0.1, eye.z);
            Vec3 vel = dir.scale(1.5);

            for (int tick = 1; tick <= 45; tick++) {
                Vec3 next = pos.add(vel);
                HitResult hit = level.clip(new ClipContext(
                        pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, emptyCtx));
                if (hit.getType() != HitResult.Type.MISS) {
                    double errSq = hit.getLocation().distanceToSqr(target);
                    if (errSq < bestErrSq) {
                        bestErrSq = errSq;
                        bestDir = dir;
                    }
                    break;
                }
                pos = next;
                vel = new Vec3(vel.x * 0.99, vel.y * 0.99 - 0.03, vel.z * 0.99);
            }
        }
        return bestDir;
    }

    private static BlockPos findBestRailBehindFoe(LocalPlayer player, ClientLevel level, Player foe) {
        BlockPos foePos = foe.blockPosition();
        BlockPos best = null;
        double bestSq = Double.MAX_VALUE;
        int[][] offsets = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] off : offsets) {
            for (int dy : new int[]{0, -1, 1}) {
                BlockPos cand = foePos.offset(off[0], dy, off[1]);
                if (!GuardBlockUtils.canPlaceAt(player, level, cand)) continue;
                if (cand.equals(player.blockPosition())) continue;
                double dSq = Vec3.atCenterOf(cand).distanceToSqr(player.position());
                if (dSq < bestSq) {
                    bestSq = dSq;
                    best = cand;
                }
            }
        }
        return best;
    }

    private static void resetFlank(LocalPlayer player) {
        player.getInventory().setSelectedSlot(savedSlot);
        flankTarget = null;
        guardPos = null;
        railPos = null;
        cartsPlaced = 0;
        flankStage = FlankStage.IDLE;
    }

    private static void placeOnTop(MultiPlayerGameMode gm, LocalPlayer player, BlockPos pos) {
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

    private static int findItemSlot(Inventory inv, Item item) {
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(item)) return i;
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
