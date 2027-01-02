package methodclient.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import methodclient.render.Draw;
import methodclient.render.Theme;

/** Das Bild im Stil Method: eine gebrochene Fläche in der Nacht, große Kristalle, Polarlicht und das Wort METHOD aus geschliffenem Stein, alles im Ton der gewählten Farbe. Kamera und Ablauf kommen von Scene. */
final class CrystalScene {
   /** Wie weit der Grat in der Mitte der Buchstaben nach vorn steht. */
   private static final float RIDGE = 0.085F;
   private static final float DEPTH = 0.3F;

   /** Derselbe Buchstabe, schmaler und ein wenig niedriger. Das Wort ist lang und die Schrift vom Logo auch schmal. */
   private static Scene.Glyph slim(Scene.Glyph g) {
      return new Scene.Glyph(g.width() * SLIM, slim(g.outline()), slim(g.faces()));
   }

   private static float[][][] slim(float[][][] all) {
      float[][][] o = new float[all.length][][];

      for (int i = 0; i < o.length; i++) {
         o[i] = new float[all[i].length][];

         for (int j = 0; j < o[i].length; j++) {
            float[] p = all[i][j];
            o[i][j] = p.length > 2 ? new float[]{p[0] * SLIM, p[1] * LOW, p[2]} : new float[]{p[0] * SLIM, p[1] * LOW};
         }
      }

      return o;
   }

   private static final float SLIM = 0.8F;
   private static final float LOW = 0.95F;

