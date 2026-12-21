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
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Camera.class)
public abstract class CameraMixin {
   @Shadow
   private boolean detached;

   @Shadow
   protected abstract void setPosition(Vec3 var1);

   @Shadow
   protected abstract void setRotation(float var1, float var2);

   @ModifyArgs(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"))
   private void allah$look(Args a) {
      Visual.FreeLook f = Modules.get(Visual.FreeLook.class);
      if (f != null && f.looking()) {
         a.set(0, f.yaw);
         a.set(1, f.pitch);
      }
   }

   @Inject(method = "alignWithEntity", at = @At("TAIL"))
   private void allah$freecam(float pt, CallbackInfo ci) {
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

   @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
   private float allah$fov(float v, float pt) {
      Visual.CameraTweaks c = Visual.CameraTweaks.on();
      if (c != null && !c.fov.off()) {
         v = Math.max(20.0F, ServerGate.allowed() ? c.fov.f() : Math.min(110.0F, c.fov.f()));
      }

      Render.Zoom z = Modules.get(Render.Zoom.class);
      return z == null ? v : v / z.frame();
   }
}
