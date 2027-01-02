package methodclient.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import methodclient.render.Draw;
import methodclient.render.SkyDome;
import methodclient.render.Theme;
import methodclient.util.Perf;

/** Das Bild im Stil Allah: Dünen in der Abendsonne und der Name in goldenen Buchstaben. Kamera und Ablauf kommen von Scene. */
final class DesertScene {
   private static final Scene.Glyph A = new Scene.Glyph(
      0.92F,
      new float[][][]{
         {{0.0F, 0.0F}, {0.235F, 0.0F}, {0.2993F, 0.2F}, {0.6207F, 0.2F}, {0.685F, 0.0F}, {0.92F, 0.0F}, {0.59F, 1.0F}, {0.33F, 1.0F}},
         {{0.46F, 0.7F}, {0.5629F, 0.38F}, {0.3571F, 0.38F}}
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.235F, 0.0F}, {0.46F, 0.7F}, {0.46F, 1.0F}, {0.33F, 1.0F}},
         {{0.46F, 0.7F}, {0.685F, 0.0F}, {0.92F, 0.0F}, {0.59F, 1.0F}, {0.46F, 1.0F}},
         {{0.2993F, 0.2F}, {0.6207F, 0.2F}, {0.5629F, 0.38F}, {0.3571F, 0.38F}}
      }
   );
   private static final Scene.Glyph L = new Scene.Glyph(
      0.66F,
      new float[][][]{{{0.0F, 0.0F}, {0.66F, 0.0F}, {0.66F, 0.14F}, {0.59F, 0.21F}, {0.22F, 0.21F}, {0.22F, 1.0F}, {0.07F, 1.0F}, {0.0F, 0.93F}}},
      new float[][][]{
         {{0.0F, 0.0F}, {0.22F, 0.0F}, {0.22F, 1.0F}, {0.07F, 1.0F}, {0.0F, 0.93F}},
         {{0.22F, 0.0F}, {0.66F, 0.0F}, {0.66F, 0.14F}, {0.59F, 0.21F}, {0.22F, 0.21F}}
      }
   );
   private static final Scene.Glyph H = new Scene.Glyph(
      0.82F,
      new float[][][]{
         {
               {0.0F, 0.0F},
               {0.22F, 0.0F},
               {0.22F, 0.395F},
               {0.6F, 0.395F},
               {0.6F, 0.0F},
               {0.82F, 0.0F},
               {0.82F, 0.93F},
               {0.75F, 1.0F},
               {0.6F, 1.0F},
               {0.6F, 0.605F},
               {0.22F, 0.605F},
               {0.22F, 1.0F},
               {0.07F, 1.0F},
               {0.0F, 0.93F}
         }
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.22F, 0.0F}, {0.22F, 1.0F}, {0.07F, 1.0F}, {0.0F, 0.93F}},
         {{0.6F, 0.0F}, {0.82F, 0.0F}, {0.82F, 0.93F}, {0.75F, 1.0F}, {0.6F, 1.0F}},
         {{0.22F, 0.395F}, {0.6F, 0.395F}, {0.6F, 0.605F}, {0.22F, 0.605F}}
      }
   );
   private static final Scene.Glyph[] WORD = new Scene.Glyph[]{A, L, L, A, H};
   private static final float[] POS = new float[WORD.length];
   private static final float[] FS;
   private static final int[] FC;
   private static final float[] q = new float[12];
   private static int qn;
   private static final int[] col = new int[4];
   private static final SkyDome.Cache CACHE;
   private static Scene now;

   private DesertScene() {
   }

   private static int mix(int a, int b, float t) {
      return Draw.mix(a | 0xFF000000, b | 0xFF000000, t);
   }

   private static int al(int c, float a) {
      return Draw.fade(c | 0xFF000000, a);
   }

   private static int day(int night, int dawn) {
      return mix(night, dawn, now.sun);
   }

   private static int ramp(float y) {
      for (int i = 1; i < FS.length; i++) {
         if (y <= FS[i]) {
            return mix(FC[i - 1], FC[i], (y - FS[i - 1]) / (FS[i] - FS[i - 1]));
         }
      }

      return FC[4] | 0xFF000000;
   }

   static void paint(Scene scene) {
      now = scene;
      float yaw = (float)Math.atan2(now.sinY, now.cosY);
      float pit = (float)Math.atan2(now.sinP, now.cosP);
      float hz = now.midY + (float)Math.tan(pit) * now.foc;
      sky(yaw, pit);
      ground(hz);
      now.base = now.midY;
      if (now.word) {
         shadows();
         letters();
         drift();
         float[] f = now.view(0.0F, 0.0F, 0.0F);
         if (f[2] > 0.1F) {
            now.base = now.sy(f);
         }
      }

      if (now.dust) {
         blowing();
      }

      float[] v = now.view(0.0F, 0.08F, 0.4F);
      float hy = v[2] > 0.1F ? now.sy(v) : hz;
      if (now.sun > 0.0F) {
         now.d
            .ellipse(
               now.d.w / 2.0F,
               hy,
               now.d.w * 0.6F,
               now.d.w * 0.072F,
               new float[]{0.0F, 0.4F, 1.0F},
               new int[]{al(16171118, 0.2F * now.sun), al(16171118, 0.1F * now.sun), al(16171118, 0.0F)}
            );
      }

      if (now.vignette) {
         now.d
            .ellipse(
               now.d.w / 2.0F,
               now.d.h * 0.52F,
               now.d.w * 0.72F,
               now.d.w * 0.72F,
               new float[]{now.d.h * 0.45F / (now.d.w * 0.72F), 0.75F, 1.0F},
               new int[]{al(394243, 0.0F), al(394243, 0.34F), al(394243, 0.72F)}
            );
      }

      float dark = 1.0F - Scene.ss(Scene.seg(now.p, 0.0F, 0.07F));
      if (dark > 0.0F) {
         now.d.rect(0.0F, 0.0F, now.d.w, now.d.h, al(394243, dark));
      }
   }

   private static void sky(float yaw, float pit) {
      SkyDome.Look l = new SkyDome.Look();
      l.dawn = now.sun;
      l.night = (1.0F - now.sun) * (0.35F + 0.65F * now.wake);
      l.day = 0.0F;
      float el = now.light >= 0.0F ? Scene.lerp(-0.2F, 0.1F, now.light) : Scene.lerp(-0.13F, 0.115F, Scene.ss(Scene.seg(now.p, 0.46F, 0.86F)));
      l.sx = 0.0F;
      l.sy = (float)Math.sin(el);
      l.sz = (float)Math.cos(el);
      l.px = 1.0F / (now.foc * now.d.ratio);
      l.sun = 2.35F;
      l.time = now.time + 5.0;
      l.turn = 2.6F;
      l.clouds = 1.1F;
      l.peaks = 0.92F;
      l.style = Theme.SAND;
      l.mist = false;
      if (now.sun < 0.5F) {
         l.moon = 0.0F;
      }

      qn = 0;
      float m = 60.0F;
      long t = Perf.start();
      SkyDome.draw(l, (x, y, z, c) -> {
         float a = x * now.cosY - z * now.sinY;
         float b = x * now.sinY + z * now.cosY;
         int i = qn * 3;
         q[i] = a;
         q[i + 1] = y * now.cosP - b * now.sinP;
         q[i + 2] = b * now.cosP + y * now.sinP;
         col[qn++] = c;
         if (qn >= 4) {
            qn = 0;
            if (!(q[2] < 0.05F) && !(q[5] < 0.05F) && !(q[8] < 0.05F) && !(q[11] < 0.05F)) {
               float x0 = now.d.w / 2.0F + q[0] / q[2] * now.foc;
               float x1 = now.d.w / 2.0F + q[3] / q[5] * now.foc;
               float x2 = now.d.w / 2.0F + q[6] / q[8] * now.foc;
               float x3 = now.d.w / 2.0F + q[9] / q[11] * now.foc;
               if (!(Math.max(Math.max(x0, x1), Math.max(x2, x3)) < -m) && !(Math.min(Math.min(x0, x1), Math.min(x2, x3)) > now.d.w + m)) {
                  float y0 = now.midY - q[1] / q[2] * now.foc;
                  float y1 = now.midY - q[4] / q[5] * now.foc;
                  float y2 = now.midY - q[7] / q[8] * now.foc;
                  float y3 = now.midY - q[10] / q[11] * now.foc;
                  if (!(Math.max(Math.max(y0, y1), Math.max(y2, y3)) < -m) && !(Math.min(Math.min(y0, y1), Math.min(y2, y3)) > now.d.h + m)) {
                     now.d.quad(x0, y0, col[0], x1, y1, col[1], x2, y2, col[2], x3, y3, col[3]);
                  }
               }
            }
         }
      }, CACHE);
      Perf.end(5, t);
   }

   private static void ground(float hz) {
      float top = hz + (float)Math.tan(0.045) * now.foc;
      float mid = hz + (float)Math.tan(0.1) * now.foc;
      float h = now.d.h - mid;
      int a = day(1843510, 10774575) | 0xFF000000;
      int b = day(1382956, 7225885);
      int c = day(856093, 3809809);
      int e = day(461072, 1641991);
      now.d.gradV(0.0F, top, now.d.w, mid - top, a & 16777215, a);
      if (h > 0.0F) {
         now.d.gradV(0.0F, mid, now.d.w, h * 0.25F, a, b);
         now.d.gradV(0.0F, mid + h * 0.25F, now.d.w, h * 0.42F, b, c);
         now.d.gradV(0.0F, mid + h * 0.67F, now.d.w, h * 0.33F + 1.0F, c, e);
      }

      for (int i = 0; i < 46; i++) {
         float z = -6.0F + i * 0.27F;
         float[] prev = null;

         for (int j = 0; j <= 44; j++) {
            float x = -6.6F + j * 0.3F;
            float[] v = now.view(x, 0.004F, z + 0.1F * (float)Math.sin(x * 2.1 + i * 0.9) + 0.05F * (float)Math.sin(x * 5.3 + i * 2.3));
            if (!(v[2] < 0.12F) && !(v[2] > 9.0F)) {
               float X = now.sx(v);
               float Y = now.sy(v);
               if (prev != null && X > -40.0F && X < now.d.w + 40.0F && Y < now.d.h + 20.0F) {
                  float s = (0.05F + 0.16F * now.sun) * now.wake * Scene.cl(1.25F - v[2] / 8.0F) * (0.4F + 0.6F * Scene.rnd(i * 50 + j));
                  now.d.line(prev[0], prev[1], X, Y, Math.min(2.0F, 0.5F + 1.0F / v[2]) * now.k * 1.2F, al(day(9278382, 16766354), s));
               }

               prev = new float[]{X, Y};
            } else {
               prev = null;
            }
         }
      }
   }

   private static void shadows() {
      if (!(now.sun < 0.02F)) {
         for (int li = 0; li < WORD.length; li++) {
            for (float[][] f : WORD[li].faces()) {
               float ox = POS[li];
               float y0 = 9.0F;
               float y1 = -9.0F;

               for (float[] v : f) {
                  y0 = Math.min(y0, v[1]);
                  y1 = Math.max(y1, v[1]);
               }

               int n = Math.max(1, Math.round((y1 - y0) / 0.1F));

               for (int i = 0; i < n; i++) {
                  float[][] c = Scene.cutY(Scene.cutY(f, Scene.lerp(y0, y1, (float)i / n), 1), Scene.lerp(y0, y1, (float)(i + 1) / n), -1);
                  if (c.length >= 3) {
                     float[][] w = new float[c.length][];
                     int[] co = new int[c.length];

                     for (int j = 0; j < c.length; j++) {
                        w[j] = new float[]{(ox + c[j][0]) * (1.0F + 0.13F * c[j][1]), 0.002F, -0.02F - c[j][1] * 3.1F};
                        co[j] = al(1313284, 0.78F * now.sun * (float)Math.pow(1.0F - Scene.cl(c[j][1]), 0.9));
                     }

                     now.poly(w, co);
                  }
               }
            }
         }
      }
   }

   private static float lit(float x, float y) {
      float v = (x + (y - 0.5F) * 0.35F - now.lightX) / 0.42F;
      return (float)Math.exp(-v * v);
   }

   private static void letters() {
      Integer[] order = new Integer[]{0, 1, 2, 3, 4};
      Arrays.sort(
         order, (axx, bxx) -> Float.compare(Math.abs(POS[bxx] + WORD[bxx].width() / 2.0F - now.camX), Math.abs(POS[axx] + WORD[axx].width() / 2.0F - now.camX))
      );
      Integer[] var2 = order;
      int var3 = var2.length;

      for (int var4 = 0; var4 < var3; var4++) {
         int li = var2[var4];
         Scene.Glyph g = WORD[li];
         float ox = POS[li];
         List<float[]> sides = new ArrayList<>();

         for (float[][] o : g.outline()) {
            for (int i = 0; i < o.length; i++) {
               float[] a = o[i];
               float[] b = o[(i + 1) % o.length];
               float nx = b[1] - a[1];
               float ny = a[0] - b[0];
               float len = (float)Math.hypot(nx, ny);
               float vx = now.camX - ox - (a[0] + b[0]) / 2.0F;
               float vy = now.camY - (a[1] + b[1]) / 2.0F;
               if (len > 1.0E-5F && nx * vx + ny * vy > 0.0F) {
                  sides.add(new float[]{vx * vx + vy * vy, a[0], a[1], b[0], b[1], ny / len});
               }
            }
         }

         sides.sort((axx, bxx) -> Float.compare(bxx[0], axx[0]));

         for (float[] s : sides) {
            int dark = day(mix(854799, 2301995, 0.5F + 0.5F * s[5]), mix(3810063, 7029530, 0.5F + 0.5F * s[5]));

            for (int i = 0; i < 6; i++) {
               float t = i / 6.0F;
               float u = (i + 1) / 6.0F;
               int c0 = side(dark, t);
               int c1 = side(dark, u);
               now.poly(
                  new float[][]{{ox + s[1], s[2], t * 0.3F}, {ox + s[3], s[4], t * 0.3F}, {ox + s[3], s[4], u * 0.3F}, {ox + s[1], s[2], u * 0.3F}},
                  new int[]{c0, c0, c1, c1}
               );
            }
         }

         for (float[][] f : g.faces()) {
            float x0 = 9.0F;
            float x1 = -9.0F;
            float y0 = 9.0F;
            float y1 = -9.0F;

            for (float[] v : f) {
               x0 = Math.min(x0, v[0]);
               x1 = Math.max(x1, v[0]);
               y0 = Math.min(y0, v[1]);
               y1 = Math.max(y1, v[1]);
            }

            int nx = Math.max(2, Math.round((x1 - x0) / 0.07F));
            int ny = Math.max(2, Math.round((y1 - y0) / 0.11F));

            for (int j = 0; j < ny; j++) {
               float[][] band = Scene.cutY(Scene.cutY(f, Scene.lerp(y0, y1, (float)j / ny), 1), Scene.lerp(y0, y1, (float)(j + 1) / ny), -1);
               if (band.length >= 3) {
                  for (int i = 0; i < nx; i++) {
                     float[][] c = Scene.cutX(Scene.cutX(band, Scene.lerp(x0, x1, (float)i / nx), 1), Scene.lerp(x0, x1, (float)(i + 1) / nx), -1);
                     if (c.length >= 3) {
                        float[][] w = new float[c.length][];
                        int[] co = new int[c.length];

                        for (int m = 0; m < c.length; m++) {
                           w[m] = new float[]{ox + c[m][0], c[m][1], 0.0F};
                           co[m] = front(ox + c[m][0], c[m][1]);
                        }

                        now.poly(w, co);
                     }
                  }
               }
            }
         }

         for (float[][] o : g.outline()) {
            for (int i = 0; i < o.length; i++) {
               float[] a = o[i];
               float[] b = o[(i + 1) % o.length];
               int n = Math.max(1, (int)Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]) / 0.12));

               for (int j = 0; j < n; j++) {
                  float t = (float)j / n;
                  float u = (float)(j + 1) / n;
                  float ax = Scene.lerp(a[0], b[0], t);
                  float ay = Scene.lerp(a[1], b[1], t);
                  float bx = Scene.lerp(a[0], b[0], u);
                  float by = Scene.lerp(a[1], b[1], u);
                  float s = lit(ox + (ax + bx) / 2.0F, (ay + by) / 2.0F);
                  now.edge(
                     ox + ax,
                     ay,
                     0.0F,
                     ox + bx,
                     by,
                     0.0F,
                     al(mix(day(6180147, 12154922), 15908965, s), Math.min(0.8F, 0.08F * now.wake + 0.26F * now.sun + s * 0.42F)),
                     1.2F + s * 0.4F
                  );
               }
            }
         }
      }
   }

   private static int side(int dark, float f) {
      float e = (float)Math.pow(f, 1.5) * (0.1F * now.wake + 0.95F * now.sun);
      return mix(mix(dark, 14852413, Math.min(1.0F, e * 1.2F)), 16765566, Scene.seg(e, 0.6F, 1.1F) * 0.6F);
   }

   private static int front(float x, float y) {
      return mix(
         day(mix(723211, 3877142, 0.15F + 0.75F * Scene.cl(y / 1.1) * now.wake), ramp(y)),
         day(14530668, 16768924),
         lit(x, y) * (0.62F + 0.1F * now.sun)
      );
   }

   private static float heap(float x) {
      return 0.035F + 0.028F * (float)Math.sin(x * 2.3 + 1.0) + 0.018F * (float)Math.sin(x * 5.9) + 0.012F * (float)Math.sin(x * 11.7);
   }

   private static void drift() {
      int n = 90;

      for (int i = 0; i < n; i++) {
         float a = -3.6F + i * 7.2F / n;
         float b = -3.6F + (i + 1) * 7.2F / n;
         float side = Scene.cl((3.6F - Math.abs(a)) * 1.2F);
         float side2 = Scene.cl((3.6F - Math.abs(b)) * 1.2F);
         int c = day(1249301, mix(7226400, 4926483, 0.5F + 0.5F * (float)Math.sin(a * 4.0F)));
         int e = day(1249301, mix(7226400, 4926483, 0.5F + 0.5F * (float)Math.sin(b * 4.0F)));
         now.poly(
            new float[][]{{a, heap(a) * side, -0.05F}, {b, heap(b) * side2, -0.05F}, {b, -0.01F, -0.34F}, {a, -0.01F, -0.34F}},
            new int[]{al(c, side), al(e, side2), al(e, 0.0F), al(c, 0.0F)}
         );
         now.edge(a, heap(a) * side, -0.05F, b, heap(b) * side2, -0.05F, al(day(7831708, 16766866), (0.1F + 0.5F * now.sun) * now.wake * side), 1.3F);
      }
   }

   private static void blowing() {
      for (int i = 0; i < 150; i++) {
         float z = -5.0F + Scene.rnd(i) * 6.4F;
         float speed = 0.5F + Scene.rnd(i + 20) * 0.9F;
         float x = (float)((Scene.rnd(i + 50) * 11.0F + now.time * speed) % 11.0) - 5.5F;
         float y = 0.01F + (float)Math.pow(Scene.rnd(i + 90), 2.4) * 0.55F + 0.02F * (float)Math.sin(now.time * 3.0 + i);
         float[] v = now.view(x, y, z);
         if (!(v[2] < 0.25F)) {
            now.edge(
               x,
               y,
               z,
               x + 0.07F + 0.16F * Scene.rnd(i + 7),
               y + 0.004F,
               z,
               al(day(11120324, 16768934), (0.05F + 0.3F * Scene.rnd(i + 3)) * now.wake * Math.min(1.0F, v[2] * 0.8F) * (1.0F - 0.3F * now.sun)),
               Math.min(1.9F, 0.7F + 0.8F / v[2])
            );
         }
      }
   }

   static {
      float x = 0.0F;

      for (int i = 0; i < WORD.length; i++) {
         POS[i] = x;
         x += WORD[i].width() + 0.17F;
      }

      for (int i = 0; i < POS.length; i++) {
         POS[i] = POS[i] - (x - 0.17F) / 2.0F;
      }

      FS = new float[]{0.0F, 0.22F, 0.46F, 0.72F, 1.02F};
      FC = new int[]{10119723, 5913111, 3022093, 6964761, 12882495};
      CACHE = new SkyDome.Cache();
   }
}
