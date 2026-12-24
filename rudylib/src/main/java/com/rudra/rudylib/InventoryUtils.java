package com.rudra.rudylib;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Predicate;

public final class InventoryUtils {

    public static final int OFFHAND_SWAP_BUTTON = 40;

    private InventoryUtils() {
    }

    public static int findHotbarSlot(Inventory inv, Predicate<ItemStack> matcher) {
        return findSlot(inv, 0, 9, matcher);
    }

    public static int findBackpackSlot(Inventory inv, Predicate<ItemStack> matcher) {
        return findSlot(inv, 9, 36, matcher);
    }

    public static int findSlot(Inventory inv, int startInclusive, int endExclusive, Predicate<ItemStack> matcher) {
        for (int i = startInclusive; i < endExclusive; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && matcher.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    public static int findEmptyHotbarSlot(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public static int toMenuSlot(int inventoryIndex) {
        if (inventoryIndex >= 0 && inventoryIndex < 9) {
            return 36 + inventoryIndex;
        }
        return inventoryIndex;
    }

    public static int countItem(LocalPlayer player, Item item) {
        return countMatching(player, stack -> stack.is(item));
    }

    public static int countMatching(LocalPlayer player, Predicate<ItemStack> matcher) {
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && matcher.test(stack)) {
                total += stack.getCount();
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && matcher.test(offhand)) {
            total += offhand.getCount();
        }
        return total;
    }

    public static boolean isAnyRail(ItemStack stack) {
        return stack.is(Items.RAIL)
                || stack.is(Items.POWERED_RAIL)
                || stack.is(Items.DETECTOR_RAIL)
                || stack.is(Items.ACTIVATOR_RAIL);
    }

    public static boolean isAnyArrow(ItemStack stack) {
        return stack.is(Items.ARROW)
                || stack.is(Items.SPECTRAL_ARROW)
                || stack.is(Items.TIPPED_ARROW);
    }

    public static boolean swapToHotbar(
            LocalPlayer player,
            MultiPlayerGameMode gameMode,
            int backpackSlot,
            int hotbarSlot
    ) {
        if (player.containerMenu != player.inventoryMenu) return false;
        if (backpackSlot < 9 || backpackSlot >= 36) return false;
        if (hotbarSlot < 0 || hotbarSlot >= 9) return false;

        gameMode.handleContainerInput(
                player.inventoryMenu.containerId,
                backpackSlot,
                hotbarSlot,
                ContainerInput.SWAP,
                player
        );
        return true;
    }

    public static boolean swapToOffhand(
            LocalPlayer player,
            MultiPlayerGameMode gameMode,
            int inventorySlot
    ) {
        if (player.containerMenu != player.inventoryMenu) return false;
        if (inventorySlot < 0 || inventorySlot >= 36) return false;

        int menuSlot = toMenuSlot(inventorySlot);
        gameMode.handleContainerInput(
                player.inventoryMenu.containerId,
                menuSlot,
                OFFHAND_SWAP_BUTTON,
                ContainerInput.SWAP,
                player
        );
        return true;
    }
}
