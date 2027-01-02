package methodclient.mixin;
//#if >=26.0

import methodclient.modules.Visual;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Projection;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Projection.class)
public class ProjectionMixin {
   @ModifyReturnValue(method = "getMatrix", at = @At("RETURN"))
   private Matrix4f method$stretch(Matrix4f m) {
      Visual.CameraTweaks c = Visual.CameraTweaks.on();
      if (c != null && c.stretch.get() != 100.0) {
         Minecraft mc = Minecraft.getInstance();
         return mc.gameRenderer != null && ((CameraAccessor)mc.gameRenderer.mainCamera()).method$projection() == (Object)this
            ? m.scaleLocal(c.stretch.f() / 100.0F, 1.0F, 1.0F)
            : m;
      } else {
         return m;
      }
   }
}
//#else
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(net.minecraft.client.renderer.GameRenderer.class)
public class ProjectionMixin {
   @ModifyReturnValue(method = "getProjectionMatrix", at = @At("RETURN"))
   private org.joml.Matrix4f method$stretch(org.joml.Matrix4f m) {
      var c = methodclient.modules.Visual.CameraTweaks.on();
      return c != null && c.stretch.get() != 100.0 ? m.scaleLocal(c.stretch.f() / 100.0F, 1.0F, 1.0F) : m;
   }

   @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
   private float method$fov(float v, net.minecraft.client.Camera camera, float pt, boolean world) {
      return world ? methodclient.modules.Visual.CameraTweaks.fov(v) : v;
   }
}
//#endif
