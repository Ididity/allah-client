package methodclient.gui;

import methodclient.MethodClient;
import methodclient.core.Config;
import methodclient.core.Keys;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.modules.Hud;
import methodclient.render.Draw;
import methodclient.render.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

public class HudEditor extends UiScreen {
   private static final float SNAP = 5.0F;
   private Hud.Element held;
   private Hud.Element picked;
   private float gx;
   private float gy;
   private Float lineX;
   private Float lineY;
   private boolean list;
   private final Scroll scroll = new Scroll();
   private long lastClick;

   public HudEditor() {
      this(mc.gui.screen());
   }

   public HudEditor(Screen parent) {
      super("HUD", parent);
   }

   private static List<Hud.Element> all() {
      List<Hud.Element> l = new ArrayList<>();

      for (Module m : Modules.ALL) {
         if (m instanceof Hud.Element e) {
            l.add(e);
         }
      }

      return l;
   }

   @Override
   protected float ratio() {
      return Draw.ratio();
   }

   @Override
   protected void paint() {
      int g = Draw.fade(Theme.on(), 0.07F);
      int m = Draw.fade(Theme.on(), 0.22F);

      for (int i = 1; i < 16; i++) {
         this.d.line(this.d.w * i / 16.0F, 0.0F, this.d.w * i / 16.0F, this.d.h, 0.6F, i == 8 ? m : g);
      }

      for (int i = 1; i < 9; i++) {
         this.d.line(0.0F, this.d.h * i / 9.0F, this.d.w, this.d.h * i / 9.0F, 0.6F, g);
      }

      this.d.line(0.0F, this.d.h / 2.0F, this.d.w, this.d.h / 2.0F, 0.6F, m);
      Hud.Element first = this.held != null ? this.held : this.picked;
      Hud.begin(this.d, first);

      for (Hud.Element e : all()) {
         if (e.enabled()) {
            e.free = e == first;
            this.draw(e);
            e.free = false;
            float s = e.scale();
            float w = e.w * s;
            float h = e.h * s;
            boolean hv = this.held == e || this.held == null && this.hover(e.x - 2.0F, e.y - 2.0F, w + 4.0F, h + 4.0F);
            int c = e != this.held && e != this.picked ? Draw.fade(Theme.on(), hv ? 0.85F : 0.3F) : Theme.on();
            this.d.border(e.x - 2.0F, e.y - 2.0F, w + 4.0F, h + 4.0F, 0.0F, hv ? 1.2F : 0.7F, c, 3);
            if (hv || e == this.picked) {
               String t = e.title() + "   " + Math.round(e.size.get()) + " %";
               float tw = this.d.width(t, Draw.Font.SMALL) + 12.0F;
               float ty = e.y > 20.0F ? e.y - 16.0F : e.y + h + 4.0F;
               float tx = Math.max(2.0F, Math.min(this.d.w - tw - 2.0F, e.x - 2.0F));
               this.d.round(tx, ty, tw, 13.0F, 3.0F, Draw.fade(Theme.deep(), 0.95F));
               this.d.text(t, tx + 6.0F, ty + 6.8F, Draw.Font.SMALL, Theme.second());
            }

            this.drag(e.x - 2.0F, e.y - 2.0F, w + 4.0F, h + 4.0F, (b, px, py) -> this.grab(e, b, px, py));
         }
      }

      if (this.lineX != null) {
         this.d.line(this.lineX, 0.0F, this.lineX, this.d.h, 0.9F, Theme.on());
      }

      if (this.lineY != null) {
         this.d.line(0.0F, this.lineY, this.d.w, this.lineY, 0.9F, Theme.on());
      }

      if (!this.dragging()) {
         this.held = null;
         this.lineX = this.lineY = null;
      }

      this.bar();
      if (this.list) {
         this.drawer();
      }
   }

