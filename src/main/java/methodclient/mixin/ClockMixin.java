package methodclient.mixin;
//#if >=26.0

import methodclient.util.Day;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//#if >=26.3
@Mixin(ClientClockManager.ClientClockInstance.class)
//#else
@Mixin(ClientClockManager.class)
//#endif
public class ClockMixin {
   @Inject(method = {"getTotalTicks"}, at = @At("RETURN"), cancellable = true)
//#if >=26.3
   private void method$time(CallbackInfoReturnable<Long> cir) {
//#else
   private void method$time(Holder<WorldClock> clock, CallbackInfoReturnable<Long> cir) {
//#endif
      long f = Day.fake;
      if (f >= 0L) {
         cir.setReturnValue(Math.floorDiv(cir.getReturnValueJ(), 24000L) * 24000L + f);
      }
   }
}
//#else
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(net.minecraft.world.level.Level.class)
public class ClockMixin {
   @ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
   private long method$time(long v) {
      long f = methodclient.util.Day.fake;
      return f >= 0L && (Object)this instanceof net.minecraft.client.multiplayer.ClientLevel ? Math.floorDiv(v, 24000L) * 24000L + f : v;
   }
}
//#endif
