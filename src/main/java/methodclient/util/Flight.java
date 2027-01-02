package methodclient.util;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ein Körper, der Tick für Tick genauso läuft, springt, fällt und anstößt wie im Spiel.
 * Kann auch einen Menschen nachrechnen: Den bewegt sein eigenes Spiel, Schläge und Explosionen kommen bei ihm erst mit Verzögerung an.
 */
public final class Flight {
   public static final double REST = -0.08 * 0.98F;
   private static final int MOST = 6;

   /** Die Welt, an der er anstößt. */
   Grid grid = Grid.MAIN;
   public double x, y, z;
   /** Schwung, mit dem der nächste Tick anfängt. */
   public double vx, vy, vz;
   public boolean ground;
   /** Laufen: so viel Schub kommt am Boden pro Tick dazu, in der Luft ein Fünftel davon. */
   public double ix, iz;
   /** Hält Springen gedrückt: springt nach jeder Landung wieder. */
   public boolean hops;
   public int rest;
   /** Schub nach vorn beim Absprung, nur im Sprint. */
   public double jx, jz;
   public double jump = 0.42F;

   public boolean frozen;
   /** Schwimmt, klettert, gleitet: da gelten andere Regeln. */
   public boolean odd;
   public boolean mob;
   public double half = 0.3;
   public double tall = 1.8;
   public double eye = 1.62;
   public double up = 0.6;
   public double gravity = 0.08;
   /** Fällt mit dem Effekt nur ganz langsam. */
   public boolean floats;

   /** Ein Mensch: Der Server merkt sich einen eigenen Schwung (s), sein Spiel bekommt Wirkungen erst nach so vielen Ticks mit. */
   public boolean human;
   public int delay;
   /** Kommt seine Bewegung beim Server vor meinen Paketen vom selben Tick an? */
   public boolean first;
   public double sx, sy = REST, sz;

   /** Der gemerkte Schwung vom Menschen, so wie ihn der Server in diesem Tick verschickt. */
   public double qx, qy = REST, qz;

   /** Wie stark Stelle und Schwung davon abhängen, wohin er lenkt (i) und wie schnell er am Anfang war (v, h nach oben). */
   public double pi, vi, pv, vv = 1.0, ph, vh = 1.0;
   /** Ist er seit dem Anfang abgesprungen? */
   public boolean leapt;
   /** Ist er im letzten Tick seitlich angestoßen? */
   public boolean stuck;
   /** Rennt er gerade? Nur für meine eigene Bahn. */
   public boolean run;
   /** In diese Richtung zum Blick laufe ich mit den Tasten (Bogenmaß), und seit so vielen Ticks. 0: ich stehe. */
   public double keys;
   public int steady;

   private int n;
   private final int[] due = new int[MOST];
   private final boolean[] set = new boolean[MOST];
   private final double[] ex = new double[MOST];
   private final double[] ey = new double[MOST];
   private final double[] ez = new double[MOST];
   /** So viele Ticks ist jede Wirkung schon unterwegs, und um so viele kommt sie schon später als gedacht. */
   private final int[] age = new int[MOST];
   private final int[] late = new int[MOST];
   /** So viele Ticks hat die letzte Wirkung gebraucht, die seit dem Anfang bei ihm ankam. Unter 0: keine. */
   int took = -1;
   /** Dann habe ich abgeschickt, was ihn als Nächstes trifft, und so viele Schritte von ihm hatte der Server da schon. */
   double sent = Double.NaN;
   long after;
   /** Dasselbe für die letzte Wirkung, die bei ihm ankam, und wie viele Schritte es im anderen Fall waren (siehe two). In when steht, bei welchem Schritt. */
   double left = Double.NaN;
   long had, alt, when;
   private final double[] out = new double[MOST];
   private final long[] hads = new long[MOST];
   private final long[] alts = new long[MOST];
   /** Dasselbe noch einmal für den Fall, dass seine Pakete in der anderen Reihenfolge ankommen (nur bei Schlägen). */
   private final boolean[] two = new boolean[MOST];
   private final double[] ax = new double[MOST];
   private final double[] ay = new double[MOST];
   private final double[] az = new double[MOST];
   /** Den anderen Fall nehmen. */
   boolean swap;
   /** Ist gerade etwas angekommen, bei dem die Reihenfolge einen Unterschied macht? */
   boolean told;

