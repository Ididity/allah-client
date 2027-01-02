package methodclient.mixin;

import methodclient.modules.Render;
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
//#if >=26.0
   private static void method$fire(PoseStack m, SubmitNodeCollector v, TextureAtlasSprite s, CallbackInfo ci) {
//#else
   private static void method$fire(PoseStack m, net.minecraft.client.renderer.MultiBufferSource v, TextureAtlasSprite s, CallbackInfo ci) {
//#endif
      if (Render.NoRender.on(n -> n.fire)) {
         ci.cancel();
      }
   }

   @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true)
//#if >=26.3
   private static void method$wall(net.minecraft.resources.Identifier s, float u0, float u1, float v0, float v1, PoseStack m, SubmitNodeCollector v, int light, CallbackInfo ci) {
//#else
//#if >=26.0
   private static void method$wall(TextureAtlasSprite s, PoseStack m, SubmitNodeCollector v, int light, CallbackInfo ci) {
//#else
   private static void method$wall(TextureAtlasSprite s, PoseStack m, net.minecraft.client.renderer.MultiBufferSource v, CallbackInfo ci) {
//#endif
//#endif
      if (Render.NoRender.on(n -> n.wall)) {
         ci.cancel();
      }
   }

   @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true)
//#if >=26.3
   private static void method$water(net.minecraft.client.renderer.state.level.PlayerRenderState.WaterOverlay c, PoseStack m, SubmitNodeCollector v, CallbackInfo ci) {
//#else
//#if >=26.0
   private static void method$water(Minecraft c, PoseStack m, SubmitNodeCollector v, CallbackInfo ci) {
//#else
   private static void method$water(Minecraft c, PoseStack m, net.minecraft.client.renderer.MultiBufferSource v, CallbackInfo ci) {
//#endif
//#endif
      if (Render.NoRender.on(n -> n.water)) {
         ci.cancel();
      }
   }
}
