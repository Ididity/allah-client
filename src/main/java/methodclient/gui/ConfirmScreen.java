package methodclient.gui;

import methodclient.render.Draw;
import methodclient.render.Icons;
import methodclient.render.Theme;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

public class ConfirmScreen extends UiScreen {
   private final String title;
   private final String text;
   private final String yes;
   private final String no;
   private final Runnable run;
   private final Runnable deny;

   public ConfirmScreen(Screen parent, String title, String text, String yes, String no, Runnable run, Runnable deny) {
      super(title, parent);
      this.title = title;
      this.text = text;
      this.yes = yes;
      this.no = no;
      this.run = run;
      this.deny = deny;
   }

   @Override
   protected void paint() {
      float e = ease(this.open);
      float w = 330.0F;
      this.d.alpha = e;
      List<String> l = this.d.wrap(this.text, w - 52.0F, Draw.Font.BODY);
      float h = 110 + l.size() * 14;
      float x = (this.d.w - w) / 2.0F;
      float y = (this.d.h - h) / 2.0F + (1.0F - e) * 10.0F;
      this.d.glow(x + 5.0F, y + 5.0F, w - 10.0F, h - 10.0F, 10.0F, 26.0F, -1610612736);
      this.d.roundV(x, y, w, h, 12.0F, Theme.bg(), Theme.deep());
      this.d.frame(x + 0.7F, y + 0.7F, w - 1.4F, h - 1.4F, 12.0F, 1.2F, 1.0F);
      this.d.frame(x + 5.0F, y + 5.0F, w - 10.0F, h - 10.0F, 11.0F, 0.7F, 0.35F);
      Icons.mark(this.d, this.d.w / 2.0F - 12.0F, y + 10.0F, 24.0F, Theme.on());
      this.d.text(this.title, this.d.w / 2.0F, y + 44.0F, Draw.Font.HEAD, Theme.head(), 0.5F);

      for (int i = 0; i < l.size(); i++) {
         this.d.text(l.get(i), this.d.w / 2.0F, y + 67.0F + i * 14, Draw.Font.BODY, Draw.mix(Theme.text(), Theme.muted(), 0.3F), 0.5F);
      }

      float by = y + h - 36.0F;
      float yw = this.d.width(this.yes, Draw.Font.BOLD) + 28.0F;
      float nw = this.no == null ? 0.0F : this.d.width(this.no, Draw.Font.BOLD) + 28.0F;
      float bx = this.d.w / 2.0F - (yw + (this.no == null ? 0.0F : nw + 10.0F)) / 2.0F;
      this.button(bx, by, yw, this.yes, true, () -> {
         mc.gui.setScreen(this.parent);
         this.run.run();
      });
      if (this.no != null) {
         this.button(bx + yw + 10.0F, by, nw, this.no, false, this::no);
      }
   }

   private void no() {
      mc.gui.setScreen(this.parent);
      if (this.deny != null) {
         this.deny.run();
      }
   }

   private void button(float x, float y, float w, String t, boolean gold, Runnable r) {
      boolean h = this.hover(x, y, w, 23.0F);
      int ink = gold ? Theme.ink() : Theme.text();
      if (gold) {
         this.d.glow(x + 2.0F, y + 2.0F, w - 4.0F, 19.0F, 5.0F, 9.0F, Draw.fade(Theme.on(), h ? 0.5F : 0.28F));
      }

      if (gold && Theme.method()) {
         ink = this.lead(x, y, w, 23.0F, 5.0F, h);
      } else if (gold) {
         this.d.roundV(x, y, w, 23.0F, 5.0F, Draw.mix(Theme.on(), -1, h ? 0.62F : 0.5F), Draw.mix(Theme.on(), -16777216, 0.12F));
      } else {
         this.d.round(x, y, w, 23.0F, 5.0F, h ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field());
      }

      this.d.text(t, x + w / 2.0F, y + 11.9F, Draw.Font.BOLD, ink, 0.5F);
      this.click(x, y, w, 23.0F, (b, p, q) -> {
         sound(1.0F);
         r.run();
      });
   }

   @Override
   public boolean keyPressed(KeyEvent k) {
      if (k.isEscape()) {
         this.onClose();
      }

      return true;
   }
}
