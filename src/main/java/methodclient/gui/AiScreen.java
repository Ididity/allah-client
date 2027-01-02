package methodclient.gui;

import methodclient.ai.Engine;
import methodclient.ai.Mic;
import methodclient.ai.Talk;
import methodclient.core.Keys;
import methodclient.core.Lang;
import methodclient.core.Modules;
import methodclient.modules.Ki;
import methodclient.render.Draw;
import methodclient.render.Theme;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** Das Gespräch mit der KI: beim ersten Mal das Laden, danach schreiben oder reden. */
public class AiScreen extends UiScreen {
   private static final float W = 440.0F;
   private static final float H = 330.0F;
   private final TextBox box = new TextBox(1000);
   private final Scroll scroll = new Scroll();
   private int count;
   private int length;
   private boolean holding;

   public AiScreen(Screen parent) {
      super("KI", parent);
      if (ki().ready()) {
         ki().wake();
      }
   }

   private static Ki ki() {
      return Modules.get(Ki.class);
   }

   @Override
   protected void paint() {
      if (this.holding && Mic.full()) {
         this.release();
      }

      float e = ease(this.open);
      this.d.alpha = e;
      float x = (this.d.w - W) / 2.0F;
      float y = (this.d.h - H) / 2.0F + (1.0F - e) * 10.0F;
      this.d.glow(x + 5.0F, y + 5.0F, W - 10.0F, H - 10.0F, 10.0F, 26.0F, -1610612736);
      this.d.roundV(x, y, W, H, 12.0F, Theme.bg(), Theme.deep());
      this.d.frame(x + 0.7F, y + 0.7F, W - 1.4F, H - 1.4F, 12.0F, 1.2F, 1.0F);
      this.d.text(Lang.t("KI"), x + 20.0F, y + 24.0F, Draw.Font.HEAD, Theme.head());
      Engine.State s = Engine.state();
      boolean there = ki().ready();
      if (!Engine.possible()) {
         this.middle(x, y, Lang.t("Auf diesem System läuft die KI leider nicht"), Lang.t("Sie braucht Windows, Linux oder einen Mac mit Apple-Chip, jeweils mit 64 Bit."));
      } else if (s == Engine.State.LOADING || s == Engine.State.CHECKING && !there) {
         this.loading(x, y, s);
      } else if (!there) {
         this.offer(x, y, s);
      } else {
         this.chat(x, y, s);
      }
   }

   private void middle(float x, float y, String title, String text) {
      this.d.text(title, x + W / 2.0F, y + 130.0F, Draw.Font.NAME, Theme.head(), 0.5F);
      this.rows(text, x + W / 2.0F, y + 152.0F, W - 90.0F);
   }

   private float rows(String text, float cx, float y, float w) {
      for (String l : this.d.wrap(text, w, Draw.Font.BODY)) {
         this.d.text(l, cx, y, Draw.Font.BODY, Theme.muted(), 0.5F);
         y += 14.0F;
      }

      return y;
   }

   private boolean button(float x, float y, float w, String t, boolean gold, Runnable r) {
      boolean h = this.hover(x, y, w, 26.0F);
      int ink = gold ? Theme.ink() : Theme.text();
      if (gold && Theme.method()) {
         ink = this.lead(x, y, w, 26.0F, 6.0F, h);
      } else {
         this.d.round(x, y, w, 26.0F, 6.0F, gold ? Draw.mix(Theme.on(), -1, h ? 0.35F : 0.15F) : (h ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field()));
      }

      this.d.text(t, x + w / 2.0F, y + 13.5F, Draw.Font.BOLD, ink, 0.5F);
      this.click(x, y, w, 26.0F, (b, p, q) -> {
         sound(1.0F);
         r.run();
      });
      return h;
   }

