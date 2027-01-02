package methodfern.mixin;

import methodfern.Fern;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class NetMixin {
   @Inject(method = "handleEntityEvent", at = @At("RETURN"))
   private void fern$event(ClientboundEntityEventPacket p, CallbackInfo ci) {
      if (p.getEventId() == 35) Fern.pop(p);
   }

   @Inject(method = "handleRemoveEntities", at = @At("RETURN"))
   private void fern$removed(net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket p, CallbackInfo ci) {
      Fern.removed(p.getEntityIds());
   }

   @Inject(method = "handleSystemChat", at = @At("RETURN"))
   private void fern$chat(ClientboundSystemChatPacket p, CallbackInfo ci) {
      Fern.chat(p.content().getString());
   }

   @Inject(method = "handleMovePlayer", at = @At("RETURN"))
   private void fern$set(ClientboundPlayerPositionPacket p, CallbackInfo ci) {
      Fern.log("Server setzt mich um");
   }
}
