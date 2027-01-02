package methodclient.render;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Eine Figur aus schrägen Klötzen, als eine einzige glatte Fläche: ohne dunklere Stellen, wo Arme und Beine vor dem Körper liegen. */
public final class Figure {
   private static final float NEAR = 0.05F;
   private static final int MOST = 48, POINTS = 24;
   private static final int[][] EDGES = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
   /** Nur auf dem Zeichen-Thread: die Umrisse auf dem Bildschirm, einer pro Klotz. */
   private static final float[][] FLAT = new float[MOST][POINTS * 2];
   private static final int[] SIZE = new int[MOST];
   private static final float[] RAW = new float[24], IN = new float[POINTS * 2];
   private static float[] steps = new float[512];

   /** Die acht Ecken von jedem Klotz in der Welt, immer x, y, z. */
   private final List<double[]> boxes;
   public final Vec3 middle;

   public Figure(List<double[]> boxes) {
      this.boxes = boxes;
      double x = 0.0, y = 0.0, z = 0.0;

      for (double[] b : boxes) {
         for (int i = 0; i < 24; i += 3) {
            x += b[i];
            y += b[i + 1];
            z += b[i + 2];
         }
      }

      double n = Math.max(1, boxes.size() * 8);
      this.middle = new Vec3(x / n, y / n, z / n);
   }

   /** Ein Stück der Fläche: oben und unten waagerecht, links und rechts je eine Kante. */
   private static final class Strip {
      int left, right;
      float y0, y1, l0, r0, l1, r1;
   }

   /** c: Farbe mit Deckkraft. front: Was davor steht, bleibt frei, null für nichts. */
   public void draw(Draw d, int c, Figure front) {
      int n = this.flat(d, 0);
      if (n == 0 || c >>> 24 == 0) {
         return;
      }

      int all = front == null ? n : front.flat(d, n);
      float top = Float.MAX_VALUE, low = -Float.MAX_VALUE;

      for (int i = 0; i < n; i++) {
         for (int k = 0; k < SIZE[i]; k++) {
            top = Math.min(top, FLAT[i][k * 2 + 1]);
            low = Math.max(low, FLAT[i][k * 2 + 1]);
         }
      }

      top = Math.max(top, 0.0F);
      low = Math.min(low, d.h);
      if (low - top < 0.01F) {
         return;
      }

      int s = heights(all, top, low);
      Strip[] open = new Strip[0];
      float[] own = new float[n * 8], cut = new float[Math.max(1, all - n) * 8];

      for (int i = 0; i + 1 < s; i++) {
         float a = steps[i], b = steps[i + 1];
         if (b - a < 0.01F) {
            continue;
         }

         int o = spans(0, n, a, b, own), h = spans(n, all, a, b, cut);
         Strip[] now = new Strip[o + h];
         int m = 0;

         for (int k = 0; k < o; k += 8) {
            float from = own[k + 2], to = own[k + 5];
            int at = k;
            float[] by = own;

            for (int j = 0; j < h; j += 8) {
               if (cut[j + 5] <= from || cut[j + 2] >= to) {
                  continue;
               }

               if (cut[j + 2] > from) {
                  now[m++] = strip(a, b, by, at, by == own ? 0 : 3, cut, j, 0);
               }

               from = cut[j + 5];
               by = cut;
               at = j;
            }

            if (from < to) {
               now[m++] = strip(a, b, by, at, by == own ? 0 : 3, own, k, 3);
            }
         }

         for (int k = 0; k < m; k++) {
            for (int j = 0; j < open.length; j++) {
               Strip q = open[j];
               // Dieselben zwei Kanten gehen einfach weiter
               if (q != null && q.left == now[k].left && q.right == now[k].right) {
                  now[k].y0 = q.y0;
                  now[k].l0 = q.l0;
                  now[k].r0 = q.r0;
                  open[j] = null;
                  break;
               }
            }
         }

         for (Strip q : open) {
            fill(d, q, c);
         }

         open = Arrays.copyOf(now, m);
      }

      for (Strip q : open) {
         fill(d, q, c);
      }
   }