   public Flight copy() {
      Flight f = new Flight().from(this);
      f.grid = this.grid;
      return f;
   }

   public Flight from(Flight o) {
      this.x = o.x;
      this.y = o.y;
      this.z = o.z;
      this.vx = o.vx;
      this.vy = o.vy;
      this.vz = o.vz;
      this.ground = o.ground;
      this.ix = o.ix;
      this.iz = o.iz;
      this.hops = o.hops;
      this.rest = o.rest;
      this.jx = o.jx;
      this.jz = o.jz;
      this.jump = o.jump;
      this.frozen = o.frozen;
      this.odd = o.odd;
      this.mob = o.mob;
      this.half = o.half;
      this.tall = o.tall;
      this.eye = o.eye;
      this.up = o.up;
      this.gravity = o.gravity;
      this.floats = o.floats;
      this.human = o.human;
      this.delay = o.delay;
      this.first = o.first;
      this.sx = o.sx;
      this.sy = o.sy;
      this.sz = o.sz;
      this.qx = o.qx;
      this.qy = o.qy;
      this.qz = o.qz;
      this.pi = o.pi;
      this.vi = o.vi;
      this.pv = o.pv;
      this.vv = o.vv;
      this.ph = o.ph;
      this.vh = o.vh;
      this.leapt = o.leapt;
      this.stuck = o.stuck;
      this.run = o.run;
      this.keys = o.keys;
      this.steady = o.steady;
      this.n = o.n;

      for (int i = 0; i < o.n; i++) {
         this.due[i] = o.due[i];
         this.set[i] = o.set[i];
         this.ex[i] = o.ex[i];
         this.ey[i] = o.ey[i];
         this.ez[i] = o.ez[i];
         this.age[i] = o.age[i];
         this.late[i] = o.late[i];
         this.two[i] = o.two[i];
         this.ax[i] = o.ax[i];
         this.ay[i] = o.ay[i];
         this.az[i] = o.az[i];
         this.out[i] = o.out[i];
         this.hads[i] = o.hads[i];
         this.alts[i] = o.alts[i];
      }

      this.sent = Double.NaN;
      this.swap = this.told = false;
      return this;
   }

   public Flight at(double x, double y, double z) {
      this.x = x;
      this.y = y;
      this.z = z;
      return this;
   }

   public Vec3 pos() {
      return new Vec3(this.x, this.y, this.z);
   }

   public Vec3 vel() {
      return new Vec3(this.vx, this.vy, this.vz);
   }

   public AABB box() {
      return new AABB(this.x - this.half, this.y, this.z - this.half, this.x + this.half, this.y + this.tall, this.z + this.half);
   }

   /** Ist noch etwas unterwegs, das ihn erst später trifft? */
   public boolean pending() {
      return this.n > 0;
   }

   public void forget() {
      this.n = 0;
   }

   /** Ab hier neu messen, wie stark Lenken und Anfangstempo wirken. */
   public void mark() {
      this.pi = this.vi = this.pv = this.ph = 0.0;
      this.vv = this.vh = 1.0;
      this.leapt = false;
      this.took = -1;
   }

   /** Ein Stoß: was danach nicht passt, lag an ihm und nicht am Tempo davor. */
   private void restart() {
      this.pv = this.ph = 0.0;
      this.vv = this.vh = 1.0;
   }

   /** Was als Nächstes bei ihm ankommt, braucht so viele Ticks länger. Überholen kann es nichts, was danach kommt. */
   public void shift(int by) {
      if (this.n == 0) {
         this.delay = Math.max(this.first ? 0 : 1, this.delay + by);
         return;
      }

      this.due[0] = Math.max(0, this.due[0] + by);
      this.late[0] += by;

      for (int i = 1; i < this.n; i++) {
         this.due[i] = Math.max(this.due[i], this.due[0]);
      }
   }

   /** Was schon länger als so viele Ticks überfällig ist, hat ihn nicht bewegt. */
   boolean stale(int most) {
      boolean gone = false;

      while (this.n > 0 && this.late[0] > most) {
         gone = true;
         this.cut();
      }

      return gone;
   }

