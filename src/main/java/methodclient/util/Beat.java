package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;

/**
 * Wie die Ticks vom Server zu meinen liegen, in Millisekunden gemessen. In ganzen Ticks gerechnet springt die Laufzeit bei kurzem Ping von Klick zu
 * Klick zwischen null und eins, obwohl sich nichts geändert hat, und der Gegner ist dann schon einen Schritt weiter als gedacht.
 */
public final class Beat {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final double TICK = 50.0;
   private static final boolean OFF = Boolean.getBoolean("methodclient.ohneuhr");
   private static final long BASE = System.nanoTime();

   private Beat() {
   }

   private static double ms(long nanos) {
      return (nanos - BASE) / 1.0E6;
   }

   // ---- Was vom Server kommt

   private static final int KEEP = 256;
   private static final Packet<?>[] came = new Packet<?>[KEEP];
   private static final long[] cameAt = new long[KEEP];
   private static volatile int count;
   /** Zu dieser Zeit und dann alle 50 ms kommt hier an, was der Server am Ende eines Ticks verschickt. */
   private static double his = Double.NaN;
   private static double heardAt = -1.0E9;
   private static Object server;
   private static long beat = Long.MIN_VALUE;
   private static double time = Double.NaN;
   private static int epoch;

   /** Zählt hoch, wenn alles neu gemessen werden muss. */
   static int epoch() {
      return epoch;
   }

   /** Dieses Paket ist gerade angekommen. Läuft im Netz-Thread, denn bis zum nächsten Bild vergeht noch Zeit. */
   public static void arrived(Packet<?> p) {
      if (p instanceof ClientboundMoveEntityPacket || p instanceof ClientboundEntityPositionSyncPacket || p instanceof ClientboundSetEntityMotionPacket
         || p instanceof ClientboundDamageEventPacket || p instanceof ClientboundHurtAnimationPacket || p instanceof ClientboundExplodePacket
         || p instanceof ClientboundBlockChangedAckPacket) {
         int i = count;
         came[i & KEEP - 1] = p;
         cameAt[i & KEEP - 1] = System.nanoTime();
         count = i + 1;
      }
   }

   /** Dieses Paket wird jetzt verarbeitet. */
   public static void on(Packet<?> p) {
      int n = count;
      time = Double.NaN;

      for (int i = n - 1; i >= 0 && i > n - KEEP; i--) {
         if (came[i & KEEP - 1] == p) {
            time = ms(cameAt[i & KEEP - 1]);
            break;
         }
      }

      if (!Double.isNaN(time) && (p instanceof ClientboundMoveEntityPacket || p instanceof ClientboundEntityPositionSyncPacket)) {
         hear(time);
      }

      // Dass etwas getroffen wurde, meldet der Server sofort, wenn er meinen Klick bearbeitet. Alles andere erst am Ende von diesem Tick
      boolean hit = p instanceof ClientboundDamageEventPacket || p instanceof ClientboundHurtAnimationPacket || p instanceof ClientboundExplodePacket;
      double t = Double.isNaN(time) ? ms(System.nanoTime()) : time;
      beat = Double.isNaN(his) ? Long.MIN_VALUE : (long)Math.floor((t - his + (!hit ? 15.0 : queued() ? 40.0 : 49.0)) / TICK);
   }

   private static void hear(double t) {
      if (Double.isNaN(his) || server != mc.getConnection() || t - heardAt > 60000.0) {
         server = mc.getConnection();
         his = t;
         trips.clear();
         n = 0;
         epoch++;
      }

      double r = t - his;
      r -= TICK * Math.rint(r / TICK);
      // Zu spät kommt immer mal etwas, zu früh nie
      his += r < 0.0 ? r * 0.5 : r * 0.02;
      heardAt = t;
   }

   /** Aus diesem Tick vom Server ist die Meldung, die gerade dran ist. */
   static long beat() {
      return beat;
   }

   /** Und dann kam sie hier an. NaN: weiß ich nicht genau. */
   static double time() {
      return time;
   }