   private static Strip strip(float a, float b, float[] l, int i, int li, float[] r, int j, int ri) {
      Strip s = new Strip();
      s.y0 = a;
      s.y1 = b;
      s.l0 = l[i + li];
      s.l1 = l[i + li + 1];
      s.r0 = r[j + ri];
      s.r1 = r[j + ri + 1];
      s.left = (int)l[i + 6 + li / 3];
      s.right = (int)r[j + 6 + ri / 3];
      return s;
   }

   private static void fill(Draw d, Strip s, int c) {
      if (s == null) {
         return;
      }

      float p = 1.0F / d.ratio;
      int none = c & 0xFFFFFF;
      d.quad(s.l0, s.y0, c, s.r0, s.y0, c, s.r1, s.y1, c, s.l1, s.y1, c);
      d.quad(s.l0 - p, s.y0, none, s.l0, s.y0, c, s.l1, s.y1, c, s.l1 - p, s.y1, none);
      d.quad(s.r0, s.y0, c, s.r0 + p, s.y0, none, s.r1 + p, s.y1, none, s.r1, s.y1, c);
   }

   /** Alle Höhen, an denen eine Kante anfängt, aufhört oder eine andere kreuzt. */
   private static int heights(int all, float top, float low) {
      int n = put(put(0, top), low);

      for (int i = 0; i < all; i++) {
         float[] p = FLAT[i];

         for (int k = 0; k < SIZE[i]; k++) {
            float y = p[k * 2 + 1];
            if (y > top && y < low) {
               n = put(n, y);
            }
         }

         for (int j = i + 1; j < all; j++) {
            float[] q = FLAT[j];

            for (int k = 0; k < SIZE[i]; k++) {
               int k2 = (k + 1) % SIZE[i];
               float x1 = p[k * 2], y1 = p[k * 2 + 1], dx = p[k2 * 2] - x1, dy = p[k2 * 2 + 1] - y1;

               for (int l = 0; l < SIZE[j]; l++) {
                  int l2 = (l + 1) % SIZE[j];
                  float x2 = q[l * 2], y2 = q[l * 2 + 1], ex = q[l2 * 2] - x2, ey = q[l2 * 2 + 1] - y2, by = dx * ey - dy * ex;
                  if (Math.abs(by) < 1.0E-6F) {
                     continue;
                  }

                  float t = ((x2 - x1) * ey - (y2 - y1) * ex) / by, u = ((x2 - x1) * dy - (y2 - y1) * dx) / by, y = y1 + dy * t;
                  if (t > 0.0F && t < 1.0F && u > 0.0F && u < 1.0F && y > top && y < low) {
                     n = put(n, y);
                  }
               }
            }
         }
      }

      Arrays.sort(steps, 0, n);
      return n;
   }

   private static int put(int n, float y) {
      if (n == steps.length) {
         steps = Arrays.copyOf(steps, n * 2);
      }

      steps[n] = y;
      return n + 1;
   }

   /** Was zwischen zwei Höhen bedeckt ist, von links nach rechts. Je acht Zahlen: links oben, unten, Mitte, rechts oben, unten, Mitte und die beiden Kanten. */
   private static int spans(int from, int to, float a, float b, float[] out) {
      float mid = (a + b) / 2.0F;
      int n = 0;

      for (int i = from; i < to; i++) {
         float[] p = FLAT[i];
         int l = -1, r = -1;
         float lm = 0.0F, rm = 0.0F;

         for (int k = 0; k < SIZE[i]; k++) {
            int k2 = (k + 1) % SIZE[i];
            float y1 = p[k * 2 + 1], y2 = p[k2 * 2 + 1];
            if (y1 <= mid == y2 <= mid) {
               continue;
            }

            float x = p[k * 2] + (p[k2 * 2] - p[k * 2]) * (mid - y1) / (y2 - y1);
            if (l < 0 || x < lm) {
               l = k;
               lm = x;
            }

            if (r < 0 || x > rm) {
               r = k;
               rm = x;
            }
         }

         if (l < 0 || rm <= lm) {
            continue;
         }

         int at = n;

         while (at > 0 && out[at - 8 + 2] > lm) {
            System.arraycopy(out, at - 8, out, at, 8);
            at -= 8;
         }

         out[at] = cross(p, SIZE[i], l, a);
         out[at + 1] = cross(p, SIZE[i], l, b);
         out[at + 2] = lm;
         out[at + 3] = cross(p, SIZE[i], r, a);
         out[at + 4] = cross(p, SIZE[i], r, b);
         out[at + 5] = rm;
         out[at + 6] = i * POINTS + l;
         out[at + 7] = i * POINTS + r;
         n += 8;
      }

      // Was sich überlappt, wird eins
      int m = 0;

      for (int i = 0; i < n; i += 8) {
         if (m > 0 && out[i + 2] <= out[m - 8 + 5]) {
            if (out[i + 5] > out[m - 8 + 5]) {
               out[m - 8 + 3] = out[i + 3];
               out[m - 8 + 4] = out[i + 4];
               out[m - 8 + 5] = out[i + 5];
               out[m - 8 + 7] = out[i + 7];
            }
         } else {
            System.arraycopy(out, i, out, m, 8);
            m += 8;
         }
      }

      return m;
   }

