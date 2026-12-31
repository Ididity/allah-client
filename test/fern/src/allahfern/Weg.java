package allahfern;

import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;

/** Nur für die Probe auf dem eigenen Rechner: Alles braucht so lange wie über das Internet. */
final class Weg extends io.netty.channel.ChannelDuplexHandler {
   private final long half;

   private Weg(int ms) {
      this.half = ms * 500000L;
   }

   /** Nach so vielen Klicks von hundert kommt mein Blick 20 ms zu spät an, so wie bei einem kurzen Ruckler im Netz. */
   private static final double LATE = Double.parseDouble(System.getProperty("fern.spaet", "0"));

   private static final class Late extends io.netty.channel.ChannelDuplexHandler {
      private final java.util.ArrayDeque<Object[]> queue = new java.util.ArrayDeque<>();
      private boolean hold;

      @Override
      public void write(io.netty.channel.ChannelHandlerContext x, Object o, io.netty.channel.ChannelPromise done) throws Exception {
         if (hold) {
            queue.add(new Object[]{o, done});
            return;
         }

         x.write(o, done);
         if (o instanceof net.minecraft.network.protocol.game.ServerboundUseItemOnPacket && Math.random() * 100.0 < LATE) {
            hold = true;
            Fern.log("Der Blick zu diesem Klick kommt zu spät an");
            // Der Klick selbst geht gleich raus, alles danach 20 ms später in derselben Reihenfolge
            x.executor().schedule(() -> {
               hold = false;
               for (Object[] q; (q = queue.poll()) != null; ) x.write(q[0], (io.netty.channel.ChannelPromise)q[1]);
               x.flush();
            }, 20L, TimeUnit.MILLISECONDS);
         }
      }
   }

   static void on(int ms) throws Exception {
      net.minecraft.network.Connection c = Minecraft.getInstance().getConnection().getConnection();
      for (java.lang.reflect.Field f : net.minecraft.network.Connection.class.getDeclaredFields()) {
         if (f.getType() == io.netty.channel.Channel.class) {
            f.setAccessible(true);
            io.netty.channel.ChannelPipeline p = ((io.netty.channel.Channel)f.get(c)).pipeline();
            if (ms > 0) p.addFirst("fernweg", new Weg(ms));
            if (LATE > 0.0) p.addLast("fernspaet", new Late());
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
