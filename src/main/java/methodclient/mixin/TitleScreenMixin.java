package methodclient.mixin;

import methodclient.util.Compat;
import methodclient.modules.Client;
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
   @org.spongepowered.asm.mixin.Shadow
   private net.minecraft.client.gui.components.SplashRenderer splash;

   private TitleScreenMixin() {
      super(null);
   }

   @WrapOperation(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V")
   )
   private void method$version(GuiGraphicsExtractor c, Font t, String s, int x, int y, int color, Operation<Void> op) {
      String brand = Client.TitleLook.versionText();
      if (brand != null && s.startsWith("Minecraft")) {
         op.call(c, t, brand, x, y, color);
      } else if (!Client.TitleLook.noTexts()) {
         op.call(c, t, s, x, y, color);
      }
   }

   @Inject(method = "extractRenderState", at = @At("HEAD"))
   private void method$glitch(CallbackInfo ci) {
      net.minecraft.network.chat.Component s = this.splash == null ? null : Client.TitleLook.glitch();
      if (s != null) {
         this.splash = new net.minecraft.client.gui.components.SplashRenderer(s);
      }
   }

   @Inject(method = "init", at = @At("TAIL"))
   private void method$copyright(CallbackInfo ci) {
      net.minecraft.network.chat.Component spruch = Client.TitleLook.splashText();
      if (spruch != null) {
         this.splash = new net.minecraft.client.gui.components.SplashRenderer(spruch);
      }

      for (GuiEventListener e : this.children()) {
         if (e instanceof PlainTextButton w) {
            Compat.visible(!Client.TitleLook.noTexts(), w);
         }
      }
   }
}
