package methodclient.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Geschliffene Flächen für den Kristall-Stil: Netze aus Dreiecken, einzelne Kristalle und Symbole. Formen werden einmal gerechnet und dann nur noch gefärbt. */
public final class Facets {
   private static final Map<String, Facets.Tri[]> MESHES = new HashMap<>();
   /** Woher das Licht kommt: links oben, schräg von vorn. */
   private static final float LX = -0.458F, LY = -0.657F, LZ = 0.598F;

   private Facets() {
   }

   /** Ein Dreieck aus einem Netz: Ecken, Helligkeit 0 bis 1, Zufall 0 bis 1, Mitte, Abstand von der Mitte des Netzes 0 bis 1. */
   public record Tri(float[] p, float tone, float lot, float cx, float cy, float far) {
   }

   /** Welche Farbe dieses Dreieck gerade hat. 0 heißt gar nicht zeichnen. */
   public interface Shade {
      int at(Facets.Tri t);
   }

   private static float cl(double v) {
      return (float)Math.max(0.0, Math.min(1.0, v));
   }

   private static float tone(float[] a, float[] b, float[] c) {
      float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
      float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
      float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
      float n = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (n < 1.0E-6F) {
         return 0.5F;
      }

      n = nz < 0.0F ? -n : n;
      return Math.max(0.0F, (nx * LX + ny * LY + nz * LZ) / n);
   }

   /** Ein Netz über w mal h mit Dreiecken von ungefähr cell Größe. Der Rand bleibt gerade. */
   public static Facets.Tri[] mesh(float w, float h, float cell, int seed) {
      return MESHES.computeIfAbsent(w + "x" + h + "/" + cell + "#" + seed, k -> build(w, h, cell, seed));
   }

   private static Facets.Tri[] build(float w, float h, float cell, int seed) {
      Random r = new Random(seed);
      int nx = Math.max(1, Math.round(w / cell)), ny = Math.max(1, Math.round(h / cell));
      float sx = w / nx, sy = h / ny;
      float[][][] g = new float[nx + 1][ny + 1][];

      for (int i = 0; i <= nx; i++) {
         for (int j = 0; j <= ny; j++) {
            float x = i * sx, y = j * sy;
            if (i > 0 && i < nx) {
               x += (r.nextFloat() - 0.5F) * 0.74F * sx;
            }

            if (j > 0 && j < ny) {
               y += (r.nextFloat() - 0.5F) * 0.74F * sy;
            }

            g[i][j] = new float[]{x, y, r.nextFloat() * cell * 0.62F};
         }
      }

      List<Facets.Tri> out = new ArrayList<>();
      float mx = w / 2.0F, my = h / 2.0F, full = (float)Math.hypot(mx, my);

      for (int i = 0; i < nx; i++) {
         for (int j = 0; j < ny; j++) {
            float[] a = g[i][j], b = g[i + 1][j], c = g[i + 1][j + 1], d = g[i][j + 1];
            float[][][] two = (i + j & 1) == 0 ? new float[][][]{{a, b, c}, {a, c, d}} : new float[][][]{{a, b, d}, {b, c, d}};

            for (float[][] t : two) {
               float cx = (t[0][0] + t[1][0] + t[2][0]) / 3.0F, cy = (t[0][1] + t[1][1] + t[2][1]) / 3.0F;
               out.add(
                  new Facets.Tri(
                     new float[]{t[0][0], t[0][1], t[1][0], t[1][1], t[2][0], t[2][1]},
                     cl((tone(t[0], t[1], t[2]) - 0.2F) / 0.75F),
                     r.nextFloat(),
                     cx,
                     cy,
                     (float)Math.hypot(cx - mx, cy - my) / full
                  )
               );
            }
         }
      }

      return out.toArray(new Facets.Tri[0]);
   }

   public static void paint(Draw d, Facets.Tri[] m, float x, float y, Facets.Shade s) {
      for (Facets.Tri t : m) {
         int c = s.at(t);
         if (c >>> 24 != 0) {
            float[] p = t.p;
            d.quad(x + p[0], y + p[1], c, x + p[2], y + p[3], c, x + p[4], y + p[5], c, x + p[0], y + p[1], c);
         }
      }
   }

