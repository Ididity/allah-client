package methodclient.modules;

import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Notify;
import methodclient.core.Setting;
import methodclient.render.Draw;
import methodclient.util.Act;
import methodclient.util.Inv;
import methodclient.util.Path;
import methodclient.util.Rot;
import methodclient.util.Scan;
import methodclient.util.Walker;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Eigene Wegfindung (kein echtes Baritone): gehen, abbauen, suchen, folgen. */
public final class Baritone {
   static final Minecraft mc = Minecraft.getInstance();

   private Baritone() {
   }

   /** Was alle Module hier gemeinsam haben: den Weg, wie er gelaufen wird und wie er aussieht. */
   public abstract static class Route extends Module {
      final Walker walker = new Walker();
      Setting.Bool dig;
      Setting.Bool leaps;
      Setting.Bool sprint;
      Setting.Num fall;
      Setting.Num turn;
      Setting.Bool show;
      Setting.Color color;

      Route(String name, String desc) {
         super(name, Category.BARITONE, false, desc);
      }

      /** Diese Einstellungen kommen bei jedem Modul ans Ende. */
      void route(boolean digs) {
         this.header("Weg");
         this.dig = this.bool("Blöcke im Weg abbauen", digs).tip("Geht mitten durch Stein, wenn das schneller ist als außen herum. Neben Lava und Wasser wird nichts aufgemacht");
         this.leaps = this.bool("Über Lücken springen", true);
         this.sprint = this.bool("Sprinten", true);
         this.fall = this.num("Höchstens so tief fallen", 3.0, 1.0, 20.0, 1.0, "Blöcke").<Setting.Num>more().tip("Ab 4 Blöcken tut es weh");
         this.turn = this.num("Dreh-Tempo", 320.0, 60.0, 1800.0, 10.0, "°/s").<Setting>more().lv(500.0, 900.0);
         this.show = this.bool("Weg anzeigen", true);
         this.color = this.color("Farbe vom Weg", -8336377).when(() -> this.show.value);
      }

      public String wayForTest() {
         return this.walker.text();
      }

      /** Einen Tick weiter zum Ziel. */
      Walker.State go(Object key, Path.Goal goal) {
         this.walker.dig = this.dig.value;
         this.walker.leaps = this.leaps.value;
         this.walker.sprint = this.sprint.value;
         this.walker.fall = this.fall.i();
         this.walker.turn = this.turn.get();
         return this.walker.flee() ? Walker.State.WALKS : this.walker.go(key, goal);
      }

      @Override
      public void onDisable() {
         this.walker.stop();
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (this.show.value) {
            Vec3 a = mc.player.position().add(0.0, 0.1, 0.0);

            for (Path.Step s : this.walker.ahead()) {
               Vec3 b = s.mid().add(0.0, 0.1, 0.0);
               d.line3d(a, b, 1.6F, this.color.get());
               a = b;

               for (BlockPos p : s.dig) {
                  if (!Act.state(p).isAir()) {
                     d.box3d(new AABB(p), 1.0F, Draw.fade(this.color.get(), 0.6F), Draw.fade(this.color.get(), 0.08F));
                  }
               }
            }
         }
      }
   }

   // ---------------- Gehen zu ----------------
   public static class GoTo extends Route {
      private final Setting.Num x = this.num("X", 0.0, -30000000.0, 30000000.0, 1.0, "");
      private final Setting.Num y = this.num("Y", 0.0, -64.0, 320.0, 1.0, "");
      private final Setting.Num z = this.num("Z", 0.0, -30000000.0, 30000000.0, 1.0, "");
      private final Setting.Bool useY = this.bool("Auf Y achten", false).tip("Aus: nur zur X/Z-Stelle laufen");
      private final Setting.Bool crosshair = this.bool("Beim Einschalten das Fadenkreuz-Ziel nehmen", true);
      private final Setting.Bool off = this.bool("Am Ziel ausschalten", true);

      public GoTo() {
         super("Gehen zu", "Sucht einen Weg zu den eingestellten Koordinaten und läuft hin: über Stufen und Lücken, um Hindernisse herum, durch Türen und Wasser.");
         this.words = "Goto Pathfind Weg Laufen zu";
         this.action("Hier bin ich gerade", "Eintragen", () -> {
            if (mc.player != null) {
               this.set(mc.player.position());
            }
         });
         this.route(false);
      }

      private void set(Vec3 p) {
         this.x.value = Math.floor(p.x);
         this.y.value = Math.floor(p.y);
         this.z.value = Math.floor(p.z);
      }

      @Override
      public void onEnable() {
         if (this.crosshair.value && mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK) {
            BlockPos p = h.getBlockPos();
            this.set(Vec3.atLowerCornerOf(Act.state(p).getCollisionShape(mc.level, p).isEmpty() ? p : p.above()));
         }
      }

