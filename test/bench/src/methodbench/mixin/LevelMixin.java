package methodbench.mixin;

import methodbench.Sync;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Im Zeitraffer läuft der Server mit hoher Tickrate. Andere Spieler würden dann springen statt zu gleiten, das ist im echten Spiel nicht so. */
@Mixin(ClientLevel.class)
public class LevelMixin {
   @Inject(method = "getRelativeTickSpeed", at = @At("HEAD"), cancellable = true)
   private void bench$smooth(CallbackInfoReturnable<Float> ci) {
      if (Sync.fast && !Boolean.getBoolean("bench.springt")) {
         ci.setReturnValue(1.0F);
      }
   }
}
