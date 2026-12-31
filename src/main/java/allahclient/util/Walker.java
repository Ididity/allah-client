package allahclient.util;

import allahclient.modules.World;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Läuft einen Weg ab wie ein Mensch: lenkt mit der Maus, schneidet Kurven, rennt nur wenn es sich lohnt, springt mal mit,
 * und haut im Weg weg, was der Weg erlaubt. Einmal pro Tick go aufrufen, und stop wenn es vorbei ist.
 */
public final class Walker {
   private static final Minecraft mc = Minecraft.getInstance();

   public enum State {
      WALKS, THERE, STUCK
   }

   public boolean dig;
   public boolean leaps = true;
   public boolean sprint = true;
   public double turn = 320.0;
   public int prio = 5;
   public int fall = 3;
   /** So viel Rechenzeit pro Tick. */
   public long budget = 2000000L;
   public Predicate<BlockState> keep = s -> false;
   /** Nur hier darf er graben. */
   public Predicate<BlockPos> only = p -> true;

   private Object key;
   private Path search;
   private Path.Goal goal;
   private List<Path.Step> way = List.of();
   private boolean whole;
   private int i;
   private int cut;
   private boolean walking;
   private boolean mining;
   private int still;
   /** So lange geht es schon nicht weiter. */
   private int slow;
   private int poise;
   private int fails;
   private int lost;
   private Vec3 last = Vec3.ZERO;
   private final java.util.Map<Long, Long> avoid = new java.util.HashMap<>();
   private float drift;
   private int hop;
   private int calm;
   private double sway, swayTo, nod, nodTo;
   private int swayLeft;
   private long opened = -100L;

   private boolean fleeing, hard;
   private int fled;
   private long calmed;

   /** Fließt Lava auf mich zu, oder stehe ich schon drin? */
   private static boolean burns() {
      if (mc.player == null || mc.level == null || mc.player.getAbilities().invulnerable || mc.player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) {
         return false;
      }

      if (mc.player.isInLava()) {
         return true;
      }

      BlockPos p = feet();
      // So dünn fließt sie nicht mehr weiter
      int last = mc.level.dimension() == net.minecraft.world.level.Level.NETHER ? 1 : 2;
      for (int y = 0; y <= 2; y++) {
         for (int k = 0; k < (y == 2 ? 1 : 5); k++) {
            net.minecraft.world.level.material.FluidState f = mc.level.getFluidState(p.offset(k == 1 ? 1 : k == 2 ? -1 : 0, y, k == 3 ? 1 : k == 4 ? -1 : 0));
            if (f.is(net.minecraft.tags.FluidTags.LAVA) && (k == 0 || y == 1 || f.getAmount() > last)) {
               return true;
            }
         }
      }

      return false;
   }

   /** Vor Lava weglaufen geht vor allem anderen. Wahr: Ich bin gerade dabei. */
   public boolean flee() {
      if (!this.fleeing) {
         if (Inv.now() < this.calmed || !burns()) {
            return false;
         }

         this.fleeing = true;
         this.hard = false;
         this.fled = 0;
         this.stop();
      }

      boolean d = this.dig;
      double t = this.turn;
      // Graben dauert zu lange, das nur, wenn es sonst nirgends hinausgeht
      this.dig = this.hard;
      this.turn = Math.max(t, 900.0);
      State s = this.go("Lava", Path.dry());
      this.dig = d;
      this.turn = t;
      if (s == State.WALKS && ++this.fled < 120 && (this.hard || this.fled < 12 || !this.way.isEmpty())) {
         return true;
      }

      this.stop();
      if (s != State.THERE && !this.hard) {
         this.hard = true;
         this.fled = 0;
         return true;
      }

      this.fleeing = false;
      this.calmed = s == State.THERE ? 0L : Inv.now() + 40L;
      return false;
   }

