package com.rudra.rudyalerts;

import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class AlertsClient implements ClientModInitializer {
    private static int tickCount = 0;
    private static long lastPingMs = 0;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.alertsEnabled || mc.player == null || mc.level == null || mc.isPaused()) return;
            if (mc.player.getAbilities().instabuild) return;

            tickCount++;
            if (tickCount < 20) return;
            tickCount = 0;

            long now = System.currentTimeMillis();
            if (now - lastPingMs < cfg.alertCooldownSec * 1000L) return;

            int low = Math.max(1, cfg.hudLowStockThreshold);
            boolean danger = InventoryUtils.countItem(mc.player, Items.TNT_MINECART) <= low
                    || InventoryUtils.countMatching(mc.player, InventoryUtils::isAnyRail) <= low
                    || InventoryUtils.countItem(mc.player, Items.TOTEM_OF_UNDYING) <= 1;

            if (!danger) {
                Inventory inv = mc.player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack st = inv.getItem(i);
                    if (st.is(Items.FLINT_AND_STEEL)) {
                        int rem = st.getMaxDamage() - st.getDamageValue();
                        if (rem <= Math.max(5, st.getMaxDamage() / 6)) {
                            danger = true;
                            break;
                        }
                    }
                }
            }

            if (danger) {
                lastPingMs = now;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(
                        SoundEvents.EXPERIENCE_ORB_PICKUP, 0.65f, 0.35f));
            }
        });
    }
}
