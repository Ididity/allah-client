package methodclient.mixin;

import methodclient.gui.Backdrop;
import methodclient.modules.Client;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSliderButton.class)
public class SliderWidgetMixin {
   @Shadow
   protected double value;

   @Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
   private void method$gold(GuiGraphicsExtractor c, int x, int y, float delta, CallbackInfo ci) {
      if (Client.TitleLook.gold()) {
         Backdrop.slider(c, (AbstractWidget)(Object)this, this.value);
      }
   }

   @WrapWithCondition(
      method = "extractWidgetRenderState",
      require = 0,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"
      )
   )
   private boolean method$texture(GuiGraphicsExtractor c, RenderPipeline p, Identifier i, int x, int y, int w, int h, int color) {
      return !Client.TitleLook.gold();
   }
}
