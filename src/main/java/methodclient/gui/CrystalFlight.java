package methodclient.gui;

import methodclient.render.Draw;
import methodclient.render.Hue;
import methodclient.render.Theme;

/** Die Welt von Flappy Falke im Stil Method: Kristalle am Horizont und Säulen aus geschliffenem Stein, alles im Ton der gewählten Farbe. */
final class CrystalFlight {
   private static final float W = Flight.W;
   private static final float H = Flight.H;
   private static final float FLOOR = Flight.FLOOR;
   /** Helligkeit und Sattheit für Abend, Nacht, Morgen und Tag, in der Reihenfolge der Farben von FalconScreen. */
   private static final double[][] LOOK = new double[][]{
      {0.24, 0.05, 0.45, 0.11, 0.76, 0.14, 0.52, 0.11, 0.44, 0.1, 0.29, 0.07, 0.34, 0.08, 0.21, 0.05, 0.3, 0.07, 0.16, 0.035, 0.9, 0.09, 0.68, 0.145, 0.33, 0.085, 0.95, 0.06},
      {0.11, 0.018, 0.18, 0.04, 0.33, 0.08, 0.25, 0.055, 0.27, 0.06, 0.17, 0.035, 0.21, 0.045, 0.13, 0.022, 0.19, 0.04, 0.1, 0.015, 0.84, 0.11, 0.58, 0.13, 0.24, 0.06, 0.88, 0.08},
      {0.4, 0.06, 0.66, 0.1, 0.9, 0.075, 0.72, 0.085, 0.62, 0.11, 0.45, 0.095, 0.5, 0.11, 0.32, 0.075, 0.45, 0.095, 0.27, 0.055, 0.94, 0.065, 0.73, 0.14, 0.38, 0.095, 0.98, 0.03},
      {0.68, 0.08, 0.82, 0.065, 0.95, 0.03, 0.85, 0.05, 0.77, 0.09, 0.61, 0.1, 0.66, 0.115, 0.47, 0.1, 0.6, 0.105, 0.4, 0.085, 0.97, 0.035, 0.74, 0.135, 0.42, 0.1, 0.995, 0.01}
   };
   private static final float[] STARS = new float[]{0.4F, 1.0F, 0.12F, 0.0F, 0.4F};
   private static final float[] SUN = new float[]{196.0F, 62.0F, 204.0F, 66.0F, 196.0F};
   private static final int[][] DAY = new int[LOOK.length][14];
   private static int from;

   private CrystalFlight() {
   }

   /** Die Farben einer Tageszeit. Neu gerechnet wird nur, wenn jemand eine andere Farbe ausgesucht hat. */
   static int[] day(int i) {
      int c = Theme.plate();
      if (c != from) {
         from = c;
         double[] q = Hue.of(c);
         double k = Math.min(1.0, Math.max(0.0, q[1] - 0.008) / 0.05);

         for (int a = 0; a < DAY.length; a++) {
            for (int b = 0; b < DAY[a].length; b++) {
               DAY[a][b] = Hue.rgb(LOOK[a][b * 2], LOOK[a][b * 2 + 1] * k, q[2]);
            }
         }
      }

      return DAY[i % DAY.length];
   }

   private static float lot(int i) {
      return Minigame.Game.lot(i);
   }

   private static float key(float[] k, float sky) {
      int a = (int)sky % 4;
      float t = sky - (int)sky;
      return k[a] + (k[a + 1] - k[a]) * t * t * (3.0F - 2.0F * t);
   }

   static void heaven(Draw d, int[] pal, float sky, double clock) {
      int top = pal[FalconScreen.TOP], mid = pal[FalconScreen.MID], low = pal[FalconScreen.LOW], sun = pal[FalconScreen.SUN];
      d.gradV(-10.0F, -10.0F, W + 20.0F, 150.0F, top, mid);
      d.gradV(-10.0F, 140.0F, W + 20.0F, 118.0F, mid, low);
      d.rect(-10.0F, 258.0F, W + 20.0F, 60.0F, low);
      float stars = key(STARS, sky);
      if (stars > 0.02F) {
         for (int i = 0; i < 60; i++) {
            float glint = 0.55F + 0.45F * (float)Math.sin(clock * (1.0 + 2.0 * lot(i + 300)) + i);
            d.circle(W * lot(i + 900), 170.0F * lot(i + 1300), 0.5F + 0.7F * lot(i + 700), Draw.fade(sun, stars * glint * 0.85F));
         }
      }

      float x = W * 0.73F, y = key(SUN, sky);
      d.orb(x, y, 118.0F, Draw.fade(sun, 0.3F));
      d.ring(x, y, 46.0F, 1.1F, Draw.fade(sun, 0.3F));
      d.ring(x, y, 48.5F, 0.6F, Draw.fade(sun, 0.16F));
      d.circle(x, y, 16.0F, sun);
   }