   /** Nur Minecraft selbst bearbeitet seit 1.21.9 alles erst am Anfang vom nächsten Tick. Server mit Plugins machen es sofort, wenn es ankommt. */
   private static boolean queued() {
      String b = mc.getConnection() == null ? null : mc.getConnection().serverBrand();
      return b != null && (b.startsWith("vanilla") || b.startsWith("fabric") || b.startsWith("quilt") || b.startsWith("forge") || b.startsWith("neoforge"));
   }

   // ---- Was von mir rausgeht

   /** Dann geht normalerweise raus, was ich in diesem Tick mache. */
   private static double mine = Double.NaN;
   private static long tick;
   private static double begun, work = 2.0;
   private static final double[] sends = new double[64];
   private static int steady;

   static void begin() {
      double t = ms(System.nanoTime());
      mine += TICK;
      if (Math.abs(t + work - mine) < 40.0) {
         steady++;
      } else {
         steady = 0;
         mine = t + work;
      }

      begun = t;
      tick = Inv.now();
      sends[(int)(tick & 63L)] = t + work;
   }

   /** Gleich geht alles aus diesem Tick raus. */
   static void sent() {
      double t = ms(System.nanoTime());
      work += (Math.min(20.0, t - begun) - work) * 0.1;
      mine += Math.max(-1.5, Math.min(1.5, (t - mine) * 0.1));
      sends[(int)(tick & 63L)] = t;
   }

   /** Dann ging raus, was ich in diesem Tick gemacht habe, oder dann wird es wohl rausgehen. */
   static double sent(long in) {
      return in <= tick ? sends[(int)(in & 63L)] : mine + TICK * (in - tick);
   }

   /** So, als hätte ich es dann abgeschickt: Hing die Antwort auf einen Treffer unterwegs, kam er wohl auch später an. */
   static double sent(long in, double answer) {
      double x = sent(in), y = answer - trip();
      return queued() || Double.isNaN(y) || Math.abs(y - x) < 12.0 ? x : y;
   }

   /** Dasselbe für einen Treffer, auf den noch keine Antwort da ist. Müsste sie schon da sein, kommt er später an. */
   static double due(long in) {
      double x = sent(in);
      return in < Inv.now() && begun > (queued() ? his + TICK * lands(x) : x + trip()) + 8.0 ? begun - trip() : x;
   }

   // ---- Meinen Takt verschieben

   /** So viele Millisekunden kommt er noch später. */
   private static double owed;
   private static long moved = -1000L, idle;

   /** Gerade ist Pause, da darf er sich verschieben. */
   static void rests() {
      idle = Inv.now();
   }

   /** Ab jetzt kommt jeder Tick um so viele Millisekunden später. Das geht langsam, damit man es nicht sieht. */
   static void later(double ms) {
      owed = ms;
      moved = tick;
   }

   /** Ist er gerade dabei, oder ist das letzte Mal noch nicht lange her? */
   static boolean shifting() {
      return owed > 0.0 || Inv.now() - moved < 200L;
   }

   /** In diesem Bild vergeht so viel Spielzeit weniger. */
   public static float hold(float ticks) {
      if (owed <= 0.0 || ticks <= 0.0F || Inv.now() - idle > 2L) {
         owed = 0.0;
         return 0.0F;
      }

      double take = Math.min(ticks * 0.04, owed / TICK);
      owed -= take * TICK;
      mine += take * TICK;
      return (float)take;
   }

   // ---- Hin und zurück

   /** So gut passt eine Messung, wenn der Wert so viele Millisekunden im erlaubten Bereich liegt (unter 0: außerhalb), als Logarithmus. Ein paar Millisekunden schwankt immer alles. */
   private static final double[] FITS = new double[121];

   static {
      for (int i = 0; i < FITS.length; i++) {
         FITS[i] = Math.log(0.02 + 0.98 / (1.0 + Math.exp((60 - i) / 3.0)));
      }
   }

   /** Messungen, von denen jede den wahren Wert auf 50 ms eingrenzt. Es gilt, was zu allen zusammen am besten passt. Neue zählen mehr. */
   static final class Votes {
      private final double[] from = new double[12], hints = new double[10];
      private int n, m;
      private int of = -1, ofHints = -1, wide;
      private double by = Double.NaN, value = Double.NaN;

