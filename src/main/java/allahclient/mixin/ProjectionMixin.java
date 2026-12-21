package allahclient.mixin;

import allahclient.modules.Visual;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Projection;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Projection.class)
public class ProjectionMixin {
   @ModifyReturnValue(method = "getMatrix", at = @At("RETURN"))
   private Matrix4f allah$stretch(Matrix4f m) {
      Visual.CameraTweaks c = Visual.CameraTweaks.on();
      if (c != null && c.stretch.get() != 100.0) {
         Minecraft mc = Minecraft.getInstance();
         return mc.gameRenderer != null && ((CameraAccessor)mc.gameRenderer.mainCamera()).allah$projection() == (Object)this
            ? m.scaleLocal(c.stretch.f() / 100.0F, 1.0F, 1.0F)
            : m;
      } else {
         return m;
      }
   }
}
