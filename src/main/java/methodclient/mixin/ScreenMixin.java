package methodclient.mixin;

import methodclient.gui.Backdrop;
import methodclient.modules.Client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class ScreenMixin {
   @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
   private void method$desert(GuiGraphicsExtractor c, float delta, CallbackInfo ci) {
      boolean title = (Object)this instanceof TitleScreen;
      if (Client.TitleLook.background(title)) {
         Backdrop.background(c, title);
         ci.cancel();
      }
   }
}