   /** Die älteste Wirkung vergessen. */
   private void cut() {
      for (int i = 1; i < this.n; i++) {
         this.due[i - 1] = this.due[i];
         this.set[i - 1] = this.set[i];
         this.ex[i - 1] = this.ex[i];
         this.ey[i - 1] = this.ey[i];
         this.ez[i - 1] = this.ez[i];
         this.age[i - 1] = this.age[i];
         this.late[i - 1] = this.late[i];
         this.two[i - 1] = this.two[i];
         this.ax[i - 1] = this.ax[i];
         this.ay[i - 1] = this.ay[i];
         this.az[i - 1] = this.az[i];
         this.out[i - 1] = this.out[i];
         this.hads[i - 1] = this.hads[i];
         this.alts[i - 1] = this.alts[i];
      }

      this.n--;
   }

   /** Alle Schritte waren um so viele falsch gezählt. */
   void renumber(long by) {
      for (int i = 0; i < this.n; i++) {
         this.hads[i] += by;
         this.alts[i] += by;
      }
   }

   /** Ist ein Schlag unterwegs, der ihn je nach Reihenfolge hebt oder nicht? */
   boolean split() {
      for (int i = 0; i < this.n; i++) {
         if (this.two[i] && Math.abs(this.ay[i] - this.ey[i]) > 0.1) {
            return true;
         }
      }

      return false;
   }

   /** Ist ein Schlag unterwegs, für den es zwei Rechnungen gibt? */
   boolean twice() {
      for (int i = 0; i < this.n; i++) {
         if (this.two[i]) {
            return true;
         }
      }

      return false;
   }

   /** Die letzte Wirkung war etwas anders als gerechnet. */
   public void fix(double x, double y, double z) {
      if (this.n > 0) {
         this.ex[this.n - 1] += x;
         this.ey[this.n - 1] += y;
         this.ez[this.n - 1] += z;
      }
   }

   /** Jemand anders hat ihn angestoßen, sein Spiel bekommt es erst noch mit. */
   public void nudge(double x, double y, double z) {
      this.send(false, x, y, z);
      this.due[this.n - 1] = Math.max(0, this.delay - 1);
   }

   private void send(boolean set, double x, double y, double z) {
      if (this.n == MOST) {
         this.cut();
      }

      // Kommt das davor später an, kann das hier nicht schneller sein
      this.due[this.n] = this.n > 0 ? Math.max(this.delay, this.due[this.n - 1]) : this.delay;
      this.age[this.n] = 0;
      this.late[this.n] = 0;
      this.set[this.n] = set;
      this.ex[this.n] = x;
      this.ey[this.n] = y;
      this.ez[this.n] = z;
      this.two[this.n] = false;
      this.out[this.n] = this.sent;
      this.hads[this.n] = this.after;
      this.alts[this.n] = this.after;
      this.n++;
   }

   /** Der letzte Schlag, so wie er wirkt, wenn seine Pakete in der anderen Reihenfolge ankommen. */
   void also(Flight o) {
      if (this.n > 0 && o.n > 0 && this.set[this.n - 1] && o.set[o.n - 1]) {
         int i = this.n - 1, j = o.n - 1;
         this.two[i] = true;
         this.ax[i] = o.ex[j];
         this.ay[i] = o.ey[j];
         this.az[i] = o.ez[j];
         this.alts[i] = o.hads[j];
      }
   }

   private void arrive() {
      this.arrive(true);
   }

