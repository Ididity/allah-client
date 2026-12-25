package allahclient.render;

import java.util.Random;

/** Der Himmel im Cyber-Stil: Stadt am Horizont, Polarlicht, Gleiter und ein Neon-Gitter als Boden. Aufbau und Zwischenspeicher kommen vom Wüstenhimmel. */
final class CyberDome {
   // Farben von unten nach oben, zu denselben Höhen wie beim Wüstenhimmel
   private static final int[] DAY = new int[]{0x7F92DE, 0x9DB0F0, 0xBBC8FC, 0xCBD8FF, 0xB2C8FF, 0x8FB1FF, 0x6794FB, 0x4474EA, 0x2747B8};
   private static final int[] DAWN = new int[]{0x2A2468, 0x4C3FA0, 0x8D79E2, 0xB3A0FF, 0x957FF8, 0x7463E6, 0x5147C6, 0x332F97, 0x191A56};
   private static final int[] NIGHT = new int[]{0x0B0C2A, 0x141645, 0x21246A, 0x2C2F86, 0x20236A, 0x161850, 0x0E1038, 0x090A24, 0x050614};
   private static final int CYAN = 0x5CD6FF;
   private static final int VIOLET = 0xA274FF;
   private static final int LAYERS = 3;
   private static final float[] BASE = new float[]{-0.4F, -0.9F, -1.8F};
   private static final float[] FOG = new float[]{0.7F, 0.46F, 0.2F};
   /** Häuser je Reihe: Winkel, halbe Breite, Höhe (alles in Grad), Zufall, Form. */
   private static final float[][][] CITY = new float[LAYERS][][];
   private static final float[] SPAN = new float[]{-30.0F, -17.0F, -9.0F, -5.0F, -2.5F, 0.0F, 2.5F, 5.0F, 9.0F, 17.0F, 30.0F};

   private CyberDome() {
   }

   static int sky(SkyDome.Look l, float el, float n, float up) {
      int c = SkyDome.three(l, SkyDome.ramp(DAY, el), SkyDome.ramp(DAWN, el), SkyDome.ramp(NIGHT, el));
      c = SkyDome.mix(c, 0xD3EEFF, (float)Math.pow(n, 14.0) * (0.6F * l.dawn + 0.4F * l.day) * up);
      return SkyDome.mix(c, 0x3B25A8, (float)Math.pow(1.0F - n, 2.0) * 0.5F * l.dawn * up);
   }

   static int horizon(SkyDome.Look l) {
      return SkyDome.three(l, 0xBECCFF, 0x9B88F0, 0x262A78);
   }

   static int rain(SkyDome.Look l) {
      return SkyDome.three(l, 0x8E9CC9, 0x5A5391, 0x1A1D3E);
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
      float a = (l.night + 0.45F * l.dawn) * clear * Math.min(1.6F, l.clouds);
      if (a > 0.03F && l.detail() > 0) {
         aurora(l, o, a);
      }

      if (l.sy > -0.25F) {
         sun(l, o, clear);
      }

      if (l.sy < 0.25F && l.night > 0.02F) {
         moon(l, o, clear);
      }

      float veil = l.clouds * (l.day + 0.6F * l.dawn + 0.12F * l.night);
      if (veil > 0.03F && clear > 0.05F) {
         SkyDome.clouds(l, o, clear);
      }
   }

   /** Leuchtende Vorhänge aus Hellblau und Lila. */
   private static void aurora(SkyDome.Look l, SkyDome.Sink o, float k) {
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
               band(o, px, pe, ph, pa, az, el, h, a, -0.05F, 0.0F, 0.0F, 1.0F, 0x4FE0FF, 0x4FE0FF);
               band(o, px, pe, ph, pa, az, el, h, a, 0.0F, 0.34F, 1.0F, 0.5F, 0x4FE0FF, 0x6E86FF);
               band(o, px, pe, ph, pa, az, el, h, a, 0.34F, 1.0F, 0.5F, 0.0F, 0x6E86FF, 0x9A5CFF);
            }