   /** Einen Tick weiter. key: solange es gleich bleibt, geht es um dasselbe Ziel. */
   public State go(Object key, Path.Goal goal) {
      if (mc.player == null || mc.level == null) {
         return State.STUCK;
      }

      Grid.MAIN.next();
      BlockPos feet = feet();
      if (!key.equals(this.key)) {
         this.key = key;
         this.search = null;
         this.way = this.way.isEmpty() ? this.way : this.way.subList(0, Math.min(this.way.size(), this.i + 4));
         this.whole = false;
         this.fails = 0;
         this.start(feet, goal);
      }

      this.goal = goal;
      if (goal.done(feet.getX(), feet.getY(), feet.getZ()) && mc.player.onGround()) {
         this.stop();
         return State.THERE;
      }

      if (this.search != null) {
         if (this.search.run(this.i >= this.way.size() ? this.budget * 2L : this.budget)) {
            this.take();
         } else if (this.way.isEmpty()) {
            this.release();
            return State.WALKS;
         }
      }

      if (this.fails > 4) {
         this.stop();
         return State.STUCK;
      }

      this.advance();
      if (this.i >= this.way.size()) {
         this.release();
         if (this.search == null) {
            this.start(feet, goal);
         }

         return State.WALKS;
      }

      // Das Ende ist nur vorläufig: weitersuchen, bevor ich dort bin
      if (!this.whole && this.search == null && this.way.size() - this.i < 8) {
         this.start(feet, goal);
      }

      this.follow();
      return State.WALKS;
   }

   /** Der Weg, der noch vor mir liegt, zum Zeichnen. */
   public List<Path.Step> ahead() {
      return this.i >= this.way.size() ? List.of() : this.way.subList(this.i, this.way.size());
   }

   public boolean busy() {
      return this.search != null;
   }

   /** Kurz, wo ich auf dem Weg gerade bin (für Tests). */
   public String text() {
      if (this.i >= this.way.size()) {
         return "kein Weg, " + this.fails + " Fehlversuche" + (this.search != null ? ", sucht " + this.search.seen() : "");
      }

      Path.Step s = this.way.get(this.i);
      return this.i + "/" + this.way.size() + (this.whole ? "" : "?") + " " + s.how + " " + s.x + " " + s.y + " " + s.z + (s.dig.isEmpty() ? "" : " gräbt " + s.dig.size())
         + " still " + this.still + " fehl " + this.fails + (this.search != null ? " sucht " + this.search.seen() : "") + (mc.player.horizontalCollision ? " stößt an" : "");
   }

   public void stop() {
      this.release();
      this.key = null;
      this.search = null;
      this.way = List.of();
      this.i = 0;
      this.still = 0;
      this.fails = 0;
   }

   /** Nur stehen bleiben, der Weg bleibt. */
   public void release() {
      if (this.walking) {
         this.walking = false;
         press(mc.options.keyUp, false);
         press(mc.options.keyDown, false);
         press(mc.options.keyLeft, false);
         press(mc.options.keyRight, false);
         press(mc.options.keyJump, false);
         press(mc.options.keySprint, false);
         press(mc.options.keyShift, false);
      }

      if (this.mining) {
         this.mining = false;
         mc.gameMode.stopDestroyBlock();
      }
   }

   public static void press(KeyMapping k, boolean on) {
      Press.set(k, on);
   }

   /** Das Feld, in dem ich stehe. An einer Kante das, das mich trägt. */
   public static BlockPos feet() {
      double x = mc.player.getX(), y = mc.player.getY() + 0.49, z = mc.player.getZ();
      BlockPos p = BlockPos.containing(x, y, z);
      if (!mc.player.onGround() || carries(p)) {
         return p;
      }

      BlockPos best = p;
      double near = 9.0;

      for (int a = -1; a <= 1; a++) {
         for (int b = -1; b <= 1; b++) {
            BlockPos q = p.offset(a, 0, b);
            double dx = Math.abs(q.getX() + 0.5 - x), dz = Math.abs(q.getZ() + 0.5 - z);
            if (dx < 0.8 && dz < 0.8 && dx + dz < near && carries(q)) {
               near = dx + dz;
               best = q;
            }
         }
      }

      return best;
   }

   private static boolean carries(BlockPos p) {
      return Grid.MAIN.solid(p.getX(), p.getY() - 1, p.getZ()) || Grid.MAIN.solid(p.getX(), p.getY(), p.getZ());
   }

