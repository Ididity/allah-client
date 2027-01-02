package methodclient.mixin;

import methodclient.gui.LoadingLook;
import methodclient.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ladebildschirm beim Start und beim Neuladen der Texturenpakete im Stil vom Client. */
@Mixin(LoadingOverlay.class)
public class LoadingOverlayMixin {
   @Shadow
   private float currentProgress;

   /** Farbe vom Hintergrund, auch beim Ausblenden. */
   @Inject(method = "replaceAlpha", at = @At("HEAD"), cancellable = true)
   private static void method$back(int color, int alpha, CallbackInfoReturnable<Integer> cir) {
      cir.setReturnValue(Theme.deep() & 16777215 | alpha << 24);
   }

   @Inject(method = "extractProgressBar", at = @At("HEAD"), cancellable = true)
   private void method$bar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float alpha, CallbackInfo ci) {
      if (LoadingLook.paint(g, this.currentProgress, alpha)) {
         ci.cancel();
      }
   }
}