            px = az;
            pe = el;
            ph = h;
            pa = a;
         }
      }
   }

   private static void band(
      SkyDome.Sink o, float x0, float e0, float h0, float a0, float x1, float e1, float h1, float a1, float t0, float t1, float k0, float k1, int c0, int c1
   ) {
      SkyDome.point(o, x0, e0 + h0 * t0, SkyDome.argb(a0 * k0, c0));
      SkyDome.point(o, x1, e1 + h1 * t0, SkyDome.argb(a1 * k0, c0));
      SkyDome.point(o, x1, e1 + h1 * t1, SkyDome.argb(a1 * k1, c1));
      SkyDome.point(o, x0, e0 + h0 * t1, SkyDome.argb(a0 * k1, c1));
   }

   private static void sun(SkyDome.Look l, SkyDome.Sink o, float clear) {
      float a = Math.min(1.0F, (l.sy + 0.25F) * 5.0F) * Math.max(l.day, l.dawn) * (0.25F + 0.75F * clear);
      float warm = l.dawn / Math.max(0.001F, l.day + l.dawn);
      float r = 0.044F * l.sun;
      int glow = SkyDome.mix(0xE2F4FF, 0xBDA4FF, warm);
      int rim = SkyDome.mix(0xBDEBFF, 0xC3ACFF, warm);
      SkyDome.disc(
         o,
         l.sx,
         l.sy,
         l.sz,
         new float[]{0.0F, 0.09F, 0.2F, 0.42F, 0.8F},
         new int[]{SkyDome.argb(0.6F * a, glow), SkyDome.argb(0.38F * a, glow), SkyDome.argb(0.18F * a, glow), SkyDome.argb(0.06F * a, glow), SkyDome.argb(0.0F, glow)}
      );
      SkyDome.disc(
         o,
         l.sx,
         l.sy,
         l.sz,
         new float[]{0.0F, r * 0.7F, r * 0.97F, r * 1.03F},
         new int[]{SkyDome.argb(a, 0xFFFFFF), SkyDome.argb(a, SkyDome.mix(0xFFFFFF, 0xEFE8FF, warm)), SkyDome.argb(a, rim), SkyDome.argb(0.0F, rim)}
      );
      hoop(l, o, l.sx, l.sy, l.sz, r * 1.55F, 0.0016F, SkyDome.argb(0.85F * a, SkyDome.mix(0xF2FBFF, 0xD9C8FF, warm)));
      hoop(l, o, l.sx, l.sy, l.sz, r * 2.15F, 0.0009F, SkyDome.argb(0.5F * a, SkyDome.mix(0xF2FBFF, 0xD9C8FF, warm)));
   }

   private static void moon(SkyDome.Look l, SkyDome.Sink o, float clear) {
      float a = l.night * clear;
      float r = 0.044F * l.moon;
      SkyDome.disc(
         o,
         -l.sx,
         -l.sy,
         -l.sz,
         new float[]{r, r * 2.2F, r * 5.0F, r * 10.0F},
         new int[]{SkyDome.argb(0.4F * a, 0x7FC9FF), SkyDome.argb(0.18F * a, 0x7D96FF), SkyDome.argb(0.07F * a, 0x8A6BFF), SkyDome.argb(0.0F, 0x8A6BFF)}
      );
      SkyDome.disc(
         o,
         -l.sx,
         -l.sy,
         -l.sz,
         new float[]{0.0F, r * 0.7F, r * 0.96F, r * 1.03F},
         new int[]{SkyDome.argb(a, 0xF3FBFF), SkyDome.argb(a, 0xDDEFFF), SkyDome.argb(a, 0xA9C9FF), SkyDome.argb(0.0F, 0xA9C9FF)}
      );
      hoop(l, o, -l.sx, -l.sy, -l.sz, r * 1.6F, 0.0014F, SkyDome.argb(0.8F * a, 0x86DCFF));
      hoop(l, o, -l.sx, -l.sy, -l.sz, r * 2.3F, 0.0008F, SkyDome.argb(0.45F * a, 0xB596FF));
   }

   /** Dünner Ring um Sonne oder Mond. */
   private static void hoop(SkyDome.Look l, SkyDome.Sink o, float x, float y, float z, float r, float w, int c) {
      float q = Math.max(w, l.px);
      SkyDome.disc(o, x, y, z, new float[]{r - q * 1.6F, r - q * 0.5F, r + q * 0.5F, r + q * 1.6F}, new int[]{c & 0xFFFFFF, c, c, c & 0xFFFFFF});
   }

   private static float lot(int i) {
      i *= 0x9E3779B1;
      i ^= i >>> 15;
      i *= 0x85EBCA77;
      i ^= i >>> 13;
      return (i & 0xFFFFFF) / 16777216.0F;
   }

   /** Rechteck in Grad neben az und über el. */
   private static void box(SkyDome.Look l, SkyDome.Sink o, float az, float el, float x0, float y0, float x1, float y1, int low, int high) {
      SkyDome.spot(l, o, az, el, 1.0F, x0, y0, low);
      SkyDome.spot(l, o, az, el, 1.0F, x1, y0, low);
      SkyDome.spot(l, o, az, el, 1.0F, x1, y1, high);
      SkyDome.spot(l, o, az, el, 1.0F, x0, y1, high);
   }

   /** Eine Reihe Häuser rundherum. */
   private static void row(SkyDome.Look l, SkyDome.Sink o, int k) {
      int haze = SkyDome.finish(l, horizon(l));
      int near = SkyDome.finish(l, SkyDome.three(l, 0x5E78D6, 0x2C2478, 0x080A26));
      int light = SkyDome.finish(l, SkyDome.three(l, 0x86A0F2, 0x44389E, 0x10133E));
      int body = 0xFF000000 | SkyDome.mix(near, haze, FOG[k]);
      int bright = 0xFF000000 | SkyDome.mix(light, haze, FOG[k]);
      float dark = Math.min(1.0F, l.night + 0.75F * l.dawn);
      float lamp = (0.16F * l.day + dark) * (1.0F - 0.6F * l.rain) * (1.0F - 0.45F * FOG[k]);
      float sun = (float)Math.atan2(l.sz, l.sx) - l.turn;
      float base = (float)Math.toRadians(BASE[k]);

      for (float[] b : CITY[k]) {
         float az = (float)Math.toRadians(b[0]);
         float w = b[1];
         float h = b[2] * l.dunes;
         int seed = (int)(b[3] * 1000000.0F);
         int form = (int)b[4];
         if (h < 0.05F) {
            continue;
         }

         // Zwei Seiten, eine davon heller
         boolean left = Math.sin(sun - az) < 0.0;
         float edge = w * (b[3] - 0.5F) * 0.9F;
         int one = left ? bright : body;
         int two = left ? body : bright;
         float hl = form == 2 ? h * 0.88F : h;
         SkyDome.flat(l, o, az, base, 1.0F, one, -w, -0.6F, -w, hl, edge, h, edge, -0.6F);
         SkyDome.flat(l, o, az, base, 1.0F, two, edge - 0.02F, -0.6F, edge - 0.02F, h, w, hl, w, -0.6F);
         float top = h;
         float half = w;
         if (form == 1) {
            // Aufsatz
            float t = h * (0.18F + 0.2F * b[3]);
            half = w * 0.62F;
            SkyDome.flat(l, o, az, base, 1.0F, one, -half, h - 0.05F, -half, h + t, edge * 0.62F, h + t, edge * 0.62F, h - 0.05F);
            SkyDome.flat(l, o, az, base, 1.0F, two, edge * 0.62F - 0.02F, h - 0.05F, edge * 0.62F - 0.02F, h + t, half, h + t, half, h - 0.05F);
            top = h + t;
         }

         int neon = lot(seed) < 0.55F ? CYAN : VIOLET;
         int glow = l.day > 0.5F ? SkyDome.mix(neon, 0xFFFFFF, 0.45F) : neon;
         if (k > 0 || form == 3) {
            // Leuchtkante am Dach
            float a = Math.min(1.0F, lamp * 0.85F + 0.12F);
            float px = Math.max(l.px * 57.3F, 0.035F);
            if (form == 2) {
               SkyDome.strip(l, o, az, base, 1.0F, SkyDome.argb(a * 0.8F, glow), px, px, -w, hl, edge, h, w, hl);
            } else {
               SkyDome.strip(l, o, az, base, 1.0F, SkyDome.argb(a * 0.8F, glow), px, px, -half, top, half, top);
            }
         }

         if (form == 3) {
            // Antenne mit Licht
            float t = 0.9F + 1.3F * b[3];
            SkyDome.strip(l, o, az, base, 1.0F, 0xFF000000 | SkyDome.mix(body & 0xFFFFFF, glow, 0.25F * dark), 0.1F, 0.04F, edge, h - 0.05F, edge, h + t);
            box(l, o, az, base, edge - 0.07F, h + t - 0.07F, edge + 0.07F, h + t + 0.07F, SkyDome.argb(lamp, 0xE4F7FF), SkyDome.argb(lamp, 0xE4F7FF));
         }

         if (lot(seed + 3) < (k == 0 ? 0.2F : 0.34F)) {
            // Leuchtband an der Wand, unten schwächer
            float x = -w + w * 2.0F * (0.12F + 0.76F * lot(seed + 4));
            float t = 0.05F + 0.04F * k;
            float up = Math.min(h, hl) - 0.25F;
            box(l, o, az, base, x - t * 2.6F, h * 0.2F, x, up, glow, SkyDome.argb(lamp * 0.3F, glow));
            box(l, o, az, base, x + t, h * 0.2F, x + t * 3.6F, up, glow, SkyDome.argb(lamp * 0.12F, glow));
            box(l, o, az, base, x, h * 0.16F, x + t, up, SkyDome.argb(lamp * 0.25F, glow), SkyDome.argb(Math.min(1.0F, lamp * 1.1F), SkyDome.mix(glow, 0xFFFFFF, 0.3F)));
         }

         if (l.detail() > 0 || k == 2) {
            windows(l, o, k, az, base, w, Math.min(h, hl), edge, seed, lamp);
         }
      }
   }

   private static void windows(SkyDome.Look l, SkyDome.Sink o, int k, float az, float base, float w, float h, float edge, int seed, float lamp) {
      float step = (l.detail() == 2 ? 0.44F : 0.66F) * (0.8F + 0.14F * k);
      float high = step * 0.86F;
      int cols = (int)((w * 2.0F - 0.3F) / step);
      int rows = (int)((h - 0.35F) / high);
      float x0 = -cols * step / 2.0F;
      float often = 0.24F + 0.3F * lot(seed + 11);
      float day = Math.min(1.0F, l.day);

      for (int i = 0; i < cols; i++) {
         float x = x0 + (i + 0.26F) * step;
         if (x < edge && x + step * 0.48F > edge) {
            continue;
         }

         for (int j = 0; j < rows; j++) {
            int id = seed + i * 131 + j * 17;
            float lot = lot(id);
            if (lot < often) {
               float y = 0.2F + (j + 0.3F) * high;
               float a = lamp * (0.4F + 0.6F * lot(id + 5)) * Math.min(1.0F, 0.35F + y * 0.45F);
               float q = lot / often;
               int c = q < 0.22F ? 0xEAF8FF : (q < 0.6F ? 0x7FD8FF : (q < 0.85F ? 0xB495FF : 0x7F9CFF));
               int f = SkyDome.argb(a, SkyDome.mix(c, 0xFFFFFF, 0.55F * day));
               box(l, o, az, base, x, y, x + step * 0.48F, y + high * 0.42F, f, f);
            }
         }
      }
   }

   /** Boden: gleichmäßig in der Farbe vom Horizont, damit das Ende der Welt nicht auffällt, darüber das Gitter. */
   private static void floor(SkyDome.Look l, SkyDome.Sink o) {
      int c = SkyDome.horizon(l) & 0xFFFFFF;
      if (l.mist) {
         SkyDome.mist(o, c);
      } else {
         for (int i = 0; i < 64; i++) {
            float a0 = i * 6.2832F / 64.0F;
            float a1 = (i + 1) * 6.2832F / 64.0F;
            float low = (float)Math.toRadians(BASE[2]);
            SkyDome.point(o, a0, low, 0xFF000000 | c);
            SkyDome.point(o, a1, low, 0xFF000000 | c);
            SkyDome.point(o, a1, -1.5708F, 0xFF000000 | c);
            SkyDome.point(o, a0, -1.5708F, 0xFF000000 | c);
         }
      }

      if (l.detail() > 0) {
         float k = (0.3F * l.day + 0.5F * l.dawn + 0.62F * l.night) * (1.0F - 0.7F * l.rain);
         int one = SkyDome.finish(l, SkyDome.three(l, 0x3C6BE8, 0x8FD9FF, 0x46C4FF));
         int two = SkyDome.finish(l, SkyDome.three(l, 0x6A4DE0, 0xC9A8FF, 0x8A5CFF));

         for (int i = -20; i <= 20; i++) {
            float x = i * 1.5F;

            for (int j = 0; j + 1 < SPAN.length; j++) {
               wire(l, o, x, SPAN[j], x, SPAN[j + 1], k, one, two);
               wire(l, o, SPAN[j], x, SPAN[j + 1], x, k, one, two);
            }
         }
      }
   }

   /** Ein Stück Linie auf dem Boden, eine Einheit unter dem Auge. */
   private static void wire(SkyDome.Look l, SkyDome.Sink o, float x0, float z0, float x1, float z1, float k, int one, int two) {
      float d0 = (float)Math.sqrt(x0 * x0 + z0 * z0 + 1.0F);
      float d1 = (float)Math.sqrt(x1 * x1 + z1 * z1 + 1.0F);
      float a0 = k * (float)Math.exp(-d0 / 8.0F);
      float a1 = k * (float)Math.exp(-d1 / 8.0F);
      if (a0 < 0.012F && a1 < 0.012F) {
         return;
      }

      int c0 = SkyDome.mix(one, two, d0 / 12.0F);
      int c1 = SkyDome.mix(one, two, d1 / 12.0F);
      boolean along = x0 == x1;
      float w0 = Math.max(l.px * 1.3F, 0.0016F) * d0 * (1.0F + d0 * 0.25F);
      float w1 = Math.max(l.px * 1.3F, 0.0016F) * d1 * (1.0F + d1 * 0.25F);

      for (int s = -1; s <= 1; s += 2) {
         ground(l, o, x0, z0, d0, SkyDome.argb(a0, c0));
         ground(l, o, x1, z1, d1, SkyDome.argb(a1, c1));
         float x = along ? x1 + w1 * s : x1;
         float z = along ? z1 : z1 + w1 * s;
         ground(l, o, x, z, (float)Math.sqrt(x * x + z * z + 1.0F), c1);
         x = along ? x0 + w0 * s : x0;
         z = along ? z0 : z0 + w0 * s;
         ground(l, o, x, z, (float)Math.sqrt(x * x + z * z + 1.0F), c0);
      }
   }

   private static void ground(SkyDome.Look l, SkyDome.Sink o, float x, float z, float d, int c) {
      float cos = (float)Math.cos(l.turn);
      float sin = (float)Math.sin(l.turn);
      o.v((x * cos - z * sin) / d, -1.0F / d, (x * sin + z * cos) / d, c);
   }

   /** Was sich schnell bewegt, in jedem Bild frisch: Gleiter und Lichtstrahlen. Nur wenige Flächen. */
   static void live(SkyDome.Look l, SkyDome.Sink o) {
      if (!l.caravan || l.detail() == 0) {
         return;
      }

      float k = (0.55F * l.day + 0.9F * l.dawn + l.night) * (1.0F - 0.75F * l.rain);
      if (l.night + l.dawn > 0.25F && l.detail() >= 2) {
         float a = 0.17F * Math.min(1.0F, l.night + 0.6F * l.dawn) * (1.0F - l.rain);

         for (int i = 0; i < 4; i++) {
            float az = i * 1.57F + 0.5F * lot(i + 60) + l.turn;
            float lean = 0.26F * (float)Math.sin(l.time * (0.11 + 0.03 * i) + i * 2.0);
            float el = 0.045F;
            float tall = 0.62F + 0.16F * lot(i + 70);
            int c = i % 2 == 0 ? 0x86DEFF : 0xB493FF;

            for (int s = -1; s <= 1; s += 2) {
               SkyDome.point(o, az, el, SkyDome.argb(a, c));
               SkyDome.point(o, az + lean, el + tall, c);
               SkyDome.point(o, az + lean + s * 0.055F, el + tall, c);
               SkyDome.point(o, az + s * 0.004F, el, c);
            }
         }
      }

      for (int i = 0; i < 18; i++) {
         float dir = i % 2 == 0 ? 1.0F : -1.0F;
         float speed = 0.012F + 0.02F * lot(i + 20);
         float az = lot(i + 30) * 6.2832F + dir * (float)(l.time * speed % 6.283185307) + l.turn;
         float el = 0.05F + 0.1F * lot(i + 40) + 0.004F * (float)Math.sin(l.time * 0.3 + i);
         float tail = -dir * (0.03F + 0.05F * lot(i + 50));
         float t = Math.max(l.px * 0.9F, 0.0009F);
         int c = i % 2 == 0 ? 0xA8EAFF : 0xC7A6FF;
         SkyDome.point(o, az + tail, el, c);
         SkyDome.point(o, az + tail, el, c);
         SkyDome.point(o, az, el + t, SkyDome.argb(0.8F * k, c));
         SkyDome.point(o, az, el - t, SkyDome.argb(0.8F * k, c));
         float r = t * 1.7F;
         int w = SkyDome.argb(0.95F * k, 0xF4FCFF);
         SkyDome.point(o, az - r, el - r, w);
         SkyDome.point(o, az + r, el - r, w);
         SkyDome.point(o, az + r, el + r, w);
         SkyDome.point(o, az - r, el + r, w);
      }
   }

   static {
      Random r = new Random(2077L);
      int[] n = new int[]{66, 52, 38};
      float[] low = new float[]{2.6F, 1.7F, 1.0F};
      float[] high = new float[]{8.2F, 6.4F, 4.6F};

      for (int k = 0; k < LAYERS; k++) {
         CITY[k] = new float[n[k]][];

         for (int i = 0; i < n[k]; i++) {
            float t = r.nextFloat();
            float w = 1.5F + 0.35F * k + 1.9F * r.nextFloat();
            float h = low[k] + (high[k] - low[k]) * t * t;
            float form = r.nextInt(4);
            if (r.nextFloat() < 0.13F) {
               // Turm
               h = high[k] * (1.1F + 0.5F * r.nextFloat());
               w *= 0.55F;
               form = 3.0F;
            }

            CITY[k][i] = new float[]{(i + (r.nextFloat() - 0.5F) * 0.9F) * 360.0F / n[k], w, h, r.nextFloat(), form};
         }
      }
   }
}
