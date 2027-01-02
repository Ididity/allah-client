package methodbench.mixin;

import methodbench.Sync;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public class ServerMixin {
   @Inject(method = "processPacketsAndTick", at = @At("HEAD"), cancellable = true)
   private void bench$receive(boolean s, CallbackInfo ci) {
      if (Sync.serverReceive((MinecraftServer)(Object)this)) {
         ci.cancel();
      }
   }

   @Inject(method = "processPacketsAndTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V"))
   private void bench$after(boolean s, CallbackInfo ci) {
      Sync.afterPackets();
   }

   @Inject(method = "processPacketsAndTick", at = @At("TAIL"))
   private void bench$sent(boolean s, CallbackInfo ci) {
      Sync.serverSent((MinecraftServer)(Object)this);
   }
}
