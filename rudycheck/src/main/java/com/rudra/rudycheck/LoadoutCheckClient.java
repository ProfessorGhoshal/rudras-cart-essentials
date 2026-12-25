package com.rudra.rudycheck;

import com.mojang.blaze3d.platform.InputConstants;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyLibClient;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public class LoadoutCheckClient implements ClientModInitializer {
    private static KeyMapping checkKey;

    @Override
    public void onInitializeClient() {
        checkKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.rudycheck.verify",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                RudyLibClient.ESSENTIALS_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (checkKey.consumeClick()) {
                if (mc.player == null) continue;
                Inventory inv = mc.player.getInventory();
                List<String> missing = new ArrayList<>();

                boolean hasFlameBow = false;
                boolean hasLoadedXbow = false;
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack st = inv.getItem(i);
                    if (st.getItem() instanceof BowItem) {
                        ItemEnchantments ench = st.get(DataComponents.ENCHANTMENTS);
                        if (ench != null) {
                            for (var h : ench.keySet()) {
                                if (h.is(Enchantments.FLAME) && ench.getLevel(h) > 0) hasFlameBow = true;
                            }
                        }
                    } else if (st.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(st)) {
                        hasLoadedXbow = true;
                    }
                }

                if (!hasFlameBow) missing.add("Flame Bow");
                if (!hasLoadedXbow) missing.add("Loaded X-Bow");
                if (InventoryUtils.countItem(mc.player, Items.TNT_MINECART) <= 0) missing.add("Carts");
                if (InventoryUtils.countMatching(mc.player, InventoryUtils::isAnyRail) <= 0) missing.add("Rails");
                if (InventoryUtils.countItem(mc.player, Items.FLINT_AND_STEEL) <= 0) missing.add("F&S");
                if (InventoryUtils.countItem(mc.player, Items.TOTEM_OF_UNDYING) <= 0) missing.add("Totem");

                String msg = missing.isEmpty()
                        ? "READY — All cart gear packed!"
                        : "Missing: " + String.join(", ", missing);
                mc.player.sendOverlayMessage(Component.literal(msg));
            }
        });
    }
}
