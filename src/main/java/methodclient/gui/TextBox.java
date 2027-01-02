package methodclient.gui;

import methodclient.render.Draw;
import methodclient.render.Theme;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

public final class TextBox {
   public String text = "";
   private int caret;
   private int mark;
   private final int max;
   private long touched = System.currentTimeMillis();

   public TextBox(int max) {
      this.max = max;
   }

   public TextBox set(String s) {
      this.text = s;
      this.caret = this.mark = s.length();
      return this;
   }

   public TextBox all() {
      this.mark = 0;
      this.caret = this.text.length();
      return this;
   }

   private int lo() {
      return Math.min(this.caret, this.mark);
   }

   private int hi() {
      return Math.max(this.caret, this.mark);
   }

   private void replace(String s) {
      StringBuilder b = new StringBuilder();
      s.codePoints().filter(c -> c >= 32 && c != 127 && c != 167).forEach(b::appendCodePoint);
      String n = this.text.substring(0, this.lo()) + b + this.text.substring(this.hi());
      if (n.length() <= this.max) {
         this.caret = this.mark = this.lo() + b.length();
         this.text = n;
      }
   }

   public boolean type(CharacterEvent c) {
      if (!c.isAllowedChatCharacter()) {
         return false;
      }

      this.touched = System.currentTimeMillis();
      this.replace(c.codepointAsString());
      return true;
   }

   public boolean key(KeyEvent k) {
      this.touched = System.currentTimeMillis();
      KeyboardHandler kb = Minecraft.getInstance().keyboardHandler;
      if (k.isSelectAll()) {
         this.all();
         return true;
      }

      if (k.isCopy() || k.isCut()) {
         if (this.lo() != this.hi()) {
            kb.setClipboard(this.text.substring(this.lo(), this.hi()));
            if (k.isCut()) {
               this.replace("");
            }
         }

         return true;
      } else {
         if (k.isPaste()) {
            this.replace(kb.getClipboard());
            return true;
         }

         switch (k.key()) {
            case 259:
               if (this.lo() == this.hi() && this.caret > 0) {
                  this.mark = k.hasControlDownWithQuirk() ? this.word(this.caret, -1) : this.caret - 1;
               }

               this.replace("");
               break;
            case 260:
            case 264:
            case 265:
            case 266:
            case 267:
            default:
               return false;
            case 261:
               if (this.lo() == this.hi() && this.caret < this.text.length()) {
                  this.mark = k.hasControlDownWithQuirk() ? this.word(this.caret, 1) : this.caret + 1;
               }

               this.replace("");
               break;
            case 262:
               this.caret = !k.hasShiftDown() && this.lo() != this.hi()
                  ? this.hi()
                  : (k.hasControlDownWithQuirk() ? this.word(this.caret, 1) : Math.min(this.text.length(), this.caret + 1));
               if (!k.hasShiftDown()) {
                  this.mark = this.caret;
               }
               break;
            case 263:
               this.caret = !k.hasShiftDown() && this.lo() != this.hi()
                  ? this.lo()
                  : (k.hasControlDownWithQuirk() ? this.word(this.caret, -1) : Math.max(0, this.caret - 1));
               if (!k.hasShiftDown()) {
                  this.mark = this.caret;
               }
               break;
            case 268:
               this.caret = 0;
               if (!k.hasShiftDown()) {
                  this.mark = 0;
               }
               break;
            case 269:
               this.caret = this.text.length();
               if (!k.hasShiftDown()) {
                  this.mark = this.caret;
               }
         }

         return true;
      }
   }

   private int word(int i, int dir) {
      i += dir;

      while (i > 0 && i < this.text.length() && (this.text.charAt(i - 1) != ' ' || this.text.charAt(i) == ' ')) {
         i += dir;
      }

      return Math.max(0, Math.min(this.text.length(), i));
   }

   public void click(Draw d, float x, Draw.Font f) {
      int i = 0;

      while (i < this.text.length() && d.width(this.text.substring(0, i + 1), f) - d.width(this.text.substring(i, i + 1), f) / 2.0F < x) {
         i++;
      }

      this.caret = this.mark = i;
      this.touched = System.currentTimeMillis();
   }

   public void draw(Draw d, float x, float cy, float w, Draw.Font f, int color, boolean focus, String hint) {
      if (this.text.isEmpty() && !focus) {
         d.text(d.clip(hint, w, f), x, cy, f, Theme.dim());
      } else {
         int from = 0;

         while (from < this.caret && d.width(this.text.substring(from, this.caret), f) > w - 3.0F) {
            from++;
         }

         String s = this.text.substring(from);

         while (!s.isEmpty() && d.width(s, f) > w) {
            s = s.substring(0, s.length() - 1);
         }

         if (focus && this.lo() != this.hi()) {
            int a = Math.max(0, this.lo() - from);
            int b = Math.max(0, Math.min(s.length(), this.hi() - from));
            if (b > a) {
               float x0 = x + d.width(s.substring(0, a), f);
               d.rect(x0, cy - f.size * 0.55F, d.width(s.substring(a, b), f), f.size * 1.1F, Draw.fade(Theme.on(), 0.4F));
            }
         }

         d.text(s, x, cy, f, color);
         if (focus && (System.currentTimeMillis() - this.touched) % 1000L < 560L) {
            float cx = x + d.width(this.text.substring(from, this.caret), f);
            d.rect(cx, cy - f.size * 0.5F, 0.9F, f.size, Theme.on());
         }
      }
   }
}