   private void start(BlockPos feet, Path.Goal goal) {
      long now = Inv.now();
      this.avoid.values().removeIf(t -> t < now);
      this.search = new Path(feet, goal);
      this.search.dig = this.dig;
      this.search.leaps = this.leaps;
      this.search.fall = this.fall;
      this.search.brave = this.fleeing;
      this.search.keep = this.keep;
      this.search.only = this.only;
      this.search.avoid.addAll(this.avoid.keySet());
   }

   private void take() {
      List<Path.Step> l = this.search.steps();
      this.whole = this.search.whole();
      this.search = null;
      if (l.isEmpty()) {
         this.fails++;
         this.i = this.way.size();
         return;
      }

      this.way = l;
      this.i = this.cut = 0;
      this.still = 0;
      this.lost = 0;
      // Während der Suche bin ich vielleicht schon weitergelaufen
      this.advance();
   }

   private static double flat(Path.Step s) {
      return Math.hypot(s.x + 0.5 - mc.player.getX(), s.z + 0.5 - mc.player.getZ());
   }

   private static boolean level(Path.Step s) {
      double d = mc.player.getY() - s.floor;
      // Beim Hochspringen zählt es erst, wenn die Füße wirklich oben sind
      return mc.player.isInWater() || mc.player.onClimbable() ? Math.abs(d) < 1.1 : d > -0.1 && d < 0.7;
   }

   private void advance() {
      // Kürze ich ab, sind alle Schritte geschafft, die weiter vom Ende der Abkürzung weg sind als ich
      if (this.cut > this.i && this.cut < this.way.size() && Math.abs(this.way.get(this.cut).floor - mc.player.getY()) < 1.5) {
         Path.Step c = this.way.get(this.cut);
         double left = flat(c);

         while (this.i < this.cut && left < Math.hypot(this.way.get(this.i).x - c.x, this.way.get(this.i).z - c.z) - 0.2) {
            this.i++;
            this.still = this.lost = this.slow = 0;
         }
      }

      for (int j = Math.min(this.way.size() - 1, this.i + 10); j >= this.i; j--) {
         Path.Step s = this.way.get(j);
         if (this.shut(s)) {
            continue;
         }

         double d = flat(s);
         boolean on = level(s) && d < 0.45;
         if (!on && level(s) && d < 1.0 && j + 1 < this.way.size()) {
            // Schon vorbei, wenn der nächste Schritt näher liegt als dieser von ihm entfernt ist
            Path.Step n = this.way.get(j + 1);
            on = level(n) && flat(n) < Math.hypot(n.x - s.x, n.z - s.z) - 0.05;
         }

         if (on && s.how == Path.How.JUMP && !mc.player.onGround() && !mc.player.isInWater() && !mc.player.onClimbable() && this.bends(j)) {
            // Auf einer Wendeltreppe erst landen: sonst falle ich beim Abbiegen gleich wieder herunter
            return;
         }

         if (on) {
            this.i = j + 1;
            this.still = this.lost = this.slow = 0;
            return;
         }
      }

      if (this.i < this.way.size() && mc.player.onGround() && !mc.player.isInWater() && !mc.player.onClimbable()) {
         Path.Step s = this.way.get(this.i);
         if (s.how != Path.How.CLIMB && s.how != Path.How.SWIM && s.floor - mc.player.getY() > 1.3) {
            // Heruntergefallen: so hoch komme ich nicht. Weiter ab dem letzten Schritt, der von hier noch geht
            int back = this.i - 1;

            while (back >= Math.max(0, this.i - 6) && (this.way.get(back).floor - mc.player.getY() > 1.3 || flat(this.way.get(back)) > 1.8)) back--;

            if (back >= Math.max(0, this.i - 6)) {
               this.i = back;
            } else if (this.search == null) {
               this.start(feet(), this.goal);
            }

            return;
         }
      }

      if (this.i < this.way.size() && mc.player.onGround()) {
         double near = 99.0;

         for (int j = Math.max(0, this.i - 1); j < Math.min(this.way.size(), this.i + 3); j++) {
            near = Math.min(near, flat(this.way.get(j)) + Math.max(0.0, Math.abs(this.way.get(j).floor - mc.player.getY()) - 1.3) * 3.0);
         }

         this.lost = near > 2.4 ? this.lost + 1 : 0;
         if (this.lost > 6 && this.search == null) {
            // Vom Weg abgekommen
            this.lost = 0;
            this.start(feet(), this.goal);
         }
      }
   }

