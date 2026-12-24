package allahbench;

import allahclient.util.Rot;
import java.util.ArrayDeque;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lässt Spiel und Server im Zeitraffer laufen, aber immer in derselben Reihenfolge wie im Einzelspieler:
 * mein Tick, dann der Server-Tick mit meinen Paketen, dann kommen seine Pakete bei mir an.
 * So ist jedes Ergebnis unabhängig davon, wie stark der Rechner ausgelastet ist.
 */
public final class Sync {
   private static final int MAGIC = 0x0A11A8C1;
   /** Bilder pro Tick, wie bei 120 FPS. */
   private static final int FRAMES = Integer.getInteger("bench.frames", 6);
   public static volatile boolean fast;
   /** Mein Ping: so viele Ticks später kommt etwas beim Server an und so viele später seine Antwort bei mir. */
   public static volatile int up;
   public static volatile int down;
   /** Zähler der Server-Ticks. */
   public static volatile long cycle;
   private static final Semaphore c2s = new Semaphore(0);
   private static final Semaphore s2c = new Semaphore(0);
   private static final ArrayDeque<Held> toClient = new ArrayDeque<>();
   private static final ArrayDeque<Held> toServer = new ArrayDeque<>();
   private static volatile long clientTick;
   private static boolean sent;
   private static long nanos = 1000000000L;

   private record Held(long due, Packet<?> packet, PacketListener to) {
   }

   private Sync() {
   }

   static void start() {
      Rot.clock = () -> nanos;
      fast = true;
   }

   public static boolean read(Connection c, Packet<?> p) {
      if (p instanceof ClientboundPingPacket q && q.getId() == MAGIC) {
         s2c.release();
         return true;
      } else if (p instanceof ServerboundPongPacket q && q.getId() == MAGIC) {
         c2s.release();
         return true;
      } else if (!fast) {
         return false;
      }

      boolean client = c.getReceiving() == PacketFlow.CLIENTBOUND;
      ArrayDeque<Held> q = client ? toClient : toServer;
      int wait = client ? down : up;
      synchronized (q) {
         if (wait == 0 && q.isEmpty()) {
            return false;
         }

         long due = (client ? clientTick : cycle) + 1L + wait;
         q.add(new Held(q.isEmpty() ? due : Math.max(due, q.peekLast().due), p, c.getPacketListener()));
      }

      return true;
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private static void run(ArrayDeque<Held> q, long now) {
      while (true) {
         Held h;
         synchronized (q) {
            h = q.peek();
            if (h == null || h.due > now) {
               return;
            }

            q.poll();
         }

         if (h.to.shouldHandleMessage(h.packet)) {
            ((Packet)h.packet).handle(h.to);
         }
      }
   }

   private static void take(Semaphore s, String who) {
      try {
         if (!s.tryAcquire(60L, TimeUnit.SECONDS)) {
            System.out.println("[BENCH] HÄNGT " + who);
            for (var e : Thread.getAllStackTraces().entrySet()) {
               System.out.println("[BENCH] " + e.getKey().getName());
               for (StackTraceElement x : e.getValue()) System.out.println("[BENCH]    " + x);
            }

            Runtime.getRuntime().halt(3);
         }
      } catch (InterruptedException e) {
         throw new RuntimeException(e);
      }
   }

   public static void clientReceive() {
      if (sent) {
         sent = false;
         take(s2c, "Spiel wartet auf Server");
         clientTick++;
         run(toClient, clientTick);
      }
   }

   public static void clientSent(Minecraft mc) {
      if (fast && !sent) {
         Bench.predict(mc);
         mc.getConnection().send(new ServerboundPongPacket(MAGIC));
         sent = true;
      }
   }

   public static void serverReceive() {
      if (fast) {
         take(c2s, "Server wartet auf Spiel");
         cycle++;
         run(toServer, cycle);
      }
   }

   public static void afterPackets() {
      if (fast) {
         Bench.afterPackets();
      }
   }

   public static void serverSent(MinecraftServer s) {
      if (fast) {
         for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (!(p instanceof Dummy)) {
               p.connection.send(new ClientboundPingPacket(MAGIC));
               return;
            }
         }

         s2c.release();
      }
   }

   public static void frames() {
      long t = nanos;

      for (int i = 0; i < FRAMES; i++) {
         nanos = t + (long)((i + 0.5) * 5.0E7 / FRAMES);
         Rot.frame();
      }

      nanos = t + 50000000L;
   }
}
