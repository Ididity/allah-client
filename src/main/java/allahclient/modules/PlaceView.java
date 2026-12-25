package allahclient.modules;

import allahclient.core.Category;
import allahclient.core.Module;
import allahclient.core.Setting;
import allahclient.render.Draw;
import allahclient.render.Projector;
import allahclient.util.Compat;
import allahclient.util.Marks;
import java.util.Iterator;
import net.minecraft.world.phys.Vec3;

/** Weich leuchtende Kästen dort, wo gleich Obsidian, Crystals oder andere Blöcke hinkommen. */
public class PlaceView extends Module {
   private final Setting.Color obsidian = this.color("Farbe für Obsidian", 0xFF2FE6A7);
   private final Setting.Color crystal = this.color("Farbe für Crystals", 0xFFC77DFF);
   private final Setting.Color block = this.color("Farbe für andere Blöcke", 0xFF7FB8FF);
   private final Setting.Mode style = this.mode("Stil", 0, "Leuchtend", "Nur Linien", "Nur Flächen");
   private final Setting.Num width = this.num("Linienbreite", 100.0, 30.0, 300.0, 10.0, "%").when(() -> !this.style.is(2));
   private final Setting.Num glow = this.num("Leuchten", 100.0, 0.0, 200.0, 10.0, "%").when(() -> this.style.is(0));
   private final Setting.Num fill = this.num("Füllung", 12.0, 0.0, 60.0, 1.0, "%").when(() -> !this.style.is(1));
   private final Setting.Bool planned = this.bool("Geplante Stellen zeigen", true);
   private final Setting.Bool numbers = this.bool("Reihenfolge als Zahl", true).when(() -> this.planned.value);
   private final Setting.Num after = this.num("Gesetztes leuchtet nach", 0.6, 0.0, 5.0, 0.1, "Sekunden").zero("Aus");
   private final Setting.Mode hand = this.mode("Von Hand gesetzt", 0, "Obsidian und Crystals", "Alles", "Nichts").when(() -> this.after.value > 0.0);
   private final Setting.Str text = this.str("Text, wenn die Fullbox zu ist", "FULL BOXED", 32);
   private final Setting.Color red = this.color("Farbe vom Text", 0xFFFF3D4F).when(() -> !this.text.value.isBlank());
   private long last;

   public PlaceView() {
      super("Platzier-Anzeige", Category.RENDER, true, "Zeigt mit leuchtenden Kästen, wo Obsidian, Crystals und andere Blöcke hinkommen, zum Beispiel bei Auto Fullbox, T-Tap und Dtap.");
      this.words = "Obsidian Crystal Fullbox Visuals Box Glow Leuchten Place ESP Kasten";
      this.defaultOn();
   }

   @Override
   public void onTick() {
      Marks.on = true;
   }

   @Override
   public void onDisable() {
      Marks.on = false;
      Marks.ALL.clear();
   }

   private int tint(int kind) {
      return (kind == Marks.OBSIDIAN ? this.obsidian : kind == Marks.CRYSTAL ? this.crystal : this.block).get();
   }

   private boolean shows(Marks.Mark m) {
      if (m.by != null) {
         return this.planned.value;
      }

      return this.after.value > 0.0 && (!m.own || this.hand.is(1) || this.hand.is(0) && m.kind != Marks.BLOCK);
   }

   @Override
   public void onWorldDraw(Draw d) {
      long now = System.nanoTime();
      float dt = Math.min(0.1F, (now - this.last) / 1.0E9F);
      this.last = now;

      for (Iterator<Marks.Mark> it = Marks.ALL.iterator(); it.hasNext();) {
         Marks.Mark m = it.next();
         // Geplantes blendet weich ein und aus, Gesetztes leuchtet kurz nach
         m.shown = m.by == null ? m.shown - dt / Math.max(0.05F, this.after.f()) : m.done ? m.shown - dt * 5.0F : Math.min(1.0F, m.shown + dt * 8.0F);
         if (m.shown <= 0.0F) {
            if (m.done) {
               it.remove();
            }

            m.shown = 0.0F;
            continue;
         }

         if (!this.shows(m)) {
            continue;
         }

         int c = this.tint(m.kind);
         float k = m.shown * m.shown * (3.0F - 2.0F * m.shown);
         float part = this.fill.f() / 100.0F * (m.by == null ? 2.0F : 1.0F);
         m.hull().draw(d, this.style.is(2) ? 0 : Draw.fade(c, k * 0.85F), this.style.is(1) ? 0 : Draw.fade(c, k * Math.min(0.8F, part)), 0.075F * this.width.f() / 100.0F, this.style.is(0) ? this.glow.f() / 100.0F : 0.0F);
         if (this.numbers.value && m.kind == Marks.CRYSTAL && m.number > 0) {
            float[] at = d.project(m.hull().middle);
            if (at != null) {
               float s = Compat.clamp(5.0F / (float)Math.max(1.0, m.hull().middle.distanceTo(Projector.cam)), 0.5F, 1.4F);
               d.zoom(at[0], at[1], s);
               d.shadow(String.valueOf(m.number), at[0], at[1], Draw.Font.TITLE, Draw.fade(-1, k), 0.5F);
               d.unzoom(s);
            }
         }

         if (m.closed != 0L && !this.text.value.isBlank()) {
            this.shout(d, m, k, (now - m.closed) / 1.0E9F);
         }
      }
   }

   /** Der Schriftzug springt kurz auf und bleibt dann stehen, bis die Box ausblendet. */
   private void shout(Draw d, Marks.Mark m, float k, float age) {
      Vec3 mid = m.hull().middle;
      float[] at = d.project(mid);
      if (at == null) {
         return;
      }

      float in = Math.min(1.0F, age * 5.0F), jump = 1.0F + 0.5F * (1.0F - in) * (1.0F - in);
      float s = Compat.clamp(5.0F / (float)Math.max(1.0, mid.distanceTo(Projector.cam)), 0.45F, 1.3F) * jump;
      int c = Draw.fade(this.red.get(), k * in);
      float half = d.width(this.text.value, Draw.Font.TITLE) / 2.0F;
      d.zoom(at[0], at[1], s);
      d.glow(at[0] - half, at[1] - 7.0F, half * 2.0F, 14.0F, 7.0F, 14.0F, Draw.fade(c, 0.3F));
      d.text(this.text.value, at[0] + 0.9F, at[1] + 1.0F, Draw.Font.TITLE, Draw.fade(-16777216, 0.8F * k * in), 0.5F);
      d.text(this.text.value, at[0], at[1], Draw.Font.TITLE, c, 0.5F);
      d.unzoom(s);
   }
}
