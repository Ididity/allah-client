package allahclient.mixin;

import allahclient.gui.Desert;
import allahclient.modules.Client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractButton.class)
public class PressableWidgetMixin {
   @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
   private void allah$gold(GuiGraphicsExtractor c, CallbackInfo ci) {
      if (Client.TitleLook.gold()) {
         Desert.button(c, (AbstractWidget)(Object)this);
         ci.cancel();
      }
   }
}
