package allahclient.mixin;

import allahclient.modules.Render;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public class InGameOverlayRendererMixin {
   @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
   private static void allah$fire(PoseStack m, SubmitNodeCollector v, TextureAtlasSprite s, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.fire)) {
         ci.cancel();
      }
   }

   @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true)
   private static void allah$wall(TextureAtlasSprite s, PoseStack m, SubmitNodeCollector v, int light, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.wall)) {
         ci.cancel();
      }
   }

   @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true)
   private static void allah$water(Minecraft c, PoseStack m, SubmitNodeCollector v, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.water)) {
         ci.cancel();
      }
   }
}
