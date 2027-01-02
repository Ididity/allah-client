package methodclient.gui;

import methodclient.core.Config;
import methodclient.core.Lang;
import methodclient.core.Modules;
import methodclient.modules.Visual;
import methodclient.render.Draw;
import methodclient.render.SkyDome;
import methodclient.render.SkyPacks;
import methodclient.render.Theme;
import methodclient.util.Compat;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** Sky Selector: normaler Himmel, die eigenen Motive und alle Himmel aus den Paketen im Texturenpaket-Ordner. */
public class SkyScreen extends UiScreen {
   private static final Draw.Font B = Draw.Font.BODY;
   private static final Draw.Font S = Draw.Font.SMALL;
   private static final int PW = 240;
   private static final int PH = 135;
   private static final Identifier[] OWN = new Identifier[Theme.STYLES.length * 4];
   private static final int[] TINT = new int[4];
   private final Scroll scroll = new Scroll();

   public SkyScreen(Screen parent) {
      super("Sky Selector", parent);
      SkyPacks.scan();
   }

   private static Visual.OwnSky sky() {
      return Modules.get(Visual.OwnSky.class);
   }

   @Override
   protected void paint() {
      float e = ease(this.open);
      this.d.alpha = e;
      Visual.OwnSky s = sky();
      float w = Math.min(this.d.w - 40.0F, 760.0F);
      float h = Math.min(this.d.h - 30.0F, 480.0F);
      float x = (this.d.w - w) / 2.0F;
      float y = (this.d.h - h) / 2.0F + (1.0F - e) * 10.0F;
      this.d.glow(x + 5.0F, y + 5.0F, w - 10.0F, h - 10.0F, 10.0F, 26.0F, -1610612736);
      this.d.roundV(x, y, w, h, 12.0F, Theme.bg(), Theme.deep());
      this.d.frame(x + 0.7F, y + 0.7F, w - 1.4F, h - 1.4F, 12.0F, 1.2F, 1.0F);
      this.d.text("Sky Selector", x + 18.0F, y + 22.0F, Draw.Font.HEAD, Theme.head());
      this.d.text(Lang.t("Nur der Himmel wird genommen, das Paket muss nicht an sein"), x + 18.0F, y + 40.0F, S, Theme.muted());
      float bx = this.button(x + w - 18.0F, y + 14.0F, Lang.t("Ordner öffnen"), () -> Compat.open(mc.getResourcePackDirectory()));
      this.button(bx - 6.0F, y + 14.0F, Lang.t("Neu suchen"), SkyPacks::scan);
      float top = y + 54.0F;
      float view = h - 66.0F;
      float in = w - 40.0F;
      int cols = Math.max(2, (int)(in / 170.0F));
      float tw = (in - (cols - 1) * 10.0F) / cols;
      float th = tw * PH / PW + 22.0F;
      this.clip(x + 14.0F, top, w - 24.0F, view);
      float at = top - this.scroll.pos + 2.0F;
      float x0 = x + 18.0F;
      at = this.title(Lang.t("Vom Client"), x0, at);

      for (int i = 0; i < 5; i++) {
         int k = i - 1;
         float tx = x0 + i % cols * (tw + 10.0F);
         float ty = at + i / cols * (th + 10.0F);
         if (i == 0) {
            this.tile(tx, ty, tw, th, Lang.t("Normaler Himmel"), !s.enabled(), null, () -> s.set(false, false));
         } else {
            this.tile(tx, ty, tw, th, Lang.t(s.scene.options[k]), s.enabled() && !s.packed() && s.scene.is(k), own(k), () -> {
               s.pack.value = "";
               s.scene.value = k;
               s.set(true, false);
            });
         }
      }

      at += (4 / cols + 1) * (th + 10.0F) + 6.0F;
      at = this.title(Lang.t("Aus deinem Texturenpaket-Ordner"), x0, at);
      List<SkyPacks.Entry> list = SkyPacks.found;
      if (list.isEmpty()) {
         this.d.text(Lang.t(SkyPacks.busy ? "Suche …" : "Keine Pakete mit eigenem Himmel gefunden"), x0, at + 8.0F, B, Theme.muted());
         at += 24.0F;
      } else {
         for (int i = 0; i < list.size(); i++) {
            SkyPacks.Entry p = list.get(i);
            this.tile(x0 + i % cols * (tw + 10.0F), at + i / cols * (th + 10.0F), tw, th, p.name, s.enabled() && s.pack.value.equals(p.file), p.image(), () -> {
               s.pack.value = p.file;
               s.set(true, false);
            });
         }

         at += ((list.size() - 1) / cols + 1) * (th + 10.0F);
      }

      this.unclip();
      this.scroll.end(at - (top - this.scroll.pos), view, this.dt);
      this.scroll.bar(this.d, x + w - 10.0F, top, view);
   }

   private float title(String t, float x, float y) {
      this.d.text(t, x, y + 7.0F, Draw.Font.BOLD, Theme.on());
      return y + 18.0F;
   }

   private float button(float right, float y, String t, Runnable run) {
      float w = this.d.width(t, B) + 20.0F;
      float x = right - w;
      boolean over = this.hover(x, y, w, 22.0F);
      this.d.round(x, y, w, 22.0F, 6.0F, over ? Theme.line() : Theme.raised());
      this.d.border(x, y, w, 22.0F, 6.0F, 0.8F, over ? Theme.on() : Theme.line());
      this.d.text(t, x + w / 2.0F, y + 11.0F, B, Theme.text(), 0.5F);
      this.click(x, y, w, 22.0F, (b, p, q) -> {
         sound(1.0F);
         run.run();
      });
      return x;
   }

