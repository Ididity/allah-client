package methodbench.mixin;

import methodbench.Bench;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Im Test sitzt niemand an der Tastatur: So sieht der Client trotzdem, dass der Spieler eine Taste festhält. */
@Mixin(InputConstants.class)
public class KeyMixin {
   @Inject(method = "isKeyDown(I)Z", at = @At("HEAD"), cancellable = true)
   private static void bench$held(int key, CallbackInfoReturnable<Boolean> ci) {
      if (Bench.HELD.contains(key)) {
         ci.setReturnValue(true);
      }
   }
}
