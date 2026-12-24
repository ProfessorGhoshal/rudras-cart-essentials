package com.rudra.rudykit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyLibClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class KitSortClient implements ClientModInitializer {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path KIT_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("rudykit_layout.json");

    private static KeyMapping saveKitKey;
    private static KeyMapping restoreKitKey;

    private String[] savedHotbar = new String[9];
    private boolean restoring = false;
    private int restoreSlot = 0;

    @Override
    public void onInitializeClient() {
        loadKit();

        saveKitKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudykit.save",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        restoreKitKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudykit.sort",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) {
            restoring = false;
            restoreSlot = 0;
            return;
        }

        while (saveKitKey.consumeClick()) {
            saveCurrentHotbar(player);
            player.sendOverlayMessage(Component.literal("Hotbar kit saved!"));
        }

        while (restoreKitKey.consumeClick()) {
            if (mc.gui.screen() == null && !restoring) {
                restoring = true;
                restoreSlot = 0;
            }
        }

        if (!restoring) return;

        if (mc.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
            restoring = false;
            return;
        }

        Inventory inv = player.getInventory();
        while (restoreSlot < 9) {
            int slot = restoreSlot++;
            String wantedId = savedHotbar[slot];
            if (wantedId == null || wantedId.isEmpty()) continue;

            ItemStack current = inv.getItem(slot);
            if (!current.isEmpty() && getItemId(current).equals(wantedId)) continue;

            int backpackSlot = InventoryUtils.findBackpackSlot(
                    inv,
                    stack -> getItemId(stack).equals(wantedId)
            );
            if (backpackSlot != -1) {
                InventoryUtils.swapToHotbar(player, mc.gameMode, backpackSlot, slot);
                return; // 1 swap per tick for clean server sync
            }
        }

        restoring = false;
        restoreSlot = 0;
    }

    private void saveCurrentHotbar(LocalPlayer player) {
        Inventory inv = player.getInventory();
        String[] layout = new String[9];
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getItem(i);
            layout[i] = stack.isEmpty() ? "" : getItemId(stack);
        }
        savedHotbar = layout;
        try {
            Files.createDirectories(KIT_PATH.getParent());
            Files.writeString(KIT_PATH, GSON.toJson(savedHotbar));
        } catch (IOException ignored) {
        }
    }

    private void loadKit() {
        if (!Files.exists(KIT_PATH)) return;
        try {
            String json = Files.readString(KIT_PATH);
            String[] loaded = GSON.fromJson(json, String[].class);
            if (loaded != null && loaded.length == 9) {
                savedHotbar = loaded;
            }
        } catch (Exception ignored) {
        }
    }

    private static String getItemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
