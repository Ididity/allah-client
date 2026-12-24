package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.core.ServerGate;
import allahclient.modules.Movement;
import allahclient.modules.Render;
import allahclient.modules.Visual;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
   @Shadow
   private boolean detached;

   @Shadow
   protected abstract void setPosition(Vec3 var1);

   @Shadow
   protected abstract void setRotation(float var1, float var2);

   private static net.minecraft.client.player.LocalPlayer allah$player() {
      return net.minecraft.client.Minecraft.getInstance().player;
   }

   @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"))
   private void allah$look(Camera c, float yaw, float pitch, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> op) {
      Visual.FreeLook f = Modules.get(Visual.FreeLook.class);
      if (f != null && f.looking()) {
         op.call(c, f.yaw, f.pitch);
      } else if (allahclient.util.Sight.split() && yaw == allah$player().getYRot() && pitch == allah$player().getXRot()) {
         op.call(c, allahclient.util.Sight.yaw(), allahclient.util.Sight.pitch());
      } else {
         float[] o = allahclient.util.Rot.offset();
         op.call(c, yaw + o[0], pitch + o[1]);
      }
   }

   @Inject(method = "alignWithEntity", at = @At("TAIL"))
//#if >=26.0
   private void allah$freecam(float pt, CallbackInfo ci) {
//#else
   private void allah$freecam(net.minecraft.world.level.Level l, net.minecraft.world.entity.Entity e, boolean third, boolean mirrored, float pt, CallbackInfo ci) {
//#endif
      Movement.Freecam f = Modules.get(Movement.Freecam.class);
      if (f != null && f.active()) {
         Vec3 p = f.frame();
         if (p != null) {
            this.setPosition(p);
            this.setRotation(f.yaw, f.pitch);
            this.detached = true;
         }
      }
   }

   @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
   private float allah$distance(float d) {
      Visual.CameraTweaks c = Visual.CameraTweaks.on();
      return c == null ? d : c.distance.f();
   }

   @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
   private void allah$noClip(float d, CallbackInfoReturnable<Float> cir) {
      Visual.CameraTweaks c = Visual.CameraTweaks.on();
      if (c != null && c.clip.value && ServerGate.allowed()) {
         cir.setReturnValue(c.distance.f());
      }
   }

//#if >=26.0
   @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
   private float allah$fov(float v, float pt) {
      return Visual.CameraTweaks.fov(v);
   }
//#endif
}
