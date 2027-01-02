package methodclient.mixin;

import methodclient.modules.Render;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public class ParticleManagerMixin {
   @Inject(
      method = "createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;",
      at = @At("HEAD"),
      cancellable = true
   )
   private void method$particle(ParticleOptions p, double x, double y, double z, double a, double b, double c, CallbackInfoReturnable<Particle> cir) {
      boolean boom = p.getType() == ParticleTypes.EXPLOSION || p.getType() == ParticleTypes.EXPLOSION_EMITTER || p.getType() == ParticleTypes.POOF;
      if (Render.NoRender.on(n -> n.particles) || boom && Render.NoRender.on(n -> n.explosions)) {
         cir.setReturnValue(null);
      }
   }
}