   /**
    * Dasselbe Netz, während es wächst oder zerspringt. grow 0 bis 1: erst die Mitte, dann nach außen. burst schiebt jedes Stück von der Mitte weg
    * und dreht es dabei.
    */
   public static void paint(Draw d, Facets.Tri[] m, float x, float y, float w, float h, float grow, float burst, Facets.Shade s) {
      for (Facets.Tri t : m) {
         float q = cl(grow * 1.55F - t.far * 0.55F);
         int c = q <= 0.0F ? 0 : s.at(t);
         if (c >>> 24 == 0) {
            continue;
         }

         float k = 1.0F - (1.0F - q) * (1.0F - q);
         float[] p = t.p;
         float ox = x + t.cx, oy = y + t.cy;
         float turn = burst == 0.0F ? (1.0F - k) * (t.lot - 0.5F) * 1.6F : burst * (t.lot - 0.5F) * 5.0F;
         float co = (float)Math.cos(turn) * k, si = (float)Math.sin(turn) * k;
         if (burst != 0.0F) {
            float dx = t.cx - w / 2.0F, dy = t.cy - h / 2.0F;
            ox += (dx * 0.34F + (t.lot - 0.5F) * 70.0F) * burst;
            oy += (dy * 0.34F + (t.lot * 37.0F % 1.0F - 0.5F) * 60.0F) * burst + 46.0F * burst * burst;
         }

         float x0 = p[0] - t.cx, y0 = p[1] - t.cy, x1 = p[2] - t.cx, y1 = p[3] - t.cy, x2 = p[4] - t.cx, y2 = p[5] - t.cy;
         d.quad(
            ox + x0 * co - y0 * si, oy + x0 * si + y0 * co, c, ox + x1 * co - y1 * si, oy + x1 * si + y1 * co, c,
            ox + x2 * co - y2 * si, oy + x2 * si + y2 * co, c, ox + x0 * co - y0 * si, oy + x0 * si + y0 * co, c
         );
      }
   }

