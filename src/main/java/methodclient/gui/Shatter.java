package methodclient.gui;

import methodclient.render.Draw;
import methodclient.render.Facets;
import methodclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Beim Schließen zerspringt das Menü in Splitter. Sie fliegen noch kurz über dem Spiel, das da schon wieder ganz normal weiterläuft. */
public final class Shatter {
   private static final float TIME = 460.0F;
   private static long from;
   private static float speed;
   private static float x;
   private static float y;
   private static float w;
   private static float h;

   private Shatter() {
   }

   static void start(float x, float y, float w, float h, float speed) {
      Shatter.x = x;
      Shatter.y = y;
      Shatter.w = w;
      Shatter.h = h;
      Shatter.speed = speed;
      from = System.currentTimeMillis();
   }

   public static void paint(GuiGraphicsExtractor g) {
      if (from == 0L) {
         return;
      }

      float t = (System.currentTimeMillis() - from) * speed / TIME;
      if (t < 0.0F || t >= 1.0F || Minecraft.getInstance().gui.screen() != null) {
         from = 0L;
         return;
      }

      Draw d = new Draw(g, 0.0F, Draw.menuRatio());
      float out = 1.0F - (1.0F - t) * (1.0F - t);
      float left = (1.0F - t) * (1.0F - t);
      float flash = Math.max(0.0F, 1.0F - t * 5.0F);
      Facets.paint(d, Facets.mesh(w, h, 62.0F, 5), x, y, w, h, 1.0F, out, s -> {
         // Jeder Splitter blitzt beim Drehen einmal auf
         float turn = (float)Math.abs(Math.sin(out * 5.0F * (s.lot() - 0.5F) + s.lot() * 9.0F));
         int c = Draw.mix(Theme.bg(), Theme.facet(Math.min(1.0F, s.tone() * 0.6F + 0.5F * turn)), 0.3F + 0.35F * turn + 0.35F * flash);
         return Draw.fade(c, left * (0.9F - 0.45F * s.far()));
      });
      d.end();
   }
}
