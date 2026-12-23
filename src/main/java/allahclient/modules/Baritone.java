package allahclient.modules;

import allahclient.core.Category;
import allahclient.core.Lang;
import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.Setting;
import allahclient.render.Draw;
import allahclient.util.Act;
import allahclient.util.Compat;
import allahclient.core.Notify;
import allahclient.util.Rot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Eigene, einfache Wegfindung (kein echtes Baritone): gehen, abbauen, suchen, folgen. */
public final class Baritone {
   static final Minecraft mc = Minecraft.getInstance();

   private Baritone() {
   }

   /** Steuert den Spieler Tick für Tick zu einem Ziel. Kommt über 1 Block hohe Stufen, nicht über große Lücken. */
   static final class Walker {
      private boolean walking;

      /** Einmal pro Tick: läuft Richtung Ziel. true, wenn angekommen (horizontal nah genug). */
      boolean step(Vec3 target, double arrive, boolean sprint, boolean edgeGuard) {
         double dx = target.x - mc.player.getX();
         double dz = target.z - mc.player.getZ();
         double flat = Math.sqrt(dx * dx + dz * dz);
         if (flat <= arrive) {
            this.stop();
            return true;
         }

         float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
         mc.player.setYRot(yaw);
         mc.options.keyUp.setDown(true);
         this.walking = true;
         if (sprint && flat > 2.0 && mc.player.getFoodData().getFoodLevel() > 6) {
            mc.options.keySprint.setDown(true);
            mc.player.setSprinting(true);
         }

         boolean needJump = mc.player.horizontalCollision && mc.player.onGround() || this.stepUp(yaw);
         if (needJump && mc.player.onGround() && !overVoid(yaw, edgeGuard)) {
            mc.options.keyJump.setDown(true);
         } else {
            mc.options.keyJump.setDown(false);
         }

         // Nicht in die Leere laufen, außer das Ziel liegt klar tiefer
         if (edgeGuard && overVoid(yaw, true) && target.y > mc.player.getY() - 2.0) {
            mc.options.keyUp.setDown(false);
         }

         return false;
      }

      /** Steht direkt vor mir eine 1-Block-Stufe mit Luft darüber? */
      private boolean stepUp(float yaw) {
         double rad = Math.toRadians(yaw);
         double fx = -Math.sin(rad);
         double fz = Math.cos(rad);
         BlockPos front = BlockPos.containing(mc.player.getX() + fx * 0.6, mc.player.getY(), mc.player.getZ() + fz * 0.6);
         return solid(front) && !solid(front.above()) && !solid(front.above(2));
      }

      void stop() {
         if (this.walking) {
            this.walking = false;
            mc.options.keyUp.setDown(false);
            mc.options.keyJump.setDown(false);
            mc.options.keySprint.setDown(false);
         }
      }
   }

   static boolean solid(BlockPos p) {
      BlockState s = Act.state(p);
      return !s.getCollisionShape(mc.level, p).isEmpty();
   }

   /** Ist direkt vor mir unten ein Loch (mind. 2 Blöcke tief)? */
   static boolean overVoid(float yaw, boolean on) {
      if (!on) {
         return false;
      }

      double rad = Math.toRadians(yaw);
      BlockPos front = BlockPos.containing(mc.player.getX() - Math.sin(rad), mc.player.getY() - 0.5, mc.player.getZ() + Math.cos(rad));
      return !solid(front) && !solid(front.below());
   }

   static int block(Setting.Listing list, BlockState s) {
      return list.ids.isEmpty() || s.getBlock().asItem() instanceof BlockItem bi && list.has(bi.getBlock()) ? 1 : 0;
   }

   // ---------------- Gehen zu ----------------
   public static class GoTo extends Module {
      private final Setting.Num x = this.num("X", 0.0, -30000000.0, 30000000.0, 1.0, "");
      private final Setting.Num y = this.num("Y", 0.0, -64.0, 320.0, 1.0, "");
      private final Setting.Num z = this.num("Z", 0.0, -30000000.0, 30000000.0, 1.0, "");
      private final Setting.Bool useY = this.bool("Auf Y achten", false).tip("Aus: nur zur X/Z-Stelle laufen");
      private final Setting.Bool crosshair = this.bool("Beim Einschalten das Fadenkreuz-Ziel nehmen", true);
      private final Setting.Bool sprint = this.bool("Sprinten", true);
      private final Setting.Bool off = this.bool("Am Ziel ausschalten", true);
      private final Baritone.Walker walker = new Baritone.Walker();

      public GoTo() {
         super("Gehen zu", Category.BARITONE, false, "Läuft zu den eingestellten Koordinaten. Kommt über Stufen, aber nicht über große Lücken.");
         this.words = "Goto Pathfind Weg Laufen zu";
      }

