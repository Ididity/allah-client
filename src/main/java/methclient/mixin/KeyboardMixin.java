package methclient.mixin;

import methclient.MethClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardMixin {
   @Inject(method = "keyPress", at = @At("HEAD"))
   private void meth$key(long window, int action, KeyEvent input, CallbackInfo ci) {
      if (action != 2) {
         MethClient.input(input.key(), action == 1);
      }
   }
}
