package methodclient.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Der Himmel im Stil Method: Kämme aus Kristall am Horizont, davor eine gebrochene Ebene, nachts Polarlicht, am Tag eine Sonne mit Ring. Alles im Ton der gewählten Farbe. */
final class CrystalDome {
   // Farben von unten nach oben, zu den Höhen in SkyDome.STOPS
   private static final int[] DAY = new int[]{0x8FAFC2, 0xAECAD8, 0xD3E6EE, 0xE6F3F8, 0xCFE7F3, 0xA6D1EA, 0x74B4DF, 0x4490CB, 0x1E639F};
   /** Helligkeit, Sattheit und wie viel Nachtblau dazukommt. Der Ton ist der von der gewählten Farbe. */
   private static final double[][] DAWN = new double[][]{
      {0.30, 0.040, 0.0}, {0.43, 0.060, 0.0}, {0.68, 0.090, 0.0}, {0.87, 0.100, 0.0}, {0.82, 0.115, 0.0}, {0.72, 0.110, 0.06}, {0.58, 0.095, 0.2}, {0.43, 0.070, 0.45}, {0.30, 0.050, 0.7}
   };
   /** Wie stark die Höhen am Tag die gewählte Farbe annehmen. */
   private static final float[] BLEND = new float[]{1.0F, 1.0F, 1.0F, 1.0F, 0.9F, 0.62F, 0.28F, 0.1F, 0.0F};
   private static final int[] NIGHT = new int[]{0x04090E, 0x08121B, 0x10283A, 0x1C455C, 0x143344, 0x0D2331, 0x081723, 0x050E17, 0x02060B};
   private static final int LAYERS = 3;
   private static final float[] BASE = new float[]{-0.3F, -0.8F, -1.7F};
   private static final float[] FOG = new float[]{0.64F, 0.4F, 0.14F};
   /** Kristalle je Reihe: Winkel, halbe Breite, Höhe, Neigung (alles in Grad), Kante in der Mitte -1 bis 1, Zufall. Große stehen vor kleinen. */
   private static final float[][][] RIDGE = new float[LAYERS][][];
   /** Das Eis auf der Ebene: Ecken der Dreiecke, eine Einheit unter dem Auge, dazu Helligkeit. */
   private static final float[][] ICE;
   private static final int WHITE = 0xFFFFFF;

   private CrystalDome() {
   }

   static int sky(SkyDome.Look l, float el, float n, float up) {
      Tones t = tones(l);
      int c = SkyDome.three(l, SkyDome.ramp(t.day, el), SkyDome.ramp(t.dawn, el), SkyDome.ramp(t.night, el));
      c = SkyDome.mix(c, SkyDome.three(l, t.sunDay, t.sunDawn, t.sunNight), (float)Math.pow(n, 16.0) * (0.55F * l.dawn + 0.45F * l.day) * up);
      return SkyDome.mix(c, t.shade, (float)Math.pow(1.0F - n, 2.0) * 0.45F * l.dawn * up);
   }

   /** Gemischt ist die Landschaft in Blau wie Eis. Hier wird daraus derselbe Farbton wie bei der gewählten Farbe. */
   private static int ice(SkyDome.Look l, int c) {
      return Hue.ice(c, l.tint) & WHITE;
   }

   /** Die Verläufe vom Himmel für einen Farbton. Einmal gerechnet, dann nur noch abgelesen, auch vom Faden im Hintergrund. */
   private static final class Tones {
      private final int tint;
      private final int[] day = new int[DAY.length];
      private final int[] dawn = new int[DAY.length];
      private final int[] night = new int[DAY.length];
      private final int sunDay;
      private final int sunDawn;
      private final int sunNight;
      private final int shade;

