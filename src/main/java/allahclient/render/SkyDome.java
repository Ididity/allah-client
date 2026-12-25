package allahclient.render;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class SkyDome {
   private static final float[] STOPS = new float[]{-90.0F, -20.0F, -3.0F, 0.0F, 5.0F, 12.0F, 24.0F, 45.0F, 90.0F};
   private static final int[] DAY = new int[]{9402194, 12031594, 14465407, 15982004, 15456174, 13684920, 10469312, 6987188, 3962526};
   private static final int[] DAWN = new int[]{3809812, 6174752, 9590831, 15771994, 15637068, 13793862, 11034186, 6963800, 2761800};
   private static final int[] NIGHT = new int[]{724505, 1185578, 1909563, 2830929, 2304584, 1646649, 1054251, 658973, 329487};
   private static final int SEG = 720;
   public static int detail = 1;
   private static final float[][] LAYERS = new float[][]{
      {15.0F, 15.0F, 30.0F, 3.2F, 7.6F, -0.4F},
      {17.0F, 12.0F, 25.0F, 2.4F, 6.0F, -1.2F},
      {19.0F, 11.0F, 23.0F, 2.0F, 4.8F, -2.2F},
      {15.0F, 16.0F, 30.0F, 2.0F, 4.4F, -4.0F}
   };
   private static final float[][][] DUNES = new float[LAYERS.length][][];
   private static final float[][] CREST = new float[LAYERS.length][721];
   private static final float[] COS = new float[721];
   private static final float[] SIN = new float[721];
   private static final float[][] STAR = new float[2600][];
   private static final float[][] BAND = new float[1100][];
   private static final float[] EL;
   private static final int COLS = 9;
   private static final int ROWS = 6;
   private static final float[][] WAVE;
   private static final float RAD = 0.0174533F;
   private static final float[] CAMEL;
   private static final int[] CAMEL_TRI;

   private SkyDome() {
   }

   static int mix(int a, int b, float t) {
      t = t < 0.0F ? 0.0F : (t > 1.0F ? 1.0F : t);
      int r = (int)((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t + 0.5F);
      int g = (int)((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t + 0.5F);
      int c = (int)((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t + 0.5F);
      return r << 16 | g << 8 | c;
   }

   static int ramp(int[] c, float el) {
      for (int i = 1; i < STOPS.length; i++) {
         if (el <= STOPS[i]) {
            return mix(c[i - 1], c[i], (el - STOPS[i - 1]) / (STOPS[i] - STOPS[i - 1]));
         }
      }

      return c[c.length - 1];
   }

   static int three(SkyDome.Look l, int day, int dawn, int night) {
      float s = Math.max(1.0E-4F, l.day + l.dawn + l.night);
      float a = l.day / s;
      float b = l.dawn / s;
      float c = l.night / s;
      int r = (int)((day >> 16 & 0xFF) * a + (dawn >> 16 & 0xFF) * b + (night >> 16 & 0xFF) * c);
      int g = (int)((day >> 8 & 0xFF) * a + (dawn >> 8 & 0xFF) * b + (night >> 8 & 0xFF) * c);
      int u = (int)((day & 0xFF) * a + (dawn & 0xFF) * b + (night & 0xFF) * c);
      return r << 16 | g << 8 | u;
   }

   static int finish(SkyDome.Look l, int c) {
      if (l.rain > 0.0F) {
         c = mix(c, l.cyber ? CyberDome.rain(l) : three(l, 12163178, 9068864, 2761759), l.rain * 0.82F);
      }

      return l.bright == 1.0F
         ? c
         : Math.min(255, (int)((c >> 16 & 0xFF) * l.bright)) << 16
            | Math.min(255, (int)((c >> 8 & 0xFF) * l.bright)) << 8
            | Math.min(255, (int)((c & 0xFF) * l.bright));
   }

   static int argb(float a, int c) {
      return (int)(Math.max(0.0F, Math.min(1.0F, a)) * 255.0F + 0.5F) << 24 | c;
   }

   public static int horizon(SkyDome.Look l) {
      return 0xFF000000 | finish(l, l.cyber ? CyberDome.horizon(l) : three(l, 14531459, 10839349, 1975616));
   }

   private static int sky(SkyDome.Look l, float x, float y, float z, float el) {
      float d = x * l.sx + y * l.sy + z * l.sz;
      float n = d * 0.5F + 0.5F;
      float up = el < 0.0F ? Math.max(0.0F, 1.0F + el / 25.0F) : 1.0F;
      if (l.cyber) {
         return finish(l, CyberDome.sky(l, el, n, up));
      }

      int c = three(l, ramp(DAY, el), ramp(DAWN, el), ramp(NIGHT, el));
      c = mix(c, 16765065, (float)Math.pow(n, 14.0) * (0.75F * l.dawn + 0.35F * l.day) * up);
      c = mix(c, 5980003, (float)Math.pow(1.0F - n, 2.0) * 0.62F * l.dawn * up);
      return finish(l, c);
   }

   private static float profile(float t, float skew) {
      float s = Math.abs(t);
      float e = 1.0F + skew * Math.signum(t);
      float soft = (1.0F - s) * (1.0F - s) * (1.0F + 2.0F * s);
      return 0.5F * soft + 0.5F * (float)Math.pow(1.0F - s, 1.5F + 0.5F * e);
   }

   private static double[] band(double a, double off) {
      double c = Math.cos(off);
      double x = Math.cos(a) * c;
      double y = Math.sin(a) * c;
      double z = Math.sin(off);
      double t = 0.95;
      return new double[]{x, y * Math.cos(t) - z * Math.sin(t), y * Math.sin(t) + z * Math.cos(t)};
   }

   private static float[] star(Random r, double x, double y, double z, double k) {
      double b = Math.pow(r.nextDouble(), 2.7);
      return new float[]{
         (float)x, (float)y, (float)z, (float)((5.5E-4 + 0.0013 * b) * (0.7 + 0.3 * k)), (float)((0.22 + 0.78 * b) * k), r.nextFloat() * 6.28F, r.nextFloat()
      };
   }

   private static void quad(
      SkyDome.Sink o, float ux, float uy, float uz, float ax, float ay, float az, float bx, float by, float bz, float x0, float y0, float x1, float y1, int c
   ) {
      o.v(ux + ax * x0 + bx * y0, uy + ay * x0 + by * y0, uz + az * x0 + bz * y0, c);
      o.v(ux + ax * x1 + bx * y0, uy + ay * x1 + by * y0, uz + az * x1 + bz * y0, c);
      o.v(ux + ax * x1 + bx * y1, uy + ay * x1 + by * y1, uz + az * x1 + bz * y1, c);
      o.v(ux + ax * x0 + bx * y1, uy + ay * x0 + by * y1, uz + az * x0 + bz * y1, c);
   }

   static void point(SkyDome.Sink o, float az, float el, int c) {
      float k = (float)Math.cos(el);
      o.v((float)Math.cos(az) * k, (float)Math.sin(el), (float)Math.sin(az) * k, c);
   }

   public static void draw(SkyDome.Look l, SkyDome.Sink o, SkyDome.Cache c) {
      draw(l, o, c, 0.0F, 0.0F, 1.0F, 4.0F);
   }

   /** Blickrichtung und halber Öffnungswinkel vom Bild: Was sicher nicht zu sehen ist, bleibt weg. */
   public static void draw(SkyDome.Look l, SkyDome.Sink o, SkyDome.Cache c, float x, float y, float z, float half) {
      l.detail = detail;
      c.step(l);
      boolean all = half > 3.0F;
      float ch = (float)Math.cos(half);
      float sh = (float)Math.sin(half);

      for (SkyDome.Part p : c.show) {
         float[] v = p.xyz;
         float[] m = p.mid;
         int[] col = p.col;

         for (int i = 0, k = 0; i < p.n; i += 4, k += 5) {
            if (all || m[k] * x + m[k + 1] * y + m[k + 2] * z >= ch * m[k + 3] - sh * m[k + 4]) {
               int a = i * 3;
               o.v(v[a], v[a + 1], v[a + 2], col[i]);
               o.v(v[a + 3], v[a + 4], v[a + 5], col[i + 1]);
               o.v(v[a + 6], v[a + 7], v[a + 8], col[i + 2]);
               o.v(v[a + 9], v[a + 10], v[a + 11], col[i + 3]);
            }
         }
      }

      float stars = l.night * (1.0F - l.rain) * l.stars;
      if (stars > 0.02F && l.meteors) {
         meteor(l, o, stars);
      }

      if (l.cyber) {
         CyberDome.live(l, o);
      }
   }

   public static void build(SkyDome.Look l, SkyDome.Sink o) {
      l.detail = detail;

      for (int i = 0; i < PARTS; i++) {
         build(l, o, i);
         float stars = l.night * (1.0F - l.rain) * l.stars;
         if (i == THINGS && l.meteors && stars > 0.02F) {
            meteor(l, o, stars);
         }
      }

      if (l.cyber) {
         CyberDome.live(l, o);
      }
   }

   // Von hinten nach vorn gemalt. Was sich bewegt, liegt extra: So muss nicht jedes Mal alles neu gerechnet werden
   static final int DOME = 0;
   static final int THINGS = 1;
   static final int FAR = 2;
   private static final int WALK = 3;
   static final int NEAR = 4;
   private static final int PASS = 5;
   private static final int PARTS = 6;

   private static void build(SkyDome.Look l, SkyDome.Sink o, int part) {
      if (l.cyber) {
         CyberDome.build(l, o, part);
         return;
      }

      switch (part) {
         case DOME -> dome(l, o);
         case THINGS -> things(l, o);
         case FAR -> {
            for (int k = 0; k < LAYERS.length - 1; k++) {
               dunes(l, o, k);
            }
         }
         case NEAR -> dunes(l, o, LAYERS.length - 1);
         case WALK, PASS -> {
            if (l.caravan && l.detail >= 2) {
               int k = part == WALK ? 2 : 3;
               float near = k / (LAYERS.length - 1.0F);
               int ink = finish(l, mix(three(l, 7228974, 2758157, 461332), three(l, 15784879, 15311708, 2896720), (0.66F - 0.56F * near) * 0.4F));
               caravan(l, o, k, part == WALK ? 5.5F : 3.2F, part == WALK ? 1 : -1, ink);
            }
         }
         default -> {
         }
      }
   }

   static void dome(SkyDome.Look l, SkyDome.Sink o) {
      int n = 64;

      for (int j = 0; j + 1 < EL.length; j++) {
         float e0 = (float)Math.toRadians(EL[j]);
         float e1 = (float)Math.toRadians(EL[j + 1]);

         for (int i = 0; i < n; i++) {
            int a = i * 720 / n;
            int b = (i + 1) * 720 / n;
            dome(l, o, a, e0, EL[j]);
            dome(l, o, b, e0, EL[j]);
            dome(l, o, b, e1, EL[j + 1]);
            dome(l, o, a, e1, EL[j + 1]);
         }
      }
   }

   /** Sterne, Sonne, Mond und Wolken. */
   private static void things(SkyDome.Look l, SkyDome.Sink o) {
      float clear = 1.0F - l.rain;
      stars(l, o, clear);
      if (l.sy > -0.25F) {
         sun(l, o, clear);
      }

      if (l.sy < 0.25F && l.night > 0.02F) {
         moon(l, o, clear);
      }

      if (l.clouds > 0.0F && clear > 0.05F) {
         clouds(l, o, clear);
      }
   }

   static void stars(SkyDome.Look l, SkyDome.Sink o, float clear) {
      float turn = (float)Math.atan2(l.sy, l.sx);
      float ct = (float)Math.cos(turn);
      float st = (float)Math.sin(turn);
      float stars = l.night * clear * l.stars;
      if (stars > 0.02F) {
         if (l.detail > 0) {
            milky(l, o, stars, ct, st);
         }

         for (int i = 0; i < STAR.length; i += l.detail == 0 ? 2 : 1) {
            star(o, STAR[i], stars, ct, st, l.time);
         }

         if (l.detail > 0) {
            for (float[] s : BAND) {
               star(o, s, stars, ct, st, l.time);
            }
         }
      }
   }

   private static void dome(SkyDome.Look l, SkyDome.Sink o, int i, float e, float deg) {
      float c = (float)Math.cos(e);
      float x = COS[i] * c;
      float y = (float)Math.sin(e);
      float z = SIN[i] * c;
      o.v(x, y, z, 0xFF000000 | sky(l, x, y, z, deg));
   }

   private static void star(SkyDome.Sink o, float[] s, float k, float ct, float st, double time) {
      float x = s[0] * ct - s[1] * st;
      float y = s[0] * st + s[1] * ct;
      float z = s[2];
      if (!(y < 0.02F)) {
         float a = s[4] * k * Math.min(1.0F, y * 6.0F) * (0.78F + 0.22F * (float)Math.sin(time * 1.7 + s[5]));
         if (!(a < 0.03F)) {
            float h = (float)Math.sqrt(x * x + z * z);
            float ax = h < 1.0E-4F ? 1.0F : -z / h;
            float az = h < 1.0E-4F ? 0.0F : x / h;
            float bx = -y * az;
            float by = ax * z * -1.0F + az * x;
            float bz = y * ax;
            int c = s[6] < 0.6F ? 15331067 : (s[6] < 0.85F ? 16771524 : 12571391);
            float r = s[3] * Math.min(1.4F, 0.8F + k * 0.3F);
            quad(o, x, y, z, ax, 0.0F, az, bx, by, bz, -r, -r, r, r, argb(a, c));
            if (s[4] > 0.72F) {
               float g = r * 3.4F;
               quad(o, x, y, z, ax, 0.0F, az, bx, by, bz, -g, -g * 0.16F, g, g * 0.16F, argb(a * 0.22F, c));
               quad(o, x, y, z, ax, 0.0F, az, bx, by, bz, -g * 0.16F, -g, g * 0.16F, g, argb(a * 0.22F, c));
            }
         }
      }
   }

   private static void milky(SkyDome.Look l, SkyDome.Sink o, float k, float ct, float st) {
      float[] w = new float[]{-0.3F, -0.17F, -0.06F, 0.03F, 0.13F, 0.28F};
      float[] b = new float[]{0.0F, 0.5F, 1.0F, 0.72F, 0.6F, 0.0F};
      int n = 90;

      for (int i = 0; i < n; i++) {
         for (int j = 0; j + 1 < w.length; j++) {
            milk(o, i, n, w[j], b[j], k, ct, st);
            milk(o, i + 1, n, w[j], b[j], k, ct, st);
            milk(o, i + 1, n, w[j + 1], b[j + 1], k, ct, st);
            milk(o, i, n, w[j + 1], b[j + 1], k, ct, st);
         }
      }
   }

   private static void milk(SkyDome.Sink o, int i, int n, float off, float b, float k, float ct, float st) {
      double a = i * Math.PI * 2.0 / n;
      double[] p = band(a, off);
      float x = (float)(p[0] * ct - p[1] * st);
      float y = (float)(p[0] * st + p[1] * ct);
      float wave = 0.62F + 0.24F * (float)Math.sin(a * 5.0 + off * 9.0F) + 0.14F * (float)Math.sin(a * 13.0 + off * 21.0F);
      o.v(x, y, (float)p[2], argb(Math.max(0.0F, b * wave * 0.17F * k * Math.min(1.0F, Math.max(0.0F, y * 4.0F))), 10465500));
   }

   private static void meteor(SkyDome.Look l, SkyDome.Sink o, float k) {
      long slot = (long)Math.floor(l.time / 7.0);
      Random r = new Random(slot * 7919L + 13L);
      double t = (l.time - slot * 7.0 - r.nextDouble() * 5.0) / 0.75;
      if (!(t < 0.0) && !(t > 1.0)) {
         float az = r.nextFloat() * 6.28F;
         float el = 0.45F + r.nextFloat() * 0.6F;
         float da = (r.nextBoolean() ? 1 : -1) * (0.25F + r.nextFloat() * 0.25F);
         float de = -0.16F - r.nextFloat() * 0.16F;
         float a = (float)(Math.sin(t * Math.PI) * k);
         float t1 = (float)t;
         float t0 = Math.max(0.0F, t1 - 0.45F);
         float w = 0.0011F;
         point(o, az + da * t0, el + de * t0, argb(0.0F, 16774104));
         point(o, az + da * t0, el + de * t0, argb(0.0F, 16774104));
         point(o, az + da * t1, el + de * t1 + w, argb(a, 16774104));
         point(o, az + da * t1, el + de * t1 - w, argb(a, 16774104));
      }
   }

   static void disc(SkyDome.Sink o, float x, float y, float z, float[] radius, int[] cols) {
      float h = (float)Math.sqrt(x * x + z * z);
      float ax = h < 1.0E-4F ? 1.0F : -z / h;
      float az = h < 1.0E-4F ? 0.0F : x / h;
      float bx = -y * az;
      float by = az * x - ax * z;
      float bz = y * ax;
      int n = 48;

      for (int i = 0; i < n; i++) {
         int a = i * 720 / n;
         int b = (i + 1) * 720 / n;

         for (int k = 0; k + 1 < radius.length; k++) {
            ray(o, x, y, z, ax, az, bx, by, bz, COS[a] * radius[k], SIN[a] * radius[k], cols[k]);
            ray(o, x, y, z, ax, az, bx, by, bz, COS[a] * radius[k + 1], SIN[a] * radius[k + 1], cols[k + 1]);
            ray(o, x, y, z, ax, az, bx, by, bz, COS[b] * radius[k + 1], SIN[b] * radius[k + 1], cols[k + 1]);
            ray(o, x, y, z, ax, az, bx, by, bz, COS[b] * radius[k], SIN[b] * radius[k], cols[k]);
         }
      }
   }

   private static void ray(SkyDome.Sink o, float x, float y, float z, float ax, float az, float bx, float by, float bz, float u, float v, int c) {
      o.v(x + ax * u + bx * v, y + by * v, z + az * u + bz * v, c);
   }

   private static void sun(SkyDome.Look l, SkyDome.Sink o, float clear) {
      float a = Math.min(1.0F, (l.sy + 0.25F) * 5.0F) * Math.max(l.day, l.dawn) * (0.25F + 0.75F * clear);
      float warm = l.dawn / Math.max(0.001F, l.day + l.dawn);
      float r = 0.046F * l.sun;
      int glow = mix(16773060, 16762743, warm);
      int core = mix(16776690, 16774095, warm);
      int rim = mix(16774872, 16766344, warm);
      disc(
         o,
         l.sx,
         l.sy,
         l.sz,
         new float[]{0.0F, 0.09F, 0.2F, 0.42F, 0.8F},
         new int[]{argb(0.62F * a, glow), argb(0.42F * a, glow), argb(0.2F * a, glow), argb(0.07F * a, glow), argb(0.0F, glow)}
      );
      disc(o, l.sx, l.sy, l.sz, new float[]{0.0F, r * 0.7F, r * 0.97F, r * 1.03F}, new int[]{argb(a, core), argb(a, core), argb(a, rim), argb(0.0F, rim)});
   }

   private static void moon(SkyDome.Look l, SkyDome.Sink o, float clear) {
      float x = -l.sx;
      float y = -l.sy;
      float z = -l.sz;
      float a = l.night * clear;
      float r = 0.04F * l.moon;
      disc(
         o,
         x,
         y,
         z,
         new float[]{r, r * 2.2F, r * 5.0F, r * 10.0F},
         new int[]{argb(0.34F * a, 13227250), argb(0.15F * a, 11977962), argb(0.05F * a, 11057380), argb(0.0F, 11057380)}
      );
      disc(
         o,
         x,
         y,
         z,
         new float[]{0.0F, r * 0.75F, r * 0.96F, r * 1.03F},
         new int[]{argb(a, 16578276), argb(a, 16182482), argb(a, 14471868), argb(0.0F, 14471868)}
      );
      float h = (float)Math.sqrt(x * x + z * z);
      float ax = h < 1.0E-4F ? 1.0F : -z / h;
      float az = h < 1.0E-4F ? 0.0F : x / h;
      float[][] spots = new float[][]{
         {-0.3F, 0.28F, 0.34F}, {0.22F, 0.4F, 0.22F}, {0.34F, -0.02F, 0.27F}, {-0.16F, -0.3F, 0.24F}, {0.14F, -0.48F, 0.15F}, {-0.52F, -0.04F, 0.16F}
      };

      for (float[] s : spots) {
         float u = s[0] * r;
         float v = s[1] * r;
         disc(
            o,
            x + ax * u - y * az * v,
            y + (az * x - ax * z) * v,
            z + az * u + y * ax * v,
            new float[]{0.0F, s[2] * r * 0.6F, s[2] * r},
            new int[]{argb(0.3F * a, 12037788), argb(0.2F * a, 12037788), argb(0.0F, 12037788)}
         );
      }
   }

   static void clouds(SkyDome.Look l, SkyDome.Sink o, float clear) {
      int lit = finish(l, l.cyber ? three(l, 0xF1F6FF, 0xD2C2FF, 0x3A3F9A) : three(l, 16775398, 16761993, 3818600));
      float k = (0.4F * l.day + 0.5F * l.dawn + 0.22F * l.night) * l.clouds * clear;
      Random r = new Random(5L);

      for (int i = 0; i < 26; i++) {
         float az = r.nextFloat() * 6.2832F + (float)(l.time * 6.0E-4);
         float el = 0.12F + r.nextFloat() * r.nextFloat() * 0.75F;
         float len = 0.16F + r.nextFloat() * 0.42F;
         float h = 0.005F + r.nextFloat() * 0.014F;
         float a = k * (0.35F + 0.65F * r.nextFloat());
         float tilt = (r.nextFloat() - 0.5F) * 0.05F;
         int n = 12;

         for (int j = 0; j < n; j++) {
            float t0 = (float)j / n;
            float t1 = (float)(j + 1) / n;
            float s0 = (float)Math.sin(t0 * Math.PI);
            float s1 = (float)Math.sin(t1 * Math.PI);
            float a0 = az + (t0 - 0.5F) * len;
            float a1 = az + (t1 - 0.5F) * len;
            float e0 = el + tilt * (t0 - 0.5F) + 0.006F * (float)Math.sin(t0 * 9.0F + i);
            float e1 = el + tilt * (t1 - 0.5F) + 0.006F * (float)Math.sin(t1 * 9.0F + i);
            int c0 = argb(a * s0, lit);
            int c1 = argb(a * s1, lit);
            int z = argb(0.0F, lit);
            point(o, a0, e0, c0);
            point(o, a1, e1, c1);
            point(o, a1, e1 + h * s1 * 2.2F, z);
            point(o, a0, e0 + h * s0 * 2.2F, z);
            point(o, a0, e0, c0);
            point(o, a1, e1, c1);
            point(o, a1, e1 - h * s1, z);
            point(o, a0, e0 - h * s0, z);
         }
      }
   }

   private static void dunes(SkyDome.Look l, SkyDome.Sink o, int k) {
      float sunAz = (float)Math.atan2(l.sz, l.sx);
      float low = Math.max(0.0F, 1.0F - Math.abs(l.sy) * 1.15F);
      int haze = three(l, 15784879, 15311708, 2896720);

      {
         float near = k / (LAYERS.length - 1.0F);
         float fog = 0.66F - 0.56F * near;
         int lit = finish(l, mix(three(l, 15781779, 15574358, 4608636), haze, fog));
         int dark = finish(l, mix(three(l, 10252096, 4991516, 1119786), haze, fog * 0.85F));
         int foot = finish(l, mix(three(l, 14465407, 9590831, 1909563), haze, fog));
         int rim = finish(l, mix(three(l, 16774098, 16769706, 9346248), haze, fog * 0.45F));
         float[] edge = k + 1 < LAYERS.length ? new float[]{LAYERS[k][5], LAYERS[k][5] - 4.0F} : new float[]{LAYERS[k][5], -10.0F, -22.0F, -45.0F, -90.0F};
         float[] shade = new float[]{0.0F, 0.06F, 0.2F, 0.36F, 0.5F};

         for (int i = 0; i < 64; i++) {
            for (int j = 0; j + 1 < edge.length; j++) {
               float a0 = i * 6.2832F / 64.0F;
               float a1 = (i + 1) * 6.2832F / 64.0F;
               float e0 = (float)Math.toRadians(edge[j]);
               float e1 = (float)Math.toRadians(edge[j + 1]);
               int c = 0xFF000000 | mix(foot, 0, edge.length == 2 ? 0.0F : shade[j]);
               int z = 0xFF000000 | mix(foot, 0, edge.length == 2 ? 0.0F : shade[j + 1]);
               point(o, a0, e0, c);
               point(o, a1, e0, c);
               point(o, a1, e1, z);
               point(o, a0, e1, z);
            }
         }

         for (float[] d : DUNES[k]) {
            dune(o, l, d, k, near, sunAz, low, lit, dark, foot, rim);
         }

         if (l.mist && k == LAYERS.length - 1) {
            mist(o, horizon(l) & 16777215);
            waves(l, o, low);
         }

         if (l.caravan && l.detail >= 2) {
            int ink = finish(l, mix(three(l, 7228974, 2758157, 461332), haze, fog * 0.4F));
            if (k == 1) {
               fort(l, o, k, 0.9F, ink);
               oasis(l, o, k, 4.15F, ink);
            }

            if (k == 2) {
               oasis(l, o, k, 2.35F, ink);
            }
         }
      }
   }

   static void mist(SkyDome.Sink o, int c) {
      float[] el = new float[]{-90.0F, -30.0F, -8.0F, -1.2F, 0.2F, 1.6F, 3.4F};
      float[] a = new float[]{1.0F, 1.0F, 1.0F, 1.0F, 0.72F, 0.26F, 0.0F};

      for (int i = 0; i < 64; i++) {
         for (int j = 0; j + 1 < el.length; j++) {
            float a0 = i * 6.2832F / 64.0F;
            float a1 = (i + 1) * 6.2832F / 64.0F;
            float e0 = (float)Math.toRadians(el[j]);
            float e1 = (float)Math.toRadians(el[j + 1]);
            point(o, a0, e0, argb(a[j], c));
            point(o, a1, e0, argb(a[j], c));
            point(o, a1, e1, argb(a[j + 1], c));
            point(o, a0, e1, argb(a[j + 1], c));
         }
      }
   }

   private static void waves(SkyDome.Look l, SkyDome.Sink o, float low) {
      int light = finish(l, three(l, 16178344, 14852186, 4872326));
      int shadow = finish(l, three(l, 11569749, 6501661, 1053994));
      float k = (0.5F + 0.3F * low) * (1.0F - 0.7F * l.rain) * Math.min(1.0F, l.dunes);
      if (l.detail >= 2) {
         int n = 14;

         for (float[] w : WAVE) {
            float el = -0.026F - 0.36F * w[1];
            float az = w[0] + l.turn;
            float a = k * w[5] * Math.min(1.0F, 0.45F + w[1] * 2.5F) * (1.0F - 0.55F * w[1]);
            float px = Math.max(l.px * 1.2F, w[3] * 0.16F);

            for (int i = 0; i < n; i++) {
               float t0 = (float)i / n;
               float t1 = (float)(i + 1) / n;
               float s0 = (float)Math.sin(t0 * Math.PI);
               float s1 = (float)Math.sin(t1 * Math.PI);
               float x0 = az + (t0 - 0.5F) * w[2] * 2.0F;
               float x1 = az + (t1 - 0.5F) * w[2] * 2.0F;
               float e0 = el + w[3] * (0.9F * s0 + w[4] * (t0 - 0.5F) + 0.12F * (float)Math.sin(t0 * 11.0F + w[0] * 5.0F));
               float e1 = el + w[3] * (0.9F * s1 + w[4] * (t1 - 0.5F) + 0.12F * (float)Math.sin(t1 * 11.0F + w[0] * 5.0F));
               int c0 = argb(a * 0.5F * s0, light);
               int c1 = argb(a * 0.5F * s1, light);
               int d0 = argb(a * 0.34F * s0, shadow);
               int d1 = argb(a * 0.34F * s1, shadow);
               int z = argb(0.0F, shadow);
               point(o, x0, e0 + px, argb(0.0F, light));
               point(o, x1, e1 + px, argb(0.0F, light));
               point(o, x1, e1, c1);
               point(o, x0, e0, c0);
               point(o, x0, e0, c0);
               point(o, x1, e1, c1);
               point(o, x1, e1 - px, argb(0.0F, light));
               point(o, x0, e0 - px, argb(0.0F, light));
               point(o, x0, e0, d0);
               point(o, x1, e1, d1);
               point(o, x1, e1 - w[3] * 1.7F * s1, z);
               point(o, x0, e0 - w[3] * 1.7F * s0, z);
            }
         }
      }
   }

   private static void dune(SkyDome.Sink o, SkyDome.Look l, float[] d, int k, float near, float sunAz, float low, int lit, int dark, int foot, int rim) {
      float az = (float)Math.toRadians(d[0]) + l.turn;
      float side = (float)Math.sin(sunAz - az);
      float front = (float)Math.cos(sunAz - az);
      float con = 0.3F + 0.7F * low;
      int rows = l.detail == 0 ? 3 : (l.detail == 1 ? 4 : 6);
      int cols = l.detail == 0 ? 5 : (l.detail == 1 ? 7 : 9);
      int crest = l.detail == 0 ? 6 : (l.detail == 1 ? 8 : 12);
      float w = (float)Math.toRadians(d[1]);
      float h = (float)Math.toRadians(d[2]) * l.dunes;
      float b = (float)Math.toRadians(d[3]);
      float drop = 0.03F + 0.012F * k;
      float back = 0.16F * front * low;
      float left = 0.56F - 0.46F * side * con - back;
      float right = 0.56F + 0.46F * side * con - back;
      if (Math.abs(side) * con < 0.25F) {
         left += 0.1F;
         right -= 0.1F;
      }

      for (int s = 0; s < 2; s++) {
         float v = Math.max(0.0F, Math.min(1.0F, s == 0 ? left : right));
         int top = mix(dark, lit, v);
         int low2 = mix(mix(dark, lit, v * 0.75F + 0.12F), foot, 0.55F);

         for (int r = 0; r < rows; r++) {
            float q0 = (float)Math.pow((float)r / rows, 1.3F);
            float q1 = (float)Math.pow((float)(r + 1) / rows, 1.3F);
            int c0 = 0xFF000000 | mix(mix(top, low2, q0 * 1.3F), foot, Math.max(0.0F, q0 - 0.55F) * 2.2F);
            int c1 = 0xFF000000 | mix(mix(top, low2, q1 * 1.3F), foot, Math.max(0.0F, q1 - 0.55F) * 2.2F);

            for (int c = 0; c < cols; c++) {
               float u0 = (float)c / cols;
               float u1 = (float)(c + 1) / cols;
               corner(o, d, az, w, h, b, drop, s, u0, q0, c0);
               corner(o, d, az, w, h, b, drop, s, u1, q0, c0);
               corner(o, d, az, w, h, b, drop, s, u1, q1, c1);
               corner(o, d, az, w, h, b, drop, s, u0, q1, c1);
            }
         }
      }

      for (int s = 0; s < 2; s++) {
         for (int c = 0; c < cols; c++) {
            int col = mix(dark, lit, Math.max(0.0F, Math.min(1.0F, s == 0 ? left : right)));
            float[] p0 = place(d, az, w, h, b, drop, s, (float)c / cols, 0.0F);
            float[] p1 = place(d, az, w, h, b, drop, s, (float)(c + 1) / cols, 0.0F);
            point(o, p0[0], p0[1], 0xFF000000 | col);
            point(o, p1[0], p1[1], 0xFF000000 | col);
            point(o, p1[0], p1[1] + l.px, col);
            point(o, p0[0], p0[1] + l.px, col);
         }
      }

      float lw = 7.0E-4F + 6.0E-4F * near;
      float shine = (0.35F + 0.45F * near) * (1.0F - 0.6F * l.rain);
      int n = cols * 2;

      for (int i = 0; i < n; i++) {
         float t0 = i * 2.0F / n - 1.0F;
         float t1 = (i + 1) * 2.0F / n - 1.0F;
         float e0 = b + h * profile(t0, d[5]);
         float e1 = b + h * profile(t1, d[5]);
         float a = shine
            * (float)Math.pow(Math.max(0.0F, 1.0F - Math.abs(t0 + t1) / 2.0F), 0.6F)
            * (0.35F + 0.65F * Math.max(0.0F, Math.min(1.0F, (t0 + t1 < 0.0F ? left : right) + 0.35F * Math.max(0.0F, front))));
         point(o, az + t0 * w, e0, argb(a, rim));
         point(o, az + t1 * w, e1, argb(a, rim));
         point(o, az + t1 * w, e1 - lw * 2.4F, argb(0.0F, rim));
         point(o, az + t0 * w, e0 - lw * 2.4F, argb(0.0F, rim));
      }

      for (int i = 0; i < crest; i++) {
         float q0 = (float)i / crest;
         float q1 = (float)(i + 1) / crest;
         float x0 = az + line(d, q0) * w;
         float x1 = az + line(d, q1) * w;
         float t0 = line(d, q0);
         float t1 = line(d, q1);
         float e0 = b + h * profile(t0, d[5]) * (1.0F - q0) - drop * q0 * (1.0F - t0 * t0);
         float e1 = b + h * profile(t1, d[5]) * (1.0F - q1) - drop * q1 * (1.0F - t1 * t1);
         float a0 = shine * 0.8F * (1.0F - q0) * (1.0F - q0);
         float a1 = shine * 0.8F * (1.0F - q1) * (1.0F - q1);
         point(o, x0 - lw * 1.6F, e0, argb(a0, rim));
         point(o, x1 - lw * 1.6F, e1, argb(a1, rim));
         point(o, x1 + lw * 1.6F, e1, argb(a1 * 0.2F, rim));
         point(o, x0 + lw * 1.6F, e0, argb(a0 * 0.2F, rim));
      }

      if (k >= 2 && l.detail != 0) {
         boolean rightLit = right > left;
         int rq = l.detail == 1 ? 3 : 5;
         int rn = l.detail == 1 ? 8 : 14;

         for (int q = 1; q <= rq; q++) {
            for (int i = 0; i < rn; i++) {
               float u0 = (float)i / rn;
               float u1 = (float)(i + 1) / rn;
               float f = 0.1F + q * 0.11F;
               float g0 = f + 0.035F * (float)Math.sin(u0 * 9.0F + q * 1.7F + d[0]);
               float g1 = f + 0.035F * (float)Math.sin(u1 * 9.0F + q * 1.7F + d[0]);
               float a = 0.2F * near * (1.0F - f) * (float)Math.sin(Math.PI * (u0 + u1) / 2.0) * Math.max(left, right);
               float[] p0 = place(d, az, w, h, b, drop, rightLit ? 1 : 0, u0, g0);
               float[] p1 = place(d, az, w, h, b, drop, rightLit ? 1 : 0, u1, g1);
               point(o, p0[0], p0[1], argb(a, rim));
               point(o, p1[0], p1[1], argb(a, rim));
               point(o, p1[0], p1[1] - 0.0016F, argb(0.0F, rim));
               point(o, p0[0], p0[1] - 0.0016F, argb(0.0F, rim));
            }
         }
      }
   }

   private static float line(float[] d, float q) {
      return d[4] * (0.16F * (float)Math.sin(q * 4.1F) + 0.42F * q * q);
   }

   private static float[] place(float[] d, float az, float w, float h, float b, float drop, int s, float u, float q) {
      float c = line(d, q);
      float t = s == 0 ? -1.0F + (c + 1.0F) * u : c + (1.0F - c) * u;
      return new float[]{az + t * w, b + h * profile(t, d[5]) * (1.0F - q) - drop * q * (1.0F - t * t)};
   }

   private static void corner(SkyDome.Sink o, float[] d, float az, float w, float h, float b, float drop, int s, float u, float q, int c) {
      float k = line(d, q);
      float t = s == 0 ? -1.0F + (k + 1.0F) * u : k + (1.0F - k) * u;
      point(o, az + t * w, b + h * profile(t, d[5]) * (1.0F - q) - drop * q * (1.0F - t * t), c);
   }

   private static float ground(SkyDome.Look l, int k, float az) {
      double t = (az % 6.283185307 + 6.283185307) % 6.283185307 / 6.283185307 * 720.0;
      int i = (int)t;
      float f = (float)(t - i);
      float b = LAYERS[k][5];
      float e = CREST[k][i % 720] * (1.0F - f) + CREST[k][(i + 1) % 720] * f;
      return (float)Math.toRadians(b + (e - b) * l.dunes) - 0.001F;
   }

   static void flat(SkyDome.Look l, SkyDome.Sink o, float az, float el, float s, int c, float... p) {
      for (int i = 0; i < 8; i += 2) {
         point(o, az + l.turn + p[i] * s * 0.0174533F, el + p[i + 1] * s * 0.0174533F, c);
      }

      rim(l, o, az, el, s, c, p);
   }

   private static void rim(SkyDome.Look l, SkyDome.Sink o, float az, float el, float s, int c, float[] p) {
      int n = p.length / 2;
      int z = c & 16777215;
      float area = 0.0F;
      float f = l.px / (s * 0.0174533F);

      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         area += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1];
      }

      float side = area > 0.0F ? f : -f;

      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         float x0 = p[i * 2];
         float y0 = p[i * 2 + 1];
         float x1 = p[j * 2];
         float y1 = p[j * 2 + 1];
         float dx = x1 - x0;
         float dy = y1 - y0;
         float q = (float)Math.sqrt(dx * dx + dy * dy);
         if (!(q < 1.0E-5F)) {
            float nx = dy / q * side;
            float ny = -dx / q * side;
            spot(l, o, az, el, s, x0, y0, c);
            spot(l, o, az, el, s, x1, y1, c);
            spot(l, o, az, el, s, x1 + nx, y1 + ny, z);
            spot(l, o, az, el, s, x0 + nx, y0 + ny, z);
         }
      }
   }

   static void spot(SkyDome.Look l, SkyDome.Sink o, float az, float el, float s, float x, float y, int c) {
      point(o, az + l.turn + x * s * 0.0174533F, el + y * s * 0.0174533F, c);
   }

   static void strip(SkyDome.Look l, SkyDome.Sink o, float az, float el, float s, int c, float w0, float w1, float... p) {
      int n = p.length / 2;
      float[] out = new float[n * 4];

      for (int i = 0; i < n; i++) {
         int a = Math.max(0, i - 1);
         int b = Math.min(n - 1, i + 1);
         float dx = p[b * 2] - p[a * 2];
         float dy = p[b * 2 + 1] - p[a * 2 + 1];
         float q = (float)Math.max(1.0E-4, Math.sqrt(dx * dx + dy * dy));
         float w = (w0 + (w1 - w0) * i / (n - 1)) / 2.0F;
         out[i * 2] = p[i * 2] - dy / q * w;
         out[i * 2 + 1] = p[i * 2 + 1] + dx / q * w;
         int k = n * 2 - 1 - i;
         out[k * 2] = p[i * 2] + dy / q * w;
         out[k * 2 + 1] = p[i * 2 + 1] - dx / q * w;
      }

      for (int i = 0; i + 1 < n; i++) {
         int k = n * 2 - 1 - i;
         spot(l, o, az, el, s, out[i * 2], out[i * 2 + 1], c);
         spot(l, o, az, el, s, out[i * 2 + 2], out[i * 2 + 3], c);
         spot(l, o, az, el, s, out[k * 2 - 2], out[k * 2 - 1], c);
         spot(l, o, az, el, s, out[k * 2], out[k * 2 + 1], c);
      }

      rim(l, o, az, el, s, c, out);
   }

   private static void palm(SkyDome.Look l, SkyDome.Sink o, float az, float el, float s, float lean, int c) {
      float tx = lean * 0.55F;
      float ty = 2.1F;
      strip(l, o, az, el, s, c, 0.17F, 0.09F, 0.0F, -0.3F, lean * 0.08F, 0.5F, lean * 0.24F, 1.2F, tx, ty);
      float[][] leaf = new float[][]{
         {-0.95F, 0.2F, -1.25F, -0.35F},
         {-0.8F, 0.52F, -1.35F, 0.25F},
         {-0.35F, 0.75F, -0.8F, 0.95F},
         {0.3F, 0.78F, 0.75F, 0.98F},
         {0.78F, 0.5F, 1.35F, 0.22F},
         {0.92F, 0.18F, 1.22F, -0.4F},
         {-0.45F, 0.0F, -0.6F, -0.62F},
         {0.45F, 0.0F, 0.62F, -0.6F}
      };

      for (float[] f : leaf) {
         strip(l, o, az, el, s, c, 0.2F, 0.02F, tx, ty, tx + f[0] * 0.45F, ty + f[1] * 0.75F, tx + f[0] * 0.85F, ty + f[1], tx + f[2], ty + f[3]);
      }
   }

   private static void oasis(SkyDome.Look l, SkyDome.Sink o, int k, float az, int ink) {
      int c = 0xFF000000 | ink;
      float[][] p = new float[][]{{-0.05F, 1.0F, -0.5F}, {-0.022F, 1.25F, 0.4F}, {0.004F, 0.85F, -0.2F}, {0.03F, 1.12F, 0.6F}, {0.052F, 0.8F, 0.3F}};

      for (float[] q : p) {
         palm(l, o, az + q[0], ground(l, k, az + q[0]), q[1], q[2], c);
      }

      float t = az + 0.085F;
      float g = ground(l, k, t);
      flat(l, o, t, g, 1.0F, c, -0.95F, -0.2F, -0.12F, 1.0F, 0.12F, 1.0F, 0.95F, -0.2F);
      strip(l, o, t, g, 1.0F, c, 0.05F, 0.05F, 0.0F, 0.9F, 0.0F, 1.35F);
      if (l.night + l.dawn > 0.3F) {
         flat(l, o, t, g, 1.0F, argb(0.85F * Math.min(1.0F, l.night + l.dawn * 0.5F), 16762995), -0.16F, -0.15F, -0.02F, 0.5F, 0.02F, 0.5F, 0.16F, -0.15F);
      }
   }

   private static void fort(SkyDome.Look l, SkyDome.Sink o, int k, float az, int ink) {
      int c = 0xFF000000 | ink;
      float g = ground(l, k, az);
      float[][] t = new float[][]{{-2.4F, 0.75F, 1.5F}, {-0.9F, 0.5F, 2.35F}, {0.75F, 0.62F, 1.75F}, {2.2F, 0.75F, 1.4F}};
      flat(l, o, az, g, 1.0F, c, -2.4F, -1.2F, -2.4F, 0.95F, 2.2F, 0.95F, 2.2F, -1.2F);

      for (int i = 0; i < 19; i++) {
         flat(l, o, az, g, 1.0F, c, -2.25F + i * 0.24F, 0.9F, -2.25F + i * 0.24F, 1.07F, -2.13F + i * 0.24F, 1.07F, -2.13F + i * 0.24F, 0.9F);
      }

      for (float[] w : t) {
         float x = w[0];
         float b = w[1] / 2.0F;
         float h = w[2];
         flat(l, o, az, g, 1.0F, c, x - b * 1.12F, -1.2F, x - b * 0.88F, h, x + b * 0.88F, h, x + b * 1.12F, -1.2F);

         for (int i = 0; i < 3; i++) {
            float q = x - b * 0.88F + i * b * 0.66F;
            flat(l, o, az, g, 1.0F, c, q, h - 0.02F, q, h + 0.17F, q + b * 0.42F, h + 0.17F, q + b * 0.42F, h - 0.02F);
         }

         if (l.night + l.dawn > 0.3F) {
            flat(
               l,
               o,
               az,
               g,
               1.0F,
               argb(0.9F * Math.min(1.0F, l.night + l.dawn * 0.5F), 16762995),
               x - 0.05F,
               h - 0.5F,
               x - 0.05F,
               h - 0.28F,
               x + 0.05F,
               h - 0.28F,
               x + 0.05F,
               h - 0.5F
            );
         }
      }
   }

   private static float[] round(float[] p) {
      int n = p.length / 2;
      int k = 4;
      float[] o = new float[n * k * 2];

      for (int i = 0; i < n; i++) {
         for (int j = 0; j < k; j++) {
            float t = (float)j / k;
            float t2 = t * t;
            float t3 = t2 * t;

            for (int a = 0; a < 2; a++) {
               float p0 = p[(i + n - 1) % n * 2 + a];
               float p1 = p[i * 2 + a];
               float p2 = p[(i + 1) % n * 2 + a];
               float p3 = p[(i + 2) % n * 2 + a];
               o[(i * k + j) * 2 + a] = 0.5F
                  * (2.0F * p1 + (p2 - p0) * t + (2.0F * p0 - 5.0F * p1 + 4.0F * p2 - p3) * t2 + (3.0F * p1 - p0 - 3.0F * p2 + p3) * t3);
            }
         }
      }

      return o;
   }

   private static int[] ears(float[] p) {
      int n = p.length / 2;
      List<Integer> l = new ArrayList<>();
      List<Integer> o = new ArrayList<>();
      float area = 0.0F;

      for (int i = 0; i < n; i++) {
         l.add(i);
         int j = (i + 1) % n;
         area += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1];
      }

      if (area < 0.0F) {
         Collections.reverse(l);
      }

      for (int guard = 0; l.size() > 2 && guard < 20000; guard++) {
         boolean cut = false;

         for (int i = 0; i < l.size() && !cut; i++) {
            int a = l.get((i + l.size() - 1) % l.size());
            int b = l.get(i);
            int c = l.get((i + 1) % l.size());
            if (!(turn(p, a, b, c) <= 1.0E-9F)) {
               boolean in = false;

               for (int q : l) {
                  if (q != a && q != b && q != c && turn(p, a, b, q) >= 0.0F && turn(p, b, c, q) >= 0.0F && turn(p, c, a, q) >= 0.0F) {
                     in = true;
                     break;
                  }
               }

               if (!in) {
                  o.add(a);
                  o.add(b);
                  o.add(c);
                  l.remove(i);
                  cut = true;
               }
            }
         }

         if (!cut) {
            break;
         }
      }

      return o.stream().mapToInt(Integer::intValue).toArray();
   }

   private static float turn(float[] p, int a, int b, int c) {
      return (p[b * 2] - p[a * 2]) * (p[c * 2 + 1] - p[a * 2 + 1]) - (p[b * 2 + 1] - p[a * 2 + 1]) * (p[c * 2] - p[a * 2]);
   }

   private static void caravan(SkyDome.Look l, SkyDome.Sink o, int k, float start, int dir, int ink) {
      int c = 0xFF000000 | ink;
      float walk = (float)(l.time * 3.5E-4 % 6.2832) * dir;
      float[] size = new float[]{1.02F, 0.94F, 1.0F, 0.72F, 0.97F, 0.92F};
      float[] gap = new float[]{0.0F, 2.15F, 4.2F, 5.95F, 7.6F, 9.7F};
      float[] form = new float[CAMEL.length];

      for (int i = 0; i < 6; i++) {
         float m = -dir;
         float az = start + walk - dir * gap[i] * 0.0174533F;
         float g = ground(l, k, az);
         float s = size[i];
         float t = (float)(l.time * 1.5 + i * 2.1);

         for (int q = 0; q < 4; q++) {
            boolean front = q < 2;
            boolean near = q % 2 == 0;
            float x = front ? 0.5F : -0.46F;
            float a = (float)Math.sin(t + (near ? 0.0 : Math.PI)) * 0.13F;
            float lift = Math.max(0.0F, (float)Math.cos(t + (near ? 0.0 : Math.PI))) * 0.05F;
            float x0 = x + (near ? 0.05F : -0.06F);
            float foot = x0 + a;
            float knee = front ? x0 + a * 0.45F + 0.025F : x0 + a * 0.45F - 0.05F;
            strip(
               l,
               o,
               az,
               g,
               s,
               c,
               front ? 0.13F : 0.17F,
               0.062F,
               m * x0,
               0.74F,
               m * ((x0 + knee) / 2.0F + (front ? 0.0F : 0.02F)),
               0.54F,
               m * knee,
               0.36F + lift,
               m * ((knee + foot) / 2.0F),
               0.18F + lift,
               m * foot,
               0.01F + lift
            );
            flat(
               l,
               o,
               az,
               g,
               s,
               c,
               m * (foot - 0.035F),
               -0.02F + lift,
               m * (foot - 0.03F),
               0.04F + lift,
               m * (foot + 0.04F),
               0.04F + lift,
               m * (foot + 0.07F),
               -0.02F + lift
            );
         }

         strip(l, o, az, g, s, c, 0.05F, 0.035F, m * -0.64F, 0.88F, m * -0.73F, 0.74F, m * -0.74F, 0.52F);

         for (int j = 0; j < CAMEL.length; j += 2) {
            form[j] = m * CAMEL[j];
            form[j + 1] = CAMEL[j + 1];
         }

         for (int j = 0; j < CAMEL_TRI.length; j += 3) {
            int a = CAMEL_TRI[j] * 2;
            int b = CAMEL_TRI[j + 1] * 2;
            int e = CAMEL_TRI[j + 2] * 2;
            spot(l, o, az, g, s, form[a], form[a + 1], c);
            spot(l, o, az, g, s, form[b], form[b + 1], c);
            spot(l, o, az, g, s, form[e], form[e + 1], c);
            spot(l, o, az, g, s, form[e], form[e + 1], c);
         }

         rim(l, o, az, g, s, c, form);
         flat(l, o, az, g, s, c, m * 0.88F, 1.44F, m * 0.86F, 1.58F, m * 0.9F, 1.58F, m * 0.97F, 1.5F);
      }
   }

   static {
      for (int i = 0; i <= 720; i++) {
         double a = i * Math.PI * 2.0 / 720.0;
         COS[i] = (float)Math.cos(a);
         SIN[i] = (float)Math.sin(a);
      }

      Random r = new Random(4711L);

      for (int k = 0; k < LAYERS.length; k++) {
         float[] l = LAYERS[k];
         int n = (int)l[0];
         DUNES[k] = new float[n][];

         for (int i = 0; i < n; i++) {
            float t = r.nextFloat();
            float q = 0.25F + 0.75F * r.nextFloat();
            DUNES[k][i] = new float[]{
               (i + (r.nextFloat() - 0.5F) * 0.7F) * 360.0F / n,
               l[1] + (l[2] - l[1]) * t,
               l[3] + (l[4] - l[3]) * (t * 0.5F + q * 0.5F),
               l[5] - r.nextFloat() * 0.8F,
               (r.nextBoolean() ? 1 : -1) * (0.5F + r.nextFloat() * 0.6F),
               (r.nextFloat() - 0.5F) * 0.5F
            };
         }

         Arrays.sort(DUNES[k], (xx, y) -> Float.compare(y[3], xx[3]));
         Arrays.fill(CREST[k], l[5] - 0.5F);

         for (float[] d : DUNES[k]) {
            for (int i = 0; i <= 720; i++) {
               float x = i * 360.0F / 720.0F - d[0];
               x -= 360 * Math.round(x / 360.0F);
               if (Math.abs(x) < d[1]) {
                  CREST[k][i] = Math.max(CREST[k][i], d[3] + d[2] * profile(x / d[1], d[5]));
               }
            }
         }
      }

      r = new Random(77L);

      for (int i = 0; i < STAR.length; i++) {
         double z = r.nextDouble() * 2.0 - 1.0;
         double a = r.nextDouble() * Math.PI * 2.0;
         double s = Math.sqrt(1.0 - z * z);
         STAR[i] = star(r, Math.cos(a) * s, z, Math.sin(a) * s, 1.0);
      }

      for (int i = 0; i < BAND.length; i++) {
         double a = r.nextDouble() * Math.PI * 2.0;
         double off = (r.nextGaussian() * 0.5 + r.nextGaussian() * 0.5) * 0.16;
         double[] p = band(a, off);
         BAND[i] = star(r, p[0], p[1], p[2], 0.62);
      }

      EL = new float[]{
         -90.0F,
         -45.0F,
         -20.0F,
         -10.0F,
         -4.0F,
         -1.0F,
         0.0F,
         1.0F,
         2.0F,
         3.5F,
         5.0F,
         7.0F,
         9.5F,
         12.5F,
         16.0F,
         20.0F,
         25.0F,
         31.0F,
         38.0F,
         47.0F,
         58.0F,
         72.0F,
         90.0F
      };
      WAVE = new float[150][];
      r = new Random(99L);

      for (int i = 0; i < WAVE.length; i++) {
         float t = (i + r.nextFloat()) / WAVE.length;
         WAVE[i] = new float[]{
            r.nextFloat() * 6.2832F,
            t * t,
            0.05F + t * t * 0.34F + r.nextFloat() * 0.05F,
            0.0022F + 0.02F * t * t,
            (r.nextFloat() - 0.5F) * 0.9F,
            0.55F + 0.45F * r.nextFloat()
         };
      }

      CAMEL = round(
         new float[]{
            -0.6F,
            0.64F,
            -0.68F,
            0.76F,
            -0.64F,
            0.92F,
            -0.5F,
            1.01F,
            -0.34F,
            1.03F,
            -0.22F,
            1.14F,
            -0.11F,
            1.31F,
            0.02F,
            1.37F,
            0.14F,
            1.29F,
            0.24F,
            1.12F,
            0.36F,
            1.01F,
            0.5F,
            0.95F,
            0.62F,
            0.92F,
            0.73F,
            0.97F,
            0.81F,
            1.11F,
            0.85F,
            1.28F,
            0.87F,
            1.43F,
            0.95F,
            1.52F,
            1.08F,
            1.5F,
            1.22F,
            1.41F,
            1.29F,
            1.32F,
            1.24F,
            1.26F,
            1.1F,
            1.28F,
            1.0F,
            1.26F,
            0.97F,
            1.12F,
            0.91F,
            0.94F,
            0.8F,
            0.78F,
            0.64F,
            0.66F,
            0.46F,
            0.6F,
            0.16F,
            0.585F,
            -0.14F,
            0.62F,
            -0.36F,
            0.66F,
            -0.48F,
            0.62F
         }
      );
      CAMEL_TRI = ears(CAMEL);
   }

   /** Fertige Flächen, dazu von jeder die Mitte am Himmel und wie weit sie reicht. */
   private static final class Part {
      private float[] xyz = new float[3072];
      private int[] col = new int[1024];
      private float[] mid = new float[1280];
      private int n;

      private void add(float x, float y, float z, int c) {
         if (this.n == this.col.length) {
            this.xyz = Arrays.copyOf(this.xyz, this.xyz.length * 2);
            this.col = Arrays.copyOf(this.col, this.col.length * 2);
            this.mid = Arrays.copyOf(this.mid, this.mid.length * 2);
         }

         this.xyz[this.n * 3] = x;
         this.xyz[this.n * 3 + 1] = y;
         this.xyz[this.n * 3 + 2] = z;
         this.col[this.n++] = c;
         if ((this.n & 3) == 0) {
            this.measure((this.n - 4) * 3, (this.n / 4 - 1) * 5);
         }
      }

      private void measure(int a, int m) {
         float[] p = this.xyz;
         float x = p[a] + p[a + 3] + p[a + 6] + p[a + 9];
         float y = p[a + 1] + p[a + 4] + p[a + 7] + p[a + 10];
         float z = p[a + 2] + p[a + 5] + p[a + 8] + p[a + 11];
         float len = (float)Math.sqrt(x * x + y * y + z * z);
         float far = -1.0F;
         if (len > 0.01F) {
            x /= len;
            y /= len;
            z /= len;
            far = 1.0F;

            for (int i = a; i < a + 12; i += 3) {
               float q = (float)Math.sqrt(p[i] * p[i] + p[i + 1] * p[i + 1] + p[i + 2] * p[i + 2]);
               far = Math.min(far, q < 1.0E-4F ? -1.0F : (p[i] * x + p[i + 1] * y + p[i + 2] * z) / q);
            }
         }

         this.mid[m] = x;
         this.mid[m + 1] = y;
         this.mid[m + 2] = z;
         // Reicht sie zu weit herum, ist sie immer dabei
         this.mid[m + 3] = far < 0.4F ? 0.0F : far;
         this.mid[m + 4] = far < 0.4F ? 100.0F : (float)Math.sqrt(Math.max(0.0F, 1.0F - far * far));
      }
   }

   private static java.util.concurrent.ExecutorService pool;

   /** Ein Faden für alle Himmel, der von selbst verschwindet, wenn keiner mehr zu sehen ist. */
   private static java.util.concurrent.ExecutorService pool() {
      if (pool == null) {
         java.util.concurrent.ThreadPoolExecutor p = new java.util.concurrent.ThreadPoolExecutor(1, 1, 5L, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "Allah-Himmel");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
         });
         p.allowCoreThreadTimeOut(true);
         pool = p;
      }

      return pool;
   }

   /** Das Neurechnen dauert länger als ein Bild. Darum nebenher und nur, was sich wirklich geändert hat, und gezeichnet wird so lange das Fertige von vorher. */
   public static final class Cache {
      private final SkyDome.Part[] show = new SkyDome.Part[PARTS];
      private final SkyDome.Part[] next = new SkyDome.Part[PARTS];
      private final SkyDome.Look[] of = new SkyDome.Look[PARTS];
      private final long[] at = new long[PARTS];
      private final boolean[] due = new boolean[PARTS];
      private java.util.concurrent.Future<?> job;

      public Cache() {
         for (int i = 0; i < PARTS; i++) {
            this.show[i] = new SkyDome.Part();
            this.next[i] = new SkyDome.Part();
         }
      }

      private void step(SkyDome.Look l) {
         if (this.job != null) {
            if (!this.job.isDone()) {
               return;
            }

            try {
               this.job.get();
               this.swap();
            } catch (Exception e) {
               allahclient.AllahClient.LOG.error("Himmel rechnen ging schief", e);
            }

            this.job = null;
         }

         long now = System.nanoTime();
         boolean first = this.of[0] == null;
         boolean any = false;

         for (int i = 0; i < PARTS; i++) {
            this.due[i] = first || this.old(i, l, now - this.at[i]);
            any |= this.due[i];
         }

         if (any) {
            SkyDome.Look k = l.copy();

            for (int i = 0; i < PARTS; i++) {
               if (this.due[i]) {
                  this.of[i] = k;
                  this.at[i] = now;
               }
            }

            if (first) {
               this.fill(k);
               this.swap();
            } else {
               this.job = pool().submit(() -> this.fill(k));
            }
         }
      }

      private void fill(SkyDome.Look k) {
         for (int i = 0; i < PARTS; i++) {
            if (this.due[i]) {
               SkyDome.Part p = this.next[i];
               p.n = 0;
               build(k, p::add, i);
            }
         }
      }

      private void swap() {
         for (int i = 0; i < PARTS; i++) {
            if (this.due[i]) {
               SkyDome.Part p = this.show[i];
               this.show[i] = this.next[i];
               this.next[i] = p;
            }
         }
      }

      /** Was sich bewegt oder funkelt, zehnmal pro Sekunde. Das Licht auf den Dünen ändert sich so langsam, dass einmal pro Sekunde reicht. */
      private boolean old(int i, SkyDome.Look l, long age) {
         float d = l.differs(this.of[i]);
         if (d > 0.006F) {
            return true;
         }

         if (age < 100000000L) {
            return false;
         }

         boolean move = switch (i) {
            case THINGS -> d > 0.0F || l.night > 0.02F && l.stars > 0.0F;
            case WALK, PASS -> l.caravan && l.detail >= 2 && !l.cyber;
            default -> l.turn != this.of[i].turn;
         };
         return move || age > (i == THINGS ? 400000000L : 1000000000L) && (d > 0.0F || i == THINGS && l.clouds > 0.0F);
      }
   }

   public static final class Look {
      public float day;
      public float dawn = 1.0F;
      public float night;
      public float sx = 1.0F;
      public float sy = 0.08F;
      public float sz;
      public float bright = 1.0F;
      public float rain;
      public float dunes = 1.0F;
      public float stars = 1.0F;
      public float sun = 1.0F;
      public float moon = 1.0F;
      public float clouds = 1.0F;
      public boolean caravan = true;
      public boolean meteors = true;
      public boolean mist = true;
      /** Neon-Stadt statt Wüste. */
      public boolean cyber;
      public double time;
      public float turn;
      public float px = 0.0013F;
      private int detail = 1;

      int detail() {
         return this.detail;
      }

      private float[] values() {
         return new float[]{
            this.day, this.dawn, this.night, this.sx, this.sy, this.sz, this.bright, this.rain, this.dunes, this.stars, this.sun, this.moon, this.clouds, this.turn, this.px,
            (this.caravan ? 1 : 0) + (this.meteors ? 2 : 0) + (this.mist ? 4 : 0) + this.detail * 8 + (this.cyber ? 64 : 0)
         };
      }

      /** Der größte Unterschied zu dem, womit zuletzt gerechnet wurde. Die Uhrzeit zählt nicht mit. */
      private float differs(SkyDome.Look o) {
         float[] a = this.values();
         float[] b = o.values();
         float d = 0.0F;

         for (int i = 0; i < a.length; i++) {
            d = Math.max(d, Math.abs(a[i] - b[i]));
         }

         return d;
      }

      private SkyDome.Look copy() {
         SkyDome.Look l = new SkyDome.Look();
         l.day = this.day;
         l.dawn = this.dawn;
         l.night = this.night;
         l.sx = this.sx;
         l.sy = this.sy;
         l.sz = this.sz;
         l.bright = this.bright;
         l.rain = this.rain;
         l.dunes = this.dunes;
         l.stars = this.stars;
         l.sun = this.sun;
         l.moon = this.moon;
         l.clouds = this.clouds;
         l.caravan = this.caravan;
         l.meteors = this.meteors;
         l.mist = this.mist;
         l.cyber = this.cyber;
         l.time = this.time;
         l.turn = this.turn;
         l.px = this.px;
         l.detail = this.detail;
         return l;
      }
   }

   public interface Sink {
      void v(float var1, float var2, float var3, int var4);
   }
}
