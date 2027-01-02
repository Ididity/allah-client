package methodclient.mixin;

import methodclient.gui.Backdrop;
import methodclient.modules.Client;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EditBox.class)
public class TextFieldWidgetMixin {
   @WrapWithCondition(
      method = "extractWidgetRenderState",
      require = 0,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"
      )
   )
   private boolean method$gold(GuiGraphicsExtractor c, RenderPipeline p, Identifier i, int x, int y, int w, int h) {
      if (!Client.TitleLook.gold()) {
         return true;
      }

      Backdrop.field(c, (AbstractWidget)(Object)this);
      return false;
   }
}