      private Tones(SkyDome.Look l) {
         this.tint = l.tint;
         double[] q = Hue.of(l.tint);
         double k = Math.min(1.0, Math.max(0.0, q[1] - 0.008) / 0.05);

         for (int i = 0; i < DAY.length; i++) {
            // Am Horizont steht die gewählte Farbe, ganz oben bleibt der Himmel am Tag blau
            this.day[i] = SkyDome.mix(DAY[i], ice(l, DAY[i]), BLEND[i]);
            this.dawn[i] = SkyDome.mix(Hue.rgb(DAWN[i][0], DAWN[i][1] * k, q[2]) & WHITE, 0x1B2A52, (float)DAWN[i][2]);
            this.night[i] = ice(l, NIGHT[i]);
         }

         this.sunDay = ice(l, 0xF6FCFF);
         this.sunDawn = Hue.rgb(0.95, 0.045 * k, q[2]) & WHITE;
         this.sunNight = ice(l, 0x2A6480);
         this.shade = Hue.rgb(0.34, 0.07 * k, q[2] - 0.5) & WHITE;
      }
   }

   private static volatile Tones tones;

   private static Tones tones(SkyDome.Look l) {
      Tones t = tones;
      if (t == null || t.tint != l.tint) {
         tones = t = new Tones(l);
      }

      return t;
   }

   static int horizon(SkyDome.Look l) {
      return SkyDome.three(l, ice(l, 0xDCECF3), ice(l, 0xD9C4C8), ice(l, 0x173A4E));
   }

   static int rain(SkyDome.Look l) {
      return SkyDome.three(l, ice(l, 0xA9BBC6), ice(l, 0x6F8290), ice(l, 0x13222C));
   }

   static int cloud(SkyDome.Look l) {
      return SkyDome.three(l, ice(l, 0xFAFDFF), ice(l, 0xFFE4DC), ice(l, 0x2A5468));
   }

   static void build(SkyDome.Look l, SkyDome.Sink o, int part) {
      switch (part) {
         case SkyDome.DOME -> SkyDome.dome(l, o);
         case SkyDome.THINGS -> things(l, o);
         case SkyDome.FAR -> {
            row(l, o, 0);
            row(l, o, 1);
         }
         case SkyDome.NEAR -> {
            row(l, o, 2);
            floor(l, o);
         }
         default -> {
         }
      }
   }

   private static void things(SkyDome.Look l, SkyDome.Sink o) {
      float clear = 1.0F - l.rain;
      SkyDome.stars(l, o, clear);
      float a = (l.night + 0.3F * l.dawn) * clear;
      if (a > 0.03F && l.lights && l.detail() > 0) {
         SkyDome.aurora(l, o, a * 0.94F, ice(l, 0x6BF0CF), ice(l, 0x54C8F5), ice(l, 0x2C63C9));
      }

      if (l.sy > -0.25F) {
         sun(l, o, clear);
      }

      if (l.sy < 0.25F && l.night > 0.02F) {
         moon(l, o, clear);
      }

      if (l.clouds > 0.0F && clear > 0.05F) {
         SkyDome.clouds(l, o, clear);
      }
   }

