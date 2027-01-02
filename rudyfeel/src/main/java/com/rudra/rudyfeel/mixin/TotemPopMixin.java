package com.rudra.rudyfeel.mixin;

import com.rudra.rudylib.RudyEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class TotemPopMixin {

    @Shadow
    private ClientLevel level;

    @Inject(method = "handleEntityEvent", at = @At("TAIL"), require = 0)
    private void rudy$detectEnemyTotemPop(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (packet.getEventId() != 35 || this.level == null) return;
        Entity entity = packet.getEntity(this.level);
        Minecraft mc = Minecraft.getInstance();
        if (entity instanceof Player player && mc.player != null && !player.getUUID().equals(mc.player.getUUID())) {
            RudyEvents.fireEnemyTotemPop(player.getUUID());
        }
    }
}