   /** real: Was jetzt ankommt, wirkt auch. Sonst steckt es schon im echten Tempo. */
   private void arrive(boolean real) {
      int keep = 0;

      for (int i = 0; i < this.n; i++) {
         if (this.due[i] > 0) {
            this.due[keep] = this.due[i] - 1;
            this.set[keep] = this.set[i];
            this.ex[keep] = this.ex[i];
            this.ey[keep] = this.ey[i];
            this.ez[keep] = this.ez[i];
            this.age[keep] = this.age[i] + 1;
            this.late[keep] = this.late[i];
            this.two[keep] = this.two[i];
            this.ax[keep] = this.ax[i];
            this.ay[keep] = this.ay[i];
            this.az[keep] = this.az[i];
            this.out[keep] = this.out[i];
            this.hads[keep] = this.hads[i];
            this.alts[keep] = this.alts[i];
            keep++;
         } else if (!real) {
            continue;
         } else if (this.set[i]) {
            this.took = this.first ? this.age[i] + 1 : this.age[i];
            this.left = this.out[i];
            this.had = this.hads[i];
            this.alt = this.alts[i];
            boolean b = this.swap && this.two[i];
            this.told |= this.two[i];
            this.vx = b ? this.ax[i] : this.ex[i];
            this.vy = b ? this.ay[i] : this.ey[i];
            this.vz = b ? this.az[i] : this.ez[i];
            this.vi = 0.0;
            this.restart();
         } else {
            this.took = this.first ? this.age[i] + 1 : this.age[i];
            this.left = this.out[i];
            this.had = this.hads[i];
            this.alt = this.alts[i];
            this.vx += this.ex[i];
            this.vy += this.ey[i];
            this.vz += this.ez[i];
            this.restart();
         }
      }

      this.n = keep;
   }

   /**
    * Ein Schlag trifft ihn, bevor der nächste Tick läuft.
    * dx, dz: von ihm zu mir. extra: Zusatz vom Sprint oder Verzauberung, in Blickrichtung yaw.
    */
   public void hit(double dx, double dz, double extra, float yaw, double resist, boolean base) {
      if (this.frozen) {
         return;
      }

      if (this.first) {
         this.recall();
      }

      double free = 1.0 - resist;
      double a = this.human ? this.sx : this.vx;
      double b = this.human ? this.sy : this.vy;
      double c = this.human ? this.sz : this.vz;
      if (free > 0.0) {
         if (base) {
            double l = Math.sqrt(dx * dx + dz * dz);
            if (l > 1.0E-5) {
               double p = 0.4F * free;
               a = a / 2.0 - dx / l * p;
               b = this.ground ? Math.min(0.4, b / 2.0 + p) : b;
               c = c / 2.0 - dz / l * p;
            }
         }

         if (extra > 0.0) {
            double p = extra * free;
            float r = yaw * (float)(Math.PI / 180.0);
            a = a / 2.0 - Mth.sin(r) * p;
            b = this.ground ? Math.min(0.4, b / 2.0 + p) : b;
            c = c / 2.0 + Mth.cos(r) * p;
         }
      }

      if (this.human) {
         // Der Server schickt ihm den Schwung und merkt sich selbst wieder den alten
         this.send(true, a, b, c);
         if (this.first) {
            this.remember();
         }
      } else {
         this.vi /= (base ? 2.0 : 1.0) * (extra > 0.0 ? 2.0 : 1.0);
         this.restart();
         this.vx = a;
         this.vy = b;
         this.vz = c;
      }
   }

   /** Schub einer Explosion. full: Der Schaden zählte ganz, dann ersetzt der Server bei Menschen den ganzen Schwung. */
   public void push(double kx, double ky, double kz, boolean full) {
      if (this.frozen) {
         return;
      }

      if (this.human) {
         if (this.first) {
            this.recall();
         }

         this.sx += kx;
         this.sy += ky;
         this.sz += kz;
         if (full) {
            this.send(true, this.sx, this.sy, this.sz);
         } else {
            this.send(false, kx, ky, kz);
         }

         if (this.first) {
            this.keep();
         }
      } else {
         this.vx += kx;
         this.vy += ky;
         this.vz += kz;
         this.restart();
      }
   }

   /** Schub vom Crystal an dieser Stelle. seen: Anteil der Explosion, der bei ihm ankommt. */
   public void blast(double cx, double cy, double cz, double seen, double free, boolean full) {
      double dx = this.x - cx, dy = this.y - cy, dz = this.z - cz;
      double far = Math.sqrt(dx * dx + dy * dy + dz * dz) / 12.0;
      if (far > 1.0) {
         return;
      }

      double ey = dy + this.eye;
      double l = Math.sqrt(dx * dx + ey * ey + dz * dz);
      double k = l < 1.0E-5 ? 0.0 : (1.0 - far) * seen * free / l;
      this.push(dx * k, ey * k, dz * k, full);
   }

