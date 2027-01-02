package methodclient.mixin;

import methodclient.modules.Movement;
import net.minecraft.client.DeltaTracker.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Timer.class)
public class RenderTickCounterMixin {
   @Shadow
   private float deltaTicks;

   @Inject(method = "advanceGameTime(J)I", at = @At(value = "FIELD", target = "Lnet/minecraft/client/DeltaTracker$Timer;lastMs:J", opcode = 181))
   private void method$timer(long t, CallbackInfoReturnable<Integer> cir) {
      this.deltaTicks = this.deltaTicks * Movement.Timer.factor();
      this.deltaTicks -= methodclient.util.Beat.hold(this.deltaTicks);
   }
}