   /** Vor dem ersten Mal: erklären, was geladen wird, und die Größe wählen. */
   private void offer(float x, float y, Engine.State s) {
      float cx = x + W / 2.0F;
      float ty = this.rows(Lang.t("Die KI läuft komplett auf deinem PC. Dafür lädt der Client einmal ein Sprachmodell. Danach braucht sie kein Internet mehr, und nichts von dem, was du sagst, verlässt deinen PC."), cx, y + 58.0F, W - 70.0F) + 8.0F;
      Engine.Model now = ki().model();
      float w = 186.0F;
      for (int i = 0; i < 2; i++) {
         Engine.Model m = Engine.Model.values()[i];
         float bx = cx + (i == 0 ? -w - 6.0F : 6.0F);
         boolean on = m == now, h = this.hover(bx, ty, w, 86.0F);
         this.d.round(bx, ty, w, 86.0F, 8.0F, h || on ? Draw.mix(Theme.field(), Theme.on(), 0.12F) : Theme.field());
         if (on) {
            this.d.border(bx, ty, w, 86.0F, 8.0F, 1.2F, Theme.on());
         }

         this.d.text(Lang.t(m.title), bx + 14.0F, ty + 18.0F, Draw.Font.NAME, on ? Theme.on() : Theme.head());
         long left = Engine.missing(m);
         this.d.text(left > 0L ? size(left) : Lang.t("Schon da"), bx + w - 14.0F, ty + 18.0F, Draw.Font.BOLD, Theme.text(), 1.0F);
         float ry = ty + 36.0F;
         for (String l : this.d.wrap(Lang.t(i == 0 ? "Schnell, für fast jeden PC. Ab 8 GB Arbeitsspeicher." : "Schlauer, aber langsamer. Ab 24 GB Arbeitsspeicher oder mit starker Grafikkarte."), w - 28.0F, Draw.Font.BODY)) {
            this.d.text(l, bx + 14.0F, ry, Draw.Font.BODY, Theme.muted());
            ry += 13.0F;
         }

         int pick = i + 1;
         this.click(bx, ty, w, 86.0F, (b, p, q) -> {
            sound(1.0F);
            ki().size.value = pick;
            methodclient.core.Config.markDirty();
         });
      }

      ty += 104.0F;
      if (s == Engine.State.ERROR) {
         this.d.text(this.d.clip(Engine.error(), W - 40.0F, Draw.Font.BODY), cx, ty, Draw.Font.BODY, Theme.BAD, 0.5F);
      } else if (Engine.ram() > 0.0 && Engine.ram() < 7.5) {
         this.d.text(Lang.t("Dein PC hat wenig Arbeitsspeicher, es könnte ruckeln"), cx, ty, Draw.Font.BODY, Theme.WARN, 0.5F);
      }

      this.button(cx - 90.0F, y + H - 46.0F, 180.0F, Lang.t(s == Engine.State.ERROR ? "Nochmal versuchen" : "Herunterladen"), true, () -> ki().wake());
   }

   static String size(long b) {
      return b >= 1_000_000_000L ? String.format(Lang.german() ? Locale.GERMANY : Locale.ROOT, "%.1f GB", b / 1.0E9) : Math.max(1L, b / 1_000_000L) + " MB";
   }

   private void loading(float x, float y, Engine.State s) {
      float cx = x + W / 2.0F, w = W - 100.0F, bx = cx - w / 2.0F, by = y + 150.0F;
      this.d.text(Lang.t(s == Engine.State.CHECKING ? "Wird geprüft" : "Wird geladen"), cx, by - 26.0F, Draw.Font.NAME, Theme.head(), 0.5F);
      float p = Engine.progress();
      this.d.pill(bx, by, w, 8.0F, Theme.field(), Theme.field());
      if (p > 0.02F) {
         this.d.pill(bx, by, w * p, 8.0F, Theme.metal(0.0F), Theme.metal(0.5F));
      }

      double v = Engine.speed();
      long left = Engine.total() - Engine.done();
      String t = Lang.f("%s von %s", size(Engine.done()), size(Engine.total()));
      if (v > 1.0E5) {
         long sec = (long)(left / v);
         t = t + "   " + String.format(Locale.ROOT, "%.0f MB/s", v / 1.0E6) + "   " + (sec > 90L ? Lang.f("noch %s Minuten", Math.round(sec / 60.0)) : Lang.f("noch %s Sekunden", sec));
      }

      this.d.text(t, cx, by + 24.0F, Draw.Font.BODY, Theme.muted(), 0.5F);
      this.d.text(Lang.t("Du kannst das Fenster zumachen und weiterspielen"), cx, by + 42.0F, Draw.Font.BODY, Theme.dim(), 0.5F);
      this.button(cx - 60.0F, y + H - 46.0F, 120.0F, Lang.t("Abbrechen"), false, Engine::stop);
   }