   private void draw(Hud.Element e) {
      if (mc.player != null) {
         try {
            e.render(this.d, true);
            return;
         } catch (Exception x) {
            MethodClient.LOG.warn("Vorschau {}", e.name, x);
         }
      }

      e.w = Math.max(60.0F, this.d.width(e.title(), Draw.Font.BODY) + 18.0F);
      e.h = 18.0F;
      float s = e.scale();
      e.x = (float)(e.px.get() / 100.0 * Math.max(0.0F, this.d.w - e.w * s));
      e.y = (float)(e.py.get() / 100.0 * Math.max(0.0F, this.d.h - e.h * s));
      this.d.round(e.x, e.y, e.w * s, e.h * s, 4.0F, Draw.fade(Theme.deep(), 0.85F));
      this.d.text(e.title(), e.x + e.w * s / 2.0F, e.y + e.h * s / 2.0F, Draw.Font.BODY, Theme.text(), 0.5F);
   }

   private void grab(Hud.Element e, int button, float px, float py) {
      if (button == 1) {
         if (this.held == null) {
            sound(0.8F);
            e.set(false, false);
            this.picked = null;
         }
      } else if (button == 0) {
         if (this.held != e) {
            this.held = e;
            this.place(e, e.x, e.y);
            e.still();
            this.gx = px - e.x;
            this.gy = py - e.y;
            long now = System.currentTimeMillis();
            if (this.picked == e && now - this.lastClick < 280L) {
               ClickGui.show(e);
               this.held = null;
               mc.gui.setScreen(new ClickGui(this.parent instanceof ClickGui ? null : this.parent));
            } else {
               this.picked = e;
               this.lastClick = now;
            }
         } else {
            float s = e.scale();
            float w = e.w * s;
            float h = e.h * s;
            float x = px - this.gx;
            float y = py - this.gy;
            this.lineX = this.lineY = null;
            if (!hasShiftDown()) {
               List<Float> vx = new ArrayList<>(List.of(4.0F, this.d.w / 2.0F, this.d.w - 4.0F));
               List<Float> vy = new ArrayList<>(List.of(4.0F, this.d.h / 2.0F, this.d.h - 4.0F));

               for (Hud.Element o : all()) {
                  if (o != e && o.enabled()) {
                     float a = o.scale();
                     vx.add(o.x);
                     vx.add(o.x + o.w * a);
                     vy.add(o.y);
                     vy.add(o.y + o.h * a);
                     vy.add(o.y + o.h * a + 4.0F);
                  }
               }

               float best = 5.0F;

               for (float v : vx) {
                  for (float f : new float[]{0.0F, w / 2.0F, w}) {
                     if (Math.abs(x + f - v) < best && (f != w / 2.0F || v == this.d.w / 2.0F)) {
                        best = Math.abs(x + f - v);
                        this.lineX = v;
                     }
                  }
               }

               if (this.lineX != null) {
                  float n = x;
                  float b = 5.0F;

                  for (float f : new float[]{0.0F, w / 2.0F, w}) {
                     if (Math.abs(x + f - this.lineX) < b) {
                        b = Math.abs(x + f - this.lineX);
                        n = this.lineX - f;
                     }
                  }

                  x = n;
               }

               best = 5.0F;

               for (float v : vy) {
                  for (float f : new float[]{0.0F, h / 2.0F, h}) {
                     if (Math.abs(y + f - v) < best && (f != h / 2.0F || v == this.d.h / 2.0F)) {
                        best = Math.abs(y + f - v);
                        this.lineY = v;
                     }
                  }
               }

               if (this.lineY != null) {
                  float n = y;
                  float b = 5.0F;

                  for (float f : new float[]{0.0F, h / 2.0F, h}) {
                     if (Math.abs(y + f - this.lineY) < b) {
                        b = Math.abs(y + f - this.lineY);
                        n = this.lineY - f;
                     }
                  }

                  y = n;
               }
            }

            this.place(e, x, y);
         }
      }
   }

   private static boolean hasShiftDown() {
      return Keys.raw(340) || Keys.raw(344);
   }