      @Override
      public void onEnable() {
         if (this.crosshair.value && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult h && h.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            BlockPos p = h.getBlockPos();
            this.x.value = p.getX() + 0.5;
            this.y.value = p.getY();
            this.z.value = p.getZ() + 0.5;
         }
      }

      @Override
      public void onDisable() {
         this.walker.stop();
      }

      @Override
      public String info() {
         return (int)this.x.get() + " " + (int)this.y.get() + " " + (int)this.z.get();
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() != null) {
            this.walker.stop();
            return;
         }

         Vec3 target = new Vec3(this.x.get(), this.useY.value ? this.y.get() : mc.player.getY(), this.z.get());
         if (this.walker.step(target, 1.0, this.sprint.value, true)) {
            Notify.good(this.name, Lang.t("Angekommen"));
            if (this.off.value) {
               this.set(false, true);
            }
         }
      }
   }

   // ---------------- Auto Mine ----------------
   public static class AutoMine extends Module {
      private final Setting.Listing blocks = this.list("Welche Blöcke abbauen", Setting.Kind.BLOCK, "minecraft:ancient_debris");
      private final Setting.Num range = this.num("Suchbereich", 24.0, 4.0, 64.0, 1.0, "Blöcke");
      private final Setting.Bool more = this.bool("Wenn mehr", true).tip("Baut immer weiter, solange es noch welche gibt. Aus: nur den nächsten");
      private final Setting.Bool walk = this.bool("Hinlaufen", true).tip("Läuft zum Block, wenn er außer Reichweite ist");
      private final Setting.Num speed = this.num("Dreh-Tempo", 500.0, 60.0, 1800.0, 10.0, "°/s");
      private final Setting.Bool off = this.bool("Ausschalten, wenn keiner mehr da ist", true);
      private final Baritone.Walker walker = new Baritone.Walker();
      private BlockPos target;
      private BlockPos breaking;
      private boolean aimed;
      private int idle;

      public AutoMine() {
         super("Auto Mine", Category.BARITONE, false, "Sucht die nächsten Blöcke der gewählten Art, läuft hin und baut sie ab.");
         this.words = "Mine Abbauen Graben Baritone";
      }

      @Override
      public void onDisable() {
         this.walker.stop();
         if (this.breaking != null) {
            mc.gameMode.stopDestroyBlock();
         }

         this.target = null;
         this.breaking = null;
      }

      private BlockPos nearest() {
         BlockPos me = mc.player.blockPosition();
         int r = (int)this.range.get();
         BlockPos best = null;
         double bd = Double.MAX_VALUE;

         for (BlockPos p : BlockPos.betweenClosed(me.offset(-r, -r, -r), me.offset(r, r, r))) {
            if (Baritone.block(this.blocks, Act.state(p)) == 1) {
               double d = p.distSqr(me);
               if (d < bd) {
                  bd = d;
                  best = p.immutable();
               }
            }
         }

         return best;
      }

      @Override
      public String info() {
         return this.target == null ? "" : this.target.toShortString();
      }

      public net.minecraft.core.BlockPos targetForTest() {
         return this.target;
      }

      public boolean aimedForTest() {
         return this.aimed;
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() != null || this.blocks.ids.isEmpty()) {
            this.walker.stop();
            return;
         }

         if (this.target == null || Baritone.block(this.blocks, Act.state(this.target)) == 0) {
            this.target = this.nearest();
         }

         if (this.target == null) {
            this.walker.stop();
            if (++this.idle > 10 && this.off.value) {
               Notify.good(this.name, Lang.t("Keine Blöcke mehr gefunden"));
               this.set(false, true);
            }

            return;
         }

         this.idle = 0;
         Vec3 c = Vec3.atCenterOf(this.target);
         double reach = mc.player.blockInteractionRange();
         boolean inReach = Act.top(this.target).getLocation().distanceTo(mc.player.getEyePosition()) <= reach;
         if (!inReach) {
            if (this.walk.value) {
               this.walker.step(c, Math.max(1.0, reach - 1.5), true, false);
            }

            return;
         }

         this.walker.stop();
         Rot.look(() -> c, this.speed.get(), 0.0, 5);
         if (Rot.angleTo(c) > 18.0) {
            return;
         }

         Direction side = Direction.getApproximateNearest(mc.player.getEyePosition().subtract(c));
         this.aimed = true;
         if (mc.player.isCreative()) {
            mc.gameMode.destroyBlock(this.target);
         } else if (!this.target.equals(this.breaking)) {
            // Survival: Abbau starten, dann Tick für Tick fortsetzen, bis er bricht
            mc.gameMode.startDestroyBlock(this.target, side);
            this.breaking = this.target;
         } else {
            mc.gameMode.continueDestroyBlock(this.target, side);
         }

         Compat.punch();
         if (Act.state(this.target).isAir()) {
            this.breaking = null;
            this.target = this.more.value ? this.nearest() : null;
            if (this.target == null && !this.more.value) {
               this.set(false, true);
            }
         }
      }
   }

   // ---------------- Suchen ----------------
   public static class Find extends Module {
      private final Setting.Listing blocks = this.list("Welche Blöcke suchen", Setting.Kind.BLOCK, "minecraft:diamond_ore");
      private final Setting.Num range = this.num("Umkreis", 32.0, 4.0, 128.0, 1.0, "Blöcke");
      private final Setting.Num want = this.num("Gesuchte Anzahl", 1.0, 1.0, 999.0, 1.0, "").tip("Meldet, sobald so viele gefunden sind");
      private final Setting.Bool more = this.bool("Wenn mehr", true).tip("Zählt laufend weiter. Aus: nur einmal suchen und melden");
      private final Setting.Bool esp = this.bool("Zeigen (Kästen)", true);
      private final Setting.Bool tracer = this.bool("Linie zum nächsten", true);
      private final Setting.Color color = this.color("Farbe", -8336377);
      private final Setting.Num limit = this.num("Höchstens zeigen", 200.0, 10.0, 2000.0, 10.0, "");
      private final List<BlockPos> found = new ArrayList<>();
      private int timer;
      private boolean told;

      public Find() {
         super("Suchen", Category.BARITONE, false, "Sucht Blöcke der gewählten Art im Umkreis, zählt sie und zeigt sie an.");
         this.words = "Find Search Suche Ore Erz Baritone";
      }

      @Override
      public void onEnable() {
         this.told = false;
         this.timer = 0;
         this.scan();
      }

      @Override
      public String info() {
         return String.valueOf(this.found.size());
      }

      public int count() {
         return this.found.size();
      }

      private void scan() {
         this.found.clear();
         if (mc.level == null || this.blocks.ids.isEmpty()) {
            return;
         }

         BlockPos me = mc.player.blockPosition();
         int r = (int)this.range.get();

         for (BlockPos p : BlockPos.betweenClosed(me.offset(-r, -r, -r), me.offset(r, r, r))) {
            if (Baritone.block(this.blocks, Act.state(p)) == 1) {
               this.found.add(p.immutable());
               if (this.found.size() >= this.limit.i()) {
                  break;
               }
            }
         }

         this.found.sort((a, b) -> Double.compare(a.distSqr(me), b.distSqr(me)));
      }

      @Override
      public void onTick() {
         if (--this.timer <= 0) {
            this.timer = 20;
            this.scan();
            if (!this.told && this.found.size() >= this.want.i()) {
               Notify.good(this.name, Lang.f("%s gefunden", this.found.size()));
               this.told = true;
               if (!this.more.value) {
                  return;
               }
            }

            if (this.found.size() < this.want.i()) {
               this.told = false;
            }
         }
      }

      @Override
      public void onWorldDraw(Draw var1) {
         if (!this.esp.value && !this.tracer.value) {
            return;
         }

         int line = this.color.get();
         int fill = Draw.fade(line, 0.18F);

         for (int i = 0; i < this.found.size(); i++) {
            BlockPos p = this.found.get(i);
            if (this.esp.value) {
               var1.box3d(new AABB(p), 1.2F, line, fill);
            }

            if (this.tracer.value && i == 0) {
               var1.line3d(mc.player.getEyePosition(), Vec3.atCenterOf(p), 1.4F, line);
            }
         }
      }
   }

   // ---------------- Folgen ----------------
   public static class Follow extends Module {
      private final Setting.Str who = this.str("Name (leer = nächster Spieler)", "", 32);
      private final Setting.Num dist = this.num("Abstand halten", 2.5, 1.0, 8.0, 0.5, "Blöcke");
      private final Setting.Num range = this.num("Nur bis", 40.0, 4.0, 120.0, 1.0, "Blöcke");
      private final Setting.Bool sprint = this.bool("Sprinten", true);
      private final Baritone.Walker walker = new Baritone.Walker();

      public Follow() {
         super("Folgen", Category.BARITONE, false, "Läuft hinter einem Spieler her und hält Abstand.");
         this.words = "Follow Folgen Baritone";
      }

      @Override
      public void onDisable() {
         this.walker.stop();
      }

      private net.minecraft.world.entity.player.Player target() {
         net.minecraft.world.entity.player.Player best = null;
         double bd = this.range.get() * this.range.get();

         for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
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
         if (mc.gui.screen() != null) {
            this.walker.stop();
            return;
         }

         net.minecraft.world.entity.player.Player t = this.target();
         if (t == null) {
            this.walker.stop();
            return;
         }

         if (mc.player.distanceTo(t) <= this.dist.get() + 0.3) {
            this.walker.stop();
         } else {
            this.walker.step(t.position(), this.dist.get(), this.sprint.value, true);
         }
      }
   }
}