   private static void sun(SkyDome.Look l, SkyDome.Sink o, float clear) {
      float a = Math.min(1.0F, (l.sy + 0.25F) * 5.0F) * Math.max(l.day, l.dawn) * (0.25F + 0.75F * clear);
      float warm = l.dawn / Math.max(0.001F, l.day + l.dawn);
      float r = 0.042F * l.sun;
      int glow = SkyDome.mix(ice(l, 0xF2FAFF), ice(l, 0xFFDCC4), warm);
      int rim = SkyDome.mix(ice(l, 0xDDF2FF), ice(l, 0xFFD2B4), warm);
      SkyDome.disc(
         o, l.sx, l.sy, l.sz, new float[]{0.0F, 0.09F, 0.2F, 0.42F, 0.8F},
         new int[]{SkyDome.argb(0.66F * a, glow), SkyDome.argb(0.4F * a, glow), SkyDome.argb(0.17F * a, glow), SkyDome.argb(0.06F * a, glow), SkyDome.argb(0.0F, glow)}
      );
      SkyDome.disc(
         o, l.sx, l.sy, l.sz, new float[]{0.0F, r * 0.7F, r * 0.97F, r * 1.03F},
         new int[]{SkyDome.argb(a, WHITE), SkyDome.argb(a, WHITE), SkyDome.argb(a, rim), SkyDome.argb(0.0F, rim)}
      );
      if (l.detail() == 0) {
         return;
      }

      // Eiskristalle in der Luft machen wirklich so einen Ring, 22 Grad um die Sonne, mit zwei Nebensonnen
      float ring = 0.404F, k = a * clear;
      SkyDome.disc(
         o, l.sx, l.sy, l.sz, new float[]{ring - 0.03F, ring - 0.004F, ring + 0.006F, ring + 0.075F},
         new int[]{SkyDome.argb(0.0F, ice(l, 0xFFE3CC)), SkyDome.argb(0.3F * k, ice(l, 0xFFEBDD)), SkyDome.argb(0.24F * k, ice(l, 0xEAF8FF)), SkyDome.argb(0.0F, ice(l, 0xCDEBFF))}
      );
      double flat = Math.sqrt(l.sx * l.sx + l.sz * l.sz);

      for (int s = -1; s <= 1; s += 2) {
         double t = s * 0.394 / Math.max(0.35, flat);
         float x = (float)(l.sx * Math.cos(t) - l.sz * Math.sin(t)), z = (float)(l.sx * Math.sin(t) + l.sz * Math.cos(t));
         SkyDome.disc(
            o, x, l.sy, z, new float[]{0.0F, 0.016F, 0.045F, 0.1F},
            new int[]{SkyDome.argb(0.7F * k, WHITE), SkyDome.argb(0.4F * k, ice(l, 0xFFF1E4)), SkyDome.argb(0.13F * k, ice(l, 0xDDF3FF)), SkyDome.argb(0.0F, ice(l, 0xDDF3FF))}
         );
      }
   }

   /** Der Mond: von vorn gesehen wie ein Brillant geschliffen. */
   private static void moon(SkyDome.Look l, SkyDome.Sink o, float clear) {
      float x = -l.sx, y = -l.sy, z = -l.sz;
      float a = l.night * clear;
      float r = 0.046F * l.moon;
      SkyDome.disc(
         o, x, y, z, new float[]{r * 0.9F, r * 2.2F, r * 5.0F, r * 11.0F},
         new int[]{SkyDome.argb(0.42F * a, ice(l, 0x9FE0FF)), SkyDome.argb(0.17F * a, ice(l, 0x6CC4F2)), SkyDome.argb(0.06F * a, ice(l, 0x4FA9E0)), SkyDome.argb(0.0F, ice(l, 0x4FA9E0))}
      );
      float[] px = new float[16], py = new float[16];

      for (int i = 0; i < 8; i++) {
         double t = i * Math.PI / 4.0 + 0.2, q = t + Math.PI / 8.0;
         px[i] = (float)Math.cos(t) * r;
         py[i] = (float)Math.sin(t) * r;
         px[i + 8] = (float)Math.cos(q) * r * 0.58F;
         py[i + 8] = (float)Math.sin(q) * r * 0.58F;
      }

      for (int i = 0; i < 8; i++) {
         int j = (i + 1) % 8;
         double t = i * Math.PI / 4.0 + 0.2;
         // Licht von links oben
         int out = shade(l, 0.5F + 0.44F * (float)Math.cos(t + 0.39 - 2.3)), in = shade(l, 0.56F + 0.36F * (float)Math.cos(t - 2.3));
         SkyDome.tri(o, x, y, z, px[i], py[i], px[j], py[j], px[i + 8], py[i + 8], SkyDome.argb(a, out));
         SkyDome.tri(o, x, y, z, px[i], py[i], px[i + 8], py[i + 8], px[(i + 7) % 8 + 8], py[(i + 7) % 8 + 8], SkyDome.argb(a, in));
         SkyDome.tri(o, x, y, z, 0.0F, 0.0F, px[i + 8], py[i + 8], px[j + 8], py[j + 8], SkyDome.argb(a, SkyDome.mix(ice(l, 0xE9F8FF), shade(l, 0.9F), 0.4F)));
      }
   }

