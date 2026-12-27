package allahfern;

import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;

/** Nur für die Probe auf dem eigenen Rechner: Alles braucht so lange wie über das Internet. */
final class Weg extends io.netty.channel.ChannelDuplexHandler {
   private final long half;

   private Weg(int ms) {
      this.half = ms * 500000L;
   }

   static void on(int ms) throws Exception {
      net.minecraft.network.Connection c = Minecraft.getInstance().getConnection().getConnection();
      for (java.lang.reflect.Field f : net.minecraft.network.Connection.class.getDeclaredFields()) {
         if (f.getType() == io.netty.channel.Channel.class) {
            f.setAccessible(true);
            ((io.netty.channel.Channel)f.get(c)).pipeline().addFirst("fernweg", new Weg(ms));
         }
      }
   }

   @Override
   public void channelRead(io.netty.channel.ChannelHandlerContext x, Object o) {
      x.executor().schedule(() -> { x.fireChannelRead(o); x.fireChannelReadComplete(); }, half, TimeUnit.NANOSECONDS);
   }

   @Override
   public void write(io.netty.channel.ChannelHandlerContext x, Object o, io.netty.channel.ChannelPromise done) {
      x.executor().schedule(() -> { x.writeAndFlush(o, done); }, half, TimeUnit.NANOSECONDS);
   }
}
