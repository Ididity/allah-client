package methodclient.gui;

import methodclient.MethodClient;
import methodclient.core.Lang;
import methodclient.render.Draw;
import methodclient.render.Hue;
import methodclient.render.Icons;
import methodclient.render.Pen;
import methodclient.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Malt den Ladebildschirm über das Mojang-Logo. */
public final class LoadingLook {
   private static boolean broken;
   private static float last;
   private static boolean again;

   private LoadingLook() {
   }

   public static boolean paint(GuiGraphicsExtractor g, float progress, float alpha) {
      if (broken) {
         return false;
      }

      try {
         Draw d = new Draw(g, 1.0F, Draw.menuRatio());
         float p = Math.max(0.0F, Math.min(1.0F, progress));
         float cx = d.w / 2.0F;
         float cy = d.h / 2.0F;
         d.alpha = Math.max(0.0F, Math.min(1.0F, alpha));
         // Beim ersten Laden, also beim Spielstart und gleich nach dem Injizieren, sind die eigenen Schriften noch nicht da. Erst ab dem zweiten gibt es Text
         again |= p < last - 0.2F;
         last = p;
         boolean fonts = again;
         if (Theme.method()) {
            logo(d, p, fonts);
            d.end();
            return true;
         }

         d.gradV(0.0F, 0.0F, d.w, d.h, Theme.bg() | 0xFF000000, Theme.deep() | 0xFF000000);
         Icons.mark(d, cx - 40.0F, cy - 92.0F, 80.0F, Theme.on());
         float w = Math.min(300.0F, d.w - 60.0F);
         float x = cx - w / 2.0F;
         float y = cy + 52.0F;
         d.round(x, y, w, 6.0F, 3.0F, Theme.line());
         if (p > 0.03F) {
            d.pill(x, y, w * p, 6.0F, Draw.mix(Theme.on(), 0xFF000000, 0.25F), Theme.second());
         }

         d.pearl(x + w * p, y + 3.0F, 5.0F, Theme.on());
         if (fonts) {
            d.text(Theme.brand(), cx, cy + 12.0F, Draw.Font.TITLE, Theme.head(), 0.5F);
            d.text(Lang.t("Texturenpakete werden geladen"), cx, cy + 34.0F, Draw.Font.BODY, Theme.muted(), 0.5F);
            d.text(Math.round(p * 100.0F) + " %", cx, y + 20.0F, Draw.Font.BODY, Theme.on(), 0.5F);
         }

         d.end();
         return true;
      } catch (Exception ex) {
         broken = true;
         MethodClient.LOG.warn("Ladebildschirm geht nicht, nehme den normalen", ex);
         return false;
      }
   }

   /** Im Stil Method ist der ganze Bildschirm das Logo. Das Wort schreibt sich von selbst, so weit wie geladen ist. */
   private static void logo(Draw d, float p, boolean fonts) {
      int plate = Theme.plate(), ink = Icons.ink();
      float cx = d.w / 2.0F, cy = d.h * 0.44F;
      d.gradV(0.0F, 0.0F, d.w, d.h, Draw.mix(plate, -1, 0.035F), Hue.dark(plate, 0.74F));
      float wide = Math.min(d.w * 0.44F, d.h * 0.9F);
      float done = Math.min(1.0F, p / 0.94F);
      Pen.METHOD.center(d, cx, cy, wide, ink, done);
      float y = cy + wide * 0.355F;
      float w = wide * 0.86F, x = cx - w / 2.0F;
      d.round(x, y, w, 3.0F, 1.5F, Draw.fade(ink, 0.28F));
      if (p > 0.012F) {
         d.round(x, y, Math.max(3.0F, w * p), 3.0F, 1.5F, ink);
      }

      if (fonts) {
         int c = Theme.onPlate();
         d.text(Lang.t("Texturenpakete werden geladen"), cx, y + 21.0F, Draw.Font.BODY, Draw.fade(c, 0.8F), 0.5F);
         d.text(Math.round(p * 100.0F) + " %", cx, y + 37.0F, Draw.Font.BOLD, c, 0.5F);
      }
   }
}