   private void chat(float x, float y, Engine.State s) {
      String state = Mic.on() ? Lang.t(Mic.hears() ? "Ich höre zu" : "Mikrofon geht an") : (Talk.busy() ? Ki.status() : (s == Engine.State.READY ? Lang.t("Bereit") : (s == Engine.State.OFF ? Lang.t("Schläft") : Ki.status())));
      int color = Mic.on() || s == Engine.State.ERROR ? Theme.BAD : (s == Engine.State.READY ? Theme.GOOD : Theme.WARN);
      float sw = this.d.width(state, Draw.Font.BODY);
      this.d.text(state, x + W - 20.0F, y + 24.0F, Draw.Font.BODY, Theme.muted(), 1.0F);
      this.d.pearl(x + W - 30.0F - sw, y + 24.0F, 3.0F, color);
      float lx = x + 14.0F, ly = y + 42.0F, lw = W - 28.0F, lh = H - 96.0F;
      List<Talk.Line> all = Talk.LINES;
      if (!all.isEmpty()) {
         boolean h = this.hover(x + 62.0F, y + 15.0F, 60.0F, 18.0F);
         this.d.text(Lang.t("Neu anfangen"), x + 66.0F, y + 25.0F, Draw.Font.SMALL, h ? Theme.on() : Theme.dim());
         this.click(x + 62.0F, y + 15.0F, 70.0F, 18.0F, (b, p, q) -> {
            sound(1.0F);
            Talk.clear();
         });
      }

      this.d.round(lx, ly, lw, lh, 8.0F, Draw.fade(Theme.deep(), 0.7F));
      this.clip(lx, ly, lw, lh);
      float top = ly + 8.0F - this.scroll.pos, cy = top;
      if (all.isEmpty()) {
         String key = ki().talk.none() ? "" : Lang.f("Im Spiel: %s halten, reden, loslassen.", Keys.name(ki().talk.binds.get(0)[0])) + " ";
         this.rows(s == Engine.State.ERROR ? Engine.error() : key + Lang.t("Hier kannst du auch schreiben. Frag sie etwas zu Minecraft oder sag zum Beispiel: Mach Fullbright an."), x + W / 2.0F, ly + lh / 2.0F - 14.0F, lw - 60.0F);
      }

      int chars = 0;
      for (Talk.Line l : all) {
         String t = l.text.isEmpty() ? "…" : l.text;
         chars += t.length();
         List<String> rows = Ki.lines(this.d, t, lw * 0.74F);
         float w = 0.0F;
         for (String r : rows) {
            w = Math.max(w, this.d.width(r, Draw.Font.BODY));
         }

         float bw = w + 20.0F, bh = rows.size() * 13.0F + 9.0F, bx = l.mine ? lx + lw - bw - 10.0F : lx + 8.0F;
         if (this.visible(cy, bh)) {
            this.d.round(bx, cy, bw, bh, 7.0F, l.mine ? Draw.mix(Theme.field(), Theme.on(), 0.28F) : Theme.field());
            float ty = cy + 11.0F;
            for (String r : rows) {
               this.d.text(r, bx + 10.0F, ty, Draw.Font.BODY, l.failed ? Theme.BAD : Theme.text());
               ty += 13.0F;
            }
         }

         cy += bh + 6.0F;
      }

      this.unclip();
      // Kommt etwas Neues dazu, rutscht die Ansicht mit nach unten
      if (all.size() != this.count || chars != this.length) {
         this.count = all.size();
         this.length = chars;
         this.scroll.to(1.0E6F);
      }

      this.scroll.end(cy - top + 10.0F, lh, this.dt);
      this.scroll.bar(this.d, lx + lw - 5.0F, ly + 6.0F, lh - 12.0F);
      float by = y + H - 44.0F, bw = W - 28.0F - 34.0F - 76.0F;
      this.d.round(lx, by, bw, 28.0F, 7.0F, Theme.field());
      this.box.draw(this.d, lx + 10.0F, by + 14.5F, bw - 20.0F, Draw.Font.BODY, Theme.text(), true, Lang.t("Schreib etwas"));
      this.click(lx, by, bw, 28.0F, (b, p, q) -> this.box.click(this.d, p - lx - 10.0F, Draw.Font.BODY));
      float mx = lx + bw + 6.0F;
      boolean mh = this.hover(mx, by, 28.0F, 28.0F);
      this.d.round(mx, by, 28.0F, 28.0F, 7.0F, this.holding ? Theme.BAD : (mh ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field()));
      this.mic(mx + 14.0F, by + 14.0F, this.holding ? -1 : Theme.text());
      if (this.holding) {
         float r = 16.0F + Mic.level() * 8.0F;
         this.d.ring(mx + 14.0F, by + 14.0F, r, 1.6F, Draw.fade(Theme.BAD, 0.7F));
      } else if (mh) {
         this.tip(Lang.t("Gedrückt halten und reden"));
      }

      this.click(mx, by, 28.0F, 28.0F, (b, p, q) -> {
         if (b == 0 && !Talk.busy()) {
            this.holding = true;
            ki().listen();
         }
      });
      boolean busy = Talk.busy();
      this.button(mx + 34.0F, by + 1.0F, 70.0F, Lang.t(busy ? "Stopp" : "Senden"), !busy, () -> {
         if (busy) {
            ki().hush();
         } else {
            this.send();
         }
      });
   }

   /** Kleines Mikrofon. */
   private void mic(float x, float y, int c) {
      this.d.round(x - 2.6F, y - 7.0F, 5.2F, 9.0F, 2.6F, c);
      this.d.arc(x, y - 1.0F, 5.0F, 0.0F, 180.0F, 1.2F, c);
      this.d.rect(x - 0.6F, y + 4.0F, 1.2F, 3.0F, c);
      this.d.rect(x - 3.0F, y + 6.6F, 6.0F, 1.2F, c);
   }

   private void send() {
      String t = this.box.text;
      if (!t.isBlank() && !Talk.busy()) {
         this.box.set("");
         ki().write(t);
      }
   }

   private void release() {
      if (this.holding) {
         this.holding = false;
         ki().send();
      }
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent c) {
      this.release();
      return super.mouseReleased(c);
   }

   @Override
   public boolean mouseScrolled(double x, double y, double dx, double dy) {
      this.scroll.wheel(dy);
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent k) {
      if (k.isEscape()) {
         this.onClose();
      } else if (k.isConfirmation()) {
         this.send();
      } else {
         this.box.key(k);
      }

      return true;
   }

   @Override
   public boolean charTyped(CharacterEvent c) {
      return this.box.type(c);
   }

   @Override
   public void removed() {
      if (this.holding) {
         this.holding = false;
         Mic.stop(null);
      }

      super.removed();
   }
}
