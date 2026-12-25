package com.rudra.rudyslotlock;

import com.rudra.rudylib.RudyConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public class SlotLockClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.slotLockEnabled || mc.player == null || mc.gui.screen() != null) {
                return;
            }
            if (isProtected(mc.player.getMainHandItem(), cfg)) {
                while (mc.options.keyDrop.consumeClick()) {
                    // Swallow hotbar drop keybind safely; inventory dragging still works normally.
                }
            }
        });
    }

    private static boolean isProtected(ItemStack stack, RudyConfig cfg) {
        if (stack.isEmpty()) return false;
        if (cfg.lockCarts && stack.is(Items.TNT_MINECART)) return true;
        if (cfg.lockCrossbow && stack.getItem() instanceof CrossbowItem) return true;
        if (cfg.lockFlint && stack.is(Items.FLINT_AND_STEEL)) return true;
        if (cfg.lockTotem && stack.is(Items.TOTEM_OF_UNDYING)) return true;
        if (cfg.lockFlameBow && stack.getItem() instanceof BowItem) {
            ItemEnchantments ench = stack.get(DataComponents.ENCHANTMENTS);
            if (ench != null) {
                for (var holder : ench.keySet()) {
                    if (holder.is(Enchantments.FLAME) && ench.getLevel(holder) > 0) return true;
                }
            }
        }
        return false;
    }
}