   private void place(Hud.Element e, float x, float y) {
      float s = e.scale();
      float rx = Math.max(1.0F, this.d.w - e.w * s);
      float ry = Math.max(1.0F, this.d.h - e.h * s);
      e.px.value = Math.max(0.0F, Math.min(100.0F, x / rx * 100.0F));
      e.py.value = Math.max(0.0F, Math.min(100.0F, y / ry * 100.0F));
      Config.markDirty();
   }

   private void bar() {
      String t = Lang.t("Ziehen verschiebt, Mausrad ändert die Größe, Rechtsklick blendet aus, Doppelklick öffnet die Einstellungen");
      String a = Lang.t("Anzeigen");
      String b = Lang.t("Alles zurücksetzen");
      String c = Lang.t("Fertig");
      Draw.Font f = Draw.Font.BOLD;
      float aw = this.d.width(a, f) + 20.0F;
      float bw = this.d.width(b, f) + 20.0F;
      float cw = this.d.width(c, f) + 24.0F;
      float tw = Math.min(this.d.width(t, Draw.Font.BODY), this.d.w - 60.0F);
      float w = Math.max(tw, aw + bw + cw + 12.0F) + 28.0F;
      float h = 50.0F;
      float x = (this.d.w - w) / 2.0F;
      float y = this.d.h / 2.0F - 25.0F;
      boolean away = this.held != null;
      float old = this.d.alpha;
      if (away) {
         this.d.alpha *= 0.12F;
      }

      this.d.glow(x + 3.0F, y + 3.0F, w - 6.0F, h - 6.0F, 8.0F, 14.0F, -1879048192);
      this.d.roundV(x, y, w, h, 8.0F, Draw.fade(Theme.bg(), 0.97F), Draw.fade(Theme.deep(), 0.97F));
      this.d.frame(x + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, 8.0F, 1.0F, 0.9F);
      this.d.text(this.d.clip(t, w - 24.0F, Draw.Font.BODY), this.d.w / 2.0F, y + 14.0F, Draw.Font.BODY, Theme.text(), 0.5F);
      float bx = this.d.w / 2.0F - (aw + bw + cw + 12.0F) / 2.0F;
      if (!away) {
         this.knob(bx, y + 24.0F, aw, a, this.list ? 1 : 0, () -> this.list = !this.list);
         this.knob(
            bx + aw + 6.0F,
            y + 24.0F,
            bw,
            b,
            0,
            () -> ClickGui.confirm(
               Lang.t("HUD zurücksetzen?"), Lang.t("Alle Anzeigen gehen auf ihren Platz und ihre Größe vom Anfang zurück."), Lang.t("Zurücksetzen"), () -> {
                  for (Hud.Element e : all()) {
                     e.px.reset();
                     e.py.reset();
                     e.size.reset();
                  }

                  Config.markDirty();
               }
            )
         );
         this.knob(bx + aw + bw + 12.0F, y + 24.0F, cw, c, 2, this::onClose);
      }

      this.d.alpha = old;
   }

   private void knob(float x, float y, float w, String t, int kind, Runnable r) {
      boolean hv = this.hover(x, y, w, 19.0F);
      int ink = kind == 0 ? Theme.text() : Theme.ink();
      if (kind == 2 && Theme.method()) {
         ink = this.lead(x, y, w, 19.0F, 4.4F, hv);
      } else if (kind == 2) {
         this.d.roundV(x, y, w, 19.0F, 4.4F, Draw.mix(Theme.on(), -1, hv ? 0.62F : 0.5F), Draw.mix(Theme.on(), -16777216, 0.12F));
      } else {
         this.d.round(x, y, w, 19.0F, 4.4F, kind == 1 ? Theme.second() : (hv ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field()));
      }

      this.d.text(t, x + w / 2.0F, y + 9.9F, Draw.Font.BOLD, ink, 0.5F);
      this.click(x, y, w, 19.0F, (b, p, q) -> {
         sound(1.0F);
         r.run();
      });
   }