   private static int shade(SkyDome.Look l, float v) {
      v = Math.max(0.0F, Math.min(1.0F, v));
      return v < 0.5F ? SkyDome.mix(ice(l, 0x4C93BD), ice(l, 0xA5DBF5), v * 2.0F) : SkyDome.mix(ice(l, 0xA5DBF5), ice(l, 0xFAFEFF), v * 2.0F - 1.0F);
   }

   /** Der Stein der Kristalle in der gewählten Farbe. */
   private static int stone(SkyDome.Look l, double light, double rich) {
      double[] q = Hue.of(l.tint);
      return Hue.rgb(light, rich * Math.min(1.0, Math.max(0.0, q[1] - 0.008) / 0.05), q[2]) & WHITE;
   }

   /** Ein Kamm aus Kristallen rundherum. */
   private static void row(SkyDome.Look l, SkyDome.Sink o, int k) {
      int haze = SkyDome.finish(l, horizon(l));
      int dark = 0xFF000000 | SkyDome.mix(SkyDome.finish(l, SkyDome.three(l, stone(l, 0.47, 0.105), stone(l, 0.38, 0.085), ice(l, 0x0A1C29))), haze, FOG[k]);
      int mid = 0xFF000000 | SkyDome.mix(SkyDome.finish(l, SkyDome.three(l, stone(l, 0.64, 0.13), stone(l, 0.53, 0.115), ice(l, 0x123246))), haze, FOG[k]);
      int lit = 0xFF000000 | SkyDome.mix(SkyDome.finish(l, SkyDome.three(l, stone(l, 0.82, 0.1), stone(l, 0.79, 0.11), ice(l, 0x235773))), haze, FOG[k]);
      int top = 0xFF000000 | SkyDome.mix(SkyDome.finish(l, SkyDome.three(l, stone(l, 0.95, 0.04), stone(l, 0.94, 0.05), ice(l, 0x5FB2D8))), haze, FOG[k] * 0.8F);
      float sun = (float)Math.atan2(l.sz, l.sx) - l.turn;
      if (l.night > 0.5F) {
         // Nachts kommt das Licht vom Mond
         sun += (float)Math.PI;
      }

      float base = (float)Math.toRadians(BASE[k]);

      for (float[] b : RIDGE[k]) {
         float h = b[2] * l.peaks;
         if (h < 0.05F) {
            continue;
         }

         float az = (float)Math.toRadians(b[0]), w = b[1] * (0.7F + 0.3F * Math.min(1.5F, l.peaks)), lean = b[3] * Math.min(1.6F, l.peaks), e = b[4] * w * 0.5F;
         boolean left = Math.sin(sun - az) < 0.0;
         float s0 = h * (0.66F + 0.08F * b[5]), s1 = h * (0.72F - 0.07F * b[5]), s2 = h * (0.6F + 0.12F * b[5]);
         float a = lean * 0.7F, tip = lean + w * (b[5] - 0.5F) * 0.5F;
         int one = left ? lit : mid, two = left ? dark : mid;
         if (!left) {
            one = dark;
            two = lit;
         }

         SkyDome.flat(l, o, az, base, 1.0F, one, -w, -0.6F, -w * 0.88F + a, s0, e + a, s1, e, -0.6F);
         SkyDome.flat(l, o, az, base, 1.0F, two, e - 0.01F, -0.6F, e - 0.01F + a, s1, w * 0.88F + a, s2, w, -0.6F);
         SkyDome.flat(l, o, az, base, 1.0F, left ? top : mid, -w * 0.88F + a, s0, tip, h, tip, h, e + a, s1);
         SkyDome.flat(l, o, az, base, 1.0F, left ? mid : top, e - 0.01F + a, s1, tip, h, tip, h, w * 0.88F + a, s2);
         if (k > 0 && l.detail() > 0) {
            // Die Kanten fangen das Licht
            float px = Math.max(l.px * 50.0F, 0.03F);
            int edge = SkyDome.argb(0.5F + 0.2F * k, top & WHITE);
            SkyDome.strip(l, o, az, base, 1.0F, edge, px, px * 0.6F, e + a, s1, tip, h);
            SkyDome.strip(l, o, az, base, 1.0F, SkyDome.argb(0.34F, top & WHITE), px * 0.4F, px, e, h * 0.1F, e + a, s1);
         }
      }
   }