   private void tile(float x, float y, float w, float h, String name, boolean on, Identifier img, Runnable run) {
      boolean over = this.hover(x, y, w, h);
      float ph = h - 22.0F;
      this.d.round(x, y, w, h, 7.0F, over ? Theme.line() : Theme.raised());
      if (img != null) {
         this.d.picture(img, x + 3.0F, y + 3.0F, w - 6.0F, ph - 3.0F, PW, PH);
      } else {
         this.d.gradV(x + 3.0F, y + 3.0F, w - 6.0F, ph - 3.0F, 0xFF78A7FF, 0xFFC4DBFF);
      }

      this.d.border(x, y, w, h, 7.0F, on ? 1.6F : 0.8F, on || over ? Theme.on() : Theme.line());
      this.d.text(this.d.clip(name, w - 14.0F, B), x + w / 2.0F, y + h - 11.0F, B, on ? Theme.on() : Theme.text(), 0.5F);
      this.click(x, y, w, h, (b, p, q) -> {
         sound(1.0F);
         run.run();
         Config.save();
      });
   }

   /** Kleines Bild vom eigenen Himmel, einmal ausgerechnet statt als Datei mitgeliefert. */
   private static Identifier own(int k) {
      int at = Theme.style() * 4 + k;
      // Im Stil Method gehört zu jeder Farbe ein eigenes Bild
      if (OWN[at] == null || Theme.method() && TINT[k] != Theme.plate()) {
         if (Theme.method()) {
            TINT[k] = Theme.plate();
         }

         SkyDome.Look l = new SkyDome.Look();
         l.style = Theme.style();
         l.day = k == 0 || k == 2 ? 1.0F : 0.0F;
         l.dawn = k == 1 ? 1.0F : 0.0F;
         l.night = k == 3 ? 1.0F : 0.0F;
         double a = Math.toRadians(k == 1 ? 7.0 : 24.0);
         l.sx = (float)Math.cos(a);
         l.sy = k == 3 ? -0.8F : (float)Math.sin(a);
         l.sz = 0.1F;
         l.meteors = false;
         l.mist = false;
         NativeImage img = new NativeImage(PW, PH, false);
         for (int y = 0; y < PH; y++) {
            for (int x = 0; x < PW; x++) {
               img.setPixel(x, y, 0xFF000000);
            }
         }

         float[][] q = new float[4][];
         int[] c = new int[1];
         int[] n = new int[1];
         SkyDome.build(l, (x, y, z, col) -> {
            // Blick Richtung Sonne, leicht nach oben
            float up = 0.2F;
            float f = x * 0.98F + y * up;
            float v = y * 0.98F - x * up;
            q[n[0]] = new float[]{f, z, v};
            c[0] = col;
            if (++n[0] == 4) {
               n[0] = 0;
               fill(img, q, c[0]);
            }
         });
         OWN[at] = Identifier.fromNamespaceAndPath("methodclient", "himmel/eigen" + at);
         Compat.texture(OWN[at], "Himmel", img);
      }

      return OWN[at];
   }

   private static void fill(NativeImage img, float[][] q, int c) {
      float a = (c >>> 24) / 255.0F;
      float[] px = new float[4];
      float[] py = new float[4];
      float x0 = PW;
      float x1 = 0.0F;
      float y0 = PH;
      float y1 = 0.0F;

      for (int i = 0; i < 4; i++) {
         if (q[i][0] < 0.12F) {
            return;
         }

         px[i] = PW / 2.0F + q[i][1] / q[i][0] * PW * 0.62F;
         py[i] = PH / 2.0F - q[i][2] / q[i][0] * PW * 0.62F;
         x0 = Math.min(x0, px[i]);
         x1 = Math.max(x1, px[i]);
         y0 = Math.min(y0, py[i]);
         y1 = Math.max(y1, py[i]);
      }

      if (a <= 0.004F || x1 < 0.0F || y1 < 0.0F || x0 >= PW || y0 >= PH) {
         return;
      }

      boolean tiny = x1 - x0 < 1.0F && y1 - y0 < 1.0F;

      for (int y = Math.max(0, (int)y0); y <= Math.min(PH - 1, (int)y1); y++) {
         for (int x = Math.max(0, (int)x0); x <= Math.min(PW - 1, (int)x1); x++) {
            boolean in = false;
            float sx = x + 0.5F;
            float sy = y + 0.5F;

            for (int i = 0, j = 3; i < 4; j = i++) {
               if (py[i] > sy != py[j] > sy && sx < (px[j] - px[i]) * (sy - py[i]) / (py[j] - py[i]) + px[i]) {
                  in = !in;
               }
            }

            if (in || tiny) {
               int d = img.getPixel(x, y);
               float k = tiny ? a * 0.5F : a;
               img.setPixel(x, y, Draw.mix(d, 0xFF000000 | c, k));
            }
         }
      }
   }

   @Override
   public boolean mouseScrolled(double x, double y, double dx, double dy) {
      this.scroll.wheel(dy);
      return true;
   }
}
