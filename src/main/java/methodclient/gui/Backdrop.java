package methodclient.gui;

import methodclient.util.Compat;
import methodclient.core.Modules;
import methodclient.modules.Client;
import methodclient.render.Draw;
import methodclient.render.Theme;
import com.mojang.blaze3d.platform.Window;
import java.time.LocalTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** Das Bild hinter allen Menüs und die Knöpfe, Regler und Felder von Minecraft im Aussehen des Clients. */
public final class Backdrop {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Scene SCENE = new Scene();
   private static float sx;
   private static float sy;
   private static long last;

   private Backdrop() {
   }

   private static boolean moved;

   /** Rückt den Spruch im Startbildschirm an die Ecke vom Wort, damit er keinen Buchstaben verdeckt. In der Wüste passt der Platz von Minecraft. */
   public static void splash(GuiGraphicsExtractor c, int w) {
      if (Client.TitleLook.background(true) && !Theme.sand()) {
         // METHOD ist ein Buchstabe länger, da ist neben dem Wort kein Platz mehr, nur noch darüber
         float k = Theme.method() ? 0.74F : 1.0F;
         float x = Math.min(w - (Theme.method() ? 62.0F : 52.0F), SCENE.endX * w + 12.0F);
         float y = Math.max(Theme.method() ? 25.0F : 20.0F, SCENE.endY * c.guiHeight() - (Theme.method() ? 23.0F : 10.0F));
         c.pose().pushMatrix();
         c.pose().translate(x, y).scale(k, k).translate(-w / 2.0F - 123.0F, -69.0F);
         moved = true;
      }
   }

   public static void splashEnd(GuiGraphicsExtractor c) {
      if (moved) {
         c.pose().popMatrix();
         moved = false;
      }
   }

   static double time() {
      return System.currentTimeMillis() % 86400000L / 1000.0;
   }

   private static float light(Client.TitleLook t) {
      if (!t.time.is(2)) {
         return t.time.is(1) ? 0.0F : 1.0F;
      }

      double h = LocalTime.now().toSecondOfDay() / 3600.0;
      return Scene.cl(Math.min((h - 5.5) / 1.5, (21.0 - h) / 1.5));
   }

   public static void background(GuiGraphicsExtractor ctx, boolean title) {
      Client.TitleLook t = Modules.get(Client.TitleLook.class);
      Draw d = new Draw(ctx, 0.0F, Draw.menuRatio());
      long now = System.nanoTime();
      float dt = Math.min(0.1F, (float)(now - last) / 1.0E9F);
      last = now;
      Window w = mc.getWindow();
      float tx = t.move.value ? (float)Math.max(-1.0, Math.min(1.0, Compat.mouseX() / w.getScreenWidth() * 2.0 - 1.0)) : 0.0F;
      float ty = t.move.value ? (float)Math.max(-1.0, Math.min(1.0, Compat.mouseY() / w.getScreenHeight() * 2.0 - 1.0)) : 0.0F;
      sx = sx + (tx - sx) * Math.min(1.0F, dt * 2.5F);
      sy = sy + (ty - sy) * Math.min(1.0F, dt * 2.5F);
      SCENE.p = 1.0F;
      SCENE.time = time();
      SCENE.swayX = sx;
      SCENE.swayY = sy;
      SCENE.horizon = title ? 0.3F : 0.46F;
      SCENE.size = t.letters.f() / 100.0F;
      SCENE.light = light(t);
      SCENE.dust = t.wind.value;
      SCENE.paint(d);
      d.end();
   }

   static float unit(GuiGraphicsExtractor ctx, Draw d) {
      return (float)mc.getWindow().getWidth() / ctx.guiWidth() / d.ratio;
   }

