package allahclient.gui;

import allahclient.render.Draw;
import java.util.ArrayList;
import java.util.List;

/** Dasselbe Bild wie die Wüste, nur im Cyber-Stil: Neon-Stadt, spiegelnder Boden und CYBER in 3D. Kamera und Ablauf kommen von der Wüste. */
final class CyberScene {
   private static final DesertScene.Glyph C = new DesertScene.Glyph(
      0.72F,
      new float[][][]{
         {
            {0.12F, 0.0F}, {0.64F, 0.0F}, {0.72F, 0.2F}, {0.28F, 0.2F}, {0.2F, 0.28F}, {0.2F, 0.72F}, {0.28F, 0.8F}, {0.72F, 0.8F}, {0.64F, 1.0F},
            {0.12F, 1.0F}, {0.0F, 0.88F}, {0.0F, 0.12F}
         }
      },
      new float[][][]{
         {{0.0F, 0.12F}, {0.12F, 0.0F}, {0.28F, 0.2F}, {0.2F, 0.28F}},
         {{0.0F, 0.12F}, {0.2F, 0.28F}, {0.2F, 0.72F}, {0.0F, 0.88F}},
         {{0.0F, 0.88F}, {0.2F, 0.72F}, {0.28F, 0.8F}, {0.12F, 1.0F}},
         {{0.12F, 0.0F}, {0.64F, 0.0F}, {0.72F, 0.2F}, {0.28F, 0.2F}},
         {{0.28F, 0.8F}, {0.72F, 0.8F}, {0.64F, 1.0F}, {0.12F, 1.0F}}
      }
   );
   private static final DesertScene.Glyph Y = new DesertScene.Glyph(
      0.8F,
      new float[][][]{{{0.3F, 0.0F}, {0.5F, 0.0F}, {0.5F, 0.4F}, {0.8F, 1.0F}, {0.565F, 1.0F}, {0.4F, 0.64F}, {0.235F, 1.0F}, {0.0F, 1.0F}, {0.3F, 0.4F}}},
      new float[][][]{
         {{0.3F, 0.0F}, {0.5F, 0.0F}, {0.5F, 0.4F}, {0.3F, 0.4F}},
         {{0.5F, 0.4F}, {0.8F, 1.0F}, {0.565F, 1.0F}, {0.4F, 0.64F}},
         {{0.3F, 0.4F}, {0.4F, 0.64F}, {0.235F, 1.0F}, {0.0F, 1.0F}},
         {{0.3F, 0.4F}, {0.5F, 0.4F}, {0.4F, 0.64F}}
      }
   );
   private static final DesertScene.Glyph B = new DesertScene.Glyph(
      0.74F,
      new float[][][]{
         {{0.0F, 0.0F}, {0.62F, 0.0F}, {0.74F, 0.12F}, {0.74F, 0.4F}, {0.66F, 0.5F}, {0.72F, 0.58F}, {0.72F, 0.88F}, {0.6F, 1.0F}, {0.0F, 1.0F}},
         {{0.2F, 0.2F}, {0.2F, 0.4F}, {0.54F, 0.4F}, {0.54F, 0.2F}},
         {{0.2F, 0.6F}, {0.2F, 0.8F}, {0.52F, 0.8F}, {0.52F, 0.6F}}
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.2F, 0.0F}, {0.2F, 1.0F}, {0.0F, 1.0F}},
         {{0.2F, 0.0F}, {0.62F, 0.0F}, {0.54F, 0.2F}, {0.2F, 0.2F}},
         {{0.62F, 0.0F}, {0.74F, 0.12F}, {0.54F, 0.2F}},
         {{0.54F, 0.2F}, {0.74F, 0.12F}, {0.74F, 0.4F}, {0.54F, 0.4F}},
         {{0.2F, 0.4F}, {0.54F, 0.4F}, {0.52F, 0.6F}, {0.2F, 0.6F}},
         {{0.54F, 0.4F}, {0.74F, 0.4F}, {0.66F, 0.5F}, {0.53F, 0.5F}},
         {{0.53F, 0.5F}, {0.66F, 0.5F}, {0.72F, 0.58F}, {0.52F, 0.6F}},
         {{0.52F, 0.6F}, {0.72F, 0.58F}, {0.72F, 0.88F}, {0.52F, 0.8F}},
         {{0.52F, 0.8F}, {0.72F, 0.88F}, {0.6F, 1.0F}},
         {{0.2F, 0.8F}, {0.52F, 0.8F}, {0.6F, 1.0F}, {0.2F, 1.0F}}
      }
   );
   private static final DesertScene.Glyph E = new DesertScene.Glyph(
      0.7F,
      new float[][][]{
         {
            {0.0F, 0.0F}, {0.62F, 0.0F}, {0.7F, 0.2F}, {0.2F, 0.2F}, {0.2F, 0.4F}, {0.54F, 0.4F}, {0.54F, 0.6F}, {0.2F, 0.6F}, {0.2F, 0.8F}, {0.7F, 0.8F},
            {0.62F, 1.0F}, {0.0F, 1.0F}
         }
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.2F, 0.0F}, {0.2F, 1.0F}, {0.0F, 1.0F}},
         {{0.2F, 0.0F}, {0.62F, 0.0F}, {0.7F, 0.2F}, {0.2F, 0.2F}},
         {{0.2F, 0.4F}, {0.54F, 0.4F}, {0.54F, 0.6F}, {0.2F, 0.6F}},
         {{0.2F, 0.8F}, {0.7F, 0.8F}, {0.62F, 1.0F}, {0.2F, 1.0F}}
      }
   );
   private static final DesertScene.Glyph R = new DesertScene.Glyph(
      0.76F,
      new float[][][]{
         {
            {0.0F, 0.0F}, {0.2F, 0.0F}, {0.2F, 0.36F}, {0.31F, 0.36F}, {0.51F, 0.0F}, {0.76F, 0.0F}, {0.55F, 0.37F}, {0.74F, 0.5F}, {0.74F, 0.88F},
            {0.62F, 1.0F}, {0.0F, 1.0F}
         },
         {{0.2F, 0.56F}, {0.2F, 0.8F}, {0.54F, 0.8F}, {0.54F, 0.56F}}
      },
      new float[][][]{
         {{0.0F, 0.0F}, {0.2F, 0.0F}, {0.2F, 1.0F}, {0.0F, 1.0F}},
         {{0.2F, 0.36F}, {0.31F, 0.36F}, {0.55F, 0.37F}, {0.54F, 0.56F}, {0.2F, 0.56F}},
         {{0.55F, 0.37F}, {0.74F, 0.5F}, {0.74F, 0.88F}, {0.54F, 0.8F}, {0.54F, 0.56F}},
         {{0.54F, 0.8F}, {0.74F, 0.88F}, {0.62F, 1.0F}},
         {{0.2F, 0.8F}, {0.54F, 0.8F}, {0.62F, 1.0F}, {0.2F, 1.0F}},
         {{0.31F, 0.36F}, {0.51F, 0.0F}, {0.76F, 0.0F}, {0.55F, 0.37F}}
      }
   );
   private static final DesertScene.Glyph[] WORD = new DesertScene.Glyph[]{C, Y, B, E, R};
   private static final float[] POS = new float[WORD.length];
   private static final float GAP = 0.17F;
   private static final float DEPTH = 0.3F;
   private static final float NEAR = 0.06F;
   /** Vorderseiten in kleine Stücke geteilt, damit Verlauf und Lichtstreifen weich laufen: x und y der Ecken. */
   private static final float[][][] CELLS = new float[WORD.length][][];
   /** Umriss in kurzen Stücken: Anfang, Ende. */
   private static final float[][][] RIMS = new float[WORD.length][][];
   /** Seitenflächen: Anfang, Ende, Richtung nach außen. */
   private static final float[][][] SIDES = new float[WORD.length][][];
   private static final int CYAN = 0x48CCFF;
   private static final int VIOLET = 0x9A5CFF;
   private static final int ICE = 0xD9F6FF;
   private static final int DEEP = 0x03040E;
   private static final float[] FS = new float[]{0.0F, 0.32F, 0.68F, 1.0F};
   private static final int[] FC = new int[]{0x6B36FF, 0x4B6DFF, 0x2FB4FF, 0xA9F0FF};
   /** Häuser: Winkel, Abstand, halbe Breite, Höhe, Zufall. Hinten zuerst. */
   private static final float[][] HOUSES = new float[104][];
   private static float X;
   private static float Z;
   private static float V;

   private CyberScene() {
   }

   private static int mix(int a, int b, float t) {
      return Draw.mix(a | 0xFF000000, b | 0xFF000000, t);
   }

   private static int al(int c, float a) {
      return Draw.fade(c | 0xFF000000, a);
   }

   private static float cl(double x) {
      return DesertScene.cl(x);
   }

   private static float rnd(int i) {
      return DesertScene.rnd(i);
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   static void paint(DesertScene s) {
      Draw d = s.d;
      boolean title = s.light >= 0.0F;
      float glow = title ? lerp(0.45F, 1.0F, s.light) : s.sun;
      float hz = s.midY + s.sinP / s.cosP * s.foc;
      sky(s, d, hz, glow);
      halo(s, glow);
      city(s, glow, title ? 1.0F : 0.25F * s.wake + 0.75F * s.sun);
      floor(s, d, hz, glow);
      s.base = s.midY;
      if (s.word) {
         mirror(s, title);
         grid(s, glow);
         letters(s, title);
         if (at(s, 0.0F, 0.0F, 0.0F)) {
            s.base = V;
         }
      } else {
         grid(s, glow);
      }

      if (s.sand) {
         motes(s, glow);
      }

      if (s.vignette) {
         d.ellipse(
            d.w / 2.0F,
            d.h * 0.52F,
            d.w * 0.74F,
            d.w * 0.74F,
            new float[]{d.h * 0.45F / (d.w * 0.74F), 0.75F, 1.0F},
            new int[]{al(DEEP, 0.0F), al(DEEP, 0.3F), al(DEEP, 0.72F)}
         );
      }

      float dark = title ? 0.0F : 1.0F - DesertScene.ss(DesertScene.seg(s.p, 0.0F, 0.07F));
      if (dark > 0.0F) {
         d.rect(0.0F, 0.0F, d.w, d.h, al(DEEP, dark));
      }
   }

   /** Punkt der Welt auf dem Bildschirm: X und V, Tiefe in Z. false, wenn er hinter der Kamera liegt. */
   private static boolean at(DesertScene s, float x, float y, float z) {
      x -= s.camX;
      y -= s.camY;
      z -= s.camZ;
      float a = x * s.cosY - z * s.sinY;
      float b = x * s.sinY + z * s.cosY;
      Z = b * s.cosP + y * s.sinP;
      if (Z < NEAR) {
         return false;
      }

      X = s.d.w / 2.0F + a / Z * s.foc;
      V = s.midY - (y * s.cosP - b * s.sinP) / Z * s.foc;
      return true;
   }

   /** Leuchtlinie: in der Mitte hell, nach außen weich weg. An beiden Enden eigene Farbe. */
   private static void beam(DesertScene s, float ax, float ay, float az, float bx, float by, float bz, float width, int ca, int cb) {
      if (ca >>> 24 < 3 && cb >>> 24 < 3) {
         return;
      }

      boolean first = at(s, ax, ay, az);
      float x0 = X;
      float y0 = V;
      float za = Z;
      boolean second = at(s, bx, by, bz);
      float x1 = X;
      float y1 = V;
      if (!first && !second) {
         return;
      }

      if (first != second) {
         float t = (NEAR * 1.01F - za) / (Z - za);
         float mx = lerp(ax, bx, t);
         float my = lerp(ay, by, t);
         float mz = lerp(az, bz, t);
         if (!at(s, mx, my, mz)) {
            return;
         }

         if (first) {
            x1 = X;
            y1 = V;
            cb = Draw.mix(ca, cb, t);
         } else {
            x0 = X;
            y0 = V;
            ca = Draw.mix(ca, cb, t);
         }
      }

      flat(s.d, x0, y0, x1, y1, width * s.k, ca, cb);
   }

   private static void flat(Draw d, float x0, float y0, float x1, float y1, float w, int ca, int cb) {
      if (Math.max(x0, x1) < -w || Math.min(x0, x1) > d.w + w || Math.max(y0, y1) < -w || Math.min(y0, y1) > d.h + w) {
         return;
      }

      float dx = x1 - x0;
      float dy = y1 - y0;
      float q = (float)Math.sqrt(dx * dx + dy * dy);
      if (q < 0.01F) {
         return;
      }

      float nx = -dy / q * w;
      float ny = dx / q * w;
      int za = ca & 0xFFFFFF;
      int zb = cb & 0xFFFFFF;
      d.quad(x0, y0, ca, x0 + nx, y0 + ny, za, x1 + nx, y1 + ny, zb, x1, y1, cb);
      d.quad(x0, y0, ca, x0 - nx, y0 - ny, za, x1 - nx, y1 - ny, zb, x1, y1, cb);
   }

   private static void sky(DesertScene s, Draw d, float hz, float glow) {
      int top = mix(0x03040F, 0x070820, glow);
      int high = mix(0x050719, 0x10104A, glow);
      int low = mix(0x0A0D33, 0x2A2399, glow);
      int rim = mix(0x141A55, 0x5B66FF, glow);
      float h = Math.max(1.0F, hz);
      d.gradV(0.0F, Math.min(0.0F, hz - h), d.w, h * 0.42F, top, high);
      d.gradV(0.0F, h * 0.42F, d.w, h * 0.36F, high, low);
      d.gradV(0.0F, h * 0.78F, d.w, h * 0.22F + 2.0F, low, rim);
      float yaw = (float)Math.atan2(s.sinY, s.cosY);

      // Sterne
      for (int i = 0; i < 190; i++) {
         float a = (rnd(i) - 0.5F) * 3.6F - yaw;
         float e = 0.03F + rnd(i + 300) * 0.62F;
         if (Math.abs(a) < 1.2F) {
            float x = d.w / 2.0F + (float)Math.tan(a) * s.foc;
            float y = s.midY - ((float)Math.tan(e) / (float)Math.cos(a) - s.sinP / s.cosP) * s.foc;
            if (x > -3.0F && x < d.w + 3.0F && y > -3.0F && y < hz) {
               float b = rnd(i + 600);
               float t = (0.25F + 0.75F * b * b) * (0.72F + 0.28F * (float)Math.sin(s.time * (1.0 + b * 1.6) + i)) * (0.35F + 0.65F * s.wake) * cl((hz - y) / (d.h * 0.12F));
               float r = (0.45F + 0.75F * b * b) * Math.max(1.0F, s.k);
               int c = i % 4 == 0 ? 0xC3A8FF : (i % 3 == 0 ? 0x9BE6FF : 0xF2F8FF);
               d.rect(x - r, y - r, r * 2.0F, r * 2.0F, al(c, t));
            }
         }
      }

      // Polarlicht: weiche Bänder, die langsam wandern
      for (int b = 0; b < 3; b++) {
         int c = b == 1 ? 0x35D2FF : (b == 0 ? 0x7A4DFF : 0x5C7BFF);
         float base = hz * (0.42F + 0.17F * b);
         float tall = hz * (0.34F + 0.06F * b);
         float px = 0.0F;
         float py = 0.0F;
         float pa = 0.0F;

         for (int i = 0; i <= 30; i++) {
            float u = i / 30.0F;
            float x = -0.08F * d.w + u * 1.16F * d.w;
            double q = u * (4.2 + b) + s.time * (0.10 + 0.03 * b) + b * 2.1 - yaw * 1.4;
            float y = base + (float)(Math.sin(q) * 0.09 + Math.sin(q * 2.3 + 1.0) * 0.04) * hz;
            float a = (0.10F + 0.10F * (float)Math.sin(q * 1.7 + b)) * (0.3F + 0.7F * glow) * s.wake * (float)Math.sin(Math.PI * cl(u));
            if (i > 0) {
               int l = al(c, Math.max(0.0F, pa));
               int r = al(c, Math.max(0.0F, a));
               int z = c & 0xFFFFFF;
               d.quad(px, py, l, x, y, r, x, y - tall, z, px, py - tall, z);
               d.quad(px, py, l, x, y, r, x, y + tall * 0.16F, z, px, py + tall * 0.16F, z);
            }

            px = x;
            py = y;
            pa = a;
         }
      }

      // Das Leuchten über der Stadt
      float cx = d.w / 2.0F - (float)Math.tan(Math.max(-1.3F, Math.min(1.3F, yaw))) * s.foc;
      d.ellipse(cx, hz, d.w * 0.85F, hz * 0.95F, new float[]{0.0F, 0.45F, 1.0F}, new int[]{al(0x7B45FF, 0.42F * glow), al(0x6A3DFF, 0.16F * glow), al(0x6A3DFF, 0.0F)});
      d.ellipse(cx, hz, d.w * 0.5F, hz * 0.42F, new float[]{0.0F, 0.4F, 1.0F}, new int[]{al(0x5CD6FF, 0.55F * glow), al(0x4AA8FF, 0.22F * glow), al(0x4AA8FF, 0.0F)});
   }

   /** Der große Ring hinter dem Wort, mit Skala und laufenden Bögen. */
   private static void halo(DesertScene s, float glow) {
      float a = (0.12F * s.wake + 0.88F * glow) * s.wake;
      if (a < 0.02F) {
         return;
      }

      float cy = 0.62F;
      float z = 5.4F;
      float r = 2.55F;
      if (at(s, 0.0F, cy, z)) {
         float cx = X;
         float y = V;
         float q = r / Z * s.foc;
         s.d.ellipse(cx, y, q, q, new float[]{0.0F, 0.62F, 1.0F}, new int[]{al(0x2C2C9E, 0.34F * a), al(0x35259A, 0.3F * a), al(0x5B3BE0, 0.34F * a)});
         s.d.ellipse(cx, y, q * 1.35F, q * 1.35F, new float[]{0.74F, 0.8F, 1.0F}, new int[]{al(VIOLET, 0.3F * a), al(VIOLET, 0.16F * a), al(VIOLET, 0.0F)});
      }

      int n = 96;

      for (int i = 0; i < n; i++) {
         double t0 = i * Math.PI * 2.0 / n;
         double t1 = (i + 1) * Math.PI * 2.0 / n;
         float x0 = (float)Math.cos(t0);
         float y0 = (float)Math.sin(t0);
         float x1 = (float)Math.cos(t1);
         float y1 = (float)Math.sin(t1);
         int c0 = al(mix(VIOLET, CYAN, y0 * 0.5F + 0.5F), 0.85F * a);
         int c1 = al(mix(VIOLET, CYAN, y1 * 0.5F + 0.5F), 0.85F * a);
         beam(s, x0 * r, cy + y0 * r, z, x1 * r, cy + y1 * r, z, 2.6F, c0, c1);
      }

      float turn = (float)(s.time * 0.045);

      for (int i = 0; i < 72; i++) {
         double t = turn + i * Math.PI / 36.0;
         float len = i % 6 == 0 ? 0.2F : 0.09F;
         float x0 = (float)Math.cos(t);
         float y0 = (float)Math.sin(t);
         int c = al(mix(VIOLET, CYAN, y0 * 0.5F + 0.5F), (i % 6 == 0 ? 0.7F : 0.36F) * a);
         beam(s, x0 * (r + 0.12F), cy + y0 * (r + 0.12F), z, x0 * (r + 0.12F + len), cy + y0 * (r + 0.12F + len), z, 1.5F, c, c);
      }

      for (int k = 0; k < 3; k++) {
         double from = -s.time * 0.12 + k * Math.PI * 2.0 / 3.0;
         float q = r - 0.17F;

         for (int i = 0; i < 12; i++) {
            double t0 = from + i * 0.055;
            double t1 = t0 + 0.055;
            int c0 = al(CYAN, a * 0.75F * i / 12.0F);
            int c1 = al(CYAN, a * 0.75F * (i + 1) / 12.0F);
            beam(
               s, (float)Math.cos(t0) * q, cy + (float)Math.sin(t0) * q, z, (float)Math.cos(t1) * q, cy + (float)Math.sin(t1) * q, z, 3.4F, c0, c1
            );
         }
      }
   }

   private static void city(DesertScene s, float glow, float light) {
      int haze = mix(0x10154A, 0x3F44D8, glow);
      boolean trails = false;

      for (int i = 0; i < HOUSES.length; i++) {
         float[] h = HOUSES[i];
         if (!trails && h[1] < 14.0F) {
            trails = true;
            traffic(s, light);
         }

         float sin = (float)Math.sin(h[0]);
         float cos = (float)Math.cos(h[0]);
         float cx = sin * h[1];
         float cz = cos * h[1];
         float tx = cos * h[2];
         float tz = -sin * h[2];
         float far = cl((h[1] - 10.5F) / 9.0F);
         int body = mix(mix(0x060820, 0x0D1138, glow), haze, 0.12F + 0.34F * far);
         int foot = mix(body, haze, 0.5F);
         if (!at(s, cx - tx, 0.0F, cz - tz)) {
            continue;
         }

         float x0 = X;
         float y0 = V;
         if (!at(s, cx + tx, 0.0F, cz + tz)) {
            continue;
         }

         float x1 = X;
         float y1 = V;
         if (Math.max(x0, x1) < -20.0F || Math.min(x0, x1) > s.d.w + 20.0F) {
            continue;
         }

         at(s, cx + tx, h[3], cz + tz);
         float x2 = X;
         float y2 = V;
         at(s, cx - tx, h[3], cz - tz);
         float x3 = X;
         float y3 = V;
         int kind = (int)(h[4] * 97.0F) % 5;
         s.d.quad(x0, y0, foot, x1, y1, foot, x2, y2, body, x3, y3, body);
         int neon = kind == 0 ? VIOLET : (kind == 1 ? CYAN : (kind == 2 ? 0x5B7CFF : 0x7F6BFF));
         float rim = (0.2F + 0.55F * light) * (1.0F - 0.45F * far);
         beam(s, cx - tx, h[3], cz - tz, cx + tx, h[3], cz + tz, 1.6F, al(neon, rim), al(neon, rim));
         float seen = Math.abs(x1 - x0);
         if (seen > 5.0F) {
            int cols = Math.max(1, Math.round(h[2] * 2.0F / 0.24F));
            int rows = Math.max(1, Math.round((h[3] - 0.2F) / 0.26F));
            int seed = (int)(h[4] * 100000.0F);

            for (int r = 0; r < rows; r++) {
               for (int c = 0; c < cols; c++) {
                  int id = seed + r * 31 + c * 7;
                  float lot = rnd(id);
                  // Manche Fenster gehen ab und zu an und aus
                  boolean on = lot < 0.3F || lot > 0.93F && rnd(id + (int)(s.time / 3.0 + lot * 40.0F)) < 0.5F;
                  if (on) {
                     float u0 = (c + 0.24F) / cols * 2.0F - 1.0F;
                     float u1 = (c + 0.76F) / cols * 2.0F - 1.0F;
                     float w0 = 0.1F + (r + 0.3F) * 0.26F;
                     float w1 = w0 + 0.12F;
                     float q0 = (w0 / h[3]);
                     float q1 = (w1 / h[3]);
                     if (q1 < 0.98F) {
                        float bright = (0.28F + 0.62F * rnd(id + 5)) * light * (1.0F - 0.35F * far);
                        int col = al(lot < 0.06F ? 0xF1F8FF : (lot < 0.17F ? 0x78DBFF : (lot < 0.25F ? 0xB493FF : 0x7C9BFF)), bright);
                        window(s.d, x0, y0, x1, y1, x2, y2, x3, y3, (u0 + 1.0F) / 2.0F, (u1 + 1.0F) / 2.0F, q0, q1, col);
                     }
                  }
               }
            }
         }

         // Leuchtstreifen und Antennen
         if (kind < 2 && h[3] > 1.7F) {
            float u = kind == 0 ? -0.72F : 0.72F;
            beam(
               s, cx + tx * u, h[3] * 0.16F, cz + tz * u, cx + tx * u, h[3] * 0.95F, cz + tz * u, 2.4F, al(neon, 0.1F * light), al(neon, 0.95F * light * (1.0F - 0.3F * far))
            );
         }

         if (kind == 3 && h[3] > 2.0F) {
            float mast = 0.35F + 0.4F * h[4];
            beam(s, cx, h[3], cz, cx, h[3] + mast, cz, 1.3F, al(0x8AA0FF, 0.7F * rim), al(0x8AA0FF, 0.9F * rim));
            float blink = (float)Math.pow(Math.max(0.0, Math.sin(s.time * 1.9 + h[4] * 60.0F)), 6.0);
            if (at(s, cx, h[3] + mast, cz)) {
               s.d.orb(X, V, 5.5F * s.k + 2.0F, al(i % 2 == 0 ? 0x74E8FF : 0xC79BFF, blink * light));
            }
         }
      }
   }

   /** Ein Fenster in der schräg stehenden Hauswand: Ecken unten links, unten rechts, oben rechts, oben links. */
   private static void window(
      Draw d, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float u0, float u1, float v0, float v1, int c
   ) {
      float ax = lerp(lerp(x0, x1, u0), lerp(x3, x2, u0), v0);
      float ay = lerp(lerp(y0, y1, u0), lerp(y3, y2, u0), v0);
      float bx = lerp(lerp(x0, x1, u1), lerp(x3, x2, u1), v0);
      float by = lerp(lerp(y0, y1, u1), lerp(y3, y2, u1), v0);
      float cx = lerp(lerp(x0, x1, u1), lerp(x3, x2, u1), v1);
      float cy = lerp(lerp(y0, y1, u1), lerp(y3, y2, u1), v1);
      float ex = lerp(lerp(x0, x1, u0), lerp(x3, x2, u0), v1);
      float ey = lerp(lerp(y0, y1, u0), lerp(y3, y2, u0), v1);
      d.quad(ax, ay, c, bx, by, c, cx, cy, c, ex, ey, c);
   }

   /** Gleiter zwischen den Häusern: Lichtpunkt mit Schweif. */
   private static void traffic(DesertScene s, float light) {
      for (int i = 0; i < 14; i++) {
         float y = 0.7F + rnd(i + 910) * 1.9F;
         float r = 14.6F + rnd(i + 930);
         float dir = i % 2 == 0 ? 1.0F : -1.0F;
         double a = rnd(i + 950) * 6.283 + dir * s.time * (0.035 + 0.03 * rnd(i + 970));
         int c = i % 3 == 0 ? 0xC59BFF : 0x8AE6FF;
         float x0 = (float)Math.sin(a) * r;
         float z0 = (float)Math.cos(a) * r;
         double b = a - dir * (0.05 + 0.05 * rnd(i + 990));
         beam(s, (float)Math.sin(b) * r, y, (float)Math.cos(b) * r, x0, y, z0, 1.8F, al(c, 0.0F), al(c, 0.95F * light));
         if (at(s, x0, y, z0)) {
            s.d.orb(X, V, 3.2F * s.k + 1.4F, al(0xFFFFFF, 0.8F * light));
         }
      }
   }

   private static void floor(DesertScene s, Draw d, float hz, float glow) {
      int near = mix(0x04050F, 0x05061A, glow);
      int mid = mix(0x060818, 0x0C0D3A, glow);
      int far = mix(0x0E1240, 0x3535C4, glow);
      float h = d.h - hz;
      if (h <= 0.0F) {
         return;
      }

      d.gradV(0.0F, hz, d.w, h * 0.14F, far, mid);
      d.gradV(0.0F, hz + h * 0.14F, d.w, h * 0.86F + 1.0F, mid, near);
      // Die helle Stadt spiegelt sich im Boden
      float yaw = (float)Math.atan2(s.sinY, s.cosY);
      float cx = d.w / 2.0F - (float)Math.tan(Math.max(-1.3F, Math.min(1.3F, yaw))) * s.foc;
      half(d, cx, hz, d.w * 0.62F, h * 0.42F, al(0x57CBFF, 0.34F * glow), al(0x6A48FF, 0.0F));
      half(d, cx, hz, d.w * 0.3F, h * 0.95F, al(0x7A5BFF, 0.24F * glow), al(0x6A48FF, 0.0F));
      d.gradV(0.0F, hz - 1.6F, d.w, 1.6F, al(0x9BE4FF, 0.0F), al(0x9BE4FF, 0.55F * glow));
      d.gradV(0.0F, hz, d.w, 2.4F, al(0x9BE4FF, 0.55F * glow), al(0x9BE4FF, 0.0F));
   }

   /** Untere Hälfte eines weichen Flecks. */
   private static void half(Draw d, float cx, float cy, float rx, float ry, int in, int out) {
      int n = 24;

      for (int i = 0; i < n; i++) {
         double a = i * Math.PI / n;
         double b = (i + 1) * Math.PI / n;
         float x0 = (float)Math.cos(a) * rx;
         float y0 = (float)Math.sin(a) * ry;
         float x1 = (float)Math.cos(b) * rx;
         float y1 = (float)Math.sin(b) * ry;
         int m = Draw.mix(in, out, 0.62F);
         d.quad(cx, cy, in, cx + x0 * 0.45F, cy + y0 * 0.45F, m, cx + x1 * 0.45F, cy + y1 * 0.45F, m, cx, cy, in);
         d.quad(cx + x0 * 0.45F, cy + y0 * 0.45F, m, cx + x0, cy + y0, out, cx + x1, cy + y1, out, cx + x1 * 0.45F, cy + y1 * 0.45F, m);
      }
   }

   private static final float[] ROWS = new float[]{-5.2F, -4.0F, -2.6F, -1.0F, 1.2F, 4.2F, 8.0F, 13.0F};

   private static float fade(float z, float camZ) {
      float t = cl(1.12F - (z - camZ) / 17.0F);
      return t * t;
   }

   /** Das Gitter auf dem Boden läuft langsam auf einen zu. */
   private static void grid(DesertScene s, float glow) {
      float a = (0.16F * s.wake + 0.4F * glow) * s.wake;
      float step = 0.62F;

      for (int i = -26; i <= 26; i++) {
         float x = i * step;
         int c = mix(CYAN, VIOLET, cl(Math.abs(x) / 7.5F));

         for (int j = 0; j + 1 < ROWS.length; j++) {
            beam(s, x, 0.0F, ROWS[j], x, 0.0F, ROWS[j + 1], 1.15F, al(c, a * fade(ROWS[j], s.camZ)), al(c, a * fade(ROWS[j + 1], s.camZ)));
         }
      }

      float slide = (float)(s.time * 0.22 % step);

      for (int j = 0; j < 30; j++) {
         float z = -5.4F + j * step + (step - slide);
         float f = a * fade(z, s.camZ) * 1.1F;
         int in = al(mix(CYAN, 0x6E7BFF, 0.3F), f);
         int out = al(VIOLET, 0.0F);
         beam(s, -4.0F, 0.0F, z, 4.0F, 0.0F, z, 1.15F, in, in);
         beam(s, -4.0F, 0.0F, z, -15.0F, 0.0F, z, 1.15F, in, out);
         beam(s, 4.0F, 0.0F, z, 15.0F, 0.0F, z, 1.15F, in, out);
      }
   }

   private static int ramp(float y) {
      for (int i = 1; i < FS.length; i++) {
         if (y <= FS[i]) {
            return mix(FC[i - 1], FC[i], (y - FS[i - 1]) / (FS[i] - FS[i - 1]));
         }
      }

      return FC[FC.length - 1] | 0xFF000000;
   }

   private static float lit(DesertScene s, float x, float y) {
      float v = (x + (y - 0.5F) * 0.35F - s.lightX) / 0.36F;
      return (float)Math.exp(-v * v);
   }

   /** Wie weit ein Buchstabe schon leuchtet. Beim Start gehen sie nacheinander an und flackern dabei kurz. */
   private static float power(DesertScene s, int li, boolean title) {
      if (title) {
         return lerp(0.62F, 1.0F, s.light);
      }

      float from = 0.42F + 0.035F * li;
      float t = DesertScene.seg(s.p, from, from + 0.1F);
      float on = DesertScene.ss(t);
      return t > 0.0F && t < 0.75F && rnd(li * 9 + (int)(s.time * 22.0)) < 0.45F ? on * 0.25F : on;
   }

   /** Kurzer Bildfehler: beim Start einmal kräftig, im Menü alle paar Sekunden ganz kurz. */
   private static float glitch(DesertScene s, boolean title) {
      if (title) {
         double t = s.time % 8.5;
         return t < 0.16 ? 0.55F : (t > 0.24 && t < 0.3 ? 0.4F : 0.0F);
      }

      float t = DesertScene.seg(s.p, 0.6F, 0.66F);
      return t > 0.0F && t < 1.0F ? 1.0F - t : 0.0F;
   }

   private static int front(DesertScene s, float x, float y, float power) {
      int off = mix(0x070A20, 0x18225C, 0.15F + 0.6F * cl(y) * s.wake);
      return mix(mix(off, ramp(y), power), 0xFFFFFF, lit(s, x, y) * (0.28F + 0.42F * power) * s.wake);
   }

   private static void cells(DesertScene s, int li, float dx, boolean mirror, float power, int tint, float alpha) {
      for (float[] c : CELLS[li]) {
         int n = c.length / 2;
         float[] x = PX[n];
         float[] y = PY[n];
         int[] col = PC[n];
         boolean all = true;

         for (int i = 0; i < n; i++) {
            float u = c[i * 2];
            float v = c[i * 2 + 1];
            all &= at(s, u + dx, mirror ? -v : v, 0.0F);
            x[i] = X;
            y[i] = V;
            if (mirror) {
               float t = 1.0F - cl(v / 0.95F);
               col[i] = Draw.fade(front(s, u, v, power), alpha * t * t);
            } else {
               col[i] = tint == 0 ? front(s, u, v, power) : al(tint, alpha);
            }
         }

         if (all) {
            for (int i = 1; i + 1 < n; i += 2) {
               int j = Math.min(i + 2, n - 1);
               s.d.quad(x[0], y[0], col[0], x[i], y[i], col[i], x[i + 1], y[i + 1], col[i + 1], x[j], y[j], col[j]);
            }
         } else if (!mirror && tint == 0) {
            float[][] w = new float[n][];
            int[] k = new int[n];

            for (int i = 0; i < n; i++) {
               w[i] = new float[]{c[i * 2] + dx, c[i * 2 + 1], 0.0F};
               k[i] = col[i];
            }

            s.poly(w, k);
         }
      }
   }

   private static final float[][] PX = new float[12][];
   private static final float[][] PY = new float[12][];
   private static final int[][] PC = new int[12][];

   private static void mirror(DesertScene s, boolean title) {
      for (int li = 0; li < WORD.length; li++) {
         float p = power(s, li, title);
         cells(s, li, 0.0F, true, p, 0, (0.1F + 0.34F * p) * s.wake);

         for (float[] r : RIMS[li]) {
            float t0 = 1.0F - cl(r[1] / 0.8F);
            float t1 = 1.0F - cl(r[3] / 0.8F);
            int c = mix(VIOLET, CYAN, (r[1] + r[3]) / 2.0F);
            beam(s, r[0], -r[1], 0.0F, r[2], -r[3], 0.0F, 2.2F, al(c, 0.3F * t0 * t0 * s.wake), al(c, 0.3F * t1 * t1 * s.wake));
         }
      }

      if (at(s, 0.0F, 0.0F, 0.0F)) {
         float p = title ? 0.7F + 0.3F * s.light : s.sun;
         float q = 1.0F / Z * s.foc;
         s.d.ellipse(X, V, q * 3.4F, q * 0.36F, new float[]{0.0F, 0.45F, 1.0F}, new int[]{al(0x55B9FF, 0.34F * p), al(0x7A55FF, 0.17F * p), al(0x7A55FF, 0.0F)});
      }
   }

   private static void letters(DesertScene s, boolean title) {
      int[] order = new int[WORD.length];

      for (int i = 0; i < order.length; i++) {
         int j = i;
         float far = Math.abs(POS[i] + WORD[i].width() / 2.0F - s.camX);

         while (j > 0 && Math.abs(POS[order[j - 1]] + WORD[order[j - 1]].width() / 2.0F - s.camX) < far) {
            order[j] = order[j - 1];
            j--;
         }

         order[j] = i;
      }

      float bad = glitch(s, title);

      for (int li : order) {
         float p = power(s, li, title);
         float[][] sides = SIDES[li];
         int n = 0;

         // Seitenflächen, die man sieht, hinten zuerst
         for (int i = 0; i < sides.length; i++) {
            float[] a = sides[i];
            float vx = s.camX - (a[0] + a[2]) / 2.0F;
            float vy = s.camY - (a[1] + a[3]) / 2.0F;
            if (a[4] * vx + a[5] * vy > 0.0F) {
               float f = vx * vx + vy * vy;
               int j = n++;

               while (j > 0 && FAR[j - 1] < f) {
                  FAR[j] = FAR[j - 1];
                  WHO[j] = WHO[j - 1];
                  j--;
               }

               FAR[j] = f;
               WHO[j] = i;
            }
         }

         for (int i = 0; i < n; i++) {
            side(s, sides[WHO[i]], p);
         }

         if (bad > 0.0F) {
            // Verschobene Farbbilder, wie bei einem gestörten Bildschirm
            float off = 0.055F * bad;
            cells(s, li, -off, false, p, 0x23E0FF, 0.5F * bad);
            cells(s, li, off, false, p, 0xB03BFF, 0.5F * bad);
         }

         cells(s, li, 0.0F, false, p, 0, 1.0F);

         for (float[] r : RIMS[li]) {
            float l = lit(s, (r[0] + r[2]) / 2.0F, (r[1] + r[3]) / 2.0F);
            int c = mix(mix(VIOLET, CYAN, (r[1] + r[3]) / 2.0F), ICE, 0.3F + 0.3F * p + 0.4F * l);
            int g = mix(VIOLET, CYAN, (r[1] + r[3]) / 2.0F);
            int soft = al(g, (0.13F + 0.13F * p + 0.12F * l) * s.wake);
            beam(s, r[0], r[1], 0.0F, r[2], r[3], 0.0F, 15.0F, soft, soft);
            int core = al(c, (0.72F + 0.28F * l) * s.wake);
            beam(s, r[0], r[1], 0.0F, r[2], r[3], 0.0F, 2.1F, core, core);
         }
      }
   }

   private static final float[] FAR = new float[64];
   private static final int[] WHO = new int[64];

   private static void side(DesertScene s, float[] a, float power) {
      // Flächen nach oben fangen mehr Licht als die nach unten
      int dark = mix(0x05071C, 0x141A52, 0.35F + 0.5F * a[5] + 0.25F * power);
      int neon0 = mix(VIOLET, CYAN, a[1]);
      int neon1 = mix(VIOLET, CYAN, a[3]);

      for (int i = 0; i < 3; i++) {
         float z0 = DEPTH * i / 3.0F;
         float z1 = DEPTH * (i + 1) / 3.0F;
         float t0 = 1.0F - i / 3.0F;
         float t1 = 1.0F - (i + 1) / 3.0F;
         float k = (0.16F + 0.42F * power) * s.wake;
         int c00 = mix(dark, neon0, t0 * t0 * k);
         int c10 = mix(dark, neon1, t0 * t0 * k);
         int c01 = mix(dark, neon0, t1 * t1 * k);
         int c11 = mix(dark, neon1, t1 * t1 * k);
         boolean ok = at(s, a[0], a[1], z0);
         float x0 = X;
         float y0 = V;
         ok &= at(s, a[2], a[3], z0);
         float x1 = X;
         float y1 = V;
         ok &= at(s, a[2], a[3], z1);
         float x2 = X;
         float y2 = V;
         ok &= at(s, a[0], a[1], z1);
         if (ok) {
            s.d.quad(x0, y0, c00, x1, y1, c10, x2, y2, c11, X, V, c01);
         } else {
            s.poly(new float[][]{{a[0], a[1], z0}, {a[2], a[3], z0}, {a[2], a[3], z1}, {a[0], a[1], z1}}, new int[]{c00, c10, c11, c01});
         }
      }

      int back = al(mix(neon0, neon1, 0.5F), 0.5F * s.wake);
      beam(s, a[0], a[1], DEPTH, a[2], a[3], DEPTH, 1.4F, back, back);
   }

   /** Leuchtende Teilchen, die langsam aufsteigen. */
   private static void motes(DesertScene s, float glow) {
      for (int i = 0; i < 90; i++) {
         float z = -4.6F + rnd(i + 40) * 8.0F;
         float x = -5.0F + rnd(i + 80) * 10.0F + 0.12F * (float)Math.sin(s.time * 0.7 + i);
         float speed = 0.05F + 0.09F * rnd(i + 120);
         float t = (float)((rnd(i + 160) + s.time * speed / 2.4) % 1.0);
         float y = t * 2.4F;
         if (at(s, x, y, z) && X > -9.0F && X < s.d.w + 9.0F) {
            float a = (float)Math.sin(t * Math.PI) * (0.25F + 0.75F * rnd(i + 200)) * (0.4F + 0.6F * glow) * s.wake * cl(Z * 0.9F - 0.3F);
            float r = Math.min(5.0F, (1.2F + 5.5F / Z)) * s.k;
            int c = i % 3 == 0 ? 0xB98CFF : 0x7FE2FF;
            s.d.orb(X, V, r * 1.7F, al(c, 0.75F * a));
            s.d.rect(X - r * 0.22F, V - r * 0.22F, r * 0.44F, r * 0.44F, al(0xFFFFFF, a));
         }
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

      for (int n = 3; n < PX.length; n++) {
         PX[n] = new float[n];
         PY[n] = new float[n];
         PC[n] = new int[n];
      }

      for (int li = 0; li < WORD.length; li++) {
         float ox = POS[li];
         List<float[]> cells = new ArrayList<>();

         for (float[][] f : WORD[li].faces()) {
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

            int nx = Math.max(1, Math.round((x1 - x0) / 0.1F));
            int ny = Math.max(1, Math.round((y1 - y0) / 0.1F));

            for (int j = 0; j < ny; j++) {
               float[][] band = DesertScene.cutY(DesertScene.cutY(f, lerp(y0, y1, (float)j / ny), 1), lerp(y0, y1, (float)(j + 1) / ny), -1);

               for (int i = 0; band.length >= 3 && i < nx; i++) {
                  float[][] c = DesertScene.cutX(DesertScene.cutX(band, lerp(x0, x1, (float)i / nx), 1), lerp(x0, x1, (float)(i + 1) / nx), -1);
                  if (c.length >= 3 && c.length < PX.length) {
                     float[] o = new float[c.length * 2];

                     for (int k = 0; k < c.length; k++) {
                        o[k * 2] = ox + c[k][0];
                        o[k * 2 + 1] = c[k][1];
                     }

                     cells.add(o);
                  }
               }
            }
         }

         CELLS[li] = cells.toArray(new float[0][]);
         List<float[]> rims = new ArrayList<>();
         List<float[]> sides = new ArrayList<>();

         for (float[][] o : WORD[li].outline()) {
            for (int i = 0; i < o.length; i++) {
               float[] a = o[i];
               float[] b = o[(i + 1) % o.length];
               float len = (float)Math.hypot(b[0] - a[0], b[1] - a[1]);
               sides.add(new float[]{ox + a[0], a[1], ox + b[0], b[1], (b[1] - a[1]) / len, (a[0] - b[0]) / len});
               int n = Math.max(1, (int)Math.ceil(len / 0.2F));

               for (int j = 0; j < n; j++) {
                  rims.add(
                     new float[]{
                        ox + lerp(a[0], b[0], (float)j / n),
                        lerp(a[1], b[1], (float)j / n),
                        ox + lerp(a[0], b[0], (float)(j + 1) / n),
                        lerp(a[1], b[1], (float)(j + 1) / n)
                     }
                  );
               }
            }
         }

         RIMS[li] = rims.toArray(new float[0][]);
         SIDES[li] = sides.toArray(new float[0][]);
      }

      // Drei Reihen Häuser rundherum. Hinter dem Wort sind sie niedriger, damit man es gut lesen kann
      for (int i = 0; i < HOUSES.length; i++) {
         int row = i < 40 ? 0 : (i < 74 ? 1 : 2);
         int in = row == 0 ? i : (row == 1 ? i - 40 : i - 74);
         int of = row == 0 ? 40 : (row == 1 ? 34 : 30);
         float a = (float)((in + 0.2F + 0.6F * rnd(i + 1200)) / of * Math.PI * 2.0);
         float off = (float)Math.abs(Math.IEEEremainder(a, Math.PI * 2.0));
         float side = cl((off - 0.12F) / 0.55F);
         float r = 19.5F - row * 3.6F + rnd(i + 1300) * 1.6F;
         float tall = (row == 0 ? 1.4F : (row == 1 ? 0.8F : 0.35F)) + (0.5F + 2.6F * rnd(i + 1400) * rnd(i + 1450)) * (0.3F + 0.95F * side) * (row == 2 ? 0.75F : 1.0F);
         HOUSES[i] = new float[]{a, r, 0.42F + 0.6F * rnd(i + 1500), tall, rnd(i + 1600)};
      }
   }
}
