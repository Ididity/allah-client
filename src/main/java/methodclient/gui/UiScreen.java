package methodclient.gui;

import methodclient.util.Compat;
import methodclient.core.Modules;
import methodclient.modules.Client;
import methodclient.render.Draw;
import methodclient.render.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public abstract class UiScreen extends Screen {
   protected static final Minecraft mc = Minecraft.getInstance();
   protected final Screen parent;
   protected Draw d;
   protected float mx = -1000.0F;
   protected float my = -1000.0F;
   protected float dt;
   protected float open;
   private final List<UiScreen.Hit> hits = new ArrayList<>();
   private UiScreen.Hit drag;
   private int dragButton;
   private long last;
   private float[] clip;
   private boolean covered;
   private String tip;
   private float tipTime;
   private String lastTip;

   protected UiScreen(String title, Screen parent) {
      super(Component.literal(title));
      this.parent = parent;
   }

   protected abstract void paint();

   protected float ratio() {
      return Draw.menuRatio();
   }

   protected boolean modal() {
      return false;
   }

   protected static Client.Menu menu() {
      return Modules.get(Client.Menu.class);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      this.dt = this.last == 0L ? 0.016F : Math.min(0.1F, (float)(now - this.last) / 1.0E9F);
      this.last = now;
      this.open = Math.min(1.0F, this.open + this.dt * 4.6F * speed());
      this.d = new Draw(ctx, delta, this.ratio());
      this.mouse();
      this.hits.clear();
      this.clip = null;
      this.tip = null;
      this.covered = this.modal();
      this.paint();
      if (this.tip != null && this.tip.equals(this.lastTip)) {
         this.tipTime = this.tipTime + this.dt;
      } else {
         this.tipTime = 0.0F;
         this.lastTip = this.tip;
      }

      if (this.tip != null && this.tipTime > 0.35F) {
         this.tooltip(this.tip);
      }

      this.d.end();
   }

   private void mouse() {
      this.mx = (float)(Compat.mouseX() * mc.getWindow().getWidth() / mc.getWindow().getScreenWidth() / this.d.ratio);
      this.my = (float)(Compat.mouseY() * mc.getWindow().getHeight() / mc.getWindow().getScreenHeight() / this.d.ratio);
   }

   protected static float speed() {
      return menu().speed.f() / 100.0F;
   }

   protected float anim(float v, boolean on) {
      float t = on ? 1.0F : 0.0F;
      v += (t - v) * Math.min(1.0F, this.dt * 14.0F * speed());
      return Math.abs(t - v) < 0.004F ? t : v;
   }

   protected static float ease(float t) {
      t = 1.0F - Math.max(0.0F, Math.min(1.0F, t));
      return 1.0F - t * t * t;
   }

   /** Der wichtigste Knopf im Stil Method: ein Feld in der gewählten Farbe mit hellem Rand. Gibt die Farbe für die Schrift zurück. */
   protected int lead(float x, float y, float w, float h, float r, boolean over) {
      int a = Theme.plate(), low = Draw.mix(a, Theme.on(), over ? 0.34F : 0.12F);
      this.d.roundV(x, y, w, h, r, Draw.mix(a, Theme.on(), over ? 0.52F : 0.3F), low);
      this.d.border(x + 0.4F, y + 0.4F, w - 0.8F, h - 0.8F, r, 0.8F, Draw.fade(Theme.on(), over ? 1.0F : 0.65F));
      return Theme.on(low);
   }

   protected boolean hover(float x, float y, float w, float h) {
      return !this.covered && !(this.mx < x) && !(this.my < y) && !(this.mx >= x + w) && !(this.my >= y + h)
         ? this.clip == null || this.mx >= this.clip[0] && this.my >= this.clip[1] && this.mx < this.clip[2] && this.my < this.clip[3]
         : false;
   }

   protected void click(float x, float y, float w, float h, UiScreen.On on) {
      if (!this.covered) {
         this.add(new UiScreen.Hit(x, y, w, h, on, false));
      }
   }

   protected void drag(float x, float y, float w, float h, UiScreen.On on) {
      if (!this.covered) {
         this.add(new UiScreen.Hit(x, y, w, h, on, true));
      }
   }

   private void add(UiScreen.Hit h) {
      if (this.clip != null) {
         float x0 = Math.max(h.x, this.clip[0]);
         float y0 = Math.max(h.y, this.clip[1]);
         float x1 = Math.min(h.x + h.w, this.clip[2]);
         float y1 = Math.min(h.y + h.h, this.clip[3]);
         if (x1 <= x0 || y1 <= y0) {
            return;
         }

         h = new UiScreen.Hit(x0, y0, x1 - x0, y1 - y0, h.on, h.drag);
      }

      this.hits.add(h);
   }

   protected void top() {
      this.covered = false;
      this.hits.clear();
      this.tip = null;
   }

   protected void clip(float x, float y, float w, float h) {
      this.clip = new float[]{x, y, x + w, y + h};
      this.d.scissor(x, y, w, h);
   }

   protected void unclip() {
      this.clip = null;
      this.d.unscissor();
   }

   protected boolean visible(float y, float h) {
      return this.clip == null || y < this.clip[3] && y + h > this.clip[1];
   }

   protected void tip(String s) {
      if (s != null && !s.isEmpty() && menu().tips.value) {
         this.tip = s;
      }
   }

   private void tooltip(String s) {
      List<String> l = new ArrayList<>();

      for (String p : s.split("\n")) {
         l.addAll(this.d.wrap(p, 230.0F, Draw.Font.BODY));
      }

      float w = 0.0F;
      float h = l.size() * 13 + 9;

      for (String p : l) {
         w = Math.max(w, this.d.width(p, Draw.Font.BODY));
      }

      w += 18.0F;
      float x = Math.min(this.mx + 10.0F, this.d.w - w - 6.0F);
      float y = this.my + 14.0F + h > this.d.h - 4.0F ? this.my - h - 8.0F : this.my + 14.0F;
      this.d.glow(x + 2.0F, y + 2.0F, w - 4.0F, h - 4.0F, 4.0F, 9.0F, Integer.MIN_VALUE);
      this.d.round(x, y, w, h, 4.0F, Theme.cyber() ? Theme.raised() : Theme.deep());
      this.d.frame(x + 0.5F, y + 0.5F, w - 1.0F, h - 1.0F, 4.0F, 0.8F, 0.8F);

      for (int i = 0; i < l.size(); i++) {
         this.d.text(l.get(i), x + 9.0F, y + 10.8F + i * 13, Draw.Font.BODY, Theme.text());
      }
   }

   protected static void sound(float pitch) {
      if (menu().sounds.value) {
         mc.getSoundManager().play(Compat.ui(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.18F));
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent c, boolean doubled) {
      if (this.d == null) {
         return true;
      }

      // Da klicken, wo die Maus jetzt ist, und nicht, wo sie beim letzten Bild war
      this.mouse();

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         UiScreen.Hit h = this.hits.get(i);
         if (!(this.mx < h.x) && !(this.my < h.y) && !(this.mx >= h.x + h.w) && !(this.my >= h.y + h.h)) {
            if (h.drag && c.button() == 0) {
               this.drag = h;
               this.dragButton = c.button();
            }

            h.on.at(c.button(), this.mx, this.my);
            return true;
         }
      }

      this.outside(c.button());
      return true;
   }

   protected void outside(int button) {
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent c, double dx, double dy) {
      if (this.drag != null && this.d != null) {
         this.mouse();
         this.drag.on.at(this.dragButton, this.mx, this.my);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent c) {
      this.drag = null;
      return true;
   }

   protected boolean dragging() {
      return this.drag != null;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      Client.Menu m = menu();
      if (mc.level == null || m.back.is(1)) {
         Backdrop.background(ctx, false);
         dim(ctx, 0.25F);
      } else if (!m.back.is(2)) {
         if (m.blur.value) {
            this.extractBlurredBackground(ctx);
         }

         dim(ctx, m.dark.f() / 100.0F * ease(this.open));
      }
   }

   private static void dim(GuiGraphicsExtractor ctx, float a) {
      ctx.fill(0, 0, ctx.guiWidth(), ctx.guiHeight(), Draw.fade(Theme.pick(0xFF0B0908, 0xFF060818, 0xFF0D0805), a));
   }

   @Override
   public void onClose() {
      mc.gui.setScreen(this.parent);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(float x, float y, float w, float h, UiScreen.On on, boolean drag) {
   }

   public interface On {
      void at(int var1, float var2, float var3);
   }
}
