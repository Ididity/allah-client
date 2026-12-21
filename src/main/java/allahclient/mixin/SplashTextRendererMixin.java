package allahclient.mixin;

import allahclient.modules.Client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.SplashRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashRenderer.class)
public class SplashTextRendererMixin {
   @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
   private void allah$splash(GuiGraphicsExtractor c, int w, Font t, float a, CallbackInfo ci) {
      if (Client.TitleLook.noSplash()) {
         ci.cancel();
      }
   }
}
