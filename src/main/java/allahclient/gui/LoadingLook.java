package allahclient.gui;

import allahclient.AllahClient;
import allahclient.core.Lang;
import allahclient.render.Draw;
import allahclient.render.Icons;
import allahclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Malt den Ladebildschirm über das Mojang-Logo. */
public final class LoadingLook {
   private static boolean broken;

   private LoadingLook() {
   }

   public static boolean paint(GuiGraphicsExtractor g, float progress, float alpha) {
      if (broken) {
         return false;
      }

      try {
         Minecraft mc = Minecraft.getInstance();
         Draw d = new Draw(g, 1.0F, Draw.menuRatio());
         float p = Math.max(0.0F, Math.min(1.0F, progress));
         float cx = d.w / 2.0F;
         float cy = d.h / 2.0F;
         d.alpha = Math.max(0.0F, Math.min(1.0F, alpha));
         d.gradV(0.0F, 0.0F, d.w, d.h, Theme.bg() | 0xFF000000, Theme.deep() | 0xFF000000);
         d.icon(Icons.logo(), cx - 40.0F, cy - 92.0F, 80.0F, 2.4F, Theme.on());
         float w = Math.min(300.0F, d.w - 60.0F);
         float x = cx - w / 2.0F;
         float y = cy + 52.0F;
         d.round(x, y, w, 6.0F, 3.0F, Theme.line());
         if (p > 0.03F) {
            d.pill(x, y, w * p, 6.0F, Draw.mix(Theme.on(), 0xFF000000, 0.25F), Theme.second());
         }

         d.pearl(x + w * p, y + 3.0F, 5.0F, Theme.on());
         // Beim Spielstart sind die Schriften noch nicht da
         if (mc.level != null || mc.gui.screen() != null) {
            d.text(Theme.brand(), cx, cy + 12.0F, Draw.Font.TITLE, Theme.head(), 0.5F);
            d.text(Lang.t("Texturenpakete werden geladen"), cx, cy + 34.0F, Draw.Font.BODY, Theme.muted(), 0.5F);
            d.text(Math.round(p * 100.0F) + " %", cx, y + 20.0F, Draw.Font.BODY, Theme.on(), 0.5F);
         }

         d.end();
         return true;
      } catch (Exception ex) {
         broken = true;
         AllahClient.LOG.warn("Ladebildschirm geht nicht, nehme den normalen", ex);
         return false;
      }
   }
}