   /** Ganz hinten stehen große Kristalle in Gruppen, im Dunst. */
   static void far(Draw d, int[] pal, double way) {
      int first = (int)Math.floor(way / 104.0) - 2, last = (int)Math.floor((way + W) / 104.0) + 2;
      int c = pal[FalconScreen.FAR], haze = pal[FalconScreen.LOW];
      int dark = Draw.mix(c, pal[FalconScreen.HILL_DARK], 0.45F), lit = Draw.mix(c, pal[FalconScreen.LIT], 0.34F);

      for (int i = first; i <= last; i++) {
         float x = (float)(i * 104 - way) + 42.0F * lot(i * 5);
         int n = 4 + (int)(3.0F * lot(i * 5 + 1));

         for (int k = 0; k < n; k++) {
            // Erst die äußeren, die in der Mitte stehen davor
            int s = k % 2 == 0 ? k / 2 : n - 1 - k / 2;
            float q = s - (n - 1) / 2.0F;
            float h = (52.0F + 58.0F * lot(i * 31 + s)) * (1.0F - 0.13F * Math.abs(q));
            stone(d, x + q * 15.0F, 262.0F, q * 0.15F + 0.12F * (lot(i * 31 + s + 9) - 0.5F), h, 7.5F + 5.0F * lot(i * 31 + s + 17), dark, c, lit, haze);
         }
      }
   }

   /** Ein stehender Kristall: links im Schatten, rechts im Licht, oben schräg geschliffen. Nach unten verliert er sich im Dunst. */
   private static void stone(Draw d, float x, float y, float lean, float h, float w, int dark, int mid, int lit, int haze) {
      if (x + w + Math.abs(lean) * h < -12.0F || x - w - Math.abs(lean) * h > W + 12.0F) {
         return;
      }

      float nx = x + lean * h * 0.74F, neck = y - h * 0.74F, tx = x + lean * h + w * 0.1F, top = y - h, e = w * 0.14F;
      int a = Draw.mix(dark, haze, 0.75F), b = Draw.mix(mid, haze, 0.75F);
      d.quad(x - w, y, a, x + e, y, a, nx + e, neck - h * 0.04F, dark, nx - w * 0.9F, neck, dark);
      d.quad(x + e, y, b, x + w, y, b, nx + w * 0.86F, neck + h * 0.05F, mid, nx + e, neck - h * 0.04F, mid);
      d.poly(Draw.mix(dark, mid, 0.55F), nx - w * 0.9F, neck, nx + e, neck - h * 0.04F, tx, top);
      d.poly(lit, nx + e, neck - h * 0.04F, nx + w * 0.86F, neck + h * 0.05F, tx, top);
      d.line(nx + w * 0.86F, neck + h * 0.05F, tx, top, 0.8F, lit);
      d.line(tx, top, nx - w * 0.9F, neck, 0.8F, mid);
   }

   /** Eine Reihe gebrochener Steine: jeder Gipfel hat eine helle und eine dunkle Seite. */
   static void ridge(Draw d, int[] pal, double way, float apart, float low, float high, int lit, int dark, int salt) {
      float base = FLOOR + 3.0F;
      int one = pal[lit], two = pal[dark], foot = Draw.mix(one, two, 0.5F);
      d.gradV(-10.0F, base - low, W + 20.0F, low, Draw.mix(one, two, 0.4F), foot);
      int first = (int)Math.floor(way / apart) - 2, last = (int)Math.floor((way + W) / apart) + 2;

      for (int i = first; i <= last; i++) {
         float h = low + 6.0F + (high - low) * lot(i * 3 + 1 + salt);
         float x = (float)(i * apart - way) + lot(i * 3 + salt) * apart * 0.45F;
         float l = x - apart * (0.42F + 0.26F * lot(i * 3 + 2 + salt)), r = x + apart * (0.7F + 0.35F * lot(i * 7 + salt));
         if (r < -12.0F || l > W + 12.0F) {
            continue;
         }

         float m = x + apart * 0.16F * (lot(i * 7 + 3 + salt) - 0.2F), y = base - h;
         int shine = Draw.mix(one, pal[FalconScreen.LIT], 0.2F);
         d.quad(l, base, foot, m, base, two, x, y, two, x, y, two);
         d.quad(m, base, foot, r, base, foot, x, y, one, x, y, one);
         // Auf der hellen Seite noch eine kleine Fläche, die mehr Licht abbekommt
         float q = x + (r - x) * 0.42F, qy = y + h * 0.42F;
         d.poly(Draw.fade(shine, 0.75F), x, y, q, qy, x + (m - x) * 0.7F + 3.0F, y + h * 0.66F);
         d.line(x, y, r, base, 1.0F, Draw.mix(one, pal[FalconScreen.LIT], 0.45F), foot);
         d.line(l, base, x, y, 1.0F, foot, Draw.mix(two, one, 0.5F));
      }
   }