   private static final Scene.Glyph M = new Scene.Glyph(
      1.0F,
      new float[][]{
         {0.0F, 0.0F}, {0.2F, 0.0F}, {0.2F, 0.6F}, {0.5F, 0.21F}, {0.8F, 0.6F}, {0.8F, 0.0F}, {1.0F, 0.0F}, {1.0F, 0.85F}, {0.9F, 1.06F}, {0.76F, 0.97F}, {0.5F, 0.61F},
         {0.24F, 0.97F}, {0.1F, 1.06F}, {0.0F, 0.85F}
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.1F, 0.0F, 1.0F}, {0.1F, 0.86F, 1.0F}, {0.0F, 0.85F}},
         {{0.1F, 0.0F, 1.0F}, {0.2F, 0.0F}, {0.2F, 0.6F}, {0.1F, 0.86F, 1.0F}},
         {{0.0F, 0.85F}, {0.1F, 0.86F, 1.0F}, {0.1F, 1.06F}},
         {{0.1F, 0.86F, 1.0F}, {0.24F, 0.97F}, {0.1F, 1.06F}},
         {{0.1F, 0.86F, 1.0F}, {0.5F, 0.41F, 1.0F}, {0.5F, 0.61F}, {0.24F, 0.97F}},
         {{0.1F, 0.86F, 1.0F}, {0.2F, 0.6F}, {0.5F, 0.21F}, {0.5F, 0.41F, 1.0F}},
         {{0.5F, 0.41F, 1.0F}, {0.5F, 0.21F}, {0.8F, 0.6F}, {0.9F, 0.86F, 1.0F}},
         {{0.5F, 0.61F}, {0.5F, 0.41F, 1.0F}, {0.9F, 0.86F, 1.0F}, {0.76F, 0.97F}},
         {{0.76F, 0.97F}, {0.9F, 0.86F, 1.0F}, {0.9F, 1.06F}},
         {{0.9F, 0.86F, 1.0F}, {1.0F, 0.85F}, {0.9F, 1.06F}},
         {{0.8F, 0.0F}, {0.9F, 0.0F, 1.0F}, {0.9F, 0.86F, 1.0F}, {0.8F, 0.6F}},
         {{0.9F, 0.0F, 1.0F}, {1.0F, 0.0F}, {1.0F, 0.85F}, {0.9F, 0.86F, 1.0F}}
      }
   );
   private static final Scene.Glyph E = new Scene.Glyph(
      0.68F,
      new float[][]{
         {0.0F, 0.0F}, {0.56F, 0.0F}, {0.68F, 0.09F}, {0.58F, 0.19F}, {0.2F, 0.19F}, {0.2F, 0.4F}, {0.46F, 0.4F}, {0.57F, 0.5F}, {0.46F, 0.6F}, {0.2F, 0.6F}, {0.2F, 0.81F},
         {0.58F, 0.81F}, {0.68F, 0.9F}, {0.56F, 1.0F}, {0.1F, 1.0F}, {0.0F, 0.88F}
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.56F, 0.0F}, {0.55F, 0.095F, 1.0F}, {0.1F, 0.095F, 1.0F}},
         {{0.56F, 0.0F}, {0.68F, 0.09F}, {0.55F, 0.095F, 1.0F}},
         {{0.68F, 0.09F}, {0.58F, 0.19F}, {0.55F, 0.095F, 1.0F}},
         {{0.55F, 0.095F, 1.0F}, {0.58F, 0.19F}, {0.2F, 0.19F}, {0.1F, 0.095F, 1.0F}},
         {{0.0F, 0.0F}, {0.1F, 0.095F, 1.0F}, {0.1F, 0.905F, 1.0F}, {0.0F, 0.88F}},
         {{0.1F, 0.095F, 1.0F}, {0.2F, 0.19F}, {0.2F, 0.4F}, {0.1F, 0.5F, 1.0F}},
         {{0.1F, 0.5F, 1.0F}, {0.2F, 0.4F}, {0.46F, 0.4F}, {0.45F, 0.5F, 1.0F}},
         {{0.46F, 0.4F}, {0.57F, 0.5F}, {0.45F, 0.5F, 1.0F}},
         {{0.57F, 0.5F}, {0.46F, 0.6F}, {0.45F, 0.5F, 1.0F}},
         {{0.45F, 0.5F, 1.0F}, {0.46F, 0.6F}, {0.2F, 0.6F}, {0.1F, 0.5F, 1.0F}},
         {{0.1F, 0.5F, 1.0F}, {0.2F, 0.6F}, {0.2F, 0.81F}, {0.1F, 0.905F, 1.0F}},
         {{0.1F, 0.905F, 1.0F}, {0.2F, 0.81F}, {0.58F, 0.81F}, {0.55F, 0.905F, 1.0F}},
         {{0.58F, 0.81F}, {0.68F, 0.9F}, {0.55F, 0.905F, 1.0F}},
         {{0.68F, 0.9F}, {0.56F, 1.0F}, {0.55F, 0.905F, 1.0F}},
         {{0.55F, 0.905F, 1.0F}, {0.56F, 1.0F}, {0.1F, 1.0F}, {0.1F, 0.905F, 1.0F}},
         {{0.0F, 0.88F}, {0.1F, 0.905F, 1.0F}, {0.1F, 1.0F}}
      }
   );
   private static final Scene.Glyph T = new Scene.Glyph(
      0.84F,
      new float[][]{{0.32F, 0.0F}, {0.52F, 0.0F}, {0.52F, 0.8F}, {0.72F, 0.8F}, {0.84F, 0.91F}, {0.72F, 1.02F}, {0.12F, 1.02F}, {0.0F, 0.91F}, {0.12F, 0.8F}, {0.32F, 0.8F}},
      new float[][][]{
         {{0.32F, 0.0F}, {0.42F, 0.0F, 1.0F}, {0.42F, 0.91F, 1.0F}, {0.32F, 0.8F}},
         {{0.42F, 0.0F, 1.0F}, {0.52F, 0.0F}, {0.52F, 0.8F}, {0.42F, 0.91F, 1.0F}},
         {{0.42F, 0.91F, 1.0F}, {0.52F, 0.8F}, {0.72F, 0.8F}, {0.71F, 0.91F, 1.0F}},
         {{0.72F, 0.8F}, {0.84F, 0.91F}, {0.71F, 0.91F, 1.0F}},
         {{0.84F, 0.91F}, {0.72F, 1.02F}, {0.71F, 0.91F, 1.0F}},
         {{0.71F, 0.91F, 1.0F}, {0.72F, 1.02F}, {0.12F, 1.02F}, {0.13F, 0.91F, 1.0F}},
         {{0.12F, 1.02F}, {0.0F, 0.91F}, {0.13F, 0.91F, 1.0F}},
         {{0.0F, 0.91F}, {0.12F, 0.8F}, {0.13F, 0.91F, 1.0F}},
         {{0.13F, 0.91F, 1.0F}, {0.12F, 0.8F}, {0.32F, 0.8F}, {0.42F, 0.91F, 1.0F}}
      }
   );
   private static final Scene.Glyph H = new Scene.Glyph(
      0.8F,
      new float[][]{
         {0.0F, 0.0F}, {0.2F, 0.0F}, {0.2F, 0.4F}, {0.6F, 0.4F}, {0.6F, 0.0F}, {0.8F, 0.0F}, {0.8F, 0.85F}, {0.72F, 1.06F}, {0.6F, 0.9F}, {0.6F, 0.6F}, {0.2F, 0.6F}, {0.2F, 0.9F},
         {0.08F, 1.06F}, {0.0F, 0.85F}
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.1F, 0.0F, 1.0F}, {0.1F, 0.87F, 1.0F}, {0.0F, 0.85F}},
         {{0.1F, 0.0F, 1.0F}, {0.2F, 0.0F}, {0.2F, 0.4F}, {0.1F, 0.5F, 1.0F}},
         {{0.1F, 0.5F, 1.0F}, {0.2F, 0.4F}, {0.6F, 0.4F}, {0.7F, 0.5F, 1.0F}},
         {{0.7F, 0.5F, 1.0F}, {0.6F, 0.6F}, {0.2F, 0.6F}, {0.1F, 0.5F, 1.0F}},
         {{0.1F, 0.5F, 1.0F}, {0.2F, 0.6F}, {0.2F, 0.9F}, {0.1F, 0.87F, 1.0F}},
         {{0.0F, 0.85F}, {0.1F, 0.87F, 1.0F}, {0.08F, 1.06F}},
         {{0.1F, 0.87F, 1.0F}, {0.2F, 0.9F}, {0.08F, 1.06F}},
         {{0.6F, 0.0F}, {0.7F, 0.0F, 1.0F}, {0.7F, 0.5F, 1.0F}, {0.6F, 0.4F}},
         {{0.7F, 0.0F, 1.0F}, {0.8F, 0.0F}, {0.8F, 0.85F}, {0.7F, 0.87F, 1.0F}},
         {{0.6F, 0.6F}, {0.7F, 0.5F, 1.0F}, {0.7F, 0.87F, 1.0F}, {0.6F, 0.9F}},
         {{0.6F, 0.9F}, {0.7F, 0.87F, 1.0F}, {0.72F, 1.06F}},
         {{0.7F, 0.87F, 1.0F}, {0.8F, 0.85F}, {0.72F, 1.06F}}
      }
   );
   private static final Scene.Glyph O = ring(
      0.84F,
      new float[][]{{0.2F, 0.0F}, {0.64F, 0.0F}, {0.84F, 0.2F}, {0.84F, 0.8F}, {0.64F, 1.0F}, {0.2F, 1.0F}, {0.0F, 0.8F}, {0.0F, 0.2F}},
      new float[][]{{0.24F, 0.1F}, {0.6F, 0.1F}, {0.74F, 0.24F}, {0.74F, 0.76F}, {0.6F, 0.9F}, {0.24F, 0.9F}, {0.1F, 0.76F}, {0.1F, 0.24F}},
      new float[][]{{0.28F, 0.2F}, {0.56F, 0.2F}, {0.64F, 0.28F}, {0.64F, 0.72F}, {0.56F, 0.8F}, {0.28F, 0.8F}, {0.2F, 0.72F}, {0.2F, 0.28F}}
   );
   private static final Scene.Glyph D = ring(
      0.8F,
      new float[][]{{0.0F, 0.0F}, {0.52F, 0.0F}, {0.8F, 0.26F}, {0.8F, 0.74F}, {0.52F, 1.0F}, {0.0F, 1.0F}},
      new float[][]{{0.1F, 0.1F}, {0.48F, 0.1F}, {0.7F, 0.3043F}, {0.7F, 0.6957F}, {0.48F, 0.9F}, {0.1F, 0.9F}},
      new float[][]{{0.2F, 0.2F}, {0.44F, 0.2F}, {0.6F, 0.3486F}, {0.6F, 0.6514F}, {0.44F, 0.8F}, {0.2F, 0.8F}}
   );
   private static final Scene.Glyph[] WORD = new Scene.Glyph[]{slim(M), slim(E), slim(T), slim(H), slim(O), slim(D)};
   private static final float[] POS = new float[WORD.length];
   private static final float GAP = 0.155F;

   /** Ein Buchstabe mit Loch: außen, Grat und innen mit gleich vielen Ecken, alle gegen den Uhrzeigersinn. */
   private static Scene.Glyph ring(float width, float[][] out, float[][] top, float[][] in) {
      int n = out.length;
      float[][][] faces = new float[n * 2][][];
      float[][] hole = new float[n][];

      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         float[] a = {top[i][0], top[i][1], 1.0F}, b = {top[j][0], top[j][1], 1.0F};
         faces[i] = new float[][]{out[i], out[j], b, a};
         faces[n + i] = new float[][]{a, b, in[j], in[i]};
         hole[i] = in[n - 1 - i];
      }

      return new Scene.Glyph(width, new float[][][]{out, hole}, faces);
   }

   /** Ein Stück einer geschliffenen Fläche: Ecken (x y z), dazu Helligkeit der Fläche, Mitte der ganzen Fläche und ein Zufallswert für den Aufbau. */
   private record Cell(float[][] p, float tone, float cx, float cy, float lot, int face) {
   }

   private static final Cell[][] CELLS = new Cell[WORD.length][];
   /** Kanten zwischen den Flächen: Anfang, Ende (x y z). */
   private static final float[][][] RIDGES = new float[WORD.length][][];

   /** Ein Kristall am Boden: Ort, Höhe, Dicke, Neigung nach rechts und nach hinten, Zufall, fern 0 bis 1. Hinten zuerst. */
   private static final float[][] STONES;
   /** Das Eis: Ecken der Dreiecke (x z) mal drei, Helligkeit, Zufall. */
   private static final float[][] ICE;
   private static final float[][] CRACKS;

   private CrystalScene() {
   }

   private static int mix(int a, int b, float t) {
      return Draw.mix(a | 0xFF000000, b | 0xFF000000, t);
   }

   private static int al(int c, float a) {
      return Draw.fade(c | 0xFF000000, a);
   }

   private static float cl(double x) {
      return Scene.cl(x);
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   /** Die Hauptfarbe, hell und dunkel. So passt das Bild zu jeder Farbe, die jemand aussucht. */
   private static int on() {
      return Theme.on();
   }

   /** Gemischt ist das Bild in Blau wie Eis. Hier wird daraus derselbe Farbton wie bei der gewählten Farbe. */
   private static int ice(int c) {
      return Theme.ice(c);
   }

   static void paint(Scene s) {
      Draw d = s.d;
      boolean title = s.light >= 0.0F;
      float glow = title ? lerp(0.5F, 1.0F, s.light) : 0.2F * s.wake + 0.8F * s.sun;
      float hz = s.midY + s.sinP / s.cosP * s.foc;
      sky(s, d, hz, glow);
      ice(s, d, hz, glow);
      stones(s, glow, title, false);
      s.base = s.midY;
      if (s.word) {
         mirror(s, glow, title);
         letters(s, glow, title);
         float[] f = s.view(0.0F, 0.0F, 0.0F);
         if (f[2] > 0.1F) {
            s.base = s.sy(f);
         }
      }

      stones(s, glow, title, true);
      if (s.dust) {
         dust(s, glow);
      }

      if (s.vignette) {
         d.ellipse(
            d.w / 2.0F, d.h * 0.52F, d.w * 0.74F, d.w * 0.74F, new float[]{d.h * 0.45F / (d.w * 0.74F), 0.75F, 1.0F}, new int[]{al(ice(0x02060B), 0.0F), al(ice(0x02060B), 0.3F), al(ice(0x02060B), 0.74F)}
         );
      }

      float dark = title ? 0.0F : 1.0F - Scene.ss(Scene.seg(s.p, 0.0F, 0.07F));
      if (dark > 0.0F) {
         d.rect(0.0F, 0.0F, d.w, d.h, al(ice(0x02060B), dark));
      }
   }

   private static void sky(Scene s, Draw d, float hz, float glow) {
      int on = on();
      int top = mix(ice(0x02050A), mix(ice(0x050B14), on, 0.02F), glow);
      int high = mix(ice(0x040910), mix(ice(0x081521), on, 0.07F), glow);
      int low = mix(ice(0x07111B), mix(ice(0x0E2536), on, 0.16F), glow);
      int rim = mix(ice(0x0C1E2C), mix(ice(0x1A4458), on, 0.34F), glow);
      float h = Math.max(1.0F, hz);
      d.gradV(0.0F, Math.min(0.0F, hz - h), d.w, h * 0.42F, top, high);
      d.gradV(0.0F, h * 0.42F, d.w, h * 0.34F, high, low);
      d.gradV(0.0F, h * 0.76F, d.w, h * 0.24F + 2.0F, low, rim);
      float yaw = (float)Math.atan2(s.sinY, s.cosY);

      // Sterne
      for (int i = 0; i < 210; i++) {
         float a = (Scene.rnd(i) - 0.5F) * 3.6F - yaw;
         float e = 0.03F + Scene.rnd(i + 300) * 0.62F;
         if (Math.abs(a) < 1.2F) {
            float x = d.w / 2.0F + (float)Math.tan(a) * s.foc;
            float y = s.midY - ((float)Math.tan(e) / (float)Math.cos(a) - s.sinP / s.cosP) * s.foc;
            if (x > -3.0F && x < d.w + 3.0F && y > -3.0F && y < hz) {
               float b = Scene.rnd(i + 600);
               float t = (0.2F + 0.8F * b * b) * (0.72F + 0.28F * (float)Math.sin(s.time * (1.0 + b * 1.6) + i)) * (0.35F + 0.65F * s.wake) * cl((hz - y) / (d.h * 0.12F));
               float r = (0.4F + 0.75F * b * b) * Math.max(1.0F, s.k);
               int c = al(i % 3 == 0 ? mix(on, 0xFFFFFF, 0.55F) : ice(0xF4FAFF), t);
               d.rect(x - r, y - r, r * 2.0F, r * 2.0F, c);
               if (b > 0.9F) {
                  // Die hellsten funkeln wie geschliffen
                  float q = r * 4.2F;
                  d.rect(x - q, y - r * 0.22F, q * 2.0F, r * 0.44F, Draw.fade(c, 0.34F));
                  d.rect(x - r * 0.22F, y - q, r * 0.44F, q * 2.0F, Draw.fade(c, 0.34F));
               }
            }
         }
      }

      // Polarlicht: wenige, lange Vorhänge in derselben Farbe
      for (int b = 0; b < 3; b++) {
         int c = mix(on, b == 1 ? 0xFFFFFF : (b == 0 ? ice(0x1FA98F) : ice(0x2A6BD8)), b == 1 ? 0.25F : 0.3F);
         float base = hz * (0.5F + 0.15F * b);
         float tall = hz * (0.44F + 0.06F * b);
         float px = 0.0F, py = 0.0F, pa = 0.0F, pt = 0.0F;

         for (int i = 0; i <= 44; i++) {
            float u = i / 44.0F;
            float x = -0.08F * d.w + u * 1.16F * d.w;
            double q = u * (3.6 + b) + s.time * (0.08 + 0.03 * b) + b * 2.1 - yaw * 1.4;
            float y = base + (float)(Math.sin(q) * 0.1 + Math.sin(q * 2.3 + 1.0) * 0.045) * hz;
            float ray = 0.72F + 0.28F * (float)Math.sin(q * 13.0 + s.time * 0.5);
            float a = (0.11F + 0.1F * (float)Math.sin(q * 1.7 + b)) * ray * (0.3F + 0.7F * glow) * s.wake * (float)Math.sin(Math.PI * cl(u));
            float t = tall * (0.7F + 0.3F * ray);
            if (i > 0) {
               int l = al(c, Math.max(0.0F, pa)), r = al(c, Math.max(0.0F, a)), z = c & 0xFFFFFF;
               d.quad(px, py, l, x, y, r, x, y - t, z, px, py - pt, z);
               d.quad(px, py, l, x, y, r, x, y + tall * 0.12F, z, px, py + tall * 0.12F, z);
            }

            px = x;
            py = y;
            pa = a;
            pt = t;
         }
      }

      // Das Leuchten hinter dem Wort
      float cx = d.w / 2.0F - (float)Math.tan(Math.max(-1.3F, Math.min(1.3F, yaw))) * s.foc;
      d.ellipse(cx, hz, d.w * 0.8F, hz * 0.9F, new float[]{0.0F, 0.45F, 1.0F}, new int[]{al(on, 0.26F * glow), al(on, 0.1F * glow), al(on, 0.0F)});
      d.ellipse(
         cx, hz, d.w * 0.44F, hz * 0.4F, new float[]{0.0F, 0.4F, 1.0F}, new int[]{al(mix(on, 0xFFFFFF, 0.5F), 0.36F * glow), al(mix(on, 0xFFFFFF, 0.2F), 0.13F * glow), al(on, 0.0F)}
      );
   }

   /** Der Boden: gebrochenes Eis aus großen Flächen, mit Rissen und dem Widerschein vom Himmel. */
   private static void ice(Scene s, Draw d, float hz, float glow) {
      int on = on();
      int far = mix(ice(0x0A1822), mix(ice(0x173A4C), on, 0.22F), glow), near = mix(ice(0x03070B), ice(0x050D14), glow);
      d.gradV(0.0F, hz, d.w, (d.h - hz) * 0.35F, far, mix(far, near, 0.72F));
      d.gradV(0.0F, hz + (d.h - hz) * 0.35F, d.w, (d.h - hz) * 0.65F + 1.0F, mix(far, near, 0.72F), near);

      for (float[] t : ICE) {
         float mx = (t[0] + t[2] + t[4]) / 3.0F, mz = (t[1] + t[3] + t[5]) / 3.0F;
         float away = cl((mz - s.camZ) / 15.0F);
         if (mz < s.camZ + 0.1F) {
            continue;
         }

         // Nah am Wort liegt mehr Licht auf dem Eis
         float shine = (float)Math.exp(-(mx * mx * 0.16F + (mz + 0.6F) * (mz + 0.6F) * 0.3F));
         float wave = 0.5F + 0.5F * (float)Math.sin(s.time * 0.5 + t[7] * 6.28F);
         float a = (0.05F + 0.16F * t[6] + 0.14F * shine * t[6] + 0.03F * wave) * glow * (1.0F - 0.75F * away);
         if (a > 0.01F) {
            int c = al(mix(on, 0xFFFFFF, 0.1F + 0.3F * t[6] * shine), a);
            s.poly(new float[][]{{t[0], 0.0F, t[1]}, {t[2], 0.0F, t[3]}, {t[4], 0.0F, t[5]}}, new int[]{c, c, c});
         }
      }

      for (float[] c : CRACKS) {
         float z = (c[1] + c[3]) / 2.0F;
         float a = c[4] * (0.1F + 0.3F * glow) * s.wake * cl(1.2F - (z - s.camZ) / 11.0F);
         s.edge(c[0], 0.002F, c[1], c[2], 0.002F, c[3], al(mix(on, 0xFFFFFF, 0.6F), a), 1.1F);
      }

      float[] v = s.view(0.0F, 0.0F, -0.1F);
      if (v[2] > 0.2F) {
         float y = s.sy(v);
         d.ellipse(s.sx(v), y, d.w * 0.46F, d.w * 0.07F, new float[]{0.0F, 0.4F, 1.0F}, new int[]{al(mix(on, 0xFFFFFF, 0.3F), 0.24F * glow), al(on, 0.1F * glow), al(on, 0.0F)});
      }
   }

   private static void stones(Scene s, float glow, boolean title, boolean front) {
      for (int i = 0; i < STONES.length; i++) {
         float[] t = STONES[i];
         if (t[1] < -0.25F != front) {
            continue;
         }

         float up = title ? 1.0F : Scene.out(Scene.seg(s.p, 0.3F + 0.22F * t[6], 0.66F + 0.22F * t[6]));
         if (up > 0.01F) {
            stone(s, t, up, glow, i);
         }
      }
   }

   /** Ein Kristall in 3D: sechs Seiten und eine schiefe Spitze. Nur was zur Kamera zeigt, wird gemalt. */
   private static void stone(Scene s, float[] t, float up, float glow, int id) {
      int on = on();
      float h = t[2] * up, r = t[3] * (0.4F + 0.6F * up);
      float ax = t[4], az = t[5], q = (float)Math.sqrt(ax * ax + 1.0F + az * az);
      ax /= q;
      float ay = 1.0F / q;
      az /= q;
      // Zwei Richtungen quer zum Kristall
      float ux = ay, uy = -ax, uz = 0.0F, uq = (float)Math.sqrt(ux * ux + uy * uy);
      ux /= uq;
      uy /= uq;
      float vx = ay * uz - az * uy, vy = az * ux - ax * uz, vz = ax * uy - ay * ux;
      float[][] low = new float[6][], high = new float[6][];
      float turn = t[6] * 6.28F;

      for (int i = 0; i < 6; i++) {
         float a = turn + i * 1.0472F + 0.22F * (float)Math.sin(t[6] * 40.0F + i * 2.6F);
         float c = (float)Math.cos(a) * r, e = (float)Math.sin(a) * r;
         float top = h * (0.66F + 0.1F * (float)Math.sin(t[6] * 90.0F + i * 1.9F));
         low[i] = new float[]{t[0] + ux * c + vx * e - ax * 0.06F, uy * c + vy * e - 0.06F, t[1] + uz * c + vz * e - az * 0.06F};
         high[i] = new float[]{t[0] + (ux * c + vx * e) * 0.9F + ax * top, (uy * c + vy * e) * 0.9F + ay * top, t[1] + (uz * c + vz * e) * 0.9F + az * top};
      }

      float lean = 0.34F * r;
      float[] tip = new float[]{t[0] + ax * h + lean * (float)Math.cos(turn), ay * h, t[1] + az * h + lean * (float)Math.sin(turn)};
      int haze = mix(ice(0x0A1822), mix(ice(0x1B4358), on, 0.28F), glow);
      float fog = t[7] * 0.86F;
      float pulse = 0.5F + 0.5F * (float)Math.sin(s.time * 0.6 + id * 1.7);
      float lit = (0.08F + 0.16F * pulse) * glow;
      int line = mix(on, 0xFFFFFF, 0.62F);

      for (int i = 0; i < 6; i++) {
         int j = (i + 1) % 6;
         float side = tone(low[i], low[j], high[j], s);
         float cap = tone(high[i], high[j], tip, s);
         if (side > -1.0F) {
            int foot = mix(Theme.facet(on, 0.2F * glow * (0.4F + side) + lit * 0.5F), haze, Math.min(1.0F, fog + 0.1F));
            int head = mix(Theme.facet(on, Math.min(1.0F, (0.12F + 0.74F * side) * (0.35F + 0.65F * glow) + lit)), haze, fog);
            s.poly(new float[][]{low[i], low[j], high[j], high[i]}, new int[]{foot, foot, head, head});
            s.edge(low[i][0], low[i][1], low[i][2], high[i][0], high[i][1], high[i][2], al(line, 0.05F * glow * (1.0F - fog)), 1.0F);
         }

         if (cap > -1.0F) {
            int one = mix(Theme.facet(on, Math.min(1.0F, (0.2F + 0.8F * cap) * (0.35F + 0.65F * glow) + lit)), haze, fog);
            int two = mix(mix(one, 0xFFFFFF, 0.22F * glow), haze, fog);
            s.poly(new float[][]{high[i], high[j], tip}, new int[]{one, one, two});
            int e = al(line, 0.34F * glow * (1.0F - fog) * (0.4F + 0.6F * Math.max(cap, 0.0F)));
            s.edge(high[i][0], high[i][1], high[i][2], tip[0], tip[1], tip[2], e, 1.1F);
            s.edge(high[i][0], high[i][1], high[i][2], high[j][0], high[j][1], high[j][2], Draw.fade(e, 0.7F), 1.0F);
         }
      }
   }

   /** Wie hell diese Fläche ist, von 0 bis 1. Kleiner als -1, wenn sie von der Kamera weg zeigt. */
   private static float tone(float[] a, float[] b, float[] c, Scene s) {
      float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
      float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
      float n = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (n < 1.0E-7F) {
         return -2.0F;
      }

      float see = nx * (s.camX - a[0]) + ny * (s.camY - a[1]) + nz * (s.camZ - a[2]);
      // Die Ecken laufen gegen den Uhrzeigersinn von oben gesehen, darum zeigt die Senkrechte nach innen
      if (see > 0.0F) {
         return -2.0F;
      }

      return cl((-nx * -0.52F + -ny * 0.56F + -nz * -0.64F) / n);
   }

   private static float lit(Scene s, float x, float y) {
      float v = (x + (y - 0.5F) * 0.5F - s.lightX) / 0.3F;
      return (float)Math.exp(-v * v);
   }

   /** Wie weit der Buchstabe li schon zusammengesetzt ist. Jede Fläche kommt ein wenig später oder früher. */
   private static float ready(Scene s, boolean title, int li, float lot) {
      if (title) {
         return 1.0F;
      }

      float from = 0.05F + 0.055F * li + 0.1F * lot;
      return Scene.out(Scene.seg(s.p, from, from + 0.16F));
   }

   private static void mirror(Scene s, float glow, boolean title) {
      int on = on();

      for (int li = 0; li < WORD.length; li++) {
         float ox = POS[li];

         for (Cell c : CELLS[li]) {
            float k = ready(s, title, li, c.lot);
            if (k < 0.9F) {
               continue;
            }

            float[][] w = new float[c.p.length][];
            int[] co = new int[c.p.length];

            for (int i = 0; i < w.length; i++) {
               float[] p = c.p[i];
               w[i] = new float[]{ox + p[0], -p[1], p[2]};
               co[i] = al(Theme.facet(on, 0.3F + 0.5F * c.tone), 0.3F * glow * (k - 0.9F) * 10.0F * (float)Math.pow(1.0F - cl(p[1] / 1.1F), 1.6));
            }

            s.poly(w, co);
         }
      }
   }

   private static void letters(Scene s, float glow, boolean title) {
      int on = on();
      Integer[] order = new Integer[WORD.length];
      Arrays.setAll(order, i -> i);
      Arrays.sort(order, (a, b) -> Float.compare(Math.abs(POS[b] + WORD[b].width() / 2.0F - s.camX), Math.abs(POS[a] + WORD[a].width() / 2.0F - s.camX)));

      s.end(POS[WORD.length - 1] + WORD[WORD.length - 1].width(), 1.0F);

      for (int li : order) {
         Scene.Glyph g = WORD[li];
         float ox = POS[li];
         float whole = ready(s, title, li, 1.0F);
         if (whole > 0.5F) {
            sides(s, g, ox, glow, (whole - 0.5F) * 2.0F);
         }

         for (Cell c : CELLS[li]) {
            float k = ready(s, title, li, c.lot);
            if (k <= 0.001F) {
               continue;
            }

            float away = 1.0F - k;
            // Die Splitter kommen von allen Seiten angeflogen und drehen sich dabei
            float dx = (c.lot - 0.5F) * 2.6F * away, dy = (c.lot * 7.0F % 1.0F - 0.2F) * 1.9F * away, dz = (-0.5F - (c.lot * 13.0F % 1.0F)) * 1.5F * away;
            float turn = away * (c.lot - 0.5F) * 9.0F, co = (float)Math.cos(turn) * (0.35F + 0.65F * k), si = (float)Math.sin(turn) * (0.35F + 0.65F * k);
            float[][] w = new float[c.p.length][];
            int[] col = new int[c.p.length];
            float flash = title ? 0.0F : (float)Math.exp(-Math.pow((k - 0.96F) / 0.05F, 2.0)) * 0.5F;

            for (int i = 0; i < w.length; i++) {
               float[] p = c.p[i];
               float x = p[0], y = p[1];
               if (away > 0.0F) {
                  float rx = x - c.cx, ry = y - c.cy;
                  x = c.cx + rx * co - ry * si + dx;
                  y = c.cy + rx * si + ry * co + dy;
               }

               w[i] = new float[]{ox + x, y, p[2] + dz};
               col[i] = al(front(s, on, ox + p[0], p[1], c.tone, glow, flash), Math.min(1.0F, k * 2.0F));
            }

            s.poly(w, col);
         }

         if (whole > 0.9F) {
            float a = (whole - 0.9F) * 10.0F;

            for (float[] e : RIDGES[li]) {
               float shine = lit(s, ox + (e[0] + e[3]) / 2.0F, (e[1] + e[4]) / 2.0F);
               s.edge(
                  ox + e[0], e[1], e[2], ox + e[3], e[4], e[5], al(mix(on, 0xFFFFFF, 0.55F + 0.45F * shine), a * (0.12F + 0.3F * glow + 0.5F * shine)), 1.0F + 0.7F * shine
               );
            }
         }
      }
   }

   private static int front(Scene s, int on, float x, float y, float tone, float glow, float flash) {
      float h = cl(y / 1.05F);
      float v = (0.1F + 0.62F * tone + 0.3F * h * tone + 0.12F * h) * (0.3F + 0.7F * glow);
      // Von innen leuchtet es unten ein wenig heller, wie Licht im Eis
      v += 0.1F * glow * (float)Math.exp(-h * h * 9.0F);
      return Theme.facet(on, Math.min(1.0F, v + 0.55F * lit(s, x, y) + flash));
   }

   /** Die Dicke der Buchstaben: nur die Seiten, die man von hier aus sieht. */
   private static void sides(Scene s, Scene.Glyph g, float ox, float glow, float a) {
      int on = on();
      List<float[]> all = new ArrayList<>();

      for (float[][] o : g.outline()) {
         for (int i = 0; i < o.length; i++) {
            float[] p = o[i], q = o[(i + 1) % o.length];
            float nx = q[1] - p[1], ny = p[0] - q[0], len = (float)Math.hypot(nx, ny);
            float vx = s.camX - ox - (p[0] + q[0]) / 2.0F, vy = s.camY - (p[1] + q[1]) / 2.0F;
            if (len > 1.0E-5F && nx * vx + ny * vy > 0.0F) {
               all.add(new float[]{vx * vx + vy * vy, p[0], p[1], q[0], q[1], ny / len});
            }
         }
      }

      all.sort((p, q) -> Float.compare(q[0], p[0]));

      for (float[] e : all) {
         int near = al(Theme.facet(on, (0.16F + 0.3F * (0.5F + 0.5F * e[5])) * (0.3F + 0.7F * glow)), a), back = al(Theme.facet(on, 0.05F), a);
         s.poly(new float[][]{{ox + e[1], e[2], 0.0F}, {ox + e[3], e[4], 0.0F}, {ox + e[3], e[4], DEPTH}, {ox + e[1], e[2], DEPTH}}, new int[]{near, near, back, back});
      }
   }

   /** Glitzer in der Luft: kleine Eiskristalle, die langsam sinken und beim Drehen aufblitzen. */
   private static void dust(Scene s, float glow) {
      int on = on();

      for (int i = 0; i < 130; i++) {
         float z = -4.6F + Scene.rnd(i) * 7.6F;
         float fall = 0.03F + 0.05F * Scene.rnd(i + 20);
         float y = 2.3F - (float)((Scene.rnd(i + 50) * 2.4F + s.time * fall) % 2.4);
         float x = (Scene.rnd(i + 90) - 0.5F) * 9.0F + 0.18F * (float)Math.sin(s.time * (0.3 + 0.3 * Scene.rnd(i + 7)) + i);
         float[] v = s.view(x, y, z);
         if (v[2] < 0.35F) {
            continue;
         }

         float turn = (float)Math.sin(s.time * (0.8 + 1.6 * Scene.rnd(i + 3)) + i * 2.0);
         float a = (0.1F + 0.75F * turn * turn * turn * turn) * s.wake * (0.35F + 0.65F * glow) * Math.min(1.0F, v[2] * 0.6F);
         float r = (1.0F + 2.4F / v[2]) * 0.62F * Math.max(1.0F, s.k), px = s.sx(v), py = s.sy(v);
         int c = al(mix(on, 0xFFFFFF, 0.45F + 0.55F * turn * turn), a);
         float wide = r * (0.35F + 0.65F * Math.abs(turn));
         s.d.poly(c, px - wide, py, px, py - r * 1.3F, px + wide, py, px, py + r * 1.3F);
      }
   }

   static {
      float x = 0.0F;

      for (int i = 0; i < WORD.length; i++) {
         POS[i] = x;
         x += WORD[i].width() + GAP;
      }

      for (int i = 0; i < POS.length; i++) {
         POS[i] -= (x - GAP) / 2.0F;
      }

      for (int li = 0; li < WORD.length; li++) {
         CELLS[li] = cells(WORD[li], li);
         RIDGES[li] = ridges(WORD[li]);
      }

      Random r = new Random(41L);
      List<float[]> stones = new ArrayList<>();

      // Ganz hinten ein Kamm aus riesigen Kristallen im Dunst
      for (int i = 0; i < 46; i++) {
         float a = (i + r.nextFloat()) / 46.0F * 2.0F - 1.0F;
         stones.add(new float[]{a * 15.0F, 11.0F + 5.0F * r.nextFloat(), 1.2F + 2.9F * r.nextFloat() * (0.5F + 0.5F * Math.abs(a)), 0.35F + 0.3F * r.nextFloat(), a * 0.3F + (r.nextFloat() - 0.5F) * 0.4F, 0.0F, r.nextFloat(), 0.86F});
      }

      // Hinter dem Wort eine Krone, zur Mitte hin niedriger
      for (int i = 0; i < 17; i++) {
         float a = (i + 0.5F + (r.nextFloat() - 0.5F) * 0.7F) / 17.0F * 2.0F - 1.0F;
         float b = Math.abs(a);
         stones.add(new float[]{a * 5.4F, 2.4F + 2.0F * r.nextFloat(), 0.9F + 1.6F * b + 0.5F * r.nextFloat(), 0.2F + 0.12F * r.nextFloat(), a * 0.5F + (r.nextFloat() - 0.5F) * 0.22F, 0.05F, r.nextFloat(), 0.36F});
      }

      // Gruppen links und rechts neben dem Wort und vorn in den Ecken
      for (int side = -1; side <= 1; side += 2) {
         for (int k = 0; k < 3; k++) {
            float gx = side * (k == 0 ? 2.75F : (k == 1 ? 3.7F : 2.35F)), gz = k == 0 ? 0.45F : (k == 1 ? -0.6F : -1.75F), size = k == 0 ? 1.2F : (k == 1 ? 1.1F : 0.46F);

            for (int i = 0; i < 7; i++) {
               float a = r.nextFloat() * 6.28F, q = (i == 0 ? 0.0F : 0.16F + 0.3F * r.nextFloat()) * size, h = size * (i == 0 ? 1.0F : 0.3F + 0.45F * r.nextFloat());
               float ox = (float)Math.cos(a) * q, oz = (float)Math.sin(a) * q * 0.7F;
               stones.add(new float[]{gx + ox, gz + oz, h, h * 0.13F + 0.03F, ox * 1.1F / size + (i == 0 ? side * 0.1F : 0.0F), oz * 0.8F / size, r.nextFloat(), k == 0 ? 0.1F : 0.0F});
            }
         }
      }

      stones.sort((a, b) -> Float.compare(b[1], a[1]));
      STONES = stones.toArray(new float[0][]);

      List<float[]> ice = new ArrayList<>();
      int nx = 17, nz = 15;
      float[][][] g = new float[nx + 1][nz + 1][];

      for (int i = 0; i <= nx; i++) {
         for (int j = 0; j <= nz; j++) {
            g[i][j] = new float[]{-9.0F + 18.0F * i / nx + (r.nextFloat() - 0.5F) * 0.8F, -5.6F + 15.0F * j / nz + (r.nextFloat() - 0.5F) * 0.75F};
         }
      }

      for (int i = 0; i < nx; i++) {
         for (int j = 0; j < nz; j++) {
            float[] a = g[i][j], b = g[i + 1][j], c = g[i + 1][j + 1], e = g[i][j + 1];
            float[][][] two = (i + j & 1) == 0 ? new float[][][]{{a, b, c}, {a, c, e}} : new float[][][]{{a, b, e}, {b, c, e}};

            for (float[][] t : two) {
               float tone = r.nextFloat();
               ice.add(new float[]{t[0][0], t[0][1], t[1][0], t[1][1], t[2][0], t[2][1], tone * tone, r.nextFloat()});
            }
         }
      }

      ICE = ice.toArray(new float[0][]);
      List<float[]> cracks = new ArrayList<>();

      for (int i = 0; i < 15; i++) {
         float px = (r.nextFloat() - 0.5F) * 8.0F, pz = -4.4F + 5.4F * r.nextFloat(), dir = r.nextFloat() * 6.28F, a = 0.5F + 0.5F * r.nextFloat();
         int n = 9 + r.nextInt(9);

         for (int k = 0; k < n; k++) {
            float len = 0.12F + 0.26F * r.nextFloat(), qx = px + (float)Math.cos(dir) * len, qz = pz + (float)Math.sin(dir) * len;
            float fade = a * (1.0F - (float)k / n);
            cracks.add(new float[]{px, pz, qx, qz, fade});
            if (r.nextFloat() < 0.3F) {
               float b = dir + (r.nextBoolean() ? 0.9F : -0.9F);
               cracks.add(new float[]{qx, qz, qx + (float)Math.cos(b) * len * 1.3F, qz + (float)Math.sin(b) * len * 1.3F, fade * 0.6F});
            }

            dir += (r.nextFloat() - 0.5F) * 1.1F;
            px = qx;
            pz = qz;
         }
      }

      CRACKS = cracks.toArray(new float[0][]);
   }

   private static float depth(float[] p) {
      return p.length > 2 ? -RIDGE * p[2] : 0.0F;
   }

   /** Teilt die Flächen in kleine Stücke, damit Verlauf und Glanz weich laufen. Die Tiefe kommt aus der Ebene der Fläche. */
   private static Cell[] cells(Scene.Glyph g, int li) {
      List<Cell> out = new ArrayList<>();

      for (int k = 0; k < g.faces().length; k++) {
         float[][] f = g.faces()[k];
         float[] a = f[0], b = f[1], c = f[2];
         float ux = b[0] - a[0], uy = b[1] - a[1], uz = depth(b) - depth(a), vx = c[0] - a[0], vy = c[1] - a[1], vz = depth(c) - depth(a);
         float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
         float n = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
         // Zur Kamera hin ist z negativ
         if (nz > 0.0F) {
            n = -n;
         }

         float tone = cl((nx / n * -0.62F + ny / n * 0.6F + nz / n * -0.5F) * 0.82F + 0.16F);
         float x0 = 9.0F, x1 = -9.0F, y0 = 9.0F, y1 = -9.0F, mx = 0.0F, my = 0.0F;

         for (float[] p : f) {
            x0 = Math.min(x0, p[0]);
            x1 = Math.max(x1, p[0]);
            y0 = Math.min(y0, p[1]);
            y1 = Math.max(y1, p[1]);
            mx += p[0] / f.length;
            my += p[1] / f.length;
         }

         float lot = Scene.rnd(li * 31 + k * 7 + 5);
         int cols = Math.max(1, Math.round((x1 - x0) / 0.1F)), rows = Math.max(1, Math.round((y1 - y0) / 0.11F));

         for (int j = 0; j < rows; j++) {
            float[][] band = Scene.cutY(Scene.cutY(f, lerp(y0, y1, (float)j / rows), 1), lerp(y0, y1, (float)(j + 1) / rows), -1);
            if (band.length < 3) {
               continue;
            }

            for (int i = 0; i < cols; i++) {
               float[][] q = Scene.cutX(Scene.cutX(band, lerp(x0, x1, (float)i / cols), 1), lerp(x0, x1, (float)(i + 1) / cols), -1);
               if (q.length >= 3) {
                  float[][] p = new float[q.length][];

                  for (int m = 0; m < q.length; m++) {
                     p[m] = new float[]{q[m][0], q[m][1], Math.abs(nz) < 1.0E-6F ? 0.0F : depth(a) - (nx * (q[m][0] - a[0]) + ny * (q[m][1] - a[1])) / nz};
                  }

                  out.add(new Cell(p, tone, mx, my, lot, k));
               }
            }
         }
      }

      return out.toArray(new Cell[0]);
   }

   private static float[][] ridges(Scene.Glyph g) {
      List<float[]> out = new ArrayList<>();

      for (float[][] f : g.faces()) {
         for (int i = 0; i < f.length; i++) {
            float[] a = f[i], b = f[(i + 1) % f.length];
            boolean twice = false;

            for (float[] o : out) {
               twice |= o[0] == b[0] && o[1] == b[1] && o[3] == a[0] && o[4] == a[1];
            }

            if (!twice) {
               out.add(new float[]{a[0], a[1], depth(a), b[0], b[1], depth(b)});
            }
         }
      }

      return out.toArray(new float[0][]);
   }
}