   /** Er springt jetzt ab, wenn er steht. */
   public void leap() {
      if (this.ground) {
         this.vy = Math.max(this.jump, this.vy);
         this.vx += this.jx;
         this.vz += this.jz;
         this.rest = 10;
         this.leapt = true;
      }
   }

   /** Ein Tick. */
   public void step() {
      this.walk();
      this.tick();
   }

   /** Nur sein eigener Schritt. Beim Menschen kommt davon pro Tick vom Server meistens einer an, manchmal aber auch keiner oder zwei. */
   void walk() {
      if (this.frozen) {
         return;
      }

      if (this.n > 0) {
         this.arrive();
      }

      if (this.odd) {
         // Schwimmt, klettert oder gleitet: einfach geradeaus weiter
         this.move();
         this.pv += this.vv;
         this.ph += this.vh;
         return;
      }

      if (this.mob) {
         if (Math.abs(this.vx) < 0.003) {
            this.vx = 0.0;
         }

         if (Math.abs(this.vz) < 0.003) {
            this.vz = 0.0;
         }
      } else if (this.vx * this.vx + this.vz * this.vz < 9.0E-6) {
         this.vx = 0.0;
         this.vz = 0.0;
      }

      if (Math.abs(this.vy) < 0.003) {
         this.vy = 0.0;
      }

      if (this.rest > 0) {
         this.rest--;
      }

      int in = this.grid.touch(this.x - this.half, this.y, this.z - this.half, this.x + this.half, this.y + this.tall, this.z + this.half);
      boolean wet = (in & Grid.WATER) != 0, web = (in & Grid.WEB) != 0;
      if (this.hops && wet && (!this.ground || (this.grid.touch(this.x - this.half, this.y + 0.4, this.z - this.half, this.x + this.half, this.y + 0.41, this.z + this.half) & Grid.WATER) != 0)) {
         this.vy += 0.04;
      } else if (this.hops && this.ground && this.rest == 0) {
         this.leap();
      }

      boolean was = this.ground;
      double y0 = this.y;
      float slip = was ? this.grid.slip(this.x, this.y - 0.500001, this.z) : 1.0F;
      double drag = wet ? 0.8 : slip * 0.91F;
      double run = !was || wet ? 0.2 : slip > 0.6F ? 0.21600002F / (slip * slip * slip) : 1.0;
      this.vx += this.ix * run;
      this.vz += this.iz * run;
      this.vi += run;
      this.pi += this.vi;
      this.pv += this.vv;
      this.ph += this.vh;
      this.vi *= drag;
      this.vv *= drag;
      this.vh *= wet ? 0.8 : 0.98F;
      if (web) {
         // Im Netz kommt er in diesem Tick nur ein kleines Stück weit und verliert allen Schwung
         this.vx *= 0.25;
         this.vy *= 0.05F;
         this.vz *= 0.25;
      }

      this.move();
      if (web) {
         this.vx = this.vy = this.vz = 0.0;
         this.vi = this.vv = this.vh = 0.0;
      }

      this.vx *= drag;
      this.vz *= drag;
      this.vy = wet ? this.vy * 0.8F - this.gravity / 16.0 : (this.vy - this.pull(this.vy)) * 0.98F;
      if (this.human) {
         if (was && !this.ground && this.y > y0) {
            // Verlässt er den Boden nach oben, glaubt der Server, er sei gesprungen
            this.sy = Math.max(this.jump, this.sy);
            this.sx += this.jx;
            this.sz += this.jz;
         }
      }
   }

   /** Und was der Server bei einem Menschen in einem Tick selbst rechnet. */
   void tick() {
      if (this.human && !this.frozen && !this.odd) {
         this.keep();
      }
   }

