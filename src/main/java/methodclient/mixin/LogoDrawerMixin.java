package methodclient.mixin;

import methodclient.modules.Client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LogoRenderer.class)
public class LogoDrawerMixin {
   @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V", at = @At("HEAD"), cancellable = true)
   private void method$logo(GuiGraphicsExtractor c, int w, float a, int y, CallbackInfo ci) {
      if (Client.TitleLook.noLogo()) {
         ci.cancel();
      }
   }
}
