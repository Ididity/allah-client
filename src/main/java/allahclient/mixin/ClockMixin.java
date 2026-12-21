package allahclient.mixin;

import allahclient.util.Day;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
public class ClockMixin {
   @Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true)
   private void allah$time(Holder<WorldClock> clock, CallbackInfoReturnable<Long> cir) {
      long f = Day.fake;
      if (f >= 0L) {
         cir.setReturnValue(Math.floorDiv(cir.getReturnValueJ(), 24000L) * 24000L + f);
      }
   }
}