   private static float cross(float[] p, int size, int k, float y) {
      int k2 = (k + 1) % size;
      return p[k * 2] + (p[k2 * 2] - p[k * 2]) * (y - p[k * 2 + 1]) / (p[k2 * 2 + 1] - p[k * 2 + 1]);
   }

   /** Rechnet die Umrisse aller Klötze aus und legt sie ab dieser Stelle ab. Gibt zurück, wo die Liste danach endet. */
   private int flat(Draw d, int at) {
      for (double[] b : this.boxes) {
         if (at == MOST) {
            break;
         }

         int n = 0;

         for (int i = 0; i < 8; i++) {
            Projector.raw(b[i * 3], b[i * 3 + 1], b[i * 3 + 2], RAW, i * 3);
            if (RAW[i * 3 + 2] >= NEAR) {
               n = point(d, n, RAW[i * 3], RAW[i * 3 + 1], RAW[i * 3 + 2]);
            }
         }

         if (n == 0) {
            continue;
         }

         if (n < 8) {
            // Ein Teil liegt hinter mir: genau vor den Augen abschneiden
            for (int[] e : EDGES) {
               int i = e[0] * 3, j = e[1] * 3;
               if (RAW[i + 2] >= NEAR != RAW[j + 2] >= NEAR) {
                  float t = (NEAR - RAW[i + 2]) / (RAW[j + 2] - RAW[i + 2]);
                  n = point(d, n, RAW[i] + (RAW[j] - RAW[i]) * t, RAW[i + 1] + (RAW[j + 1] - RAW[i + 1]) * t, NEAR);
               }
            }
         }

         int k = around(n, FLAT[at]);
         if (k > 2) {
            SIZE[at++] = k;
         }
      }

      return at;
   }

   private static int point(Draw d, int n, float x, float y, float w) {
      IN[n * 2] = (x / w + 1.0F) / 2.0F * d.w;
      IN[n * 2 + 1] = (1.0F - y / w) / 2.0F * d.h;
      return n + 1;
   }

   /** Der Umriss um alle Punkte, ohne Einbuchtungen. */
   private static int around(int n, float[] out) {
      // Von links nach rechts sortieren, es sind höchstens zwanzig
      for (int i = 1; i < n; i++) {
         float x = IN[i * 2], y = IN[i * 2 + 1];
         int j = i;

         while (j > 0 && (IN[j * 2 - 2] > x || IN[j * 2 - 2] == x && IN[j * 2 - 1] > y)) {
            IN[j * 2] = IN[j * 2 - 2];
            IN[j * 2 + 1] = IN[j * 2 - 1];
            j--;
         }

         IN[j * 2] = x;
         IN[j * 2 + 1] = y;
      }

      int k = 0;

      for (int pass = 0; pass < 2; pass++) {
         int start = k;

         for (int i = 0; i < n; i++) {
            int q = pass == 0 ? i : n - 1 - i;
            float x = IN[q * 2], y = IN[q * 2 + 1];

            while (k >= start + 2 && (out[k * 2 - 2] - out[k * 2 - 4]) * (y - out[k * 2 - 3]) - (out[k * 2 - 1] - out[k * 2 - 3]) * (x - out[k * 2 - 4]) <= 0.0F) {
               k--;
            }

            if (k < POINTS) {
               out[k * 2] = x;
               out[k * 2 + 1] = y;
               k++;
            }
         }

         k--;
      }

      return k;
   }
}
