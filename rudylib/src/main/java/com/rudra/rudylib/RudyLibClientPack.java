package com.rudra.rudylib;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class RudyLibClient implements ClientModInitializer {

    public static final KeyMapping.Category ESSENTIALS_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("rudylib", "essentials")
    );

    private static KeyMapping openConfigKey;

    @Override
    public void onInitializeClient() {
        RudyConfig.load();

        openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudylib.config",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null || mc.gameMode == null) {
                TickScheduler.clear();
                return;
            }
            while (openConfigKey.consumeClick()) {
                if (mc.gui.screen() == null) {
                    mc.gui.setScreen(new RudyConfigScreen(null));
                }
            }
            TickScheduler.tick();
        });
    }
}
