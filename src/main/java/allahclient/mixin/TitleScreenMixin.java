package allahclient.mixin;

import allahclient.util.Compat;
import allahclient.modules.Client;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
   private TitleScreenMixin() {
      super(null);
   }

   @WrapOperation(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V")
   )
   private void allah$version(GuiGraphicsExtractor c, Font t, String s, int x, int y, int color, Operation<Void> op) {
      if (!Client.TitleLook.noTexts()) {
         op.call(c, t, s, x, y, color);
      }
   }

   @Inject(method = "init", at = @At("TAIL"))
   private void allah$copyright(CallbackInfo ci) {
      for (GuiEventListener e : this.children()) {
         if (e instanceof PlainTextButton w) {
            Compat.visible(!Client.TitleLook.noTexts(), w);
         }
      }
   }
}
