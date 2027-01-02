package methodclient.gui;

import methodclient.core.Lang;
import methodclient.render.Draw;
import methodclient.render.Hue;
import methodclient.render.Icons;
import methodclient.render.Theme;

/** Malt Spielkarten: im Stil Method hell mit der gewählten Farbe, im Cyber-Stil leuchtend, im Stil Allah auf Papier mit Goldrand. */
final class Cards {
   static final float W = 50.0F;
   static final float H = 70.0F;
   /** Wo auf einer Zahlenkarte die Zeichen sitzen: Spalte von -1 bis 1, Zeile von -1 bis 1. */
   private static final float[][] PIPS = new float[][]{
      {},
      {},
      {0, -1, 0, 1},
      {0, -1, 0, 0, 0, 1},
      {-1, -1, 1, -1, -1, 1, 1, 1},
      {-1, -1, 1, -1, 0, 0, -1, 1, 1, 1},
      {-1, -1, 1, -1, -1, 0, 1, 0, -1, 1, 1, 1},
      {-1, -1, 1, -1, 0, -0.5F, -1, 0, 1, 0, -1, 1, 1, 1},
      {-1, -1, 1, -1, 0, -0.5F, -1, 0, 1, 0, 0, 0.5F, -1, 1, 1, 1},
      {-1, -1, 1, -1, -1, -0.34F, 1, -0.34F, 0, 0, -1, 0.34F, 1, 0.34F, -1, 1, 1, 1},
      {-1, -1, 1, -1, 0, -0.67F, -1, -0.34F, 1, -0.34F, -1, 0.34F, 1, 0.34F, 0, 0.67F, -1, 1, 1, 1}
   };
   private static final float[][] HEART = heart();

   private Cards() {
   }

   private static float[][] heart() {
      float[][] o = new float[28][];

      for (int i = 0; i < o.length; i++) {
         double t = i * Math.PI * 2.0 / o.length;
         double x = Math.pow(Math.sin(t), 3.0) * 16.0;
         double y = -(13.0 * Math.cos(t) - 5.0 * Math.cos(2.0 * t) - 2.0 * Math.cos(3.0 * t) - Math.cos(4.0 * t));
         o[i] = new float[]{(float)(x / 34.0), (float)((y - 2.5) / 31.0)};
      }

      return o;
   }

   static String name(int rank) {
      boolean de = Lang.german();

      return switch (rank) {
         case 1 -> "A";
         case 11 -> de ? "B" : "J";
         case 12 -> de ? "D" : "Q";
         case 13 -> "K";
         default -> String.valueOf(rank);
      };
   }

   /** Farbe der Zeichen: 0 Herz, 1 Karo, 2 Pik, 3 Kreuz. */
   private static int ink(int suit) {
      if (Theme.cyber()) {
         return suit < 2 ? 0xFFFF7AC0 : 0xFF72E0FF;
      }

      if (Theme.sand()) {
         return suit < 2 ? 0xFFBE3527 : 0xFF2B2118;
      }

      return suit < 2 ? (Theme.grey() ? 0xFFC23B2E : Draw.mix(Theme.on(), 0xFF000000, 0.2F)) : Draw.mix(Theme.bg(), 0xFF000000, 0.15F);
   }

   /** Zeichen mit Mitte x/y und Größe s. */
   static void suit(Draw d, int suit, float x, float y, float s, int c) {
      switch (suit) {
         case 0 -> shape(d, x, y, s, HEART, false, c);
         case 1 -> shape(d, x, y, s, new float[][]{{0.0F, -0.54F}, {0.4F, 0.0F}, {0.0F, 0.54F}, {-0.4F, 0.0F}}, false, c);
         case 2 -> {
            shape(d, x, y - s * 0.06F, s * 0.96F, HEART, true, c);
            stem(d, x, y, s, c);
         }
         default -> {
            float r = s * 0.235F;
            d.circle(x, y - s * 0.24F, r, c);
            d.circle(x - s * 0.25F, y + s * 0.1F, r, c);
            d.circle(x + s * 0.25F, y + s * 0.1F, r, c);
            d.circle(x, y, s * 0.13F, c);
            stem(d, x, y, s, c);
         }
      }
   }