   /** Geht es nach diesem Schritt in eine andere Richtung weiter? */
   private boolean bends(int j) {
      if (j < 1 || j + 1 >= this.way.size()) {
         return true;
      }

      Path.Step a = this.way.get(j - 1), b = this.way.get(j), c = this.way.get(j + 1);
      return b.x - a.x != c.x - b.x || b.z - a.z != c.z - b.z;
   }

   private boolean shut(Path.Step s) {
      for (BlockPos p : s.dig) {
         if (blocked(p)) {
            return true;
         }
      }

      return false;
   }

   private static boolean blocked(BlockPos p) {
      return !Act.state(p).getCollisionShape(mc.level, p).isEmpty();
   }

   private void follow() {
      Path.Step s = this.way.get(this.i);
      if (this.shut(s) && flat(s) < 2.6 && Math.abs(s.floor - mc.player.getY()) < 3.5) {
         this.clear(s);
         return;
      }

      if (this.mining) {
         this.mining = false;
         mc.gameMode.stopDestroyBlock();
      }

      if (this.door(s)) {
         return;
      }

      this.wander();
      int far = this.cut = this.sight();
      Path.Step t = this.way.get(far);
      Vec3 me = mc.player.position(), to = t.mid();
      double dx = to.x - me.x, dz = to.z - me.z, l = Math.sqrt(dx * dx + dz * dz);
      boolean end = far == this.way.size() - 1;
      if (s.how == Path.How.WALK && this.hangs(to)) {
         // Ich stehe halb über einer Kante: erst zurück auf den Block, der mich trägt, sonst ginge es gleich hinunter
         BlockPos on = feet();
         dx = on.getX() + 0.5 - me.x;
         dz = on.getZ() + 0.5 - me.z;
      } else if (l > 1.5 && far > this.i) {
         // Niemand läuft genau auf der Linie
         dx += -dz / l * this.sway * 0.22;
         dz += dx / l * this.sway * 0.22;
      }

      // Genau darüber oder darunter, zum Beispiel an der Leiter: gerade hoch oder runter und schon dahin schauen, wo es danach weitergeht
      boolean plumb = Math.abs(s.floor - me.y) > 0.1 && flat(s) < 0.24 && (s.how == Path.How.CLIMB || s.how == Path.How.SWIM);
      if (plumb) {
         for (int j = this.i + 1; j < this.way.size(); j++) {
            Path.Step n = this.way.get(j);
            if (n.x != s.x || n.z != s.z) {
               dx = n.x + 0.5 - me.x;
               dz = n.z + 0.5 - me.z;
               break;
            }
         }
      }

      float want = (float)Math.toDegrees(Math.atan2(-dx, dz));
      this.view(far, plumb ? want : this.gaze(far));
      float turn = net.minecraft.util.Mth.wrapDegrees(want - Rot.soon()), aim = turn;
      boolean up = s.floor - me.y > 0.6 && s.floor - me.y < 1.3, leap = s.how == Path.How.LEAP, fluid = mc.player.isInWater() || mc.player.isInLava(), rung = mc.player.onClimbable(), ground = mc.player.onGround();
      boolean go = !plumb;
      if (leap && ground && Math.abs(turn) > 25.0F) {
         // Vor einem weiten Sprung erst ausrichten: solange zur Mitte vom Absprung
         Path.Step b = this.i > 0 ? this.way.get(this.i - 1) : null;
         go = b != null && flat(b) > 0.35 && flat(b) < 1.5;
         if (go) {
            turn = net.minecraft.util.Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-(b.x + 0.5 - me.x), b.z + 0.5 - me.z)) - Rot.soon());
         }
      }

      float a = this.keys(go ? turn : 0.0F, go);
      double left = this.straight(far);
      // Ein kurzer Satz auf einen schmalen Steg: Mit Sprint flöge ich darüber hinaus
      boolean soft = leap && this.narrow(s);
      if (soft && mc.player.isSprinting()) {
         mc.player.setSprinting(false);
      }

      boolean run = this.sprint && go && Math.abs(turn) < 30.0F && mc.player.getFoodData().getFoodLevel() > 6 && !mc.player.isUsingItem() && (leap ? !soft : left > (this.calm > 0 ? 9.0 : 2.5));
      boolean jump = this.jumps(s, up, leap, fluid, rung, leap ? aim : turn, far, left);
      boolean shy = ground && !jump && !fluid && !rung && this.brink(s, go ? Rot.soon() + a : Float.NaN);
      if (shy) {
         // Der nächste Schritt ginge ins Leere: schleichen, bis es passt
         this.poise = 2;
         run = false;
      } else if (this.poise > 0 && leap && ground) {
         // Vom Schleichen aus geht kein Sprint: einen Moment stehen, dann mit Schwung los
         this.poise--;
         this.keys(0.0F, false);
         jump = run = false;
      } else {
         this.poise = 0;
      }

      press(mc.options.keyShift, shy);
      press(mc.options.keySprint, run);
      if (!run && mc.player.isSprinting() && !leap && left < 1.2 && end) {
         mc.player.setSprinting(false);
      }

      press(mc.options.keyJump, jump);
      this.walking = true;
      this.stuck(go);
   }

   /** Dahin schaue ich: auf das nächste Stück Weg, das nicht direkt vor den Füßen liegt. */
   private float gaze(int far) {
      for (int j = far; j < Math.min(this.way.size(), far + 5); j++) {
         Path.Step n = this.way.get(j);
         if (flat(n) > (j == far ? 0.8 : 1.4)) {
            return (float)Math.toDegrees(Math.atan2(-(n.x + 0.5 - mc.player.getX()), n.z + 0.5 - mc.player.getZ()));
         }
      }

      return mc.player.getYRot();
   }

   /** Verliere ich mit dem nächsten Schritt in diese Richtung den Boden, obwohl der Weg das nicht will? */
   private boolean brink(Path.Step s, float yaw) {
      Vec3 p = mc.player.position(), v = mc.player.getDeltaMovement();
      double dx = v.x, dz = v.z;
      if (!Float.isNaN(yaw)) {
         double a = Math.toRadians(yaw + 90.0F);
         dx += Math.cos(a) * 0.13;
         dz += Math.sin(a) * 0.13;
      }

      // Einmal am Schleichen, geht es erst normal weiter, wenn mich der Boden wieder richtig trägt
      double deep = s.how == Path.How.LEAP ? 0.7 : Math.max(0.7, this.fall + 0.6), r = this.poise > 0 && s.how != Path.How.LEAP ? 0.22 : 0.3;
      for (int k = r < 0.3 ? 0 : 1; k <= 2; k++) {
         // Auch auf halber Strecke: Oft komme ich nicht so weit wie gedacht
         double x = p.x + dx * k * 0.5, z = p.z + dz * k * 0.5, f = Grid.MAIN.floor(x - r, p.y + 0.02, z - r, x + r, p.y + 0.5, z + r, deep);
         if ((f < p.y + 0.021 - deep || f < p.y - 0.7 && hot(x, f, z)) && !wet(x, p.y, z)) {
            return true;
         }
      }

      return false;
   }

   /** Trägt mich ein anderer Block als der, über dem ich stehe, und ginge es geradeaus ins Leere? */
   private boolean hangs(Vec3 to) {
      if (!mc.player.onGround() || mc.player.isInWater()) {
         return false;
      }

      BlockPos on = feet();
      return (on.getX() != net.minecraft.util.Mth.floor(mc.player.getX()) || on.getZ() != net.minecraft.util.Mth.floor(mc.player.getZ())) && !this.clear(to);
   }

   /** Liegt dort unten Wasser? Dann tut es nicht weh, und oft will der Weg genau da hinein. */
   private static boolean wet(double x, double y, double z) {
      for (int k = 0; k < 24; k++) {
         BlockPos p = BlockPos.containing(x, y - 0.5 - k, z);
         BlockState b = Act.state(p);
         if (b.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
            return true;
         }

         if (!b.getCollisionShape(mc.level, p).isEmpty()) {
            return false;
         }
      }

      return false;
   }

   /** Das Ziel für die nächsten Ticks wandert ein bisschen, damit nichts schnurgerade ist. */
   private void wander() {
      if (--this.swayLeft <= 0) {
         this.swayLeft = 8 + (int)(Math.random() * 26.0);
         this.swayTo = Math.random() + Math.random() - 1.0;
         this.nodTo = Math.random() + Math.random() - 1.0;
      }

      this.sway += (this.swayTo - this.sway) * 0.09;
      this.nod += (this.nodTo - this.nod) * 0.07;
      if (this.calm > 0) {
         this.calm--;
      } else if (Math.random() < 0.004) {
         // Ab und zu ein paar Schritte nur gehen
         this.calm = 10 + (int)(Math.random() * 25.0);
      }
   }

   /** Wie weit kann ich vom Weg abkürzen und einfach geradeaus laufen? */
   private int sight() {
      int best = this.i;
      Path.Step a = this.way.get(this.i);
      if (a.how != Path.How.WALK || !mc.player.onGround() || Math.abs(a.floor - mc.player.getY()) > 0.6) {
         return best;
      }

      for (int j = this.i + 1; j < Math.min(this.way.size(), this.i + 14); j++) {
         Path.Step s = this.way.get(j);
         if (s.how != Path.How.WALK || !s.dig.isEmpty() || Math.abs(s.floor - this.way.get(j - 1).floor) > 0.6 || !this.clear(s.mid())) {
            break;
         }

         best = j;
      }

      return best;
   }

   /** Komme ich von hier in gerader Linie dorthin, ohne anzustoßen und ohne herunterzufallen? */
   private boolean clear(Vec3 to) {
      Vec3 me = mc.player.position();
      double dx = to.x - me.x, dz = to.z - me.z, l = Math.sqrt(dx * dx + dz * dz), y = me.y;

      for (double d = 0.3; d < l; d += 0.35) {
         double x = me.x + dx / l * d, z = me.z + dz / l * d;
         double up = 0.0;
         while (up <= 0.6 && !Grid.MAIN.free(x - 0.34, y + up + 0.01, z - 0.34, x + 0.34, y + up + 1.8, z + 0.34)) {
            up += 0.125;
         }

         if (up > 0.6) {
            return false;
         }

         double f = Grid.MAIN.floor(x - 0.12, y + up + 0.02, z - 0.12, x + 0.12, y + up + 0.5, z + 0.12, 0.75);
         if (f < y + up - 0.7 || hot(x, f, z)) {
            return false;
         }

         y = f;
      }

      return true;
   }

   /** Steht man hier in etwas, das weh tut oder bremst: Lava, Feuer, Wasser, Netze, Magma. y: Höhe vom Boden. */
   static boolean hot(double x, double y, double z) {
      BlockPos p = BlockPos.containing(x, y + 0.1, z);
      BlockState a = Act.state(p), b = Act.state(p.below());
      return !a.getFluidState().isEmpty()
         || a.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock
         || a.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH)
         || a.is(net.minecraft.world.level.block.Blocks.COBWEB)
         || a.is(net.minecraft.world.level.block.Blocks.WITHER_ROSE)
         || b.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
         || b.is(net.minecraft.world.level.block.Blocks.CACTUS)
         || b.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock;
   }

   /** So viele Blöcke geht es noch geradeaus. */
   private double straight(int far) {
      return flat(this.way.get(far));
   }

   /** Beim Laufen schaut man ein Stück voraus auf den Weg, nicht auf die eigenen Füße. */
   private void view(int far, float want) {
      int j = far;
      while (j + 1 < this.way.size() && flat(this.way.get(j)) < 4.0) j++;

      Path.Step v = this.way.get(j);
      double d = Math.max(3.0, flat(v)), h = Compat.clamp(v.floor + 1.25 + this.nod * 0.5 - mc.player.getEyeY(), -d * 0.8, d * 0.6);
      double a = Math.toRadians(want + this.sway * 2.2 + 90.0);
      Vec3 rel = new Vec3(Math.cos(a) * d, h, Math.sin(a) * d);
      Rot.look(() -> mc.player.getEyePosition().add(rel), this.turn, 0.25, this.prio);
   }

   /** Drückt die Lauftasten und sagt, in welche Richtung zum Blick das geht. */
   private float keys(float turn, boolean go) {
      // Es gibt nur acht Richtungen: was eine zu weit links liegt, gleicht die nächste rechts wieder aus
      float a = Math.abs(turn) < 14.0F ? 0.0F : 45.0F * Math.round(turn / 45.0F), other = a + (turn > a ? 45.0F : -45.0F), miss = this.drift + turn;
      if (Math.abs(turn) > 25.0F && Math.abs(miss - other) < Math.abs(miss - a)) {
         a = other;
      }

      this.drift = go ? Compat.clamp(miss - a, -45.0F, 45.0F) * 0.8F : 0.0F;
      a = net.minecraft.util.Mth.wrapDegrees(a);
      float b = Math.abs(a);
      press(mc.options.keyUp, go && b < 67.5F);
      press(mc.options.keyDown, go && b > 112.5F);
      press(mc.options.keyRight, go && a > 22.5F && a < 157.5F);
      press(mc.options.keyLeft, go && a < -22.5F && a > -157.5F);
      return a;
   }

   private boolean jumps(Path.Step s, boolean up, boolean leap, boolean fluid, boolean rung, float turn, int far, double left) {
      if (fluid) {
         return s.floor > mc.player.getY() - 0.4 || s.how != Path.How.SWIM;
      }

      if (rung) {
         return s.floor > mc.player.getY() + 0.1;
      }

      if (!mc.player.onGround()) {
         return false;
      }

      double v = mc.player.getDeltaMovement().horizontalDistance();
      if (up) {
         return flat(s) < 1.1 + v * 1.6 || mc.player.horizontalCollision;
      }

      if (leap) {
         Path.Step b = this.i > 0 ? this.way.get(this.i - 1) : null;
         double fx = b != null ? b.x + 0.5 : Math.floor(mc.player.getX()) + 0.5, fz = b != null ? b.z + 0.5 : Math.floor(mc.player.getZ()) + 0.5;
         double dx = s.x + 0.5 - fx, dz = s.z + 0.5 - fz, l = Math.sqrt(dx * dx + dz * dz);
         double on = ((mc.player.getX() - fx) * dx + (mc.player.getZ() - fz) * dz) / l;
         Vec3 m = mc.player.getDeltaMovement();
         // So spät wie möglich, aber noch vor der Kante. Mit Schwung zur Seite ginge es daneben
         return on + v > (l < 2.5 ? 0.25 : 0.62) && Math.abs(turn) < 25.0F && Math.abs(m.x * dz - m.z * dx) / l < 0.1;
      }

      if (mc.player.horizontalCollision && this.still > 3) {
         return true;
      }

      // Auf langen Strecken wird mal gehüpft, mal nicht
      if (this.hop > 0) {
         this.hop--;
         return left > 5.0 && Math.abs(turn) < 12.0F && mc.player.isSprinting() && this.high();
      }

      if (this.sprint && left > 7.0 && this.calm == 0 && mc.player.isSprinting() && Math.random() < 0.03) {
         this.hop = 2 + (int)(Math.random() * 7.0);
      }

      return false;
   }

   /** Ist gleich hinter der Landestelle schon wieder Schluss, und ist die Lücke nur einen Block breit? */
   private boolean narrow(Path.Step s) {
      Path.Step b = this.i > 0 ? this.way.get(this.i - 1) : null;
      if (b == null || Math.abs(s.x - b.x) + Math.abs(s.z - b.z) != 2) {
         return false;
      }

      int x = s.x + Integer.signum(s.x - b.x), z = s.z + Integer.signum(s.z - b.z);
      return !Grid.MAIN.solid(x, s.y - 1, z) && !Grid.MAIN.solid(x, s.y, z);
   }

   private boolean high() {
      Vec3 p = mc.player.position(), v = mc.player.getDeltaMovement().multiply(1.0, 0.0, 1.0);
      Vec3 q = p.add(v.scale(6.0));
      return Grid.MAIN.free(p.x - 0.3, p.y + 0.1, p.z - 0.3, p.x + 0.3, p.y + 3.1, p.z + 0.3) && Grid.MAIN.free(q.x - 0.3, p.y + 0.6, q.z - 0.3, q.x + 0.3, p.y + 3.1, q.z + 0.3);
   }

   private void stuck(boolean go) {
      Vec3 p = mc.player.position();
      this.still = go && p.distanceToSqr(this.last) < 0.0036 ? this.still + 1 : Math.max(0, this.still - 1);
      this.last = p;
      if (this.still > 24 || ++this.slow > 80) {
         this.still = this.slow = 0;
         this.fails++;
         Path.Step s = this.way.get(this.i);
         this.avoid.put(BlockPos.asLong(s.x, s.y, s.z), Inv.now() + 400L);
         this.start(feet(), this.goal);
      }
   }

   /** Steht eine geschlossene Tür im Weg, wird sie aufgemacht. */
   private boolean door(Path.Step s) {
      for (int k = 0; k < 2; k++) {
         BlockPos p = new BlockPos(s.x, s.y + k, s.z);
         BlockState b = Act.state(p);
         if ((b.getBlock() instanceof DoorBlock || b.getBlock() instanceof FenceGateBlock) && b.hasProperty(BlockStateProperties.OPEN) && blocked(p) && !b.getValue(BlockStateProperties.OPEN)) {
            Vec3 c = Act.core(p);
            if (c.distanceTo(mc.player.getEyePosition()) > 3.6) {
               return false;
            }

            this.release();
            Rot.look(() -> c, this.turn, 0.2, this.prio);
            BlockHitResult h = this.ray();
            BlockPos q = h.getBlockPos();
            boolean on = q.equals(p) || b.getBlock() instanceof DoorBlock && q.getX() == p.getX() && q.getZ() == p.getZ() && Act.state(q).is(b.getBlock());
            if (h.getType() == HitResult.Type.BLOCK && on && Inv.now() - this.opened > 8L) {
               this.opened = Inv.now();
               Act.use(h, InteractionHand.MAIN_HAND);
            }

            return true;
         }
      }

      return false;
   }

   private BlockHitResult ray() {
      Vec3 e = mc.player.getEyePosition();
      return mc.level.clip(new ClipContext(e, e.add(Rot.look().scale(mc.player.blockInteractionRange())), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
   }

   /** Haut weg, was für diesen Schritt weg muss. */
   private void clear(Path.Step s) {
      if (this.walking) {
         boolean was = this.mining;
         this.mining = false;
         this.release();
         this.mining = was;
      }

      for (BlockPos p : s.dig) {
         if (blocked(p)) {
            this.slow = 0;
            if (mine(p, this.turn, this.prio)) {
               this.mining = true;
            } else if (++this.still > 60) {
               this.still = 0;
               this.fails++;
               this.avoid.put(BlockPos.asLong(s.x, s.y, s.z), Inv.now() + 400L);
               this.start(feet(), this.goal);
            }

            return;
         }
      }
   }

   private static BlockPos mined;
   private static int off;

   /** Schaut den Block an und baut ihn mit dem besten Werkzeug ab, solange das Fadenkreuz wirklich darauf liegt. Falsch: komme gerade nicht dran. */
   public static boolean mine(BlockPos p, double turn, int prio) {
      if (!p.equals(mined)) {
         mined = p;
         off = 0;
      }

      Vec3 c = Act.core(p);
      BlockHitResult seen = off > 5 ? Act.face(p) : null;
      Vec3 to = seen != null ? seen.getLocation() : c;
      Rot.look(() -> to, turn, 0.15, prio);
      Vec3 e = mc.player.getEyePosition();
      BlockHitResult h = mc.level.clip(new ClipContext(e, e.add(Rot.look().scale(mc.player.blockInteractionRange())), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
      if (h.getType() != HitResult.Type.BLOCK) {
         off++;
         return false;
      }

      BlockPos q = h.getBlockPos();
      BlockState st = Act.state(q);
      // Liegt etwas davor, muss das zuerst weg, aber nur wenn das Fadenkreuz schon ruhig ist
      if (!q.equals(p) && (Rot.angleTo(to) > 6.0 || st.hasBlockEntity() || st.getDestroySpeed(mc.level, q) < 0.0F)) {
         off++;
         return false;
      }

      int t = World.AutoTool.best(st);
      if (t >= 0 && t != Inv.selected()) {
         Inv.select(t);
         return true;
      }

      off = 0;
      if (Takt.full()) {
         // In diesem Tick war schon etwas anderes dran
         return true;
      }

      mc.gameMode.continueDestroyBlock(q, h.getDirection());
      Compat.punch();
      return true;
   }
}
