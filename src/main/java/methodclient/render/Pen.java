package methodclient.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Handschrift vom Logo: Striche wie mit einem Stift gezogen, überall ein wenig anders dick. Ein Wort lässt sich auch nur bis zu einem Teil
 * zeichnen, dann sieht es aus, als würde es gerade geschrieben.
 */
public final class Pen {
   /** Wie dick der Stift ist, gemessen an der Höhe der kleinen Buchstaben. */
   private static final float THICK = 0.118F;
   private static final float GAP = 0.155F;
   /** Zwischen zwei Strichen hebt der Stift kurz ab: so viel Weg zählt das. */
   private static final float LIFT = 0.28F;
   private static final Map<Character, Letter> LETTERS = new HashMap<>();
   /** Der Name in ganzer Länge und ein einzelnes m für alles, was klein ist. */
   public static final Word METHOD, M;

   private Pen() {
   }

   private record Letter(float width, float[][][] strokes) {
   }

   private record Stroke(float[] x, float[] y, float[] w, float[] way, float from) {
   }

   /** Ein fertiges Wort. Die kleinen Buchstaben gehen von y = 0 bis y = 1, top ist die Oberkante der hohen. */
   public static final class Word {
      private final List<Stroke> strokes = new ArrayList<>();
      public final float width;
      public final float top;
      private float way;

      private Word(String s) {
         float x = 0.0F, top = 0.0F;

         for (int i = 0; i < s.length(); i++) {
            Letter l = LETTERS.get(s.charAt(i));

            for (float[][] p : l.strokes) {
               Stroke k = stroke(p, x, this.way);
               this.strokes.add(k);
               this.way += k.way[k.way.length - 1] + LIFT;

               for (float y : k.y) {
                  top = Math.min(top, y);
               }
            }

            x += l.width + GAP;
         }

         this.width = x - GAP;
         this.top = top - THICK / 2.0F;
      }

      /** k: wie hoch ein kleiner Buchstabe wird. done 0 bis 1: wie weit schon geschrieben ist. */
      public void draw(Draw d, float x, float y, float k, int c, float done) {
         float reach = done >= 1.0F ? Float.MAX_VALUE : done * this.way;

         for (Stroke s : this.strokes) {
            float left = reach - s.from;
            if (left <= 0.0F) {
               return;
            }

            int n = s.x.length;
            float part = 1.0F;
            if (left < s.way[n - 1]) {
               n = 1;

               while (s.way[n] < left) {
                  n++;
               }

               part = (left - s.way[n - 1]) / Math.max(1.0E-5F, s.way[n] - s.way[n - 1]);
               n++;
            }

            d.pen(s.x, s.y, s.w, n, part, x, y, k, c);
         }
      }

      /** Mittig um cx und cy, so breit wie angegeben. */
      public void center(Draw d, float cx, float cy, float wide, int c, float done) {
         float k = wide / this.width;
         this.draw(d, cx - wide / 2.0F, cy - (1.0F + this.top) / 2.0F * k, k, c, done);
      }
   }

   /** Rundet die Stützpunkte zu einer weichen Linie. */
   private static Stroke stroke(float[][] p, float left, float from) {
      int fine = 9, n = (p.length - 1) * fine + 1;
      float[][] o = new float[3][n];
      float[] way = new float[n];

      for (int i = 0; i < n; i++) {
         int s = Math.min(i / fine, p.length - 2);
         float t = (float)(i - s * fine) / fine;
         float[] a = p[Math.max(0, s - 1)], b = p[s], c = p[s + 1], e = p[Math.min(p.length - 1, s + 2)];

         for (int j = 0; j < 3; j++) {
            o[j][i] = 0.5F
               * (2.0F * b[j] + (c[j] - a[j]) * t + (2.0F * a[j] - 5.0F * b[j] + 4.0F * c[j] - e[j]) * t * t + (3.0F * b[j] - a[j] - 3.0F * c[j] + e[j]) * t * t * t);
         }

         o[0][i] += left;
         o[2][i] *= THICK;
         way[i] = i == 0 ? 0.0F : way[i - 1] + (float)Math.hypot(o[0][i] - o[0][i - 1], o[1][i] - o[1][i - 1]);
      }

      return new Stroke(o[0], o[1], o[2], way, from);
   }