   private static void stem(Draw d, float x, float y, float s, int c) {
      d.poly(c, x, y, x - s * 0.2F, y + s * 0.5F, x + s * 0.2F, y + s * 0.5F);
   }

   private static void shape(Draw d, float x, float y, float s, float[][] o, boolean over, int c) {
      int n = o.length;
      float[][] p = new float[n][];

      for (int i = 0; i < n; i++) {
         float[] q = o[over ? n - 1 - i : i];
         p[i] = new float[]{x + q[0] * s, y + (over ? -q[1] : q[1]) * s};
      }

      d.fill(x, y, Draw.normals(p), (a, b) -> c);
   }

   /** Eine Karte mit Mitte x/y. turn: Drehung im Bogenmaß, flip: 0 Rückseite bis 1 Vorderseite, big: Vergrößerung. */
   static void card(Draw d, int rank, int suit, float x, float y, float turn, float flip, float big, float lift) {
      boolean face = flip > 0.5F;
      float flat = Math.max(0.03F, (float)Math.abs(Math.cos(flip * Math.PI)));
      // Schatten, weiter weg und weicher, je höher die Karte ist
      d.turn(x + 1.0F + lift * 0.3F, y + 2.0F + lift * 0.55F, turn, flat * big, big);
      float sx = x + 1.0F + lift * 0.3F - W / 2.0F;
      float sy = y + 2.0F + lift * 0.55F - H / 2.0F;
      d.glow(sx + 3.0F, sy + 3.0F, W - 6.0F, H - 6.0F, 5.0F, 7.0F + lift * 0.4F, Draw.fade(0xFF000000, 0.5F));
      d.back();
      d.turn(x, y, turn, flat * big, big);
      if (face) {
         front(d, rank, suit, x - W / 2.0F, y - H / 2.0F);
      } else {
         rear(d, x - W / 2.0F, y - H / 2.0F);
      }

      d.back();
   }

   private static void front(Draw d, int rank, int suit, float x, float y) {
      boolean neon = Theme.cyber();
      int c = ink(suit);
      if (neon) {
         d.glow(x + 2.0F, y + 2.0F, W - 4.0F, H - 4.0F, 5.0F, 8.0F, Draw.fade(c, 0.3F));
      }

      d.roundV(x, y, W, H, 5.0F, Theme.pick(Draw.mix(-1, Theme.second(), 0.06F), 0xFF1A2152, 0xFFFFF9EA), Theme.pick(Draw.mix(-1, Theme.second(), 0.34F), 0xFF0B0F2C, 0xFFF1E1C0));
      d.border(x + 0.5F, y + 0.5F, W - 1.0F, H - 1.0F, 5.0F, 1.0F, Theme.pick(Draw.mix(Theme.on(), Theme.second(), 0.3F), Draw.fade(c, 0.9F), 0xFFB48A46));
      float cx = x + W / 2.0F;
      float cy = y + H / 2.0F;

      for (int i = 0; i < 2; i++) {
         if (i == 1) {
            d.turn(cx, cy, (float)Math.PI, 1.0F, 1.0F);
         }

         float in = neon ? 0.8F : 0.0F;
         d.text(name(rank), x + 7.0F + in, y + 8.6F + in, Draw.Font.BOLD, c, 0.5F);
         suit(d, suit, x + 7.0F + in, y + 17.8F + in, 5.8F, c);
         if (i == 1) {
            d.back();
         }
      }

      if (rank == 1) {
         if (neon) {
            d.orb(cx, cy, 20.0F, Draw.fade(c, 0.4F));
         }

         suit(d, suit, cx, cy, 25.0F, c);
      } else if (rank > 10) {
         figure(d, rank, suit, cx, cy, c, neon);
      } else {
         float[] p = PIPS[rank];

         for (int i = 0; i < p.length; i += 2) {
            float px = cx + p[i] * 7.6F;
            float py = cy + p[i + 1] * 21.5F;
            boolean over = p[i + 1] > 0.01F;
            if (over) {
               d.turn(px, py, (float)Math.PI, 1.0F, 1.0F);
            }

            suit(d, suit, px, py, 8.6F, c);
            if (over) {
               d.back();
            }
         }
      }
   }

