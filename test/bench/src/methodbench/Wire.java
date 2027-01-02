package methodbench;

import io.netty.channel.ChannelFutureListener;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

/** Verbindung ohne Leitung: alles, was der Server dem Gegner schickt, landet direkt bei seinem nachgebauten Spiel. */
final class Wire extends Connection {
   Dummy to;

   Wire() {
      super(PacketFlow.SERVERBOUND);
   }

   @Override
   public void send(Packet<?> p, ChannelFutureListener l, boolean flush) {
      if (this.to != null) {
         this.to.received(p);
      }
   }

   @Override
   public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> i, T l) {
   }

   @Override
   public void setupOutboundProtocol(ProtocolInfo<?> i) {
   }

   @Override
   public void tick() {
      if (this.to != null) {
         this.to.connectionTick();
      }
   }

   @Override
   public boolean isConnected() {
      return true;
   }

   @Override
   public boolean isConnecting() {
      return false;
   }

   @Override
   public SocketAddress getRemoteAddress() {
      return new InetSocketAddress("127.0.0.1", 1);
   }

   @Override
   public void setReadOnly() {
   }

   @Override
   public void flushChannel() {
   }

   @Override
   public void handleDisconnection() {
   }

   @Override
   public void disconnect(Component c) {
      System.out.println("[BENCH] Gegner getrennt: " + c.getString());
   }

   @Override
   public void disconnect(DisconnectionDetails d) {
      System.out.println("[BENCH] Gegner getrennt: " + d.reason().getString());
   }
}
