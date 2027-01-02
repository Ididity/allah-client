package methodclient.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Die Regeln von Flappy Falke: Schwerkraft, Säulen und Punkte, in den Maßen vom Spielfeld.
 * Hier kommt nichts von Minecraft vor, darum lässt sich das Spiel auch ohne prüfen.
 */
public final class Flight {
   public static final float W = 520.0F;
   public static final float H = 300.0F;
   /** Ab hier ist Sand. */
   public static final float FLOOR = 274.0F;
   public static final float START_X = 128.0F;
   static final double START_Y = 128.0;
   /** So groß ist der Falke, wenn es um Treffer geht. Etwas kleiner, als er aussieht. */
   public static final float R = 7.2F;
   public static final float WIDE = 46.0F;
   /** So weit steht die Platte an der Lücke über, und so dick ist sie. */
   public static final float LIP = 4.0F;
   public static final float CAP = 11.0F;
   public static final float APART = 152.0F;
   static final double STEP = 1.0 / 240.0;
   static final double GRAVITY = 830.0;
   static final double FLAP = 238.0;
   static final double SINK = 340.0;

   public enum Phase {
      WAITS, FLIES, FALLS, OVER
   }

   /** Eine Säule von oben, eine von unten, dazwischen die Lücke. */
   public static final class Column {
      public final int n;
      public final float mid;
      public final float gap;
      double x;
      private boolean passed;

      Column(int n, double x, float mid, float gap) {
         this.n = n;
         this.x = x;
         this.mid = mid;
         this.gap = gap;
      }

      public float top() {
         return this.mid - this.gap / 2.0F;
      }

      public float low() {
         return this.mid + this.gap / 2.0F;
      }
   }

   private final Random random;
   public final List<Column> columns = new ArrayList<>();
   public Phase phase = Phase.WAITS;
   public int score;
   private int made;
   private double x = START_X;
   private double y = START_Y;
   private double vy;
   private double way;
   private double clock;
   /** Zeit, die für einen ganzen Schritt noch nicht reicht. */
   private double rest;

   public Flight(Random random) {
      this.random = random;
   }

   public void reset() {
      this.columns.clear();
      this.phase = Phase.WAITS;
      this.score = this.made = 0;
      this.x = START_X;
      this.y = START_Y;
      this.vy = this.clock = this.rest = 0.0;
   }

   /** Ein Flügelschlag. Der erste startet die Runde. false: Gerade geht keiner. */
   public boolean flap() {
      if (this.phase != Phase.WAITS && this.phase != Phase.FLIES) {
         return false;
      }

      this.phase = Phase.FLIES;
      this.vy = -FLAP;
      return true;
   }

   /** Rechnet in kleinen gleichen Schritten. So spielt es sich mit 30 Bildern genauso wie mit 240. */
   public void advance(double seconds) {
      this.rest += seconds;
      while (this.rest >= STEP) {
         this.rest -= STEP;
         this.step();
      }
   }

   private void step() {
      this.clock += STEP;
      switch (this.phase) {
         case WAITS -> {
            this.way += this.speed() * STEP;
            this.y = START_Y + Math.sin(this.clock * 3.2) * 5.0;
         }
         case FLIES -> {
            double go = this.speed() * STEP;
            this.way += go;
            this.fall();
            this.y = Math.max(this.y, R);
            for (Column c : this.columns) {
               c.x -= go;
               if (!c.passed && c.x + WIDE / 2.0F < this.x) {
                  c.passed = true;
                  this.score++;
               }
            }

            this.columns.removeIf(c -> c.x < -WIDE - 20.0F);
            this.build();
            if (this.columns.stream().anyMatch(this::hits)) {
               this.phase = Phase.FALLS;
               this.vy = Math.min(this.vy, -110.0);
            }

            this.land();
         }
         case FALLS -> {
            // Prallt ab und fällt vor der Säule herunter
            this.x = Math.max(START_X - 12.0, this.x - 90.0 * STEP);
            this.fall();
            this.land();
         }
         default -> {
         }
      }
   }

   private void fall() {
      this.vy = Math.min(SINK, this.vy + GRAVITY * STEP);
      this.y += this.vy * STEP;
   }

   private void land() {
      if (this.y + R >= FLOOR) {
         this.y = FLOOR - R;
         this.vy = 0.0;
         this.phase = Phase.OVER;
      }
   }

   private void build() {
      Column last = this.columns.isEmpty() ? null : this.columns.get(this.columns.size() - 1);
      while (last == null || last.x < W) {
         last = this.next(last);
         this.columns.add(last);
      }
   }

   /** Die nächste Säule nach dieser. Nie weiter weg, als man in der Zeit dazwischen fliegen kann. */
   Column next(Column last) {
      int n = this.made++;
      float gap = gap(n);
      float from = last == null ? (float)START_Y : last.mid;
      float reach = last == null ? 30.0F : Math.min(95.0F, 60.0F + n);
      float a = Math.max(gap / 2.0F + 26.0F, from - reach);
      float b = Math.min(FLOOR - gap / 2.0F - 22.0F, from + reach);
      return new Column(n, last == null ? START_X + 332.0F : last.x + APART, a + (b - a) * this.random.nextFloat(), gap);
   }

   static float gap(int n) {
      return 98.0F - Math.min(24.0F, n * 0.5F);
   }

   public double speed() {
      return this.phase == Phase.WAITS || this.phase == Phase.FLIES ? 104.0 + Math.min(46.0, this.score * 0.9) : 0.0;
   }

   private boolean hits(Column c) {
      float top = c.top();
      float low = c.low();
      return this.box(c.x, -400.0, WIDE, top + 400.0)
         || this.box(c.x - LIP, top - CAP, WIDE + LIP * 2.0F, CAP)
         || this.box(c.x, low, WIDE, 400.0)
         || this.box(c.x - LIP, low, WIDE + LIP * 2.0F, CAP);
   }

   private boolean box(double bx, double by, double bw, double bh) {
      double dx = this.x - Math.max(bx, Math.min(bx + bw, this.x));
      double dy = this.y - Math.max(by, Math.min(by + bh, this.y));
      return dx * dx + dy * dy < R * R;
   }

   // ---- Zum Malen: dahin, wo es zwischen zwei Schritten gerade wäre

   public float x() {
      return (float)this.x;
   }

   public float y() {
      return (float)(this.phase == Phase.WAITS ? this.y : Math.min(FLOOR - R, this.y + this.vy * this.rest));
   }

   public float vy() {
      return (float)this.vy;
   }

   public float x(Column c) {
      return (float)(c.x - this.speed() * this.rest);
   }

   /** So weit ist er schon geflogen. */
   public double way() {
      return this.way + this.speed() * this.rest;
   }
}
