package methodclient.gui;

import methodclient.render.Draw;
import methodclient.render.Theme;

final class Scroll {
   float pos;
   float target;
   float max;

   void wheel(double amount) {
      this.target = Math.max(0.0F, Math.min(this.max, this.target - (float)amount * 36.0F));
   }

   void to(float v) {
      this.target = Math.max(0.0F, v);
   }

   void end(float content, float view, float dt) {
      this.max = Math.max(0.0F, content - view);
      this.target = Math.max(0.0F, Math.min(this.max, this.target));
      this.pos = this.pos + (this.target - this.pos) * Math.min(1.0F, dt * 18.0F);
      if (Math.abs(this.target - this.pos) < 0.1F) {
         this.pos = this.target;
      }
   }

   void bar(Draw d, float x, float y, float h) {
      if (!(this.max < 1.0F)) {
         float k = Math.max(16.0F, h * h / (h + this.max));
         float p = y + (h - k) * (this.pos / this.max);
         d.pill(x, y, 1.4F, h, Draw.fade(Theme.line(), 0.5F), Draw.fade(Theme.line(), 0.5F));
         d.pill(x - 0.4F, p, 2.2F, k, Theme.metal(0.0F), Theme.metal(0.4F));
      }
   }
}