   static void ground(Draw d, int[] pal, double way) {
      int a = pal[FalconScreen.SAND], b = pal[FalconScreen.SAND_DARK], lit = pal[FalconScreen.LIT];
      float deep = H - FLOOR + 10.0F;
      d.gradV(-10.0F, FLOOR, W + 20.0F, deep, a, b);
      int first = (int)Math.floor(way / 38.0) - 2, last = (int)Math.floor((way + W) / 38.0) + 2;

      for (int i = first; i <= last; i++) {
         float x = (float)(i * 38 - way), n = x + 38.0F;
         float u = x + 16.0F * (lot(i * 3) - 0.5F), v = n + 16.0F * (lot(i * 3 + 3) - 0.5F), low = (u + v) / 2.0F - 6.0F + 12.0F * lot(i * 3 + 1);
         d.poly(Draw.fade(lit, 0.03F + 0.1F * lot(i * 3 + 2)), u, FLOOR, v, FLOOR, low, FLOOR + 15.0F);
         d.poly(Draw.fade(b, 0.25F + 0.3F * lot(i * 3 + 4)), v, FLOOR, low, FLOOR + 15.0F, v + 8.0F, H + 4.0F);
      }

      d.rect(-10.0F, FLOOR, W + 20.0F, 1.3F, Draw.mix(a, lit, 0.5F));
   }

   /** Der Schaft einer Säule, drei Seiten und schräge Schnitte, von der Lücke weg. way: -1 nach oben, 1 nach unten. */
   static void shaft(Draw d, int[] pal, int n, float x, float from, int way, float end) {
      float w = Flight.WIDE, a = Math.min(from, end), h = Math.abs(end - from);
      int lit = pal[FalconScreen.LIT], rock = pal[FalconScreen.ROCK], dark = pal[FalconScreen.DARK];
      float one = x + w * 0.3F, two = x + w * 0.72F;
      // Weg von der Lücke wird es dunkler, so fällt die Lücke selbst auf
      int near0 = Draw.mix(dark, rock, 0.35F), far0 = Draw.mix(dark, 0xFF000000, 0.25F);
      int near1 = rock, far1 = Draw.mix(rock, dark, 0.6F);
      int near2 = Draw.mix(rock, lit, 0.55F), far2 = Draw.mix(rock, dark, 0.25F);
      boolean up = way < 0;
      d.gradV(x, a, one - x, h, up ? far0 : near0, up ? near0 : far0);
      d.gradV(one, a, two - one, h, up ? far1 : near1, up ? near1 : far1);
      d.gradV(two, a, x + w - two, h, up ? far2 : near2, up ? near2 : far2);
      float y = 0.0F;

      for (int i = 0; y < h; i++) {
         int s = n * 53 + i * 7 + (up ? 3 : 900);
         float t = 15.0F + 22.0F * lot(s), to = y + t;
         float p = from + way * y, q = from + way * Math.min(h, to), c = from + way * Math.min(h, y + t * (0.3F + 0.4F * lot(s + 1)));
         if (lot(s + 2) < 0.62F) {
            d.poly(Draw.fade(lit, 0.08F + 0.16F * lot(s + 3)), one, p, two, c, one, q);
         }

         if (lot(s + 4) < 0.6F) {
            d.poly(Draw.fade(lit, 0.1F + 0.24F * lot(s + 5)), two, p, x + w, p, two, q);
         }

         if (lot(s + 6) < 0.6F) {
            d.poly(Draw.fade(0xFF000000, 0.06F + 0.14F * lot(s + 7)), x, c, one, p, one, q);
         }

         y = to;
      }

      d.rect(one - 0.4F, a, 0.8F, h, Draw.fade(lit, 0.34F));
      d.rect(two - 0.4F, a, 0.8F, h, Draw.fade(lit, 0.6F));
      d.rect(x, a, 0.9F, h, Draw.mix(dark, rock, 0.5F));
      d.rect(x + w - 1.0F, a, 1.0F, h, lit);
   }

   /** Die Platte am Rand der Lücke: schräg geschliffen, in der Mitte ein leuchtender Stein. */
   static void plate(Draw d, int[] pal, float l, float y, float w, float h) {
      int lit = pal[FalconScreen.LIT], rock = pal[FalconScreen.ROCK], dark = pal[FalconScreen.DARK];
      d.glow(l + 2.0F, y + 2.0F, w - 4.0F, h - 4.0F, 3.0F, 11.0F, Draw.fade(Theme.on(), 0.3F));
      d.form(l, y, w, h, 3.4F, (p, q) -> Draw.mix(Draw.mix(dark, rock, 0.45F), Draw.mix(rock, lit, 0.72F), (p - l) / w * 0.75F + (y + h - q) / h * 0.25F), 1);
      d.rect(l + 3.6F, y + 0.4F, w - 7.2F, 1.2F, Draw.fade(lit, 0.9F));
      d.rect(l + 3.6F, y + h - 1.5F, w - 7.2F, 1.2F, Draw.fade(dark, 0.75F));
      d.gem(l + w / 2.0F, y + h / 2.0F, 6.2F, 3.6F, Theme.on());
   }
}
