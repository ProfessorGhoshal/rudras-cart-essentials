
package com.rudra.rudyautototem;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import com.rudra.rudylib.RudyLibClient;
import com.rudra.rudylib.TickScheduler;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;

public class AutoTotemClient implements ClientModInitializer {

    private static KeyMapping toggleKey;
    private boolean reloadScheduled = false;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudyautototem.toggle",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) {
            reloadScheduled = false;
            return;
        }

        while (toggleKey.consumeClick()) {
            RudyConfig.INSTANCE.autoTotemEnabled = !RudyConfig.INSTANCE.autoTotemEnabled;
            RudyConfig.save();
            if (RudyConfig.INSTANCE.autoTotemNotify) {
                player.sendOverlayMessage(Component.literal(
                        "Auto-Totem: " + (RudyConfig.INSTANCE.autoTotemEnabled ? "ON" : "OFF")
                ));
            }
        }

        RudyConfig cfg = RudyConfig.INSTANCE;
        if (!cfg.autoTotemEnabled) {
            return;
        }

        if (mc.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
            return;
        }

        boolean offhandEmpty = player.getOffhandItem().isEmpty();
        boolean lowHpNeedsTotem = cfg.autoTotemLowHpEnabled
                && !player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                && player.getHealth() <= cfg.autoTotemLowHpHearts * 2.0f;

        if ((!offhandEmpty && !lowHpNeedsTotem) || reloadScheduled) {
            return;
        }

        if (findTotemSlot(player.getInventory()) == -1) {
            return;
        }

        reloadScheduled = true;
        int delay = Math.max(1, cfg.autoTotemDelayTicks);

        TickScheduler.schedule(delay, () -> {
            reloadScheduled = false;

            RudyConfig c = RudyConfig.INSTANCE;
            if (!c.autoTotemEnabled) return;
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.gameMode == null) return;
            if (mc.gui.screen() != null || p.containerMenu != p.inventoryMenu) return;

            boolean stillEmpty = p.getOffhandItem().isEmpty();
            boolean stillLowHp = c.autoTotemLowHpEnabled
                    && !p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                    && p.getHealth() <= c.autoTotemLowHpHearts * 2.0f;
            if (!stillEmpty && !stillLowHp) return;

            int totemSlot = findTotemSlot(p.getInventory());
            if (totemSlot == -1) return;

            if (InventoryUtils.swapToOffhand(p, mc.gameMode, totemSlot)) {
                RudyEvents.fireTotemReloaded();
                RudyEvents.fireTotemRefillTime(delay);
            }
        });
    }

    private static int findTotemSlot(Inventory inv) {
        int backpackSlot = InventoryUtils.findBackpackSlot(inv, stack -> stack.is(Items.TOTEM_OF_UNDYING));
        if (backpackSlot != -1) return backpackSlot;
        return InventoryUtils.findHotbarSlot(inv, stack -> stack.is(Items.TOTEM_OF_UNDYING));
    }
}