   /** Nur für mich selbst: Meine Stelle ist gerade zum Server gegangen. Der merkt sich meinen Schwung für sich, und trifft mich eine Explosion voll, gilt nur noch der. sprint: Der Server glaubt, ich sprinte. */
   void sent(double x, double y, double z, boolean ground, boolean sprint, float yaw) {
      if (this.n > 0) {
         this.arrive(false);
      }

      boolean up = this.ground && !ground && y > this.y;
      this.at(x, y, z);
      this.ground = ground;
      if (up) {
         this.sy = Math.max(this.jump, this.sy);
         if (sprint) {
            float r = yaw * (float)(Math.PI / 180.0);
            this.sx -= Mth.sin(r) * 0.2F;
            this.sz += Mth.cos(r) * 0.2F;
         }
      }

      this.keep();
   }

   /** Nur für mich selbst: Der Server hat meinen Schwung gemeldet, so war er dort vor so vielen Ticks. */
   void heard(double x, double y, double z, int ago) {
      this.sx = x;
      this.sy = y;
      this.sz = z;

      for (int i = 0; i < ago; i++) {
         this.keep();
      }
   }

   /** Nur für mich selbst: Ist es genau der Schwung, der jetzt ankommen sollte? Dann stimmt schon alles. */
   boolean expected(Vec3 v) {
      for (int i = 0; i < this.n; i++) {
         if (this.set[i] && Math.abs(this.ex[i] - v.x) + Math.abs(this.ey[i] - v.y) + Math.abs(this.ez[i] - v.z) < 0.02) {
            return true;
         }
      }

      return false;
   }

   /** Übernimmt den Schwung, den der Server sich gemerkt hat, und alles, was noch unterwegs ist. */
   Flight mind(Flight o) {
      this.human = this.first = true;
      this.delay = o.delay;
      this.sx = o.sx;
      this.sy = o.sy;
      this.sz = o.sz;
      this.qx = o.qx;
      this.qy = o.qy;
      this.qz = o.qz;
      this.n = o.n;

      for (int i = 0; i < o.n; i++) {
         this.due[i] = o.due[i];
         this.set[i] = o.set[i];
         this.ex[i] = o.ex[i];
         this.ey[i] = o.ey[i];
         this.ez[i] = o.ez[i];
         this.age[i] = o.age[i];
         this.late[i] = o.late[i];
         this.two[i] = false;
      }

      return this;
   }

   /** So stark zieht es ihn in diesem Tick nach unten. */
   private double pull(double v) {
      return this.floats && v <= 0.0 ? Math.min(this.gravity, 0.01) : this.gravity;
   }

   /** So weit liegt der Schwung, den der Server gemeldet hat, neben der Rechnung. */
   double stray(Vec3 v) {
      return this.human ? Math.abs(v.x - this.qx) + Math.abs(v.y - this.qy) + Math.abs(v.z - this.qz) : Math.abs(v.x - this.vx) + Math.abs(v.y - this.vy) + Math.abs(v.z - this.vz);
   }

   private void keep() {
      this.qx = this.sx;
      this.qy = this.sy;
      this.qz = this.sz;
      this.remember();
   }

   /** Trifft ihn etwas nach seiner Bewegung, hat der Server diesen Tick mit dem gemerkten Schwung noch nicht gerechnet. */
   private void recall() {
      this.sx = this.qx;
      this.sy = this.qy;
      this.sz = this.qz;
   }

   /** Der Schwung, den sich der Server vom Menschen merkt, läuft dort für sich weiter und stößt auch an. */
   public void remember() {
      if (this.ground && this.sx == 0.0 && this.sz == 0.0 && this.sy <= 0.0) {
         this.sy = -this.pull(0.0) * 0.98F;
         return;
      }

      if (this.sx * this.sx + this.sz * this.sz < 9.0E-6) {
         this.sx = 0.0;
         this.sz = 0.0;
      }

      if (Math.abs(this.sy) < 0.003) {
         this.sy = 0.0;
      }

      double x0 = this.x - this.half, x1 = this.x + this.half, y0 = this.y, y1 = this.y + this.tall, z0 = this.z - this.half, z1 = this.z + this.half;
      double dy = this.grid.slide(1, x0, y0, z0, x1, y1, z1, this.sy);
      if (dy != this.sy) {
         this.sy = 0.0;
      }

      if (this.sx != 0.0 || this.sz != 0.0) {
         boolean zFirst = Math.abs(this.sx) < Math.abs(this.sz);
         double dz = zFirst ? this.grid.slide(2, x0, y0 + dy, z0, x1, y1 + dy, z1, this.sz) : 0.0;
         double dx = this.grid.slide(0, x0, y0 + dy, z0 + dz, x1, y1 + dy, z1 + dz, this.sx);
         if (!zFirst) {
            dz = this.grid.slide(2, x0 + dx, y0 + dy, z0, x1 + dx, y1 + dy, z1, this.sz);
         }

         if (dx != this.sx) {
            this.sx = 0.0;
         }

         if (dz != this.sz) {
            this.sz = 0.0;
         }
      }

      double drag = this.ground ? this.grid.slip(this.x, this.y - 0.500001, this.z) * 0.91F : 0.91F;
      this.sx *= drag;
      this.sz *= drag;
      this.sy = (this.sy - this.pull(this.sy)) * 0.98F;
   }

