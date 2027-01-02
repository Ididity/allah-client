package methodbench.mixin;

import methodbench.Sync;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DeltaTracker.Timer.class)
public class TimerMixin {
   @Inject(method = "advanceGameTime", at = @At("HEAD"), cancellable = true)
   private void bench$one(long now, CallbackInfoReturnable<Integer> ci) {
      if (Sync.fast) {
         ci.setReturnValue(1);
      }
   }
}