   /** Bube, Dame, König: Wappen mit Buchstabe, dazu Krone oder Helmbusch. */
   private static void figure(Draw d, int rank, int suit, float x, float y, int c, boolean neon) {
      int gold = Theme.pick(Theme.on(), Draw.mix(Theme.second(), -1, 0.25F), 0xFFC8952F);
      float w = 24.0F;
      float h = 38.0F;
      d.roundV(x - w / 2.0F, y - h / 2.0F, w, h, 3.0F, Draw.fade(c, neon ? 0.2F : 0.13F), Draw.fade(c, neon ? 0.07F : 0.05F));
      d.border(x - w / 2.0F, y - h / 2.0F, w, h, 3.0F, 0.8F, Draw.fade(gold, 0.9F));
      d.text(name(rank), x, y + 2.0F, Draw.Font.HEAD, c, 0.5F);
      suit(d, suit, x, y + 13.6F, 6.5F, c);
      float t = y - 12.6F;
      if (rank == 11) {
         // Feder
         d.poly(gold, x - 6.0F, t + 2.6F, x - 1.0F, t - 2.6F, x + 6.0F, t - 3.4F, x + 2.0F, t + 1.6F);
         d.poly(gold, x - 6.0F, t + 2.6F, x + 5.0F, t + 2.6F, x + 5.0F, t + 3.8F, x - 6.0F, t + 3.8F);
      } else {
         // Krone, beim König mit drei Zacken
         float r = rank == 13 ? 7.0F : 5.6F;
         d.poly(gold, x - r, t + 3.6F, x + r, t + 3.6F, x + r, t + 1.4F, x - r, t + 1.4F);
         d.poly(gold, x - r, t + 1.6F, x - r, t - 2.6F, x - r * 0.3F, t + 1.6F);
         d.poly(gold, x + r, t + 1.6F, x + r * 0.3F, t + 1.6F, x + r, t - 2.6F);
         d.poly(gold, x - r * 0.55F, t + 1.6F, x, t - 3.8F, x + r * 0.55F, t + 1.6F);
         d.circle(x, t - 3.8F, 1.1F, gold);
         if (rank == 13) {
            d.circle(x - r, t - 2.8F, 1.0F, gold);
            d.circle(x + r, t - 2.8F, 1.0F, gold);
         }
      }
   }

   static void rear(Draw d, float x, float y) {
      int line = Theme.sand() ? 0xFFD9A84E : Theme.on();
      d.roundV(x, y, W, H, 5.0F, Theme.pick(Draw.mix(Theme.plate(), -1, 0.06F), 0xFF171D4C, 0xFF6B2E1E), Theme.pick(Hue.dark(Theme.plate(), 0.55F), 0xFF090C26, 0xFF3C170F));
      d.border(x + 0.5F, y + 0.5F, W - 1.0F, H - 1.0F, 5.0F, 1.0F, Theme.sand() ? 0xFFE4C07A : Draw.mix(Theme.on(), Theme.second(), 0.5F));
      d.border(x + 4.0F, y + 4.0F, W - 8.0F, H - 8.0F, 3.0F, 0.7F, Draw.fade(line, 0.65F));
      float cx = x + W / 2.0F;
      float cy = y + H / 2.0F;

      for (int i = 0; i < 4; i++) {
         float r = 7.0F + i * 5.0F;
         int c = Draw.fade(line, 0.42F - i * 0.08F);
         d.line(cx, cy - r * 1.25F, cx + r * 0.88F, cy, 0.7F, c);
         d.line(cx + r * 0.88F, cy, cx, cy + r * 1.25F, 0.7F, c);
         d.line(cx, cy + r * 1.25F, cx - r * 0.88F, cy, 0.7F, c);
         d.line(cx - r * 0.88F, cy, cx, cy - r * 1.25F, 0.7F, c);
      }

      d.circle(cx, cy, 11.0F, Theme.pick(Hue.dark(Theme.plate(), 0.3F), 0xFF10153C, 0xFF4B1E13));
      d.ring(cx, cy, 11.0F, 0.8F, line);
      Icons.mark(d, cx - 7.5F, cy - 7.5F, 15.0F, line);
   }
}