   private void move() {
      double x0 = this.x - this.half, x1 = this.x + this.half;
      double z0 = this.z - this.half, z1 = this.z + this.half;
      double y0 = this.y, y1 = this.y + this.tall;
      double my = this.grid.slide(1, x0, y0, z0, x1, y1, z1, this.vy);
      double mx = this.vx, mz = this.vz;
      boolean zFirst = Math.abs(mx) < Math.abs(mz);
      if (zFirst) {
         mz = this.grid.slide(2, x0, y0 + my, z0, x1, y1 + my, z1, mz);
         mx = this.grid.slide(0, x0, y0 + my, z0 + mz, x1, y1 + my, z1 + mz, mx);
      } else {
         mx = this.grid.slide(0, x0, y0 + my, z0, x1, y1 + my, z1, mx);
         mz = this.grid.slide(2, x0 + mx, y0 + my, z0, x1 + mx, y1 + my, z1, mz);
      }

      boolean below = my != this.vy && this.vy < 0.0;
      boolean hx = mx != this.vx, hz = mz != this.vz;
      if ((hx || hz) && this.up > 0.0 && (below || this.ground)) {
         // Kleine Stufen läuft er hoch
         double base = below ? my : 0.0;
         double rise = this.grid.slide(1, Math.min(x0, x0 + this.vx), y0 + base, Math.min(z0, z0 + this.vz), Math.max(x1, x1 + this.vx), y1 + base, Math.max(z1, z1 + this.vz), this.up);
         double sx = this.vx, sz = this.vz, b0 = y0 + base + rise, b1 = y1 + base + rise;
         if (zFirst) {
            sz = this.grid.slide(2, x0, b0, z0, x1, b1, z1, sz);
            sx = this.grid.slide(0, x0, b0, z0 + sz, x1, b1, z1 + sz, sx);
         } else {
            sx = this.grid.slide(0, x0, b0, z0, x1, b1, z1, sx);
            sz = this.grid.slide(2, x0 + sx, b0, z0, x1 + sx, b1, z1, sz);
         }

         if (sx * sx + sz * sz > mx * mx + mz * mz + 1.0E-9) {
            double down = this.grid.slide(1, x0 + sx, b0, z0 + sz, x1 + sx, b1, z1 + sz, -rise);
            if (rise + down > 1.0E-6) {
               mx = sx;
               mz = sz;
               my = base + rise + down;
               below = true;
               hx = mx != this.vx;
               hz = mz != this.vz;
            }
         }
      }

      this.x += mx;
      this.y += my;
      this.z += mz;
      if (Math.abs(this.vy) > 0.0) {
         this.ground = below;
      }

      this.stuck = hx || hz;
      if (hx) {
         this.vx = 0.0;
      }

      if (hz) {
         this.vz = 0.0;
      }

      if (my != this.vy) {
         this.vy = 0.0;
         this.vh = 0.0;
      }
   }

   public float seen(double cx, double cy, double cz) {
      return this.grid.exposure(cx, cy, cz, this.x - this.half, this.y, this.z - this.half, this.x + this.half, this.y + this.tall, this.z + this.half);
   }

   public double far(double cx, double cy, double cz) {
      double a = this.x - cx, b = this.y - cy, c = this.z - cz;
      return Math.sqrt(a * a + b * b + c * c);
   }
}
