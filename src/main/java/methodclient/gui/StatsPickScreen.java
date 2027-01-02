package methodclient.gui;

import methodclient.render.Draw;
import methodclient.render.Theme;
import methodclient.core.Lang;
import methodclient.util.Scores;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.screens.Screen;

/** Zeigt die Zeilen des Scoreboards zum Anklicken. Die angeklickte Zeile wird dann verfolgt. */
public class StatsPickScreen extends UiScreen {
   private final BiConsumer<String, Integer> pick;

   public StatsPickScreen(Screen parent, BiConsumer<String, Integer> pick) {
      super("Stats Calculator", parent);
      this.pick = pick;
   }

   @Override
   protected void paint() {
      float e = ease(this.open);
      this.d.alpha = e;
      List<Scores.Line> lines = Scores.lines();
      float w = 320.0F;
      float rows = Math.max(1, lines.size());
      float h = 86.0F + rows * 22.0F;
      float x = (this.d.w - w) / 2.0F;
      float y = (this.d.h - h) / 2.0F + (1.0F - e) * 10.0F;
      this.d.glow(x + 5.0F, y + 5.0F, w - 10.0F, h - 10.0F, 10.0F, 26.0F, -1610612736);
      this.d.roundV(x, y, w, h, 12.0F, Theme.bg(), Theme.deep());
      this.d.frame(x + 0.7F, y + 0.7F, w - 1.4F, h - 1.4F, 12.0F, 1.2F, 1.0F);
      this.d.text(Lang.t("Stats Calculator"), this.d.w / 2.0F, y + 26.0F, Draw.Font.HEAD, Theme.head(), 0.5F);
      this.d.text(
         Lang.t(lines.isEmpty() ? "Kein Scoreboard zu sehen" : "Klicke die Zahl, die du verfolgen willst"),
         this.d.w / 2.0F,
         y + 46.0F,
         Draw.Font.BODY,
         Theme.muted(),
         0.5F
      );
      float ry = y + 62.0F;

      for (int i = 0; i < lines.size(); i++) {
         Scores.Line line = lines.get(i);
         float rx = x + 16.0F;
         float rw = w - 32.0F;
         boolean hov = this.hover(rx, ry, rw, 20.0F);
         this.d.round(rx, ry, rw, 20.0F, 5.0F, hov ? Draw.mix(Theme.field(), Theme.on(), 0.18F) : Theme.field());
         String text = line.text().isBlank() ? "(leer)" : line.text();
         this.d.text(text, rx + 8.0F, ry + 10.5F, Draw.Font.BODY, Theme.text(), 0.0F);
         this.d.text(num(line.value()), rx + rw - 8.0F, ry + 10.5F, Draw.Font.BOLD, Theme.on(), 1.0F);
         int idx = i;
         String key = line.key();
         this.click(rx, ry, rw, 20.0F, (b, p, q) -> {
            sound(1.0F);
            this.pick.accept(key, idx);
            mc.gui.setScreen(this.parent);
         });
         ry += 22.0F;
      }
   }

   public static String num(double v) {
      return v == Math.floor(v) && !Double.isInfinite(v) ? String.valueOf((long)v) : String.format(java.util.Locale.ROOT, "%.2f", v);
   }
}
