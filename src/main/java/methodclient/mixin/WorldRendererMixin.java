package methodclient.mixin;

import methodclient.modules.Visual;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class WorldRendererMixin {
//#if <26.3
   @Inject(method = "addCloudsPass", at = @At("HEAD"), cancellable = true)
//#if >=26.0
   private void method$clouds(FrameGraphBuilder b, CloudStatus mode, Vec3 cam, long time, float t, int color, float height, int range, CallbackInfo ci) {
//#else
   private void method$clouds(FrameGraphBuilder b, CloudStatus mode, Vec3 cam, long time, float t, int color, float height, CallbackInfo ci) {
//#endif
      Visual.OwnSky s = Visual.OwnSky.on();
      if (s != null && s.clouds.value) {
         ci.cancel();
      }
   }
//#endif
//#if <26.0
   @Inject(method = "renderLevel", at = @At("HEAD"))
   private void method$matrices(com.mojang.blaze3d.resource.GraphicsResourceAllocator a, net.minecraft.client.DeltaTracker t, boolean outline, net.minecraft.client.Camera camera,
      org.joml.Matrix4f view, org.joml.Matrix4f projection, org.joml.Matrix4f cull, com.mojang.blaze3d.buffers.GpuBufferSlice fog, org.joml.Vector4f color, boolean sky, CallbackInfo ci) {
      methodclient.render.Projector.capture(camera.position(), view, projection);
   }
//#endif
}
