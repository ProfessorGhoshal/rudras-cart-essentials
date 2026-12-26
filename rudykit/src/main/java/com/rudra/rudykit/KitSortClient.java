package com.rudra.rudykit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyLibClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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

public class KitSortClient implements ClientModInitializer {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path LEGACY_KIT_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("rudykit_layout.json");
    private static final Path KITS_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("rudykit_layouts.json");

    private static KeyMapping saveKitKey;
    private static KeyMapping restoreKitKey;

    private String[][] savedKits = new String[3][9];
    private boolean restoring = false;
    private int restoreSlot = 0;
    private int restoreKitIndex = 0;
    private int missingCount = 0;

    @Override
    public void onInitializeClient() {
        loadKits();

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
            missingCount = 0;
            return;
        }

        int activeIdx = Math.max(0, Math.min(2, RudyConfig.INSTANCE.kitActiveSlot - 1));

        while (saveKitKey.consumeClick()) {
            saveCurrentHotbar(player, activeIdx);
            if (RudyConfig.INSTANCE.kitNotify) {
                player.sendOverlayMessage(Component.literal("Hotbar kit " + (activeIdx + 1) + " saved!"));
            }
        }

        while (restoreKitKey.consumeClick()) {
            if (mc.gui.screen() == null && !restoring) {
                restoring = true;
                restoreSlot = 0;
                restoreKitIndex = activeIdx;
                missingCount = 0;
            }
        }

        if (!restoring) return;

        if (mc.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
            restoring = false;
            return;
        }

        String[] targetLayout = savedKits[restoreKitIndex];
        Inventory inv = player.getInventory();
        while (restoreSlot < 9) {
            int slot = restoreSlot++;
            String wantedId = targetLayout[slot];
            if (wantedId == null || wantedId.isEmpty()) continue;

            ItemStack current = inv.getItem(slot);
            if (!current.isEmpty() && getItemId(current).equals(wantedId)) continue;

            int backpackSlot = InventoryUtils.findBackpackSlot(
                    inv,
                    stack -> getItemId(stack).equals(wantedId)
            );
            if (backpackSlot != -1) {
                InventoryUtils.swapToHotbar(player, mc.gameMode, backpackSlot, slot);
                return;
            } else {
                missingCount++;
            }
        }

        if (RudyConfig.INSTANCE.kitNotify) {
            String msg = missingCount > 0
                    ? "Kit " + (restoreKitIndex + 1) + " ready (" + missingCount + " missing)"
                    : "Kit " + (restoreKitIndex + 1) + " restored!";
            player.sendOverlayMessage(Component.literal(msg));
        }
        restoring = false;
        restoreSlot = 0;
        missingCount = 0;
    }

    private void saveCurrentHotbar(LocalPlayer player, int kitIdx) {
        Inventory inv = player.getInventory();
        String[] layout = new String[9];
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getItem(i);
            layout[i] = stack.isEmpty() ? "" : getItemId(stack);
        }
        savedKits[kitIdx] = layout;
        saveAllKits();
    }

    private void saveAllKits() {
        try {
            Files.createDirectories(KITS_PATH.getParent());
            Files.writeString(KITS_PATH, GSON.toJson(savedKits));
        } catch (IOException ignored) {
        }
    }

    private void loadKits() {
        for (int i = 0; i < 3; i++) {
            savedKits[i] = new String[9];
        }

        if (Files.exists(KITS_PATH)) {
            try {
                String[][] loaded = GSON.fromJson(Files.readString(KITS_PATH), String[][].class);
                if (loaded != null) {
                    for (int i = 0; i < Math.min(3, loaded.length); i++) {
                        if (loaded[i] != null && loaded[i].length == 9) {
                            savedKits[i] = loaded[i];
                        }
                    }
                }
                return;
            } catch (Exception ignored) {
            }
        }

        // Auto-migrate legacy single-kit layout into Kit 1
        if (Files.exists(LEGACY_KIT_PATH)) {
            try {
                String[] legacy = GSON.fromJson(Files.readString(LEGACY_KIT_PATH), String[].class);
                if (legacy != null && legacy.length == 9) {
                    savedKits[0] = legacy;
                    saveAllKits();
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static String getItemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
