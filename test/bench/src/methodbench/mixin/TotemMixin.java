package methodbench.mixin;

import methodbench.Bench;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zählt, wie oft mich ein Totem rettet und wie oft ich ohne sterben würde. Damit es weitergeht, stirbt man hier nie wirklich. */
@Mixin(LivingEntity.class)
public class TotemMixin {
   @Inject(method = "checkTotemDeathProtection", at = @At("RETURN"), cancellable = true)
   private void bench$totem(DamageSource d, CallbackInfoReturnable<Boolean> cir) {
      LivingEntity e = (LivingEntity)(Object)this;
      if (Bench.mine(e, cir.getReturnValueZ(), d.getMsgId())) {
         e.setHealth(1.0F);
         cir.setReturnValue(true);
      }
   }
}
