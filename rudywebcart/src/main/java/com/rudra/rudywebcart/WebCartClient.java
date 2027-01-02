package com.rudra.rudywebcart;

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
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class WebCartClient implements ClientModInitializer {

    private enum Stage { IDLE, PLACE_WEB, PLACE_GUARD, PLACE_RAIL, PLACE_CARTS, IGNITE }

    private static KeyMapping webCartKey;
    private static Stage stage = Stage.IDLE;
    private static int savedSlot = 0;
    private static BlockPos webPos = null;
    private static BlockPos guardPos = null;
    private static BlockPos railPos = null;
    private static int targetCarts = 1;
    private static int cartsPlaced = 0;

    @Override
    public void onInitializeClient() {
        webCartKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudywebcart.trigger",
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

            while (webCartKey.consumeClick()) {
                if (mc.gui.screen() != null || !cfg.webCartEnabled || stage != Stage.IDLE) continue;
                startWebCart(player, level, cfg);
            }

            if (stage == Stage.IDLE) return;

            Inventory inv = player.getInventory();
            switch (stage) {
                case PLACE_WEB -> {
                    int wSlot = findItemSlot(inv, Items.COBWEB);
                    if (wSlot != -1 && webPos != null && TargetingUtils.isPlaceable(level, webPos)) {
                        inv.setSelectedSlot(wSlot);
                        placeOnTop(mc.gameMode, player, webPos);
                    }
                    stage = (guardPos != null) ? Stage.PLACE_GUARD : Stage.PLACE_RAIL;
                }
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
                        finish(player);
                        return;
                    }
                    inv.setSelectedSlot(rSlot);
                    placeOnTop(mc.gameMode, player, railPos);
                    cartsPlaced = 0;
                    stage = Stage.PLACE_CARTS;
                }
                case PLACE_CARTS -> {
                    int cSlot = findItemSlot(inv, Items.TNT_MINECART);
                    if (cSlot == -1 || railPos == null) {
                        stage = (cartsPlaced > 0) ? Stage.IGNITE : Stage.IDLE;
                        if (stage == Stage.IDLE) finish(player);
                        return;
                    }
                    inv.setSelectedSlot(cSlot);
                    Vec3 hit = Vec3.atBottomCenterOf(railPos).add(0.0, 0.08, 0.0);
                    TargetingUtils.lookAt(player, hit);
                    mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(hit, Direction.UP, railPos, false));
                    OwnedCartTracker.recordOwnCart(railPos);
                    cartsPlaced++;
                    if (cartsPlaced >= targetCarts || findItemSlot(inv, Items.TNT_MINECART) == -1) {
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
                    RudyEvents.fireCartPlaced("webcart");
                    finish(player);
                }
                default -> stage = Stage.IDLE;
            }
        });
    }

    private static void startWebCart(LocalPlayer player, ClientLevel level, RudyConfig cfg) {
        Inventory inv = player.getInventory();
        if (findRailSlot(inv) == -1 || findItemSlot(inv, Items.TNT_MINECART) == -1) {
            player.sendOverlayMessage(Component.literal("Web-Cart: Need Rail + TNT Cart"));
            return;
        }

        Player foe = findNearestFoe(player, level, 4.5);
        if (foe == null) {
            player.sendOverlayMessage(Component.literal("Web-Cart: No foe within 4.5m"));
            return;
        }

        BlockPos foePos = foe.blockPosition();
        webPos = (findItemSlot(inv, Items.COBWEB) != -1 && TargetingUtils.isPlaceable(level, foePos))
                ? foePos
                : null;

        railPos = findBestAdjacentRailPos(player, level, foePos);
        if (railPos == null) {
            player.sendOverlayMessage(Component.literal("Web-Cart: No rail spot beside foe"));
            return;
        }

        savedSlot = inv.getSelectedSlot();
        guardPos = (cfg.blastGuardEnabled && GuardBlockUtils.findGuardBlockSlot(inv) != -1)
                ? GuardBlockUtils.findInstaGuardBlockPos(player, level, railPos)
                : null;
        if (guardPos != null && guardPos.equals(webPos)) {
            guardPos = null;
        }

        targetCarts = Math.max(1, Math.min(4, cfg.cartStackCount));
        cartsPlaced = 0;

        if (webPos != null) {
            stage = Stage.PLACE_WEB;
        } else if (guardPos != null) {
            stage = Stage.PLACE_GUARD;
        } else {
            stage = Stage.PLACE_RAIL;
        }
    }

    private static BlockPos findBestAdjacentRailPos(LocalPlayer player, ClientLevel level, BlockPos foePos) {
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        int[][] offsets = {
                {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
        };
        for (int[] off : offsets) {
            for (int dy : new int[]{0, -1, 1}) {
                BlockPos cand = foePos.offset(off[0], dy, off[1]);
                if (!GuardBlockUtils.canPlaceAt(player, level, cand)) continue;
                if (cand.equals(player.blockPosition())) continue;
                double dSq = Vec3.atCenterOf(cand).distanceToSqr(player.position());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    best = cand;
                }
            }
        }
        return best;
    }

    private static Player findNearestFoe(LocalPlayer self, ClientLevel level, double maxDist) {
        Player best = null;
        double bestSq = maxDist * maxDist;
        for (Player p : level.players()) {
            if (p == self || !p.isAlive() || p.isSpectator()) continue;
            double dSq = p.distanceToSqr(self);
            if (dSq <= bestSq) {
                bestSq = dSq;
                best = p;
            }
        }
        return best;
    }

    private static void finish(LocalPlayer player) {
        player.getInventory().setSelectedSlot(savedSlot);
        webPos = null;
        guardPos = null;
        railPos = null;
        cartsPlaced = 0;
        stage = Stage.IDLE;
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

    private static int findItemSlot(Inventory inv, net.minecraft.world.item.Item item) {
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