   /**
    * Ein einzelner Kristall. Der Fuß steht bei x/y, ang ist die Richtung in Grad (-90 zeigt nach oben). lit 0 bis 1: wie stark er von innen leuchtet,
    * on: seine Farbe.
    */
   public static void prism(Draw d, float x, float y, float ang, float len, float half, float tip, float skew, int on, float lit, float alpha) {
      if (len < 0.5F || alpha < 0.01F) {
         return;
      }

      double t = Math.toRadians(ang);
      float ux = (float)Math.cos(t), uy = (float)Math.sin(t);
      // v zeigt nach links vom Kristall aus gesehen, auf dem Bildschirm also bei -90 Grad nach links
      float vx = uy, vy = -ux;
      tip = Math.min(tip, len * 0.7F);
      float body = len - tip, in = half * 0.42F;
      float[] u = {0.0F, 0.0F, 0.0F, 0.0F, body + tip * 0.16F, body - tip * 0.1F, body - tip * 0.16F, body + tip * 0.05F, len};
      float[] v = {half, in, -in, -half, half, in, -in, -half, half * skew};
      float[] px = new float[9], py = new float[9];

      for (int i = 0; i < 9; i++) {
         px[i] = x + ux * u[i] + vx * v[i];
         py[i] = y + uy * u[i] + vy * v[i];
      }

      float side = vx * LX + vy * LY, up = ux * LX + uy * LY;
      // Die drei Seiten und die drei Flächen der Spitze
      float[] tone = {
         cl(0.46F + 0.62F * side), cl(0.52F), cl(0.46F - 0.62F * side), cl(0.62F + 0.5F * side + 0.34F * up), cl(0.66F + 0.34F * up), cl(0.5F - 0.5F * side + 0.34F * up)
      };
      int[][] f = {{0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {4, 5, 8, 8}, {5, 6, 8, 8}, {6, 7, 8, 8}};

      for (int i = 0; i < 6; i++) {
         int[] g = f[i];
         int low = Draw.fade(Theme.facet(on, tone[i] * (0.42F + 0.5F * lit)), alpha);
         int high = Draw.fade(Theme.facet(on, Math.min(1.0F, tone[i] * (0.86F + 0.14F * lit) + 0.12F * lit)), alpha);
         int a = i < 3 ? low : high;
         d.quad(px[g[0]], py[g[0]], a, px[g[1]], py[g[1]], a, px[g[2]], py[g[2]], high, px[g[3]], py[g[3]], high);
      }

      int rim = Draw.fade(Theme.facet(on, 0.86F), alpha * (0.34F + 0.4F * lit)), soft = Draw.fade(rim, 0.25F);
      d.line(px[0], py[0], px[4], py[4], 0.8F, soft, rim);
      d.line(px[4], py[4], px[8], py[8], 0.8F, rim);
      d.line(px[8], py[8], px[7], py[7], 0.8F, rim);
      d.line(px[7], py[7], px[3], py[3], 0.8F, rim, soft);
      d.line(px[1], py[1], px[5], py[5], 0.5F, Draw.fade(rim, 0.1F), Draw.fade(rim, 0.6F));
      d.line(px[5], py[5], px[8], py[8], 0.5F, Draw.fade(rim, 0.6F));
      d.line(px[2], py[2], px[6], py[6], 0.5F, Draw.fade(rim, 0.06F), Draw.fade(rim, 0.4F));
      d.line(px[6], py[6], px[8], py[8], 0.5F, Draw.fade(rim, 0.4F));
   }

   /** Ein Symbol aus geschliffenen Flächen auf einem Feld von 24 mal 24. */
   public static final class Gem {
      private final float[][] faces;
      private final float[] tone;
      private final float[][] rim;
      private final int[] owner;

      /** Flächen mit Leerzeichen getrennt: Helligkeit in Prozent, Doppelpunkt, dann die Ecken. */
      Gem(String s) {
         String[] all = s.split(" ");
         this.faces = new float[all.length][];
         this.tone = new float[all.length];
         Map<String, float[]> edges = new HashMap<>();
         Map<String, Integer> from = new HashMap<>();

         for (int i = 0; i < all.length; i++) {
            int k = all[i].indexOf(':');
            this.tone[i] = Integer.parseInt(all[i].substring(0, k)) / 99.0F;
            String[] n = all[i].substring(k + 1).split(",");
            float[] p = new float[n.length];

            for (int j = 0; j < n.length; j++) {
               p[j] = Float.parseFloat(n[j]);
            }

            this.faces[i] = p;

            // Kanten, die nur zu einer Fläche gehören, sind der Umriss
            for (int j = 0; j < p.length; j += 2) {
               int q = (j + 2) % p.length;
               String a = Math.round(p[j] * 20.0F) + "/" + Math.round(p[j + 1] * 20.0F), b = Math.round(p[q] * 20.0F) + "/" + Math.round(p[q + 1] * 20.0F);
               String key = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
               if (edges.remove(key) == null && from.put(key, i) == null) {
                  edges.put(key, new float[]{p[j], p[j + 1], p[q], p[q + 1]});
               }
            }
         }

         this.rim = new float[edges.size()][];
         this.owner = new int[edges.size()];
         int i = 0;

         for (Map.Entry<String, float[]> e : edges.entrySet()) {
            this.owner[i] = from.get(e.getKey());
            this.rim[i++] = e.getValue();
         }
      }

      /** on: die Farbe, lit 0 bis 1: wie hell, glint: wo gerade ein Glanz drüberläuft (0 links oben bis 1 rechts unten, sonst keiner). */
      public void paint(Draw d, float x, float y, float size, int on, float lit, float glint) {
         float k = size / 24.0F;
         int[] c = new int[this.faces.length];

         for (int i = 0; i < c.length; i++) {
            float[] p = this.faces[i];
            float near = ((p[0] + p[1] + p[2] + p[3]) / 96.0F - glint) / 0.13F;
            float t = this.tone[i] * (0.8F + 0.2F * lit) + 0.07F * lit + 0.55F * (float)Math.exp(-near * near);
            c[i] = Theme.facet(on, Math.min(1.0F, t));

            for (int j = 2; j + 3 < p.length; j += 4) {
               int q = j + 5 < p.length ? j + 4 : j + 2;
               d.quad(x + p[0] * k, y + p[1] * k, c[i], x + p[j] * k, y + p[j + 1] * k, c[i], x + p[j + 2] * k, y + p[j + 3] * k, c[i], x + p[q] * k, y + p[q + 1] * k, c[i]);
            }
         }

         for (int i = 0; i < this.rim.length; i++) {
            float[] r = this.rim[i];
            d.line(x + r[0] * k, y + r[1] * k, x + r[2] * k, y + r[3] * k, 0.7F, c[this.owner[i]]);
         }
      }
   }
}
