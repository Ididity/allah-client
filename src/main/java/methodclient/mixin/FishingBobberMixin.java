package methodclient.mixin;

import methodclient.modules.Movement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FishingHook.class)
public class FishingBobberMixin {
   @Inject(method = "pullEntity", at = @At("HEAD"), cancellable = true)
   private void method$pull(Entity e, CallbackInfo ci) {
      if (Movement.Velocity.noRod(e)) {
         ci.cancel();
      }
   }
}
