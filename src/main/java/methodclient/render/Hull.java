package methodclient.render;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Die Außenhaut von einem Haufen Blöcke: eine Form ohne Linien dazwischen, mit runden Ecken und weichem Leuchten. Einmal ausgerechnet, dann jedes Bild gezeichnet. */
public final class Hull {
   /** So weit laufen die Linien innen am Rand entlang, und so rund sind die Ecken. */
   private static final double INSET = 0.035, ROUND = 0.16;
   private static final int ARC = 4;
   /** Querschnitt vom Leuchten: Abstand von der Mitte in halben Breiten und wie hell es dort ist. */
   private static final float[] OUT = {-3.4F, -1.0F, -0.35F, 0.35F, 1.0F, 3.4F}, LIT = {0.0F, 0.26F, 1.0F, 1.0F, 0.26F, 0.0F};

   private final List<Side> sides = new ArrayList<>();
   private float[] xy = new float[64];
   private boolean[] ok = new boolean[32], bent = new boolean[32];
   private float[] tilt = new float[64];
   private final float[] cut = new float[4];

   public final Vec3 middle;

   public Hull(Collection<BlockPos> cells) {
      Set<BlockPos> all = new HashSet<>(cells);
      Vec3 sum = Vec3.ZERO;

      for (BlockPos p : all) {
         sum = sum.add(Vec3.atCenterOf(p));
      }

      this.middle = all.isEmpty() ? sum : sum.scale(1.0 / all.size());

      for (int axis = 0; axis < 3; axis++) {
         for (int dir = -1; dir <= 1; dir += 2) {
            this.sides(all, axis, dir);
         }
      }
   }

   private static BlockPos at(int axis, int plane, int u, int v) {
      return axis == 0 ? new BlockPos(plane, u, v) : axis == 1 ? new BlockPos(u, plane, v) : new BlockPos(u, v, plane);
   }

   private static long key(int u, int v) {
      return (long)u << 32 | v & 4294967295L;
   }

   /** Alle Flächen, die in eine Richtung schauen, nach Ebenen sortiert und an den Kanten zusammengefasst. */
   private void sides(Set<BlockPos> all, int axis, int dir) {
      java.util.TreeMap<Integer, Set<Long>> planes = new java.util.TreeMap<>();

      for (BlockPos p : all) {
         int plane = axis == 0 ? p.getX() : axis == 1 ? p.getY() : p.getZ();
         int u = axis == 0 ? p.getY() : p.getX(), v = axis == 2 ? p.getY() : p.getZ();
         if (!all.contains(at(axis, plane + dir, u, v))) {
            planes.computeIfAbsent(plane, k -> new HashSet<>()).add(key(u, v));
         }
      }

      planes.forEach((plane, open) -> this.sides.add(new Side(axis, dir, plane + (dir > 0 ? 1 : 0), open)));
   }

   /**
    * line und fill: Farben mit Deckkraft. width: Breite der Linien in Blöcken. glow: 0 nur die Linie, 1 weit leuchtend.
    */
   public void draw(Draw d, int line, int fill, float width, float glow) {
      Vec3 cam = Projector.cam;
      float focal = (float)(Math.hypot(d.w, d.h) / 2.0 / Math.tan(Projector.half()));

      for (Side s : this.sides) {
         double off = (s.axis == 0 ? cam.x : s.axis == 1 ? cam.y : cam.z) - s.plane;
         // Zeigt die Seite zu mir, ist sie kräftig. Was hinten liegt, schimmert nur durch
         float k = off * s.dir > 0.0 ? 1.0F : 0.42F;
         if (fill >>> 24 > 0) {
            s.fill(d, Draw.fade(fill, k));
         }

         if (line >>> 24 > 0) {
            for (double[] loop : s.loops) {
               this.stroke(d, loop, Draw.fade(line, k), width, glow, focal, cam);
            }
         }
      }
   }

   private void stroke(Draw d, double[] p, int c, float width, float glow, float focal, Vec3 cam) {
      int n = p.length / 3;
      if (this.ok.length < n) {
         this.ok = new boolean[n * 2];
         this.bent = new boolean[n * 2];
         this.xy = new float[n * 4];
         this.tilt = new float[n * 4];
      }

      boolean any = false;

      for (int i = 0; i < n; i++) {
         this.ok[i] = Projector.project(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], d.w, d.h, this.xy, i * 2);
         any |= this.ok[i];
      }

      if (!any) {
         return;
      }

      for (int i = 0; i < n; i++) {
         this.bend((i + n - 1) % n, i, (i + 1) % n);
      }

      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         float x1 = this.xy[i * 2], y1 = this.xy[i * 2 + 1], x2 = this.xy[j * 2], y2 = this.xy[j * 2 + 1];
         boolean a = this.ok[i], b = this.ok[j];
         if (!a || !b) {
            // Ein Ende liegt hinter mir: dort abschneiden
            if (!a && !b || !Projector.line(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], p[j * 3], p[j * 3 + 1], p[j * 3 + 2], d.w, d.h, this.cut)) {
               continue;
            }

