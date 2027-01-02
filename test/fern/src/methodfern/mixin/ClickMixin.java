package methodfern.mixin;

import methodfern.Fern;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public class ClickMixin {
   @org.spongepowered.asm.mixin.injection.Redirect(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
   private void fern$attack(net.minecraft.client.multiplayer.ClientPacketListener net, net.minecraft.network.protocol.Packet<?> packet, net.minecraft.world.entity.player.Player p, net.minecraft.world.entity.Entity e) {
      if (Fern.lets(e)) net.send(packet);
   }

   @Inject(method = "tick", at = @At("HEAD"))
   private void fern$tick(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
      Fern.tick();
   }

   @Inject(method = "useItemOn", at = @At("HEAD"))
   private void fern$click(LocalPlayer p, InteractionHand h, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> ci) {
      Fern.click(p, h, hit);
   }
}
