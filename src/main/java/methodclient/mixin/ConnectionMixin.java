package methodclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public class ConnectionMixin {
   /** Ein Klick auf einen Block wartet auf den Schritt aus demselben Tick, dann kommen beide zusammen an. */
   @ModifyVariable(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V", at = @At("HEAD"), argsOnly = true)
   private boolean method$together(boolean now, Packet<?> p) {
      return now && (!Minecraft.getInstance().isSameThread() || methodclient.util.Takt.goes(p));
   }

   /** Wann etwas ankommt, weiß man hier am genauesten. Verarbeitet wird es erst beim nächsten Bild. */
   @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
   private void method$arrived(io.netty.channel.ChannelHandlerContext x, Packet<?> p, CallbackInfo ci) {
      methodclient.util.Beat.arrived(p);
   }
}
