package allahclient.gui;

import allahclient.render.Draw;
import allahclient.render.SkyDome;
import allahclient.render.Theme;
import allahclient.util.Perf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class DesertScene {
   public float p = 1.0F;
   public float swayX;
   public float swayY;
   public float horizon = 0.56F;
   public float size = 1.0F;
   public float light = -1.0F;
   public double time;
   public boolean word = true;
   public boolean sand = true;
   public boolean vignette = true;
   public float base;
   private static final float DEPTH = 0.3F;
   private static final float NEAR = 0.06F;
   private static final float GAP = 0.17F;
   private static final DesertScene.Glyph A = new DesertScene.Glyph(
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
   private static final DesertScene.Glyph L = new DesertScene.Glyph(
      0.66F,
      new float[][][]{{{0.0F, 0.0F}, {0.66F, 0.0F}, {0.66F, 0.14F}, {0.59F, 0.21F}, {0.22F, 0.21F}, {0.22F, 1.0F}, {0.07F, 1.0F}, {0.0F, 0.93F}}},
      new float[][][]{
         {{0.0F, 0.0F}, {0.22F, 0.0F}, {0.22F, 1.0F}, {0.07F, 1.0F}, {0.0F, 0.93F}},
         {{0.22F, 0.0F}, {0.66F, 0.0F}, {0.66F, 0.14F}, {0.59F, 0.21F}, {0.22F, 0.21F}}
      }
   );
   private static final DesertScene.Glyph H = new DesertScene.Glyph(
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
   private static final DesertScene.Glyph[] WORD = new DesertScene.Glyph[]{A, L, L, A, H};
   private static final float[] POS = new float[WORD.length];
   private static final float[] FS;
   private static final int[] FC;
   // Kamera und Licht nutzt auch das Bild im Cyber-Stil
   Draw d;
   float camX;
   float camY;
   float camZ;
   float cosY;
   float sinY;
   float cosP;
   float sinP;
   float foc;
   float midY;
   float sun;
   float wake;
   float lightX;
   float k;
   private final float[] q = new float[12];
   private int qn;
   private final int[] col = new int[4];
   private static final SkyDome.Cache CACHE;

   static float cl(double x) {
      return (float)Math.max(0.0, Math.min(1.0, x));
   }

   static float seg(float p, float a, float b) {
      return cl((p - a) / (b - a));
   }

   static float ss(float x) {
      return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
   }

   static float out(float x) {
      float i = 1.0F - cl(x);
      return 1.0F - i * i * i * i;
   }

   static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   static float rnd(int i) {
      double x = Math.sin(i * 127.1 + 311.7) * 43758.5453;
      return (float)(x - Math.floor(x));
   }

   private static int mix(int a, int b, float t) {
      return Draw.mix(a | 0xFF000000, b | 0xFF000000, t);
   }

   private static int al(int c, float a) {
      return Draw.fade(c | 0xFF000000, a);
   }

   private int day(int night, int dawn) {
      return mix(night, dawn, this.sun);
   }

   private static int ramp(float y) {
      for (int i = 1; i < FS.length; i++) {
         if (y <= FS[i]) {
            return mix(FC[i - 1], FC[i], (y - FS[i - 1]) / (FS[i] - FS[i - 1]));
         }
      }

      return FC[4] | 0xFF000000;
   }

   private float[] view(float x, float y, float z) {
      x -= this.camX;
      y -= this.camY;
      z -= this.camZ;
      float a = x * this.cosY - z * this.sinY;
      float b = x * this.sinY + z * this.cosY;
      return new float[]{a, y * this.cosP - b * this.sinP, b * this.cosP + y * this.sinP};
   }

   private float sx(float[] v) {
      return this.d.w / 2.0F + v[0] / v[2] * this.foc;
   }

   private float sy(float[] v) {
      return this.midY - v[1] / v[2] * this.foc;
   }

   void poly(float[][] pts, int[] cols) {
      int n = pts.length;
      float[][] v = new float[n][];
      boolean all = true;

      for (int i = 0; i < n; i++) {
         v[i] = this.view(pts[i][0], pts[i][1], pts[i][2]);
         all &= v[i][2] > 0.06F;
      }

      if (!all) {
         List<float[]> o = new ArrayList<>();
         List<Integer> c = new ArrayList<>();

         for (int i = 0; i < n; i++) {
            float[] a = v[i];
            float[] b = v[(i + 1) % n];
            boolean in = a[2] > 0.06F;
            boolean in2 = b[2] > 0.06F;
            if (in) {
               o.add(new float[]{this.sx(a), this.sy(a)});
               c.add(cols[i]);
            }

            if (in != in2) {
               float t = (0.06F - a[2]) / (b[2] - a[2]);
               float[] m = new float[]{lerp(a[0], b[0], t), lerp(a[1], b[1], t), 0.06F};
               o.add(new float[]{this.sx(m), this.sy(m)});
               c.add(Draw.mix(cols[i], cols[(i + 1) % n], t));
            }
         }

         if (o.size() > 2) {
            this.d.fan(o.toArray(new float[0][]), c.stream().mapToInt(Integer::intValue).toArray());
         }
      } else {
         float[][] o = new float[n][];

         for (int i = 0; i < n; i++) {
            o[i] = new float[]{this.sx(v[i]), this.sy(v[i])};
         }

         this.d.fan(o, cols);
      }
   }

   private void edge(float ax, float ay, float az, float bx, float by, float bz, int c, float width) {
      if (c >>> 24 >= 3) {
         float[] p = this.view(ax, ay, az);
         float[] q = this.view(bx, by, bz);
         if (!(p[2] < 0.06F) || !(q[2] < 0.06F)) {
            if (p[2] < 0.06F || q[2] < 0.06F) {
               float t = (0.06F - p[2]) / (q[2] - p[2]);
               float[] m = new float[]{lerp(p[0], q[0], t), lerp(p[1], q[1], t), 0.06F};
               if (p[2] < 0.06F) {
                  p = m;
               } else {
                  q = m;
               }
            }

            this.d.line(this.sx(p), this.sy(p), this.sx(q), this.sy(q), width * this.k, c);
         }
      }
   }

   public void paint(Draw draw) {
      this.d = draw;
      this.k = this.d.h / 540.0F * 0.67F;
      float pull = ss(seg(this.p, 0.34F, 0.6F));
      float gl = seg(this.p, 0.0F, 0.68F);
      float post = seg(this.p, 0.6F, 1.0F);
      this.sun = this.light >= 0.0F ? this.light : ss(seg(this.p, 0.46F, 0.74F));
      this.wake = ss(seg(this.p, 0.01F, 0.16F));
      this.foc = this.d.h / 2.0F / (float)Math.tan(0.36);
      this.midY = this.d.h * this.horizon;
      this.camX = lerp(lerp(-2.9F, 0.9F, gl), 0.0F, pull) + this.swayX * 0.22F;
      this.camY = lerp(lerp(0.2F, 0.5F, gl), 0.43F, pull) + this.swayY * 0.05F;
      this.camZ = lerp(lerp(-0.75F, -1.25F, gl), (-5.75F + post * 0.45F) / this.size, pull);
      float yaw = lerp(lerp(1.08F, 0.6F, gl), 0.0F, pull) - this.swayX * 0.038F;
      float pit = lerp(lerp(0.1F, 0.07F, gl), 0.012F, pull);
      this.cosY = (float)Math.cos(yaw);
      this.sinY = (float)Math.sin(yaw);
      this.cosP = (float)Math.cos(pit);
      this.sinP = (float)Math.sin(pit);
      this.lightX = this.p < 0.5F
         ? lerp(-3.0F, 1.9F, ss(seg(this.p, 0.04F, 0.5F)))
         : (this.p < 1.0F ? lerp(-3.6F, 4.2F, ss(seg(this.p, 0.7F, 0.93F))) : -4.4F + (float)(this.time % 9.0) * 1.5F);
      float hz = this.midY + (float)Math.tan(pit) * this.foc;
      if (Theme.cyber()) {
         CyberScene.paint(this);
         return;
      }

      this.sky(yaw, pit);
      this.ground(hz);
      this.base = this.midY;
      if (this.word) {
         this.shadows();
         this.letters();
         this.drift();
         float[] f = this.view(0.0F, 0.0F, 0.0F);
         if (f[2] > 0.1F) {
            this.base = this.sy(f);
         }
      }

      if (this.sand) {
         this.blowing();
      }

      float[] v = this.view(0.0F, 0.08F, 0.4F);
      float hy = v[2] > 0.1F ? this.sy(v) : hz;
      if (this.sun > 0.0F) {
         this.d
            .ellipse(
               this.d.w / 2.0F,
               hy,
               this.d.w * 0.6F,
               this.d.w * 0.072F,
               new float[]{0.0F, 0.4F, 1.0F},
               new int[]{al(16171118, 0.2F * this.sun), al(16171118, 0.1F * this.sun), al(16171118, 0.0F)}
            );
      }

      if (this.vignette) {
         this.d
            .ellipse(
               this.d.w / 2.0F,
               this.d.h * 0.52F,
               this.d.w * 0.72F,
               this.d.w * 0.72F,
               new float[]{this.d.h * 0.45F / (this.d.w * 0.72F), 0.75F, 1.0F},
               new int[]{al(394243, 0.0F), al(394243, 0.34F), al(394243, 0.72F)}
            );
      }

      float dark = 1.0F - ss(seg(this.p, 0.0F, 0.07F));
      if (dark > 0.0F) {
         this.d.rect(0.0F, 0.0F, this.d.w, this.d.h, al(394243, dark));
      }
   }

   private void sky(float yaw, float pit) {
      SkyDome.Look l = new SkyDome.Look();
      l.dawn = this.sun;
      l.night = (1.0F - this.sun) * (0.35F + 0.65F * this.wake);
      l.day = 0.0F;
      float el = this.light >= 0.0F ? lerp(-0.2F, 0.1F, this.light) : lerp(-0.13F, 0.115F, ss(seg(this.p, 0.46F, 0.86F)));
      l.sx = 0.0F;
      l.sy = (float)Math.sin(el);
      l.sz = (float)Math.cos(el);
      l.px = 1.0F / (this.foc * this.d.ratio);
      l.sun = 2.35F;
      l.time = this.time + 5.0;
      l.turn = 2.6F;
      l.clouds = 1.1F;
      l.dunes = 0.92F;
      l.mist = false;
      if (this.sun < 0.5F) {
         l.moon = 0.0F;
      }

      this.qn = 0;
      float m = 60.0F;
      long t = Perf.start();
      SkyDome.draw(l, (x, y, z, c) -> {
         float a = x * this.cosY - z * this.sinY;
         float b = x * this.sinY + z * this.cosY;
         int i = this.qn * 3;
         this.q[i] = a;
         this.q[i + 1] = y * this.cosP - b * this.sinP;
         this.q[i + 2] = b * this.cosP + y * this.sinP;
         this.col[this.qn++] = c;
         if (this.qn >= 4) {
            this.qn = 0;
            if (!(this.q[2] < 0.05F) && !(this.q[5] < 0.05F) && !(this.q[8] < 0.05F) && !(this.q[11] < 0.05F)) {
               float x0 = this.d.w / 2.0F + this.q[0] / this.q[2] * this.foc;
               float x1 = this.d.w / 2.0F + this.q[3] / this.q[5] * this.foc;
               float x2 = this.d.w / 2.0F + this.q[6] / this.q[8] * this.foc;
               float x3 = this.d.w / 2.0F + this.q[9] / this.q[11] * this.foc;
               if (!(Math.max(Math.max(x0, x1), Math.max(x2, x3)) < -m) && !(Math.min(Math.min(x0, x1), Math.min(x2, x3)) > this.d.w + m)) {
                  float y0 = this.midY - this.q[1] / this.q[2] * this.foc;
                  float y1 = this.midY - this.q[4] / this.q[5] * this.foc;
                  float y2 = this.midY - this.q[7] / this.q[8] * this.foc;
                  float y3 = this.midY - this.q[10] / this.q[11] * this.foc;
                  if (!(Math.max(Math.max(y0, y1), Math.max(y2, y3)) < -m) && !(Math.min(Math.min(y0, y1), Math.min(y2, y3)) > this.d.h + m)) {
                     this.d.quad(x0, y0, this.col[0], x1, y1, this.col[1], x2, y2, this.col[2], x3, y3, this.col[3]);
                  }
               }
            }
         }
      }, CACHE);
      Perf.end(5, t);
   }

   private void ground(float hz) {
      float top = hz + (float)Math.tan(0.045) * this.foc;
      float mid = hz + (float)Math.tan(0.1) * this.foc;
      float h = this.d.h - mid;
      int a = this.day(1843510, 10774575) | 0xFF000000;
      int b = this.day(1382956, 7225885);
      int c = this.day(856093, 3809809);
      int e = this.day(461072, 1641991);
      this.d.gradV(0.0F, top, this.d.w, mid - top, a & 16777215, a);
      if (h > 0.0F) {
         this.d.gradV(0.0F, mid, this.d.w, h * 0.25F, a, b);
         this.d.gradV(0.0F, mid + h * 0.25F, this.d.w, h * 0.42F, b, c);
         this.d.gradV(0.0F, mid + h * 0.67F, this.d.w, h * 0.33F + 1.0F, c, e);
      }

      for (int i = 0; i < 46; i++) {
         float z = -6.0F + i * 0.27F;
         float[] prev = null;

         for (int j = 0; j <= 44; j++) {
            float x = -6.6F + j * 0.3F;
            float[] v = this.view(x, 0.004F, z + 0.1F * (float)Math.sin(x * 2.1 + i * 0.9) + 0.05F * (float)Math.sin(x * 5.3 + i * 2.3));
            if (!(v[2] < 0.12F) && !(v[2] > 9.0F)) {
               float X = this.sx(v);
               float Y = this.sy(v);
               if (prev != null && X > -40.0F && X < this.d.w + 40.0F && Y < this.d.h + 20.0F) {
                  float s = (0.05F + 0.16F * this.sun) * this.wake * cl(1.25F - v[2] / 8.0F) * (0.4F + 0.6F * rnd(i * 50 + j));
                  this.d.line(prev[0], prev[1], X, Y, Math.min(2.0F, 0.5F + 1.0F / v[2]) * this.k * 1.2F, al(this.day(9278382, 16766354), s));
               }

               prev = new float[]{X, Y};
            } else {
               prev = null;
            }
         }
      }
   }

   private void shadows() {
      if (!(this.sun < 0.02F)) {
         for (int li = 0; li < WORD.length; li++) {
            for (float[][] f : WORD[li].faces) {
               float ox = POS[li];
               float y0 = 9.0F;
               float y1 = -9.0F;

               for (float[] v : f) {
                  y0 = Math.min(y0, v[1]);
                  y1 = Math.max(y1, v[1]);
               }

               int n = Math.max(1, Math.round((y1 - y0) / 0.1F));

               for (int i = 0; i < n; i++) {
                  float[][] c = cutY(cutY(f, lerp(y0, y1, (float)i / n), 1), lerp(y0, y1, (float)(i + 1) / n), -1);
                  if (c.length >= 3) {
                     float[][] w = new float[c.length][];
                     int[] co = new int[c.length];

                     for (int j = 0; j < c.length; j++) {
                        w[j] = new float[]{(ox + c[j][0]) * (1.0F + 0.13F * c[j][1]), 0.002F, -0.02F - c[j][1] * 3.1F};
                        co[j] = al(1313284, 0.78F * this.sun * (float)Math.pow(1.0F - cl(c[j][1]), 0.9));
                     }

                     this.poly(w, co);
                  }
               }
            }
         }
      }
   }

   private float lit(float x, float y) {
      float v = (x + (y - 0.5F) * 0.35F - this.lightX) / 0.42F;
      return (float)Math.exp(-v * v);
   }

   private void letters() {
      Integer[] order = new Integer[]{0, 1, 2, 3, 4};
      Arrays.sort(
         order, (axx, bxx) -> Float.compare(Math.abs(POS[bxx] + WORD[bxx].width / 2.0F - this.camX), Math.abs(POS[axx] + WORD[axx].width / 2.0F - this.camX))
      );
      Integer[] var2 = order;
      int var3 = var2.length;

      for (int var4 = 0; var4 < var3; var4++) {
         int li = var2[var4];
         DesertScene.Glyph g = WORD[li];
         float ox = POS[li];
         List<float[]> sides = new ArrayList<>();

         for (float[][] o : g.outline) {
            for (int i = 0; i < o.length; i++) {
               float[] a = o[i];
               float[] b = o[(i + 1) % o.length];
               float nx = b[1] - a[1];
               float ny = a[0] - b[0];
               float len = (float)Math.hypot(nx, ny);
               float vx = this.camX - ox - (a[0] + b[0]) / 2.0F;
               float vy = this.camY - (a[1] + b[1]) / 2.0F;
               if (len > 1.0E-5F && nx * vx + ny * vy > 0.0F) {
                  sides.add(new float[]{vx * vx + vy * vy, a[0], a[1], b[0], b[1], ny / len});
               }
            }
         }

         sides.sort((axx, bxx) -> Float.compare(bxx[0], axx[0]));

         for (float[] s : sides) {
            int dark = this.day(mix(854799, 2301995, 0.5F + 0.5F * s[5]), mix(3810063, 7029530, 0.5F + 0.5F * s[5]));

            for (int i = 0; i < 6; i++) {
               float t = i / 6.0F;
               float u = (i + 1) / 6.0F;
               int c0 = this.side(dark, t);
               int c1 = this.side(dark, u);
               this.poly(
                  new float[][]{{ox + s[1], s[2], t * 0.3F}, {ox + s[3], s[4], t * 0.3F}, {ox + s[3], s[4], u * 0.3F}, {ox + s[1], s[2], u * 0.3F}},
                  new int[]{c0, c0, c1, c1}
               );
            }
         }

         for (float[][] f : g.faces) {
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
               float[][] band = cutY(cutY(f, lerp(y0, y1, (float)j / ny), 1), lerp(y0, y1, (float)(j + 1) / ny), -1);
               if (band.length >= 3) {
                  for (int i = 0; i < nx; i++) {
                     float[][] c = cutX(cutX(band, lerp(x0, x1, (float)i / nx), 1), lerp(x0, x1, (float)(i + 1) / nx), -1);
                     if (c.length >= 3) {
                        float[][] w = new float[c.length][];
                        int[] co = new int[c.length];

                        for (int m = 0; m < c.length; m++) {
                           w[m] = new float[]{ox + c[m][0], c[m][1], 0.0F};
                           co[m] = this.front(ox + c[m][0], c[m][1]);
                        }

                        this.poly(w, co);
                     }
                  }
               }
            }
         }

         for (float[][] o : g.outline) {
            for (int i = 0; i < o.length; i++) {
               float[] a = o[i];
               float[] b = o[(i + 1) % o.length];
               int n = Math.max(1, (int)Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]) / 0.12));

               for (int j = 0; j < n; j++) {
                  float t = (float)j / n;
                  float u = (float)(j + 1) / n;
                  float ax = lerp(a[0], b[0], t);
                  float ay = lerp(a[1], b[1], t);
                  float bx = lerp(a[0], b[0], u);
                  float by = lerp(a[1], b[1], u);
                  float s = this.lit(ox + (ax + bx) / 2.0F, (ay + by) / 2.0F);
                  this.edge(
                     ox + ax,
                     ay,
                     0.0F,
                     ox + bx,
                     by,
                     0.0F,
                     al(mix(this.day(6180147, 12154922), 15908965, s), Math.min(0.8F, 0.08F * this.wake + 0.26F * this.sun + s * 0.42F)),
                     1.2F + s * 0.4F
                  );
               }
            }
         }
      }
   }

   private int side(int dark, float f) {
      float e = (float)Math.pow(f, 1.5) * (0.1F * this.wake + 0.95F * this.sun);
      return mix(mix(dark, 14852413, Math.min(1.0F, e * 1.2F)), 16765566, seg(e, 0.6F, 1.1F) * 0.6F);
   }

   private int front(float x, float y) {
      return mix(
         this.day(mix(723211, 3877142, 0.15F + 0.75F * cl(y / 1.1) * this.wake), ramp(y)),
         this.day(14530668, 16768924),
         this.lit(x, y) * (0.62F + 0.1F * this.sun)
      );
   }

   static float[][] cutX(float[][] f, float k, int side) {
      return cut(f, k, side, 0);
   }

   static float[][] cutY(float[][] f, float k, int side) {
      return cut(f, k, side, 1);
   }

   private static float[][] cut(float[][] f, float k, int side, int ax) {
      List<float[]> o = new ArrayList<>(f.length + 2);

      for (int i = 0; i < f.length; i++) {
         float[] a = f[i];
         float[] b = f[(i + 1) % f.length];
         boolean in = (a[ax] - k) * side >= -1.0E-6F;
         boolean in2 = (b[ax] - k) * side >= -1.0E-6F;
         if (in) {
            o.add(a);
         }

         if (in != in2) {
            float t = (k - a[ax]) / (b[ax] - a[ax]);
            o.add(new float[]{lerp(a[0], b[0], t), lerp(a[1], b[1], t)});
         }
      }

      return o.toArray(new float[0][]);
   }

   private static float heap(float x) {
      return 0.035F + 0.028F * (float)Math.sin(x * 2.3 + 1.0) + 0.018F * (float)Math.sin(x * 5.9) + 0.012F * (float)Math.sin(x * 11.7);
   }

   private void drift() {
      int n = 90;

      for (int i = 0; i < n; i++) {
         float a = -3.6F + i * 7.2F / n;
         float b = -3.6F + (i + 1) * 7.2F / n;
         float side = cl((3.6F - Math.abs(a)) * 1.2F);
         float side2 = cl((3.6F - Math.abs(b)) * 1.2F);
         int c = this.day(1249301, mix(7226400, 4926483, 0.5F + 0.5F * (float)Math.sin(a * 4.0F)));
         int e = this.day(1249301, mix(7226400, 4926483, 0.5F + 0.5F * (float)Math.sin(b * 4.0F)));
         this.poly(
            new float[][]{{a, heap(a) * side, -0.05F}, {b, heap(b) * side2, -0.05F}, {b, -0.01F, -0.34F}, {a, -0.01F, -0.34F}},
            new int[]{al(c, side), al(e, side2), al(e, 0.0F), al(c, 0.0F)}
         );
         this.edge(a, heap(a) * side, -0.05F, b, heap(b) * side2, -0.05F, al(this.day(7831708, 16766866), (0.1F + 0.5F * this.sun) * this.wake * side), 1.3F);
      }
   }

   private void blowing() {
      for (int i = 0; i < 150; i++) {
         float z = -5.0F + rnd(i) * 6.4F;
         float speed = 0.5F + rnd(i + 20) * 0.9F;
         float x = (float)((rnd(i + 50) * 11.0F + this.time * speed) % 11.0) - 5.5F;
         float y = 0.01F + (float)Math.pow(rnd(i + 90), 2.4) * 0.55F + 0.02F * (float)Math.sin(this.time * 3.0 + i);
         float[] v = this.view(x, y, z);
         if (!(v[2] < 0.25F)) {
            this.edge(
               x,
               y,
               z,
               x + 0.07F + 0.16F * rnd(i + 7),
               y + 0.004F,
               z,
               al(this.day(11120324, 16768934), (0.05F + 0.3F * rnd(i + 3)) * this.wake * Math.min(1.0F, v[2] * 0.8F) * (1.0F - 0.3F * this.sun)),
               Math.min(1.9F, 0.7F + 0.8F / v[2])
            );
         }
      }
   }

   static {
      float x = 0.0F;

      for (int i = 0; i < WORD.length; i++) {
         POS[i] = x;
         x += WORD[i].width + 0.17F;
      }

      for (int i = 0; i < POS.length; i++) {
         POS[i] = POS[i] - (x - 0.17F) / 2.0F;
      }

      FS = new float[]{0.0F, 0.22F, 0.46F, 0.72F, 1.02F};
      FC = new int[]{10119723, 5913111, 3022093, 6964761, 12882495};
      CACHE = new SkyDome.Cache();
   }

   record Glyph(float width, float[][][] outline, float[][][] faces) {
   }
}