      /** Der wahre Wert liegt zwischen hier und 50 ms weiter. */
      void add(double at) {
         this.from[this.n++ % this.from.length] = at;
      }

      /** Dasselbe, aber das kommt oft vor und ist nicht so genau. */
      void hint(double at) {
         this.hints[this.m++ % this.hints.length] = at;
      }

      void clear() {
         this.n = this.m = 0;
         this.of = this.ofHints = -1;
      }

      boolean any() {
         return this.n + this.m > 0;
      }

      /** Was am besten passt. want: So wäre es nach einer anderen Schätzung, NaN: keine Ahnung. */
      double value(double want) {
         if (!this.any()) {
            return Double.NaN;
         }

         if (this.of != this.n || this.ofHints != this.m || Double.compare(this.by, want) != 0) {
            this.of = this.n;
            this.ofHints = this.m;
            this.by = want;
            this.value = this.vote(want);
         }

         return this.value;
      }

      /** In so vielen Millisekunden nebeneinander passt es fast gleich gut: So genau ist der Wert. */
      double wide() {
         this.value(this.by);
         return this.wide;
      }

      private double vote(double want) {
         double from = (this.n > 0 ? this.from[(this.n - 1) % this.from.length] : this.hints[(this.m - 1) % this.hints.length]) - 48.5, top = -Double.MAX_VALUE, best = top, sum = 0.0;
         double[] fits = new double[147];
         int count = 0;

         for (int i = 0; i < fits.length; i++) {
            fits[i] = weigh(this.from, this.n, from + i, 1.0) + weigh(this.hints, this.m, from + i, 0.2);
            top = Math.max(top, fits[i]);
         }

         this.wide = 0;

         for (int i = 0; i < fits.length; i++) {
            double h = from + i, f = Double.isNaN(want) ? fits[i] : fits[i] - Math.min(1.0, Math.abs(h - want) / 40.0) * 0.5;
            if (fits[i] > top - 0.7) {
               this.wide++;
            }

            if (f > best + 0.04) {
               best = f;
               sum = h;
               count = 1;
            } else if (f > best - 0.04) {
               best = Math.max(best, f);
               sum += h;
               count++;
            }
         }

         return sum / count;
      }

      private static double weigh(double[] from, int n, double h, double w) {
         double fits = 0.0;

         for (int i = Math.min(n, from.length); i > 0; i--) {
            // i - 1 Messungen sind neuer
            double f = from[(n - i) % from.length], room = Math.min(h - f, f + TICK - h);
            fits += FITS[(int)Math.max(0.0, Math.min(120.0, room + 60.0))] * w * AGE[i - 1];
         }

         return fits;
      }

      private static final double[] AGE = new double[12];

      static {
         for (int i = 0; i < AGE.length; i++) {
            AGE[i] = Math.pow(0.87, i);
         }
      }
   }

   /** Bestätigungen kommen erst am Ende vom Tick, das grenzt die Laufzeit nur ein. */
   private static final Votes trips = new Votes();
   /** Auf einen Treffer antworten die meisten Server sofort, das misst sie direkt. */
   private static final double[] straight = new double[9];
   private static int n;
   private static double trip = Double.NaN;

   /** Die Antwort auf das, was ich in diesem Tick abgeschickt habe, kam aus seinem Tick at. time: dann kam sie an, NaN: Sie sagt nur, in welchem Tick er es bearbeitet hat. */
   static void answered(long in, long at, double time) {
      long age = Inv.now() - in;
      if (at == Long.MIN_VALUE || age < 0L || age > 40L) {
         return;
      }

      double x = time - sent(in);
      if (!queued() && !Double.isNaN(x)) {
         if (x > 0.0 && x < 1500.0) {
            straight[n++ % straight.length] = x;
         }
      } else {
         double y = TICK * at - (sent(in) - his);
         if (y > -5.0 && y < 1500.0) {
            trips.add(y - TICK);
         }
      }

      trip = Double.NaN;
   }