   /** Striche mit | getrennt, darin Punkte aus x, y und Dicke. */
   private static void letter(char c, float width, String s) {
      String[] all = s.split(" \\| ");
      float[][][] out = new float[all.length][][];

      for (int i = 0; i < all.length; i++) {
         String[] p = all[i].split(" ");
         out[i] = new float[p.length][];

         for (int j = 0; j < p.length; j++) {
            String[] q = p[j].split(",");
            out[i][j] = new float[]{Float.parseFloat(q[0]), Float.parseFloat(q[1]), Float.parseFloat(q[2])};
         }
      }

      LETTERS.put(c, new Letter(width, out));
   }

   static {
      letter('m', 0.5F, "0.035,-0.05,0.8 0.03,0.3,1 0.02,0.7,1.02 0,1.02,0.85 | 0.03,0.36,0.7 0.09,0.12,0.95 0.17,0.02,1.05 0.235,0.14,1 0.245,0.5,1 0.235,0.9,0.9 0.24,1,0.75 | 0.24,0.34,0.7 0.3,0.1,0.95 0.385,0.03,1.05 0.455,0.16,1 0.47,0.55,1 0.47,0.86,0.95 0.5,1.03,0.7");
      letter('e', 0.37F, "0.05,0.56,0.75 0.17,0.53,0.9 0.3,0.43,1 0.335,0.22,1 0.235,0.03,1.05 0.105,0.08,1 0.02,0.32,1.02 0,0.62,1.05 0.06,0.92,1.05 0.17,1.01,1 0.29,0.93,0.9 0.37,0.78,0.65");
      letter('t', 0.3F, "0.155,-0.34,0.75 0.15,0,1 0.135,0.5,1.05 0.135,0.84,1 0.19,1,0.95 0.29,0.95,0.65 | -0.02,0.13,0.7 0.12,0.1,0.95 0.34,0.02,0.72");
      letter('h', 0.36F, "0.045,-0.56,0.75 0.035,0,1 0.02,0.55,1.05 0,1.02,0.85 | 0.025,0.44,0.7 0.085,0.16,0.95 0.19,0.03,1.05 0.285,0.14,1 0.31,0.5,1 0.315,0.86,0.95 0.36,1.02,0.68");
      letter('o', 0.37F, "0.21,0.02,0.85 0.09,0.07,1 0,0.38,1.05 0.02,0.76,1.05 0.14,1.01,1 0.28,0.92,1 0.365,0.58,1.02 0.335,0.2,1 0.22,0.01,0.95 0.12,0.045,0.7");
      letter('d', 0.4F, "0.315,0.2,0.72 0.22,0.03,0.95 0.1,0.09,1 0,0.44,1.05 0.03,0.84,1.05 0.14,1.01,1 0.26,0.86,0.95 0.335,0.52,0.72 | 0.375,-0.6,0.75 0.36,0,1 0.345,0.55,1.05 0.355,0.88,1 0.41,1.02,0.68");
      letter('1', 1.02F, "0.1,-0.06,1.1 0.09,0.3,1.35 0.06,0.7,1.4 0.02,1,1.2 | 0.09,0.42,0.9 0.19,0.14,1.25 0.34,0.02,1.4 0.47,0.16,1.35 0.5,0.55,1.35 0.47,0.99,1.15 | 0.5,0.42,0.9 0.6,0.14,1.25 0.76,0.02,1.4 0.9,0.17,1.35 0.935,0.55,1.35 0.94,0.86,1.25 1.02,1.01,0.95");
      METHOD = new Word("method");
      M = new Word("1");
   }
}
