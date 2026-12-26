package com.rudra.rudyxloader;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyLibClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class XLoaderClient implements ClientModInitializer {

    private static KeyMapping quickLoadKey;

    private boolean wasMainCharged = false;
    private boolean wasOffCharged = false;
    private boolean autoLoading = false;
    private int loadingSlot = -1;

    @Override
    public void onInitializeClient() {
        quickLoadKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudyxloader.load",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) {
            stopLoading(mc);
            wasMainCharged = false;
            wasOffCharged = false;
            return;
        }

        // Charge-ready chime detector (main hand & offhand)
        ItemStack main = player.getMainHandItem();
        boolean mainCharged = main.is(Items.CROSSBOW) && CrossbowItem.isCharged(main);
        if (mainCharged && !wasMainCharged && RudyConfig.INSTANCE.xLoaderSoundCue) {
            playReadyChime(mc);
        }
        wasMainCharged = mainCharged;

        ItemStack off = player.getOffhandItem();
        boolean offCharged = off.is(Items.CROSSBOW) && CrossbowItem.isCharged(off);
        if (offCharged && !wasOffCharged && RudyConfig.INSTANCE.xLoaderSoundCue) {
            playReadyChime(mc);
        }
        wasOffCharged = offCharged;

        while (quickLoadKey.consumeClick()) {
            if (!RudyConfig.INSTANCE.xLoaderEnabled || mc.gui.screen() != null) continue;
            if (autoLoading) {
                stopLoading(mc);
                continue;
            }
            int slot = InventoryUtils.findHotbarSlot(
                    player.getInventory(),
                    stack -> stack.is(Items.CROSSBOW) && !CrossbowItem.isCharged(stack)
            );
            if (slot == -1) continue;

            boolean hasAmmo = player.isCreative()
                    || InventoryUtils.countMatching(player, stack ->
                            InventoryUtils.isAnyArrow(stack) || stack.is(Items.FIREWORK_ROCKET)) > 0;
            if (!hasAmmo) continue;

            loadingSlot = slot;
            autoLoading = true;
            player.getInventory().setSelectedSlot(slot);
            mc.options.keyUse.setDown(true);
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        }

        if (!autoLoading) return;

        if (!RudyConfig.INSTANCE.xLoaderEnabled
                || mc.gui.screen() != null
                || player.getInventory().getSelectedSlot() != loadingSlot) {
            stopLoading(mc);
            return;
        }

        ItemStack held = player.getInventory().getItem(loadingSlot);
        if (!held.is(Items.CROSSBOW) || CrossbowItem.isCharged(held)) {
            stopLoading(mc);
        } else if (!mc.options.keyUse.isDown()) {
            mc.options.keyUse.setDown(true);
        }
    }

    private void stopLoading(Minecraft mc) {
        if (autoLoading && mc != null && mc.options != null) {
            mc.options.keyUse.setDown(false);
        }
        autoLoading = false;
        loadingSlot = -1;
    }

    private static void playReadyChime(Minecraft mc) {
        RudyConfig cfg = RudyConfig.INSTANCE;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                cfg.xLoaderChimePitch,
                cfg.xLoaderChimeVolume
        ));
    }
}
