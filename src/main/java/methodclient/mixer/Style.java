package methodclient.mixer;

import methodclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.network.chat.Component;

final class Style {
   private Style() {
   }

   static int alpha(int var0, float var1) {
      return Math.round((var0 >>> 24 & 0xFF) * var1) << 24 | var0 & 16777215;
   }

   static int panel() {
      return alpha(Theme.deep(), 0.92F);
   }

   static int frame() {
      return Theme.line();
   }

   static int gold() {
      return Theme.head();
   }

   static int text() {
      return Theme.text();
   }

   static int muted() {
      return Theme.muted();
   }

   static int accent() {
      return Theme.on();
   }

   static void box(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4) {
      var0.fill(var1, var2, var1 + var3, var2 + var4, panel());
      var0.outline(var1, var2, var3, var4, frame());
      var0.fill(var1 + 1, var2, var1 + var3 - 1, var2 + 1, alpha(gold(), 0.55F));
   }

   static void background(GuiGraphicsExtractor var0, int var1, int var2) {
      var0.fillGradient(0, 0, var1, var2, alpha(Theme.bg(), 0.94F), alpha(Theme.deep(), 0.97F));
      var0.fill(0, 40, var1, 41, alpha(gold(), 0.45F));
   }

   static void field(EditBox var0) {
      var0.setTextColor(text());
   }

   static Style.Builder builder(Component var0, OnPress var1) {
      return new Style.Builder(var0, var1);
   }

   static final class Builder {
      private final Component msg;
      private final OnPress press;
      private int x;
      private int y;
      private int w = 150;
      private int h = 20;
      private Tooltip tip;

      Builder(Component var1, OnPress var2) {
         this.msg = var1;
         this.press = var2;
      }

      Style.Builder bounds(int var1, int var2, int var3, int var4) {
         this.x = var1;
         this.y = var2;
         this.w = var3;
         this.h = var4;
         return this;
      }

      Style.Builder tooltip(Tooltip var1) {
         this.tip = var1;
         return this;
      }

      Button build() {
         Style.Gold var1 = new Style.Gold(this.x, this.y, this.w, this.h, this.msg, this.press);
         if (this.tip != null) {
            var1.setTooltip(this.tip);
         }

         return var1;
      }
   }

   static final class Gold extends Button {
      Gold(int var1, int var2, int var3, int var4, Component var5, OnPress var6) {
         super(var1, var2, var3, var4, var5, var6, DEFAULT_NARRATION);
      }

      @Override
      protected void extractContents(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
         boolean var5 = this.isHovered() && this.active;
         int var6 = this.getX();
         int var7 = this.getY();
         int var8 = this.getWidth();
         int var9 = this.getHeight();
         var1.fill(
            var6,
            var7,
            var6 + var8,
            var7 + var9,
            this.active ? (var5 ? Style.alpha(Theme.raised(), 1.0F) : Style.alpha(Theme.field(), 0.95F)) : Style.alpha(Theme.deep(), 0.8F)
         );
         var1.outline(var6, var7, var8, var9, var5 ? Style.gold() : Style.frame());
         if (var5) {
            var1.fill(var6 + 2, var7 + var9 - 2, var6 + var8 - 2, var7 + var9 - 1, Style.gold());
         }

         Font var10 = Minecraft.getInstance().font;
         String var11 = var10.plainSubstrByWidth(this.getMessage().getString(), var8 - 8);
         var1.centeredText(var10, var11, var6 + var8 / 2, var7 + (var9 - 8) / 2, !this.active ? Style.muted() : (var5 ? Style.gold() : Style.text()));
      }
   }
}
