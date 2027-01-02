package methodclient.render;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Der eigene Himmel: Farbverlauf, Sterne, Wolken und die Hilfen für alle Stile. Was darin steht, malen CrystalDome, CyberDome und DesertDome. */
public final class SkyDome {
   private static final float[] STOPS = new float[]{-90.0F, -20.0F, -3.0F, 0.0F, 5.0F, 12.0F, 24.0F, 45.0F, 90.0F};
   private static final int SEG = 720;
   public static int detail = 1;
   private static final float[] COS = new float[721];
   private static final float[] SIN = new float[721];
   private static final float[][] STAR = new float[2600][];
   private static final float[][] BAND = new float[1100][];
   private static final float[] EL;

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
         c = mix(c, l.cyber() ? CyberDome.rain(l) : (l.sand() ? DesertDome.rain(l) : CrystalDome.rain(l)), l.rain * 0.82F);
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
      return 0xFF000000 | finish(l, l.cyber() ? CyberDome.horizon(l) : (l.sand() ? DesertDome.horizon(l) : CrystalDome.horizon(l)));
   }

   private static int sky(SkyDome.Look l, float x, float y, float z, float el) {
      float d = x * l.sx + y * l.sy + z * l.sz;
      float n = d * 0.5F + 0.5F;
      float up = el < 0.0F ? Math.max(0.0F, 1.0F + el / 25.0F) : 1.0F;
      return finish(l, l.cyber() ? CyberDome.sky(l, el, n, up) : (l.sand() ? DesertDome.sky(l, el, n, up) : CrystalDome.sky(l, el, n, up)));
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

      live(l, o);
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

      live(l, o);
   }

   private static void live(SkyDome.Look l, SkyDome.Sink o) {
      if (l.cyber()) {
         CyberDome.live(l, o);
      } else if (!l.sand()) {
         CrystalDome.live(l, o);
      }
   }

   // Von hinten nach vorn gemalt. Was sich bewegt, liegt extra: So muss nicht jedes Mal alles neu gerechnet werden
   static final int DOME = 0;
   static final int THINGS = 1;
   static final int FAR = 2;
   static final int WALK = 3;
   static final int NEAR = 4;
   static final int PASS = 5;
   private static final int PARTS = 6;

   private static void build(SkyDome.Look l, SkyDome.Sink o, int part) {
      if (l.cyber()) {
         CyberDome.build(l, o, part);
      } else if (l.sand()) {
         DesertDome.build(l, o, part);
      } else {
         CrystalDome.build(l, o, part);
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

   /** Ein Dreieck in der Ebene um den Punkt x/y/z am Himmel, zum Beispiel auf dem Mond. */
   static void tri(SkyDome.Sink o, float x, float y, float z, float u0, float v0, float u1, float v1, float u2, float v2, int c) {
      float h = (float)Math.sqrt(x * x + z * z);
      float ax = h < 1.0E-4F ? 1.0F : -z / h;
      float az = h < 1.0E-4F ? 0.0F : x / h;
      float bx = -y * az;
      float by = az * x - ax * z;
      float bz = y * ax;
      ray(o, x, y, z, ax, az, bx, by, bz, u0, v0, c);
      ray(o, x, y, z, ax, az, bx, by, bz, u1, v1, c);
      ray(o, x, y, z, ax, az, bx, by, bz, u2, v2, c);
      ray(o, x, y, z, ax, az, bx, by, bz, u2, v2, c);
   }

   /** Leuchtende Vorhänge, unten in der ersten Farbe, nach oben in der dritten. */
   static void aurora(SkyDome.Look l, SkyDome.Sink o, float k, int low, int mid, int high) {
      int n = l.detail() == 1 ? 34 : 60;

      for (int b = 0; b < 4; b++) {
         float from = b * 1.63F + 0.4F + l.turn;
         float wide = 1.5F + 0.35F * b;
         float px = 0.0F;
         float pe = 0.0F;
         float ph = 0.0F;
         float pa = 0.0F;

         for (int i = 0; i <= n; i++) {
            float u = (float)i / n;
            double q = u * (5.0 + b) + l.time * 0.035 + b * 2.3;
            float az = from + (u - 0.5F) * wide;
            float el = 0.3F + 0.09F * b + (float)(0.075 * Math.sin(q) + 0.035 * Math.sin(q * 2.7 + 1.0));
            float h = 0.3F + 0.1F * (float)Math.sin(q * 1.9 + b) + 0.05F * (float)Math.sin(q * 7.0);
            float a = k * (float)Math.sin(Math.PI * u) * (0.3F + 0.22F * (float)Math.sin(q * 3.1 + b) + 0.1F * (float)Math.sin(q * 11.0));
            if (i > 0) {
               veil(o, px, pe, ph, pa, az, el, h, a, -0.05F, 0.0F, 0.0F, 1.0F, low, low);
               veil(o, px, pe, ph, pa, az, el, h, a, 0.0F, 0.34F, 1.0F, 0.5F, low, mid);
               veil(o, px, pe, ph, pa, az, el, h, a, 0.34F, 1.0F, 0.5F, 0.0F, mid, high);
            }

            px = az;
            pe = el;
            ph = h;
            pa = a;
         }
      }
   }

   private static void veil(
      SkyDome.Sink o, float x0, float e0, float h0, float a0, float x1, float e1, float h1, float a1, float t0, float t1, float k0, float k1, int c0, int c1
   ) {
      point(o, x0, e0 + h0 * t0, argb(a0 * k0, c0));
      point(o, x1, e1 + h1 * t0, argb(a1 * k0, c0));
      point(o, x1, e1 + h1 * t1, argb(a1 * k1, c1));
      point(o, x0, e0 + h0 * t1, argb(a0 * k1, c1));
   }

   static void clouds(SkyDome.Look l, SkyDome.Sink o, float clear) {
      int lit = finish(l, l.cyber() ? three(l, 0xF1F6FF, 0xD2C2FF, 0x3A3F9A) : (l.sand() ? DesertDome.cloud(l) : CrystalDome.cloud(l)));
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

   static void flat(SkyDome.Look l, SkyDome.Sink o, float az, float el, float s, int c, float... p) {
      for (int i = 0; i < 8; i += 2) {
         point(o, az + l.turn + p[i] * s * 0.0174533F, el + p[i + 1] * s * 0.0174533F, c);
      }

      rim(l, o, az, el, s, c, p);
   }

   static void rim(SkyDome.Look l, SkyDome.Sink o, float az, float el, float s, int c, float[] p) {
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

   static {
      for (int i = 0; i <= 720; i++) {
         double a = i * Math.PI * 2.0 / 720.0;
         COS[i] = (float)Math.cos(a);
         SIN[i] = (float)Math.sin(a);
      }

      Random r = new Random(77L);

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

   /** Ein Faden für alle Himmel. */
   private static final methodclient.util.Worker POOL = new methodclient.util.Worker("Method-Himmel", Thread.MIN_PRIORITY);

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
               methodclient.MethodClient.LOG.error("Himmel rechnen ging schief", e);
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
               this.job = POOL.submit(() -> this.fill(k));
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

      /** Was sich bewegt oder funkelt, zehnmal pro Sekunde. Das Licht auf der Landschaft ändert sich so langsam, dass einmal pro Sekunde reicht. */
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
            case WALK, PASS -> l.sand() && l.lights && l.detail >= 2;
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
      /** Wie hoch die Landschaft am Horizont ist. */
      public float peaks = 1.0F;
      public float stars = 1.0F;
      public float sun = 1.0F;
      public float moon = 1.0F;
      public float clouds = 1.0F;
      /** Polarlicht, Funkeln und alles, was sich bewegt. */
      public boolean lights = true;
      public boolean meteors = true;
      public boolean mist = true;
      /** Wessen Himmel das ist, in der Reihenfolge von Theme.STYLES. */
      public int style;
      /** Im Stil Method die gewählte Farbe, nach ihr richtet sich die ganze Landschaft. */
      public int tint = Theme.plate();
      public double time;
      public float turn;
      public float px = 0.0013F;
      private int detail = 1;

      int detail() {
         return this.detail;
      }

      boolean cyber() {
         return this.style == Theme.CYBER;
      }

      boolean sand() {
         return this.style == Theme.SAND;
      }

      private float[] values() {
         return new float[]{
            this.day, this.dawn, this.night, this.sx, this.sy, this.sz, this.bright, this.rain, this.peaks, this.stars, this.sun, this.moon, this.clouds, this.turn, this.px,
            (this.lights ? 1 : 0) + (this.meteors ? 2 : 0) + (this.mist ? 4 : 0) + this.detail * 8 + this.style * 64,
            (this.tint >> 16 & 0xFF) / 64.0F, (this.tint >> 8 & 0xFF) / 64.0F, (this.tint & 0xFF) / 64.0F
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
         l.peaks = this.peaks;
         l.stars = this.stars;
         l.sun = this.sun;
         l.moon = this.moon;
         l.clouds = this.clouds;
         l.lights = this.lights;
         l.meteors = this.meteors;
         l.mist = this.mist;
         l.style = this.style;
         l.tint = this.tint;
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
