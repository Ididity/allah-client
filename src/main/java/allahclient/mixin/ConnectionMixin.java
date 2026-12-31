package allahclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Connection.class)
public class ConnectionMixin {
   /** Ein Klick auf einen Block wartet auf den Schritt aus demselben Tick, dann kommen beide zusammen an. */
   @ModifyVariable(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V", at = @At("HEAD"), argsOnly = true)
   private boolean allah$together(boolean now, Packet<?> p) {
      return now && (!Minecraft.getInstance().isSameThread() || allahclient.util.Takt.goes(p));
   }
}
