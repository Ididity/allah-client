package allahclient.mixin;

import allahclient.modules.Render;
import allahclient.modules.Visual;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public class FogRendererMixin {
//#if <26.0
   @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "computeFogColor", at = @At("RETURN"))
   private Vector4f allah$color(Vector4f out, Camera camera, float pt, ClientLevel world, int distance, float dark) {
//#else
   @Inject(method = "computeFogColor", at = @At("TAIL"))
   private void allah$color(Camera camera, float pt, ClientLevel world, int distance, float dark, Vector4f out, CallbackInfo ci) {
//#endif
      Visual.DesertSky s = Visual.DesertSky.on();
      if (s != null && !s.packed() && s.fog.value && camera.getFluidInCamera() == FogType.NONE) {
         int c = s.horizon();
         out.set((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, 1.0F);
      }
//#if <26.0
      return out;
//#endif
   }

   @ModifyExpressionValue(method = "getBuffer", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;fogEnabled:Z"))
   private boolean allah$noFog(boolean v) {
      return v && !Render.NoRender.on(n -> n.fog);
   }
}
