package com.rudra.rudycartassistant;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.RudyAssistantBridge;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyEvents;
import com.rudra.rudylib.RudyLibClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class CartAssistantClient implements ClientModInitializer {
    private static KeyMapping toggleSessionKey;
    private static int tickCounter = 0;

    @Override
    public void onInitializeClient() {
        AssistantStore.load();

        toggleSessionKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudycartassistant.toggle_session",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        RudyEvents.onTypedCartPlaced(AssistantStore::recordCartPlaced);
        RudyEvents.onShotFired(AssistantStore::recordShotFired);
        RudyEvents.onTotemReloaded(AssistantStore::recordTotemReloaded);
        RudyEvents.onTotemRefillTime(AssistantStore::recordTotemRefillTicks);
        RudyEvents.onBlastBlocked(AssistantStore::recordBlastBlocked);

        RudyAssistantBridge.register(
                AssistantStore::startSession,
                parent -> {
                    AssistantStore.endSession();
                    if (RudyConfig.INSTANCE.assistantAutoOpenSummary) {
                        Minecraft.getInstance().gui.setScreen(new CartSummaryScreen(parent));
                    }
                },
                AssistantStore::isActive,
                parent -> Minecraft.getInstance().gui.setScreen(new CartSummaryScreen(parent)),
                AssistantStore::hasAnyData
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleSessionKey.consumeClick()) {
                if (!RudyConfig.INSTANCE.assistantEnabled) continue;
                if (AssistantStore.isActive()) {
                    AssistantStore.endSession();
                    if (client.player != null) client.player.sendOverlayMessage(Component.literal("Cart Session Ended"));
                } else {
                    AssistantStore.startSession();
                    if (client.player != null) client.player.sendOverlayMessage(Component.literal("Cart Session Started"));
                }
            }

            if (client.player != null && client.level != null && !client.isPaused() && AssistantStore.isActive()) {
                tickCounter++;
                if (tickCounter >= 20) {
                    tickCounter = 0;
                    AssistantStore.tickOneSecond();
                }
            }
        });
    }
}
