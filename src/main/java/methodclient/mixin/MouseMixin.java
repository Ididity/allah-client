package methodclient.mixin;

import methodclient.MethodClient;
import methodclient.core.Modules;
import methodclient.modules.Render;
import methodclient.util.Stats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseMixin {
   @Inject(method = "onButton", at = @At("HEAD"))
   private void method$button(long window, MouseButtonInfo input, int action, CallbackInfo ci) {
      if (action == 1 && Minecraft.getInstance().gui.screen() == null) {
         Stats.click(input.button());
      }

      MethodClient.input(-100 - input.button(), action == 1);
   }

   @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
   private void method$scroll(long window, double h, double v, CallbackInfo ci) {
      Render.Zoom z = Modules.get(Render.Zoom.class);
      if (Minecraft.getInstance().gui.screen() == null && z != null && z.scroll(v)) {
         ci.cancel();
      }
   }
}
