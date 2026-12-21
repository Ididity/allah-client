package allahclient.mixin;

import allahclient.modules.Render;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Lightmap.class)
public abstract class LightmapTextureManagerMixin {
   @Inject(method = "render", at = @At("HEAD"), cancellable = true)
   private void allah$bright(LightmapRenderState state, CallbackInfo ci) {
      int c = Render.Fullbright.light();
      if (c != 0) {
         Lightmap self = (Lightmap)(Object)this;
         RenderSystem.getDevice()
            .createCommandEncoder()
            .clearColorTexture(self.getTextureView().texture(), new Vector4f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, 1.0F));
         ci.cancel();
      }
   }
}