   /** Die Ebene: in der Farbe vom Horizont, damit das Ende der Welt nicht auffällt, darüber schwach die Flächen vom Eis. */
   private static void floor(SkyDome.Look l, SkyDome.Sink o) {
      int c = SkyDome.horizon(l) & WHITE;
      if (l.mist) {
         SkyDome.mist(o, c);
      } else {
         float low = (float)Math.toRadians(BASE[2]);

         for (int i = 0; i < 64; i++) {
            float a0 = i * 6.2832F / 64.0F, a1 = (i + 1) * 6.2832F / 64.0F;
            SkyDome.point(o, a0, low, 0xFF000000 | c);
            SkyDome.point(o, a1, low, 0xFF000000 | c);
            SkyDome.point(o, a1, -1.5708F, 0xFF000000 | c);
            SkyDome.point(o, a0, -1.5708F, 0xFF000000 | c);
         }
      }

      if (l.detail() == 0) {
         return;
      }

      float k = (0.5F * l.day + 0.5F * l.dawn + 0.6F * l.night) * (1.0F - 0.7F * l.rain);
      int dark = SkyDome.finish(l, SkyDome.three(l, ice(l, 0x7FB4D2), ice(l, 0x5B7C9A), ice(l, 0x07141E))), lit = SkyDome.finish(l, SkyDome.three(l, WHITE, ice(l, 0xFFF0E8), ice(l, 0x4FA6CC)));
      float cos = (float)Math.cos(l.turn), sin = (float)Math.sin(l.turn);

      for (float[] t : ICE) {
         float mx = (t[0] + t[2] + t[4]) / 3.0F, mz = (t[1] + t[3] + t[5]) / 3.0F, far = (float)Math.sqrt(mx * mx + mz * mz);
         float a = k * (float)Math.exp(-far / 9.0F) * Math.abs(t[6] - 0.5F) * 1.3F;
         if (a < 0.012F) {
            continue;
         }

         int col = SkyDome.argb(a, t[6] < 0.5F ? dark : lit);

         for (int i = 0; i < 4; i++) {
            int j = Math.min(i, 2) * 2;
            float d = (float)Math.sqrt(t[j] * t[j] + t[j + 1] * t[j + 1] + 1.0F);
            o.v((t[j] * cos - t[j + 1] * sin) / d, -1.0F / d, (t[j] * sin + t[j + 1] * cos) / d, col);
         }
      }
   }

   /** In jedem Bild frisch, nur wenige Flächen: an den Spitzen blitzt es ab und zu, dazu Glitzer in der Luft. */
   static void live(SkyDome.Look l, SkyDome.Sink o) {
      if (!l.lights || l.detail() == 0) {
         return;
      }

      float k = (0.9F * l.day + l.dawn + 0.85F * l.night) * (1.0F - l.rain);

      for (int i = 0; i < 26; i++) {
         int row = i % 3 == 0 ? 1 : 2;
         float[] b = RIDGE[row][i * 7 % RIDGE[row].length];
         float t = (float)Math.sin(l.time * (0.5 + 0.4 * b[5]) + i * 2.4);
         t *= t;
         t *= t;
         t *= t * t;
         if (t < 0.02F || b[2] * l.peaks < 0.3F) {
            continue;
         }

         float lean = b[3] * Math.min(1.6F, l.peaks), w = b[1] * (0.7F + 0.3F * Math.min(1.5F, l.peaks));
         float az = (float)Math.toRadians(b[0] + lean + w * (b[5] - 0.5F) * 0.5F) + l.turn, el = (float)Math.toRadians(BASE[row] + b[2] * l.peaks);
         spark(o, az, el, 0.012F * (0.5F + 0.5F * t), SkyDome.argb(t * k, WHITE));
      }

      if (l.detail() >= 2) {
         for (int i = 0; i < 60; i++) {
            float q = i * 0.6180340F % 1.0F, t = (float)Math.sin(l.time * (0.9 + q) + i * 1.3);
            t *= t;
            t *= t;
            float az = i * 2.3999F + 0.02F * (float)Math.sin(l.time * 0.3 + i), el = 0.04F + 0.5F * ((q * 7.0F + (float)(1.0 - l.time * 0.006 % 1.0)) % 1.0F);
            spark(o, az, el, 0.0035F, SkyDome.argb(0.7F * t * k, WHITE));
         }
      }
   }

