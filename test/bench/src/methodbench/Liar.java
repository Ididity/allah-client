package methodbench;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;

/** Ein Server, der das Leben der anderen verfälscht, bevor er es verschickt. So machen es manche Plugins gegen Lebensanzeigen. */
final class Liar extends ChannelOutboundHandlerAdapter {
   /** 0: ehrlich, 1: jedes Mal gewürfelt, 2: immer 20, 3: jede vierte Meldung gewürfelt. */
   static volatile int mode;
   static volatile int victim = -1;
   private static final Random dice = new Random(7L);
   private static int slot = -1, count;

   static void install(ServerPlayer me) {
      try {
         Object c = me.connection;
         Field f = null;
         for (Class<?> k = c.getClass(); f == null && k != null; k = k.getSuperclass()) for (Field x : k.getDeclaredFields()) if (x.getType() == Connection.class) f = x;
         f.setAccessible(true);
         Object net = f.get(c);
         for (Field x : Connection.class.getDeclaredFields()) {
            if (Channel.class.isAssignableFrom(x.getType())) {
               x.setAccessible(true);
               Channel ch = (Channel)x.get(net);
               if (ch.pipeline().get("bench_liar") == null) ch.pipeline().addLast("bench_liar", new Liar());
            }
         }
      } catch (ReflectiveOperationException e) {
         throw new IllegalStateException(e);
      }
   }

   /** Ab jetzt über diesen hier lügen. */
   static void about(ServerPlayer p, int how) {
      victim = p.getId();
      count = 0;
      mode = how;
      var all = p.getEntityData().getNonDefaultValues();
      if (all != null) for (var v : all) if (v.value() instanceof Float f && f == p.getHealth()) slot = v.id();
   }

   @Override
   public void write(ChannelHandlerContext c, Object msg, ChannelPromise p) throws Exception {
      super.write(c, mode == 0 ? msg : change(msg), p);
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private static Object change(Object msg) {
      if (msg instanceof ClientboundBundlePacket b) {
         List<Packet> l = new ArrayList<>();
         for (Object x : b.subPackets()) l.add((Packet)change(x));
         return new ClientboundBundlePacket((Iterable)l);
      }

      if (msg instanceof ClientboundSetEntityDataPacket d && d.id() == victim) {
         List<SynchedEntityData.DataValue<?>> l = new ArrayList<>();
         for (SynchedEntityData.DataValue<?> v : d.packedItems()) {
            l.add(v.id() == slot && v.value() instanceof Float f && f > 0.0F ? new SynchedEntityData.DataValue(v.id(), v.serializer(), said(f)) : v);
         }

         return new ClientboundSetEntityDataPacket(d.id(), l);
      }

      return msg;
   }

   private static float said(float real) {
      count++;
      return mode == 2 ? 20.0F : mode == 1 || count % 4 == 0 ? 1.0F + dice.nextInt(20) : real;
   }
}