      @Override
      public String info() {
         return (int)this.x.get() + " " + (int)this.y.get() + " " + (int)this.z.get();
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() != null) {
            this.walker.release();
            return;
         }

         Vec3 to = new Vec3(this.x.get() + 0.5, this.y.get(), this.z.get() + 0.5);
         switch (this.go(to + " " + this.useY.value, Path.near(to.x, to.y, to.z, 0.8, this.useY.value))) {
            case THERE -> {
               Notify.good(this.name, Lang.t("Angekommen"));
               if (this.off.value) {
                  this.set(false, true);
               }
            }
            case STUCK -> {
               Notify.warn(this.name, "Da komme ich nicht hin");
               this.set(false, true);
            }
            default -> {
            }
         }
      }
   }

   // ---------------- Auto Mine ----------------
   public static class AutoMine extends Route {
      private final Setting.Listing blocks = this.list("Welche Blöcke abbauen", Setting.Kind.BLOCK, "minecraft:ancient_debris");
      private final Setting.Num range = this.num("Suchbereich", 32.0, 4.0, 128.0, 1.0, "Blöcke");
      private final Setting.Bool more = this.bool("Wenn mehr", true).tip("Baut immer weiter, solange es noch welche gibt. Aus: nur den nächsten");
      private final Setting.Bool walk = this.bool("Hinlaufen", true).tip("Läuft zum Block, wenn er außer Reichweite ist");
      private final Setting.Bool pick = this.bool("Drops einsammeln", true);
      private final Setting.Bool full = this.bool("Aufhören, wenn das Inventar voll ist", true);
      private final Setting.Num life = this.num("Aufhören unter", 8.0, 0.0, 20.0, 1.0, "Leben");
      private final Setting.Bool off = this.bool("Ausschalten, wenn keiner mehr da ist", true);
      private final Scan scan = new Scan();
      private final Map<BlockPos, Long> skip = new HashMap<>();
      private BlockPos target;
      private boolean aimed;
      private boolean mined;
      private int idle;
      private int tries;
      private int wait;
      private int fetch;

      public AutoMine() {
         super("Auto Mine", "Sucht die gewählten Blöcke, gräbt sich auf dem schnellsten Weg hin, baut sie ab und sammelt die Drops ein.");
         this.words = "Mine Abbauen Graben Baritone";
         this.route(true);
      }

      @Override
      public void onEnable() {
         this.scan.clear();
         this.skip.clear();
         this.mined = false;
         this.idle = 0;
         this.fetch = 0;
      }

      @Override
      public void onDisable() {
         super.onDisable();
         mc.gameMode.stopDestroyBlock();
         this.target = null;
         this.aimed = false;
      }

      @Override
      public String info() {
         return this.target == null ? "" : this.target.toShortString();
      }

      public BlockPos targetForTest() {
         return this.target;
      }

      public boolean aimedForTest() {
         return this.aimed;
      }

      private boolean wanted(BlockState s) {
         return this.blocks.has(s.getBlock());
      }

      private void end(String why, boolean good) {
         if (good) {
            Notify.good(this.name, Lang.t(why));
         } else {
            Notify.warn(this.name, why);
         }

         this.set(false, true);
      }

      /** Alles, was gerade in Frage kommt, das Nächste zuerst. */
      private List<BlockPos> open() {
         return this.scan.found().stream().filter(p -> !this.skip.containsKey(p) && this.wanted(Act.state(p))).limit(48L).toList();
      }

      private static Path.Goal any(List<BlockPos> l) {
         return new Path.Goal() {
            @Override
            public boolean done(int x, int y, int z) {
               for (BlockPos p : l) {
                  double dx = x - p.getX(), dy = y + 1.12 - p.getY(), dz = z - p.getZ();
                  if (dx * dx + dy * dy + dz * dz <= 7.0) {
                     return true;
                  }
               }

               return false;
            }

            @Override
            public double left(int x, int y, int z) {
               double best = Double.MAX_VALUE;

               for (BlockPos p : l) {
                  double dx = Math.abs(x - p.getX()), dz = Math.abs(z - p.getZ()), dy = y + 1.12 - p.getY();
                  double d = Math.max(0.0, Math.max(dx, dz) + 0.414 * Math.min(dx, dz) - 2.6) * 3.56 + Math.max(0.0, Math.abs(dy) - 2.6) * (dy > 0.0 ? 1.2 : 4.0);
                  best = Math.min(best, d);
               }

               return best;
            }
         };
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() != null || this.blocks.ids.isEmpty()) {
            this.walker.release();
            return;
         }

         this.walker.keep = s -> false;
         long now = Inv.now();
         this.skip.values().removeIf(t -> t < now);
         if (this.walker.flee()) {
            // Hier fließt Lava: weg, und was hier noch liegt, eine Weile liegen lassen
            if (this.target != null) {
               mc.gameMode.stopDestroyBlock();
               this.target = null;
            }

            this.fetch = 0;
            for (BlockPos p : this.open()) {
               if (Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition()) < 6.0) {
                  this.skip.put(p, now + 600L);
               }
            }

            return;
         }

         if (mc.player.getHealth() < this.life.get()) {
            this.end("Zu wenig Leben, ich höre auf", false);
            return;
         }

         if (this.full.value && mc.player.getInventory().getFreeSlot() < 0) {
            this.end("Dein Inventar ist voll", false);
            return;
         }

         boolean done = this.scan.run(this::wanted, this.range.i(), 256, 700000L);
         if (this.wait > 0) {
            this.wait--;
         }

         if (this.target != null && !this.wanted(Act.state(this.target))) {
            // Geschafft
            this.target = null;
            this.mined = true;
            this.tries = 0;
            this.wait = 3;
            this.fetch = 60;
            if (!this.more.value && !this.pick.value) {
               this.set(false, true);
               return;
            }
         }

         if (this.target != null && this.mine()) {
            return;
         }

         List<BlockPos> l = this.open();
         // Steht einer in Reichweite, dann gleich den
         BlockPos near = null;
         double best = 1.0E9;

         for (BlockPos p : l) {
            double d = Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition());
            if (d < Math.min(best, mc.player.blockInteractionRange() - 0.2) && Act.face(p) != null) {
               best = d;
               near = p;
            }
         }

         if (near != null && (this.more.value || !this.mined)) {
            this.target = near;
            this.tries = 0;
            this.mine();
            return;
         }

         if (this.pick.value && this.fetch > 0 && this.fetches()) {
            return;
         }

         if (this.mined && !this.more.value) {
            this.set(false, true);
            return;
         }

         if (l.isEmpty()) {
            this.walker.release();
            if (done && ++this.idle > 1 && this.off.value) {
               this.end("Keine Blöcke mehr gefunden", true);
            }

            return;
         }

         this.idle = 0;
         if (!this.walk.value) {
            this.walker.release();
            return;
         }

         Walker.State s = this.go(l.get(0).asLong() + l.size() * 31L, any(l));
         if (s == Walker.State.STUCK) {
            // Dorthin geht es nicht: die nächsten Stellen eine Weile auslassen
            for (int i = 0; i < Math.min(4, l.size()); i++) {
               this.skip.put(l.get(i), now + 1200L);
            }
         } else if (s == Walker.State.THERE) {
            // Nah genug, aber etwas ist davor: wegmachen
            double d = 1.0E9;

            for (BlockPos p : l) {
               double q = Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition());
               if (q < d) {
                  d = q;
                  this.target = p;
               }
            }

            this.tries = 0;
         }
      }

      /** Baut das Ziel ab. Falsch: Ich komme von hier nicht dran. */
      private boolean mine() {
         Vec3 c = Vec3.atCenterOf(this.target);
         if (c.distanceTo(mc.player.getEyePosition()) > mc.player.blockInteractionRange() + 0.3) {
            this.target = null;
            return false;
         }

         this.walker.release();
         if (Walker.mine(this.target, this.turn.get(), 5)) {
            this.aimed = true;
            this.tries = 0;
         } else if (++this.tries > 50) {
            this.skip.put(this.target, Inv.now() + 600L);
            this.target = null;
            this.tries = 0;
         }

         return true;
      }

      /** Holt, was herumliegt. */
      private boolean fetches() {
         if (this.wait > 0) {
            return true;
         }

         this.fetch--;
         ItemEntity best = null;
         double near = 7.0;

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ItemEntity i && i.isAlive()) {
               double d = i.distanceTo(mc.player);
               if (d < near) {
                  near = d;
                  best = i;
               }
            }
         }

         if (best == null) {
            this.fetch = 0;
            return false;
         }

         BlockPos p = best.blockPosition();
         Walker.State s = this.go("Drop " + p.asLong(), Path.near(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.9, true));
         if (s == Walker.State.STUCK) {
            this.fetch = 0;
         }

         return s != Walker.State.STUCK;
      }

      @Override
      public void onWorldDraw(Draw d) {
         super.onWorldDraw(d);
         if (this.show.value && this.target != null) {
            d.box3d(new AABB(this.target), 1.6F, this.color.get(), Draw.fade(this.color.get(), 0.2F));
         }
      }
   }

   // ---------------- Suchen ----------------
   public static class Find extends Route {
      private final Setting.Listing blocks = this.list("Welche Blöcke suchen", Setting.Kind.BLOCK, "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore");
      private final Setting.Num range = this.num("Umkreis", 48.0, 4.0, 160.0, 1.0, "Blöcke");
      private final Setting.Num want = this.num("Gesuchte Anzahl", 1.0, 1.0, 999.0, 1.0, "").tip("Meldet, sobald so viele gefunden sind");
      private final Setting.Bool more = this.bool("Wenn mehr", true).tip("Zählt laufend weiter. Aus: nur einmal suchen und melden");
      private final Setting.Bool walk = this.bool("Zum nächsten hinlaufen", false);
      private final Setting.Bool esp = this.bool("Zeigen (Kästen)", true);
      private final Setting.Bool tracer = this.bool("Linie zum nächsten", true);
      private final Setting.Num limit = this.num("Höchstens zeigen", 200.0, 10.0, 2000.0, 10.0, "");
      private final Scan scan = new Scan();
      private boolean told;
      private boolean once;

      public Find() {
         super("Suchen", "Sucht Blöcke der gewählten Art im Umkreis, zählt sie, zeigt sie an und läuft auf Wunsch zum nächsten.");
         this.words = "Find Search Suche Ore Erz Baritone";
         this.route(false);
      }

      @Override
      public void onEnable() {
         this.told = false;
         this.once = false;
         this.scan.clear();
      }

      @Override
      public String info() {
         return String.valueOf(this.scan.found().size());
      }

      public int count() {
         return this.scan.found().size();
      }

      @Override
      public void onTick() {
         if (this.blocks.ids.isEmpty()) {
            this.scan.clear();
            this.walker.release();
            return;
         }

         if ((!this.once || this.more.value) && this.scan.run(s -> this.blocks.has(s.getBlock()), this.range.i(), this.limit.i(), 700000L)) {
            this.once = true;
            int n = this.count();
            if (n < this.want.i()) {
               this.told = false;
            } else if (!this.told) {
               Notify.good(this.name, Lang.f("%s gefunden", n));
               this.told = true;
            }
         }

         if (this.walk.value && mc.gui.screen() == null && this.count() > 0) {
            BlockPos p = this.scan.found().get(0);
            Walker.State s = this.go(p, Path.reach(p, 2.8));
            if (s != Walker.State.WALKS) {
               if (s == Walker.State.THERE) {
                  Notify.good(this.name, Lang.t("Angekommen"));
               } else {
                  Notify.warn(this.name, "Da komme ich nicht hin");
               }

               this.walk.value = false;
            }
         } else {
            this.walker.release();
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         super.onWorldDraw(d);
         int line = this.color.get(), fill = Draw.fade(line, 0.18F);
         List<BlockPos> l = this.scan.found();

         for (int i = 0; i < l.size(); i++) {
            if (this.esp.value) {
               d.box3d(new AABB(l.get(i)), 1.2F, line, fill);
            }

            if (this.tracer.value && i == 0) {
               d.line3d(mc.player.getEyePosition().add(Rot.look()), Vec3.atCenterOf(l.get(i)), 1.4F, line);
            }
         }
      }
   }

   // ---------------- Folgen ----------------
   public static class Follow extends Route {
      private final Setting.Str who = this.str("Name (leer = nächster Spieler)", "", 32);
      private final Setting.Num dist = this.num("Abstand halten", 2.5, 1.0, 8.0, 0.5, "Blöcke");
      private final Setting.Num range = this.num("Nur bis", 40.0, 4.0, 120.0, 1.0, "Blöcke");
      private Vec3 goal = Vec3.ZERO;
      private int count;

      public Follow() {
         super("Folgen", "Läuft einem Spieler hinterher, auch um Hindernisse herum, und hält Abstand.");
         this.words = "Follow Folgen Baritone";
         this.route(false);
      }

      private Player target() {
         Player best = null;
         double bd = this.range.get() * this.range.get();

         for (Player p : mc.level.players()) {
            if (p != mc.player && p.isAlive()) {
               if (!this.who.value.isBlank()) {
                  if (p.getName().getString().equalsIgnoreCase(this.who.value.trim())) {
                     return p;
                  }
               } else {
                  double d = p.distanceToSqr(mc.player);
                  if (d < bd) {
                     bd = d;
                     best = p;
                  }
               }
            }
         }

         return best;
      }

      @Override
      public void onTick() {
         Player t = mc.gui.screen() != null ? null : this.target();
         if (t == null) {
            this.walker.release();
            return;
         }

         double keep = this.dist.get(), far = t.position().distanceTo(this.goal);
         // Den Weg nur neu suchen, wenn er sich deutlich bewegt hat
         if (far > Math.max(1.0, mc.player.distanceTo(t) * 0.18)) {
            this.goal = t.position();
            this.count++;
         }

         if (mc.player.distanceTo(t) <= keep + 0.2) {
            this.walker.release();
         } else {
            this.go(this.count, Path.near(this.goal.x, this.goal.y, this.goal.z, keep, true));
         }
      }
   }
}
