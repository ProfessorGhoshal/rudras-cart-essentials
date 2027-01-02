package com.rudra.rudyfeel.mixin;

import com.rudra.rudylib.RudyConfig;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public class CleanVisionMixin {

    @Unique
    private static int rudy$popParticleCounter = 0;

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void rudy$filterBlastAndPopParticles(
            ParticleOptions options,
            double x, double y, double z,
            double vx, double vy, double vz,
            CallbackInfoReturnable<Particle> cir
    ) {
        RudyConfig cfg = RudyConfig.INSTANCE;
        if (!cfg.lowSmokeEnabled && !cfg.cleanPopEnabled) return;

        ParticleType<?> type = options.getType();
        if (cfg.lowSmokeEnabled) {
            if (type == ParticleTypes.EXPLOSION
                    || type == ParticleTypes.EXPLOSION_EMITTER
                    || type == ParticleTypes.LARGE_SMOKE
                    || type == ParticleTypes.SMOKE
                    || type == ParticleTypes.CAMPFIRE_COSY_SMOKE
                    || type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE) {
                cir.setReturnValue(null);
                return;
            }
        }

        if (cfg.cleanPopEnabled && type == ParticleTypes.TOTEM_OF_UNDYING) {
            // Keep 1 in 4 totem sparkles for clean readability instead of a yellow wall
            if ((++rudy$popParticleCounter & 3) != 0) {
                cir.setReturnValue(null);
            }
        }
    }
}
