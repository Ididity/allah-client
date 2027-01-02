package methodfern;

import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;

/** Nur für die Probe auf dem eigenen Rechner: Alles braucht so lange wie über das Internet. */
final class Weg extends io.netty.channel.ChannelDuplexHandler {
   private final long half;

   private Weg(int ms) {
      this.half = ms * 500000L;
   }

   /** So viele Millisekunden länger brauchen manche Pakete, die meisten viel weniger. Überholen kann keins, was davor kam. */
   private static final double SHAKE = Double.parseDouble(System.getProperty("fern.wackeln", "0"));
   private long gone, back;
   // Wer zuerst kam, geht auch zuerst weiter, egal welcher Wecker zuerst klingelt
   private final java.util.ArrayDeque<Runnable> in = new java.util.ArrayDeque<>(), away = new java.util.ArrayDeque<>();

   private long due(long before) {
      return Math.max(before, System.nanoTime() + this.half + (long)(SHAKE * 1000000.0 * Math.pow(Math.random(), 3.0)));
   }

   /** Nach so vielen Klicks von hundert kommt mein Blick 20 ms zu spät an, so wie bei einem kurzen Ruckler im Netz. Was zusammen rausgeht, kommt aber auch zusammen an. */
   private static final double LATE = Double.parseDouble(System.getProperty("fern.spaet", "0"));

   private static final class Late extends io.netty.channel.ChannelDuplexHandler {
      private final java.util.ArrayDeque<Object[]> queue = new java.util.ArrayDeque<>();
      private boolean hold;
      private boolean alone;

      @Override
      public void write(io.netty.channel.ChannelHandlerContext x, Object o, io.netty.channel.ChannelPromise done) throws Exception {
         if (hold) {
            queue.add(new Object[]{o, done});
            return;
         }

         x.write(o, done);
         alone = o instanceof net.minecraft.network.protocol.game.ServerboundUseItemOnPacket || alone && !(o instanceof net.minecraft.network.protocol.game.ServerboundMovePlayerPacket);
      }

      @Override
      public void flush(io.netty.channel.ChannelHandlerContext x) {
         x.flush();
         boolean click = alone;
         alone = false;
         if (click && !hold && Math.random() * 100.0 < LATE) {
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

   /** Schreibt mit, was rausgeht: jeden Schritt, und ab einem Klick alles bis zum Schritt danach. */
   private static final boolean LIST = Boolean.getBoolean("fern.pakete");

   private static final class List extends io.netty.channel.ChannelDuplexHandler {
      private StringBuilder now;
      private long from;

      @Override
      public void write(io.netty.channel.ChannelHandlerContext x, Object o, io.netty.channel.ChannelPromise done) throws Exception {
         x.write(o, done);
         if (o instanceof net.minecraft.network.protocol.game.ServerboundMovePlayerPacket m) Fern.log(String.format(java.util.Locale.ROOT, "Schritt %.8f %.8f %.8f Blick %.4f %.4f Boden %b Wand %b", m.getX(0), m.getY(0), m.getZ(0), m.getYRot(0), m.getXRot(0), m.isOnGround(), m.horizontalCollision()));
         else if (o instanceof net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket m) Fern.log("Befehl " + m.getAction());
         else if (o instanceof net.minecraft.network.protocol.game.ServerboundPlayerInputPacket m) Fern.log("Tasten " + m.input());
         if (now == null && o instanceof net.minecraft.network.protocol.game.ServerboundUseItemOnPacket) {
            now = new StringBuilder();
            from = System.nanoTime();
         }

         if (now != null) {
            now.append(' ').append(o.getClass().getSimpleName().replace("Serverbound", "").replace("Packet", "")).append('@').append((System.nanoTime() - from) / 100000L / 10.0);
            if (o instanceof net.minecraft.network.protocol.game.ServerboundClientTickEndPacket) {
               Fern.log("Raus:" + now);
               now = null;
            }
         }
      }

      @Override
      public void flush(io.netty.channel.ChannelHandlerContext x) {
         x.flush();
         if (now != null) now.append(" |");
      }
   }

   static void on(int ms) throws Exception {
      net.minecraft.network.Connection c = Minecraft.getInstance().getConnection().getConnection();
      for (java.lang.reflect.Field f : net.minecraft.network.Connection.class.getDeclaredFields()) {
         if (f.getType() == io.netty.channel.Channel.class) {
            f.setAccessible(true);
            io.netty.channel.ChannelPipeline p = ((io.netty.channel.Channel)f.get(c)).pipeline();
            if (ms > 0 || SHAKE > 0.0) p.addFirst("fernweg", new Weg(ms));
            if (LATE > 0.0) p.addLast("fernspaet", new Late());
            if (LIST) p.addLast("fernliste", new List());
         }
      }
   }

   @Override
   public void channelRead(io.netty.channel.ChannelHandlerContext x, Object o) {
      this.back = this.due(this.back);
      this.in.add(() -> { x.fireChannelRead(o); x.fireChannelReadComplete(); });
      x.executor().schedule(() -> this.in.poll().run(), this.back - System.nanoTime(), TimeUnit.NANOSECONDS);
   }

   private java.util.List<Object[]> out = new java.util.ArrayList<>();

   @Override
   public void write(io.netty.channel.ChannelHandlerContext x, Object o, io.netty.channel.ChannelPromise done) {
      out.add(new Object[]{o, done});
   }

   @Override
   public void flush(io.netty.channel.ChannelHandlerContext x) {
      java.util.List<Object[]> all = out;
      out = new java.util.ArrayList<>();
      if (!all.isEmpty()) {
         this.gone = this.due(this.gone);
         this.away.add(() -> {
            for (Object[] q : all) x.write(q[0], (io.netty.channel.ChannelPromise)q[1]);
            x.flush();
         });
         x.executor().schedule(() -> this.away.poll().run(), this.gone - System.nanoTime(), TimeUnit.NANOSECONDS);
      }
   }
}
