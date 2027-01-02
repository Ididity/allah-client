package methodclient.mixin;
//#if >=26.0

import methodclient.modules.Render;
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
   private void method$bright(LightmapRenderState state, CallbackInfo ci) {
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
//#else
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(net.minecraft.client.renderer.LightTexture.class)
public abstract class LightmapTextureManagerMixin {
   @Inject(method = "updateLightTexture", at = @At("HEAD"), cancellable = true)
   private void method$bright(float pt, CallbackInfo ci) {
      int c = methodclient.modules.Render.Fullbright.light();
      if (c != 0) {
         var self = (net.minecraft.client.renderer.LightTexture)(Object)this;
         com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearColorTexture(self.getTextureView().texture(), c | 0xFF000000);
         ci.cancel();
      }
   }
}
//#endif
