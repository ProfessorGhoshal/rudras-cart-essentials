package com.rudra.rudylib;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class RudyLibClient implements ClientModInitializer {

    public static final KeyMapping.Category ESSENTIALS_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("rudylib", "essentials")
    );

    @Override
    public void onInitializeClient() {
        RudyConfig.load();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null || mc.gameMode == null) {
                TickScheduler.clear();
                return;
            }
            TickScheduler.tick();
        });
    }
}