   private void drawer() {
      List<Hud.Element> l = all();
      float w = 250.0F;
      float h = Math.min(this.d.h / 2.0F - 44.0F, 190.0F);
      float x = (this.d.w - w) / 2.0F;
      float y = this.d.h / 2.0F + 32.0F;
      float row = 21.0F;
      this.d.glow(x + 3.0F, y + 3.0F, w - 6.0F, h - 6.0F, 8.0F, 14.0F, -1879048192);
      this.d.roundV(x, y, w, h, 8.0F, Draw.fade(Theme.bg(), 0.98F), Draw.fade(Theme.deep(), 0.98F));
      this.d.frame(x + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, 8.0F, 1.0F, 0.9F);
      this.click(x, y, w, h, (b, p, q) -> {});
      this.clip(x + 6.0F, y + 8.0F, w - 12.0F, h - 16.0F);
      float ry = y + 8.0F - this.scroll.pos;

      for (Hud.Element e : l) {
         e.switchAnim = this.anim(e.switchAnim, e.enabled());
         if (this.visible(ry, row)) {
            boolean hv = this.hover(x + 6.0F, ry, w - 12.0F, row);
            if (hv) {
               this.d.gradH(x + 6.0F, ry, w - 12.0F, row, Draw.fade(Theme.on(), 0.12F), Draw.fade(Theme.on(), 0.0F));
            }

            this.d
               .text(this.d.clip(e.title(), w - 70.0F, Draw.Font.BODY), x + 16.0F, ry + row / 2.0F, Draw.Font.BODY, e.enabled() ? Theme.head() : Theme.muted());
            this.d.toggle(x + w - 44.0F, ry + row / 2.0F, 25.0F, e.switchAnim, Theme.on());
            this.click(x + 6.0F, ry, w - 12.0F, row, (b, p, q) -> {
               sound(e.enabled() ? 0.85F : 1.15F);
               e.set(!e.enabled(), false);
               this.picked = e.enabled() ? e : null;
            });
         }

         ry += row;
      }

      this.unclip();
      this.scroll.end(l.size() * row, h - 16.0F, this.dt);
      this.scroll.bar(this.d, x + w - 9.0F, y + 10.0F, h - 20.0F);
   }

   @Override
   public boolean mouseScrolled(double x, double y, double h, double v) {
      if (this.list && this.mx > this.d.w / 2.0F - 125.0F && this.mx < this.d.w / 2.0F + 125.0F && this.my > this.d.h / 2.0F + 32.0F) {
         this.scroll.wheel(v);
         return true;
      }

      List<Hud.Element> l = all();

      for (int i = l.size() - 1; i >= 0; i--) {
         Hud.Element e = l.get(i);
         float s = e.scale();
         if (e.enabled() && !(this.mx < e.x - 2.0F) && !(this.my < e.y - 2.0F) && !(this.mx > e.x + e.w * s + 2.0F) && !(this.my > e.y + e.h * s + 2.0F)) {
            e.size.set(e.size.value + Math.signum(v) * e.size.step);
            this.picked = e;
            Config.markDirty();
            return true;
         }
      }

      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent k) {
      if (k.isEscape() || menu().open.hit(k.key()) > 0) {
         this.onClose();
         return true;
      }

      if (this.picked == null) {
         return true;
      }

      float n = k.hasShiftDown() ? 8.0F : 1.0F;
      float x = this.picked.x + (k.isRight() ? n : (k.isLeft() ? -n : 0.0F));
      float y = this.picked.y + (k.isDown() ? n : (k.isUp() ? -n : 0.0F));
      if (x != this.picked.x || y != this.picked.y) {
         this.place(this.picked, x, y);
      }

      if (k.key() == 261) {
         this.picked.set(false, false);
         this.picked = null;
      }

      return true;
   }

   @Override
   protected void outside(int button) {
      this.picked = null;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      if (mc.level == null) {
         Backdrop.background(ctx, false);
      }

      ctx.fill(0, 0, ctx.guiWidth(), ctx.guiHeight(), 1426457603);
   }

   @Override
   public void removed() {
      Config.markDirty();
   }
}