   /** So viele Millisekunden vergehen hin und zurück. */
   private static double trip() {
      if (n > 0) {
         if (Double.isNaN(trip)) {
            double[] s = java.util.Arrays.copyOf(straight, Math.min(n, straight.length));
            java.util.Arrays.sort(s);
            // Zu spät kommt immer mal etwas, zu früh nie
            trip = s[(s.length - 1) / 3];
         }

         return trip;
      }

      int real = Spots.latency(mc.player);
      return trips.any() ? trips.value(real > 0 ? real + 4.0 : Double.NaN) : real + 4.0;
   }

   /** Läuft beides gleichmäßig genug, dass man damit rechnen kann? */
   static boolean good() {
      return !OFF && steady >= 10 && (n > 0 || trips.any()) && server == mc.getConnection() && server != null && begun - heardAt < 3000.0 && Math.abs(Pace.slow() - 1.0) < 0.05;
   }

   /** So lange rechnet der Server an einem Tick, bevor er verschickt, was darin passiert ist. Was in der Zeit ankommt, bearbeitet er erst danach. */
   private static final double BUSY = 3.0;

   /** In welchem Tick bearbeitet der Server, was ich zu dieser Zeit abschicke? */
   static long lands(double sent) {
      return (long)Math.ceil((sent - his + trip() + (queued() ? 0.0 : BUSY)) / TICK);
   }

   /** Der letzte Tick vom Server, aus dem jetzt schon eine Meldung da sein könnte. */
   static long last() {
      return (long)Math.floor((begun - his + 1.0) / TICK);
   }

   /** Was ich bis dahin abgeschickt habe, hat der Server in diesem Tick noch mitbekommen. */
   static double until(long tick) {
      return his + TICK * tick - trip() - (queued() ? 0.0 : BUSY);
   }

   /** So viele Ticks länger als nötig bin ich mit dem unterwegs, was ich jetzt abschicke. Wie Spots.ping(). */
   static int way() {
      return (int)Math.max(0L, lands(mine) - (long)Math.floor((mine - work - his + 1.0) / TICK) - 1L);
   }

   // ---- Und die Schritte von einem Gegner, gezählt wie die Ticks vom Server, in denen man sie sieht

   /** So viele Schritte von ihm hat der Server schon, wenn ankommt, was ich zu dieser Zeit abschicke. lead: wann seine ankommen, verglichen mit dem, was ich schicke. */
   static long steps(double sent, double lead) {
      return (long)Math.floor((sent + lead) / TICK) + 1L;
   }

   /** So viele Schritte hatte der Server wirklich schon. Dann fängt hier der Bereich an, in dem lead liegt. */
   static double lead(long steps, double sent) {
      return TICK * (steps - 1L) - sent;
   }

   /** Dann geht zu ihm raus, was mein Treffer auslöst, gezählt wie die Zeiten, zu denen ich etwas abschicke. */
   static double leaves(double sent) {
      return queued() ? his + TICK * lands(sent) - trip() : sent;
   }

   /** Ab diesem Schritt sieht man es ihm an. sum: wie lead, nur dass es erst noch zu ihm und mit seinem Schritt wieder zurück muss. */
   static long shown(double leaves, double sum) {
      return (long)Math.ceil((leaves + sum) / TICK) + 1L;
   }

   /** Ab diesem Schritt hat man es wirklich gesehen. Dann fängt hier der Bereich an, in dem sum liegt. */
   static double sum(long shown, double leaves) {
      return TICK * (shown - 2L) - leaves;
   }

   /** Für den Test: alles auf einen Blick. */
   public static String text() {
      StringBuilder b = new StringBuilder(String.format(java.util.Locale.ROOT, "gut %b wartet %b weg %d Abstand %.1f Laufzeit %.1f Arbeit %.1f Rand %.1f Tick %+.1f gemessen", good(), queued(), way(),
         rest(mine - his), trip(), work, rest(mine - his + trip()), begun + work - mine));

      for (int i = Math.max(0, n - straight.length); i < n; i++) {
         b.append(String.format(java.util.Locale.ROOT, " %.0f", straight[i % straight.length]));
      }

      return b.toString();
   }

   static double rest(double t) {
      return (t % TICK + TICK) % TICK;
   }
}
