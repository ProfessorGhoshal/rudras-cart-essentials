package com.rudra.rudyrestock;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyLibClient;
import java.util.function.Predicate;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class RestockClient implements ClientModInitializer {
    private static KeyMapping restockKey;
    private static int srcMenuSlot = -1;
    private static int dstMenuSlot = -1;
    private static int phase = 0;

    @Override
    public void onInitializeClient() {
        restockKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudyrestock.top_up",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.gameMode == null || mc.gui.screen() != null) {
                reset();
                return;
            }

            if (phase > 0) {
                int cid = mc.player.containerMenu.containerId;
                if (phase == 1) {
                    mc.gameMode.handleContainerInput(cid, dstMenuSlot, 0, ContainerInput.PICKUP, mc.player);
                    phase = 2;
                } else {
                    if (!mc.player.containerMenu.getCarried().isEmpty()) {
                        mc.gameMode.handleContainerInput(cid, srcMenuSlot, 0, ContainerInput.PICKUP, mc.player);
                    }
                    reset();
                }
                return;
            }

            while (restockKey.consumeClick()) {
                tryStartTopUp(mc);
            }
        });
    }

    private static void reset() {
        srcMenuSlot = -1;
        dstMenuSlot = -1;
        phase = 0;
    }

    private static void tryStartTopUp(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null) return;
        Inventory inv = mc.player.getInventory();
        if (startMatch(mc, inv, st -> st.is(Items.TNT_MINECART), 1)) return;
        if (startMatch(mc, inv, InventoryUtils::isAnyRail, 16)) return;
        if (startMatch(mc, inv, InventoryUtils::isAnyArrow, 16)) return;
        startMatch(mc, inv, st -> st.is(Items.FLINT_AND_STEEL), 1);
    }

    private static boolean startMatch(Minecraft mc, Inventory inv, Predicate<ItemStack> pred, int minCount) {
        int dstHotbar = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && pred.test(st) && st.getCount() < minCount && st.getCount() < st.getMaxStackSize()) {
                dstHotbar = i;
                break;
            }
        }
        if (dstHotbar < 0) return false;

        int srcBp = -1;
        for (int i = 9; i < 36; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && pred.test(st) && ItemStack.isSameItemSameComponents(st, inv.getItem(dstHotbar))) {
                srcBp = i;
                break;
            }
        }
        if (srcBp < 0) return false;

        srcMenuSlot = InventoryUtils.toMenuSlot(srcBp);
        dstMenuSlot = InventoryUtils.toMenuSlot(dstHotbar);
        mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, srcMenuSlot, 0, ContainerInput.PICKUP, mc.player);
        phase = 1;
        return true;
    }
}
