package methodbench.mixin;

import methodbench.Sync;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
   @Shadow
   private void pick(float t) {
   }

   @Inject(method = "runTick", at = @At("HEAD"))
   private void bench$receive(boolean b, CallbackInfo ci) {
      Sync.clientReceive();
   }

   @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;tick()V", shift = At.Shift.AFTER))
   private void bench$sent(boolean b, CallbackInfo ci) {
      Sync.clientSent((Minecraft)(Object)this);
   }

   @Inject(method = "renderFrame", at = @At("HEAD"), cancellable = true)
   private void bench$frame(boolean b, CallbackInfo ci) {
      if (Sync.fast) {
         Minecraft mc = (Minecraft)(Object)this;
         if (mc.level != null) {
            mc.level.update();
            this.pick(1.0F);
         }

         Sync.frames();
         ci.cancel();
      }
   }
}