            x1 = this.cut[0];
            y1 = this.cut[1];
            x2 = this.cut[2];
            y2 = this.cut[3];
         }

         float dx = x2 - x1, dy = y2 - y1, len = (float)Math.sqrt(dx * dx + dy * dy);
         if (len < 1.0E-3F || Math.max(x1, x2) < -40.0F || Math.max(y1, y2) < -40.0F || Math.min(x1, x2) > d.w + 40.0F || Math.min(y1, y2) > d.h + 40.0F) {
            continue;
         }

         float nx = -dy / len, ny = dx / len;
         boolean sa = a && this.bent[i], sb = b && this.bent[j];
         float ax = sa ? this.tilt[i * 2] : nx, ay = sa ? this.tilt[i * 2 + 1] : ny, bx = sb ? this.tilt[j * 2] : nx, by = sb ? this.tilt[j * 2 + 1] : ny;
         float w1 = this.wide(width, focal, cam, p, i), w2 = this.wide(width, focal, cam, p, j);

         for (int q = 0; q + 1 < OUT.length; q++) {
            float o0 = reach(OUT[q], glow), o1 = reach(OUT[q + 1], glow);
            int c0 = Draw.fade(c, LIT[q]), c1 = Draw.fade(c, LIT[q + 1]);
            d.quad(x1 + ax * w1 * o0, y1 + ay * w1 * o0, c0, x1 + ax * w1 * o1, y1 + ay * w1 * o1, c1, x2 + bx * w2 * o1, y2 + by * w2 * o1, c1, x2 + bx * w2 * o0, y2 + by * w2 * o0, c0);
         }
      }
   }

   private static float reach(float o, float glow) {
      return Math.abs(o) > 1.0F ? Math.signum(o) * (1.0F + (Math.abs(o) - 1.0F) * glow) : o;
   }

   /** An der Ecke i teilen sich beide Stücke eine Schräge, dann bleibt keine Lücke und nichts liegt doppelt. */
   private void bend(int before, int i, int after) {
      this.bent[i] = false;
      if (!this.ok[before] || !this.ok[i] || !this.ok[after]) {
         return;
      }

      float ax = this.xy[i * 2] - this.xy[before * 2], ay = this.xy[i * 2 + 1] - this.xy[before * 2 + 1], al = (float)Math.sqrt(ax * ax + ay * ay);
      float bx = this.xy[after * 2] - this.xy[i * 2], by = this.xy[after * 2 + 1] - this.xy[i * 2 + 1], bl = (float)Math.sqrt(bx * bx + by * by);
      if (al < 1.0E-3F || bl < 1.0E-3F) {
         return;
      }

      float mx = -ay / al - by / bl, my = ax / al + bx / bl, m = mx * mx + my * my;
      if (m > 0.5F) {
         float k = Math.min(1.6F, 2.0F / m);
         this.tilt[i * 2] = mx * k;
         this.tilt[i * 2 + 1] = my * k;
         this.bent[i] = true;
      }
   }

   private float wide(float width, float focal, Vec3 cam, double[] p, int i) {
      double x = p[i * 3] - cam.x, y = p[i * 3 + 1] - cam.y, z = p[i * 3 + 2] - cam.z;
      return Math.max(0.55F, Math.min(7.0F, (float)(width / 2.0F * focal / Math.max(0.3, Math.sqrt(x * x + y * y + z * z)))));
   }

   /** Alles, was in einer Ebene liegt und in dieselbe Richtung schaut. */
   private static final class Side {
      final int axis, dir;
      final double plane;
      final List<double[]> loops = new ArrayList<>();
      /** Je Blockfläche ein Vieleck, runde Ecken schon weggeschnitten. */
      final List<double[]> plates = new ArrayList<>();
      private final float[] flat = new float[48];

      Side(int axis, int dir, double plane, Set<Long> open) {
         this.axis = axis;
         this.dir = dir;
         this.plane = plane;
         this.trace(open);

         for (long k : open) {
            this.plates.add(this.plate(open, (int)(k >> 32), (int)k));
         }
      }

      private void put(List<Double> to, double u, double v) {
         // Ein Hauch vor der Fläche, sonst flackert es mit dem Block um die Wette
         double at = this.plane + this.dir * 0.004;
         to.add(this.axis == 0 ? at : u);
         to.add(this.axis == 0 ? u : this.axis == 1 ? at : v);
         to.add(this.axis == 2 ? at : v);
      }

      private static double[] pack(List<Double> l) {
         double[] a = new double[l.size()];

         for (int i = 0; i < a.length; i++) {
            a[i] = l.get(i);
         }

         return a;
      }

      private double[] plate(Set<Long> open, int u, int v) {
         List<Double> l = new ArrayList<>();
         int[][] corner = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};

         for (int i = 0; i < 4; i++) {
            int su = corner[i][0] * 2 - 1, sv = corner[i][1] * 2 - 1;
            boolean du = open.contains(key(u + su, v)), dv = open.contains(key(u, v + sv));
            double cu = u + corner[i][0], cv = v + corner[i][1];
            if (du || dv) {
               this.put(l, cu - (du ? 0.0 : su * INSET), cv - (dv ? 0.0 : sv * INSET));
            } else {
               // Freie Ecke: rund
               double mu = cu - su * (INSET + ROUND), mv = cv - sv * (INSET + ROUND);
               boolean first = su == sv;

               for (int k = 0; k <= ARC; k++) {
                  double t = Math.PI / 2.0 * k / ARC;
                  this.put(l, mu + su * ROUND * (first ? Math.cos(t) : Math.sin(t)), mv + sv * ROUND * (first ? Math.sin(t) : Math.cos(t)));
               }
            }
         }

         return pack(l);
      }

      /** Läuft am Rand entlang, die Fläche immer links. */
      private void trace(Set<Long> open) {
         // Kante = Ecke und Richtung: 0 +u, 1 +v, 2 -u, 3 -v
         Set<String> todo = new java.util.LinkedHashSet<>();

         for (long k : open) {
            int u = (int)(k >> 32), v = (int)k;
            if (!open.contains(key(u, v - 1))) todo.add(u + " " + v + " 0");
            if (!open.contains(key(u + 1, v))) todo.add(u + 1 + " " + v + " 1");
            if (!open.contains(key(u, v + 1))) todo.add(u + 1 + " " + (v + 1) + " 2");
            if (!open.contains(key(u - 1, v))) todo.add(u + " " + (v + 1) + " 3");
         }

         int[] mu = {1, 0, -1, 0}, mv = {0, 1, 0, -1};

         while (!todo.isEmpty()) {
            String start = todo.iterator().next();
            String[] s = start.split(" ");
            int u = Integer.parseInt(s[0]), v = Integer.parseInt(s[1]), way = Integer.parseInt(s[2]);
            List<int[]> bends = new ArrayList<>();

            while (todo.remove(u + " " + v + " " + way)) {
               u += mu[way];
               v += mv[way];
               // Erst nach links um die Ecke, dann geradeaus, dann nach rechts
               int next = -1;

               for (int turn : new int[]{1, 0, 3}) {
                  int w = (way + turn) % 4;
                  if (todo.contains(u + " " + v + " " + w) || (u + " " + v + " " + w).equals(start)) {
                     next = w;
                     break;
                  }
               }

               if (next < 0) {
                  break;
               }

               if (next != way) {
                  bends.add(new int[]{u, v, way, next});
               }

               way = next;
            }

            if (bends.size() >= 4) {
               this.loops.add(this.round(bends, mu, mv));
            }
         }
      }

      private double[] round(List<int[]> bends, int[] mu, int[] mv) {
         List<Double> l = new ArrayList<>();

         for (int[] b : bends) {
            int in = b[2], out = b[3];
            // Links von der Laufrichtung liegt die Fläche: dorthin einrücken
            int lin = (in + 1) % 4, lout = (out + 1) % 4;
            double pu = b[0] + (mu[lin] + mu[lout]) * INSET, pv = b[1] + (mv[lin] + mv[lout]) * INSET;

            for (int k = 0; k <= ARC; k++) {
               double t = (double)k / ARC, a = (1.0 - t) * (1.0 - t), e = t * t;
               this.put(l, pu - mu[in] * ROUND * a + mu[out] * ROUND * e, pv - mv[in] * ROUND * a + mv[out] * ROUND * e);
            }
         }

         return pack(l);
      }

      void fill(Draw d, int c) {
         for (double[] p : this.plates) {
            int n = p.length / 3;
            boolean all = true;

            for (int i = 0; i < n && all; i++) {
               all = Projector.project(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], d.w, d.h, this.flat, i * 2);
            }

            if (!all) {
               continue;
            }

            // Vieleck ohne Dellen: als Fächer, immer zwei Dreiecke auf einmal
            for (int i = 1; i + 1 < n; i += 2) {
               int j = Math.min(i + 2, n - 1);
               d.quad(this.flat[0], this.flat[1], c, this.flat[i * 2], this.flat[i * 2 + 1], c, this.flat[i * 2 + 2], this.flat[i * 2 + 3], c, this.flat[j * 2], this.flat[j * 2 + 1], c);
            }
         }
      }
   }
}
