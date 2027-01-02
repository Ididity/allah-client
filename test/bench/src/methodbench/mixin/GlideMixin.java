package methodbench.mixin;

import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mit -Dbench.altgleit=true gleiten andere Spieler so wie bis 26.2. Dazu gehört -Dmethodclient.altgleit=true. */
@Mixin(Player.class)
public class GlideMixin {
   @Inject(method = "createInterpolationHandler", at = @At("HEAD"), cancellable = true)
   private void bench$old(CallbackInfoReturnable<InterpolationHandler> ci) {
      if (Boolean.getBoolean("bench.altgleit")) {
         ci.setReturnValue(LinearInterpolationHandler.create((Player)(Object)this, 3));
      }
   }
}