   /** Ein kleiner vierzackiger Blitz. */
   private static void spark(SkyDome.Sink o, float az, float el, float r, int c) {
      int z = c & WHITE;
      float t = r * 0.13F;
      SkyDome.point(o, az - r, el, z);
      SkyDome.point(o, az, el - t, c);
      SkyDome.point(o, az + r, el, z);
      SkyDome.point(o, az, el + t, c);
      SkyDome.point(o, az, el - r, z);
      SkyDome.point(o, az + t, el, c);
      SkyDome.point(o, az, el + r, z);
      SkyDome.point(o, az - t, el, c);
   }

   static {
      Random r = new Random(1887L);
      int[] groups = new int[]{15, 13, 9};
      float[] high = new float[]{8.6F, 6.6F, 4.4F};
      float[] wide = new float[]{1.5F, 1.35F, 1.05F};

      for (int k = 0; k < LAYERS; k++) {
         List<float[]> all = new ArrayList<>();

         for (int g = 0; g < groups[k]; g++) {
            // Immer ein paar zusammen, aus einer Wurzel, außen kleiner und schräger
            float mid = (g + (r.nextFloat() - 0.5F) * 0.7F) * 360.0F / groups[k], size = 0.45F + 0.55F * r.nextFloat();
            int n = 5 + r.nextInt(4);

            for (int i = 0; i < n; i++) {
               float at = n == 1 ? 0.0F : i * 2.0F / (n - 1) - 1.0F, side = Math.abs(at);
               float h = high[k] * size * (1.0F - 0.62F * side) * (0.72F + 0.4F * r.nextFloat());
               all.add(new float[]{
                  mid + at * (3.4F + 2.6F * size) + (r.nextFloat() - 0.5F), wide[k] * (0.55F + 0.5F * size) * (1.0F - 0.3F * side), h,
                  at * h * 0.42F + (r.nextFloat() - 0.5F) * 0.5F, r.nextFloat() * 1.4F - 0.7F, r.nextFloat()
               });
            }
         }

         all.sort((a, b) -> Float.compare(Math.abs(b[3]), Math.abs(a[3])));
         RIDGE[k] = all.toArray(new float[0][]);
      }

      List<float[]> ice = new ArrayList<>();
      int n = 15;
      float[][][] g = new float[n + 1][n + 1][];

      for (int i = 0; i <= n; i++) {
         for (int j = 0; j <= n; j++) {
            // Nach außen werden die Felder größer
            float u = i * 2.0F / n - 1.0F, v = j * 2.0F / n - 1.0F;
            g[i][j] = new float[]{26.0F * u * (0.35F + 0.65F * Math.abs(u)) + (r.nextFloat() - 0.5F) * 1.1F, 26.0F * v * (0.35F + 0.65F * Math.abs(v)) + (r.nextFloat() - 0.5F) * 1.1F};
         }
      }

      for (int i = 0; i < n; i++) {
         for (int j = 0; j < n; j++) {
            float[] a = g[i][j], b = g[i + 1][j], c = g[i + 1][j + 1], d = g[i][j + 1];
            float[][][] two = (i + j & 1) == 0 ? new float[][][]{{a, b, c}, {a, c, d}} : new float[][][]{{a, b, d}, {b, c, d}};

            for (float[][] t : two) {
               ice.add(new float[]{t[0][0], t[0][1], t[1][0], t[1][1], t[2][0], t[2][1], r.nextFloat()});
            }
         }
      }

      ICE = ice.toArray(new float[0][]);
   }
}
