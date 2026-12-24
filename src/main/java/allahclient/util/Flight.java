package allahclient.util;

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

   /** Ein Mensch: Der Server merkt sich einen eigenen Schwung (s), sein Spiel bekommt Wirkungen erst nach so vielen Ticks mit. */
   public boolean human;
   public int delay;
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

   private int n;
   private final int[] due = new int[MOST];
   private final boolean[] set = new boolean[MOST];
   private final double[] ex = new double[MOST];
   private final double[] ey = new double[MOST];
   private final double[] ez = new double[MOST];

   public Flight copy() {
      return new Flight().from(this);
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
      this.human = o.human;
      this.delay = o.delay;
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
      this.n = o.n;

      for (int i = 0; i < o.n; i++) {
         this.due[i] = o.due[i];
         this.set[i] = o.set[i];
         this.ex[i] = o.ex[i];
         this.ey[i] = o.ey[i];
         this.ez[i] = o.ez[i];
      }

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
   }

   /** Ein Stoß: was danach nicht passt, lag an ihm und nicht am Tempo davor. */
   private void restart() {
      this.pv = this.ph = 0.0;
      this.vv = this.vh = 1.0;
   }

   /** Alles, was noch unterwegs ist, kommt so viele Ticks später an. */
   public void shift(int by) {
      this.delay = Math.max(1, this.delay + by);

      for (int i = 0; i < this.n; i++) {
         this.due[i] = Math.max(0, this.due[i] + by);
      }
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
         System.arraycopy(this.due, 1, this.due, 0, MOST - 1);
         System.arraycopy(this.set, 1, this.set, 0, MOST - 1);
         System.arraycopy(this.ex, 1, this.ex, 0, MOST - 1);
         System.arraycopy(this.ey, 1, this.ey, 0, MOST - 1);
         System.arraycopy(this.ez, 1, this.ez, 0, MOST - 1);
         this.n--;
      }

      this.due[this.n] = this.delay;
      this.set[this.n] = set;
      this.ex[this.n] = x;
      this.ey[this.n] = y;
      this.ez[this.n] = z;
      this.n++;
   }

   private void arrive() {
      int keep = 0;

      for (int i = 0; i < this.n; i++) {
         if (this.due[i] > 0) {
            this.due[keep] = this.due[i] - 1;
            this.set[keep] = this.set[i];
            this.ex[keep] = this.ex[i];
            this.ey[keep] = this.ey[i];
            this.ez[keep] = this.ez[i];
            keep++;
         } else if (this.set[i]) {
            this.vx = this.ex[i];
            this.vy = this.ey[i];
            this.vz = this.ez[i];
            this.vi = 0.0;
            this.restart();
         } else {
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
         this.sx += kx;
         this.sy += ky;
         this.sz += kz;
         if (full) {
            this.send(true, this.sx, this.sy, this.sz);
         } else {
            this.send(false, kx, ky, kz);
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

      if (this.hops && this.ground && this.rest == 0) {
         this.leap();
      }

      boolean was = this.ground;
      double y0 = this.y;
      float slip = was ? Grid.slip(this.x, this.y - 0.500001, this.z) : 1.0F;
      double drag = slip * 0.91F;
      double run = !was ? 0.2 : slip > 0.6F ? 0.21600002F / (slip * slip * slip) : 1.0;
      this.vx += this.ix * run;
      this.vz += this.iz * run;
      this.vi += run;
      this.pi += this.vi;
      this.pv += this.vv;
      this.ph += this.vh;
      this.vi *= drag;
      this.vv *= drag;
      this.vh *= 0.98F;
      this.move();
      this.vx *= drag;
      this.vz *= drag;
      this.vy = (this.vy - this.gravity) * 0.98F;
      if (this.human) {
         if (was && !this.ground && this.y > y0) {
            // Verlässt er den Boden nach oben, glaubt der Server, er sei gesprungen
            this.sy = Math.max(this.jump, this.sy);
            this.sx += this.jx;
            this.sz += this.jz;
         }

         this.qx = this.sx;
         this.qy = this.sy;
         this.qz = this.sz;
         this.remember();
      }
   }

   /** Der Schwung, den sich der Server vom Menschen merkt, läuft dort für sich weiter und stößt auch an. */
   public void remember() {
      if (this.sx * this.sx + this.sz * this.sz < 9.0E-6) {
         this.sx = 0.0;
         this.sz = 0.0;
      }

      if (Math.abs(this.sy) < 0.003) {
         this.sy = 0.0;
      }

      double x0 = this.x - this.half, x1 = this.x + this.half, y0 = this.y, y1 = this.y + this.tall, z0 = this.z - this.half, z1 = this.z + this.half;
      double dy = Grid.slide(1, x0, y0, z0, x1, y1, z1, this.sy);
      if (dy != this.sy) {
         this.sy = 0.0;
      }

      if (this.sx != 0.0 || this.sz != 0.0) {
         boolean zFirst = Math.abs(this.sx) < Math.abs(this.sz);
         double dz = zFirst ? Grid.slide(2, x0, y0 + dy, z0, x1, y1 + dy, z1, this.sz) : 0.0;
         double dx = Grid.slide(0, x0, y0 + dy, z0 + dz, x1, y1 + dy, z1 + dz, this.sx);
         if (!zFirst) {
            dz = Grid.slide(2, x0 + dx, y0 + dy, z0, x1 + dx, y1 + dy, z1, this.sz);
         }

         if (dx != this.sx) {
            this.sx = 0.0;
         }

         if (dz != this.sz) {
            this.sz = 0.0;
         }
      }

      double drag = this.ground ? Grid.slip(this.x, this.y - 0.500001, this.z) * 0.91F : 0.91F;
      this.sx *= drag;
      this.sz *= drag;
      this.sy = (this.sy - this.gravity) * 0.98F;
   }

   private void move() {
      double x0 = this.x - this.half, x1 = this.x + this.half;
      double z0 = this.z - this.half, z1 = this.z + this.half;
      double y0 = this.y, y1 = this.y + this.tall;
      double my = Grid.slide(1, x0, y0, z0, x1, y1, z1, this.vy);
      double mx = this.vx, mz = this.vz;
      boolean zFirst = Math.abs(mx) < Math.abs(mz);
      if (zFirst) {
         mz = Grid.slide(2, x0, y0 + my, z0, x1, y1 + my, z1, mz);
         mx = Grid.slide(0, x0, y0 + my, z0 + mz, x1, y1 + my, z1 + mz, mx);
      } else {
         mx = Grid.slide(0, x0, y0 + my, z0, x1, y1 + my, z1, mx);
         mz = Grid.slide(2, x0 + mx, y0 + my, z0, x1 + mx, y1 + my, z1, mz);
      }

      boolean below = my != this.vy && this.vy < 0.0;
      boolean hx = mx != this.vx, hz = mz != this.vz;
      if ((hx || hz) && this.up > 0.0 && (below || this.ground)) {
         // Kleine Stufen läuft er hoch
         double base = below ? my : 0.0;
         double rise = Grid.slide(1, Math.min(x0, x0 + this.vx), y0 + base, Math.min(z0, z0 + this.vz), Math.max(x1, x1 + this.vx), y1 + base, Math.max(z1, z1 + this.vz), this.up);
         double sx = this.vx, sz = this.vz, b0 = y0 + base + rise, b1 = y1 + base + rise;
         if (zFirst) {
            sz = Grid.slide(2, x0, b0, z0, x1, b1, z1, sz);
            sx = Grid.slide(0, x0, b0, z0 + sz, x1, b1, z1 + sz, sx);
         } else {
            sx = Grid.slide(0, x0, b0, z0, x1, b1, z1, sx);
            sz = Grid.slide(2, x0 + sx, b0, z0, x1 + sx, b1, z1, sz);
         }

         if (sx * sx + sz * sz > mx * mx + mz * mz + 1.0E-9) {
            double down = Grid.slide(1, x0 + sx, b0, z0 + sz, x1 + sx, b1, z1 + sz, -rise);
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
      return Grid.exposure(cx, cy, cz, this.x - this.half, this.y, this.z - this.half, this.x + this.half, this.y + this.tall, this.z + this.half);
   }

   public double far(double cx, double cy, double cz) {
      double a = this.x - cx, b = this.y - cy, c = this.z - cz;
      return Math.sqrt(a * a + b * b + c * c);
   }
}