   public static void slider(GuiGraphicsExtractor ctx, AbstractWidget b, double value) {
      Draw d = new Draw(ctx, 0.0F, Draw.ratio());
      float k = unit(ctx, d);
      float x = b.getX() * k;
      float y = b.getY() * k;
      float w = b.getWidth() * k;
      float h = b.getHeight() * k;
      float r = Math.min(h * 0.22F, 7.0F);
      boolean hot = b.active && b.isHoveredOrFocused();
      d.alpha = b.getAlpha();
      if (hot) {
         d.glow(x + 2.0F, y + 2.0F, w - 4.0F, h - 4.0F, r, 8.0F, Draw.fade(Theme.on(), 0.3F));
      }

      d.roundV(x, y, w, h, r, Draw.fade(Theme.deep(), 0.94F), Draw.fade(Draw.mix(Theme.deep(), Theme.bg(), 0.7F), 0.94F));
      float hw = 8.0F * k;
      float hx = x + (float)value * (w - hw);
      float m = 3.2F;
      float left = x + r + 1.0F;
      if (b.active && hx > left) {
         d.gradH(left, y + m, hx + hw / 2.0F - left, h - m * 2.0F, Draw.fade(Theme.on(), 0.1F), Draw.fade(Theme.on(), 0.42F));
      }

      d.frame(x + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, r, hot ? 1.2F : 1.0F, b.active ? (hot ? 0.95F : 0.6F) : 0.28F);
      float gx = hx + hw * 0.2F;
      float gw = hw * 0.6F;
      d.glow(gx, y + 3.0F, gw, h - 6.0F, gw / 2.0F, 4.0F, Integer.MIN_VALUE);
      d.form(
         gx,
         y + 2.4F,
         gw,
         h - 4.8F,
         gw / 2.0F,
         (u, v) -> b.active ? Draw.mix(Draw.mix(Theme.on(), -1, hot ? 0.62F : 0.45F), Draw.mix(Theme.on(), -16777216, 0.2F), (v - y) / h) : Theme.dim(),
         2
      );
      d.end();
   }

   public static void field(GuiGraphicsExtractor ctx, AbstractWidget b) {
      Draw d = new Draw(ctx, 0.0F, Draw.ratio());
      float k = unit(ctx, d);
      float x = b.getX() * k;
      float y = b.getY() * k;
      float w = b.getWidth() * k;
      float h = b.getHeight() * k;
      float r = Math.min(h * 0.18F, 5.0F);
      boolean hot = b.isFocused();
      d.alpha = b.getAlpha();
      if (hot) {
         d.glow(x + 2.0F, y + 2.0F, w - 4.0F, h - 4.0F, r, 7.0F, Draw.fade(Theme.on(), 0.28F));
      }

      d.roundV(x, y, w, h, r, Draw.fade(Theme.deep(), 0.96F), Draw.fade(Draw.mix(Theme.deep(), Theme.bg(), 0.6F), 0.96F));
      d.frame(x + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, r, hot ? 1.2F : 0.9F, hot ? 1.0F : 0.5F);
      d.end();
   }

   public static void button(GuiGraphicsExtractor ctx, AbstractWidget b) {
      Draw d = new Draw(ctx, 0.0F, Draw.ratio());
      float k = unit(ctx, d);
      float x = b.getX() * k;
      float y = b.getY() * k;
      float w = b.getWidth() * k;
      float h = b.getHeight() * k;
      float r = Math.min(h * 0.22F, 7.0F);
      float a = b.getAlpha();
      boolean hot = b.active && b.isHoveredOrFocused();
      d.alpha = a;
      if (hot) {
         d.glow(x + 2.0F, y + 2.0F, w - 4.0F, h - 4.0F, r, 8.0F, Draw.fade(Theme.on(), 0.35F));
      }

      int top = b.active ? (hot ? Draw.mix(Theme.field(), Theme.on(), 0.26F) : Theme.raised()) : Draw.mix(Theme.bg(), Theme.deep(), 0.5F);
      int low = b.active ? (hot ? Draw.mix(Theme.raised(), Theme.on(), 0.14F) : Theme.deep()) : Theme.deep();
      d.roundV(x, y, w, h, r, Draw.fade(top, 0.94F), Draw.fade(low, 0.94F));
      d.frame(x + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, r, hot ? 1.3F : 1.0F, b.active ? (hot ? 1.0F : 0.75F) : 0.28F);
      d.end();
   }
}
