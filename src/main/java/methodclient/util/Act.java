package methodclient.util;

import methodclient.MethodClient;
import methodclient.mixin.ClientPlayerAccessor;
import methodclient.modules.Combat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Act {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final double[][] FACE = new double[][]{{0.0, 0.0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}};
   private static final List<Act.Later> LATER = new ArrayList<>();
   public static boolean replaying;
   private static boolean deferred;
   private static boolean held;

   private Act() {
   }

   public static boolean waiting() {
      return !LATER.isEmpty();
   }

   /** Geht eine Handlung noch in diesem Tick raus? */
   public static boolean now() {
      return Takt.free();
   }

   public static void flush() {
      if (!LATER.isEmpty()) {
         if (mc.player != null && mc.level != null && mc.gameMode != null) {
            // Immer nur, was in diesen Tick noch passt. Der Rest bleibt in der Reihe
            for (int n = LATER.size(); n > 0 && !LATER.isEmpty() && LATER.get(0).tick() < Inv.now() && Takt.free(); n--) {
               Act.Later var2 = LATER.remove(0);
               methodclient.core.Module was = methodclient.core.Modules.current;
               methodclient.core.Modules.current = var2.owner();

               try {
                  Inv.force(var2.slot());
                  var2.run().run();
               } catch (RuntimeException var4) {
                  MethodClient.LOG.warn("Verzögerte Aktion fehlgeschlagen", var4);
               } finally {
                  methodclient.core.Modules.current = was;
               }
            }
         } else {
            LATER.clear();
            Inv.unsorted();
         }
      }
   }

   public static void drop(methodclient.core.Module m) {
      if (LATER.removeIf(x -> x.owner() == m)) {
         Inv.unsorted();
      }
   }

   /** Läuft gleich am Anfang vom nächsten Tick, in dem es passt. */
   static void wait(Runnable r) {
      later(r);
   }

   /** Glaubt der Server gerade, dass ich sprinte? */
   static boolean told() {
      return ((ClientPlayerAccessor)mc.player).method$toldSprint();
   }

   private static void later(Runnable var0) {
      // Beim Klick vom Spieler oder zwischen den Ticks gemerkt: gleich am Anfang vom nächsten. Wollte das Modul vorher noch etwas anderes in die Hand, gehört das dazu
      LATER.add(new Act.Later(Takt.open() ? Inv.now() : Inv.now() - 1L, var0, methodclient.core.Modules.current, Inv.claim()));
   }

   /** Dieser Schlag wird jetzt nicht ausgeführt, ein Modul holt ihn gleich selbst nach. */
   public static void hold() {
      deferred = true;
      held = true;
   }

   /** Der Spieler hat gerade selbst geklickt. */
   public static void click() {
      held = false;
   }

   /** Kommt der Schlag von diesem Klick erst später? */
   public static boolean held() {
      return held;
   }

   /** Der Schlag von eben, der erst jetzt drankommt. */
   private static boolean late;

   /** Trifft der Blick dieses Wesen auch jetzt noch, und steht niemand davor? */
   private static boolean aimed(Entity e) {
      return looksAt(e) && clear(e);
   }

   /** Nur für Testläufe: Wer steht bei welcher Blickrichtung vor diesem Wesen? Hier zählen auch Zuschauer. */
   private static String sight(Entity e) {
      Vec3 eye = mc.player.getEyePosition();
      float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
      float[][] looks = {{pitch, yaw}, {pitch, Rot.sent()}, {Rot.sentPitch(), Rot.sent()}};
      StringBuilder out = new StringBuilder(String.format(java.util.Locale.ROOT, " bei %.3f %.3f %.3f, Auge %.3f %.3f %.3f, Blick %.2f %.2f, davor %.2f %.2f:",
         e.getX(), e.getY(), e.getZ(), eye.x, eye.y, eye.z, yaw, pitch, Rot.sent(), Rot.sentPitch()));

      for (int i = 0; i < looks.length; i++) {
         Vec3 p = e.getBoundingBox().clip(eye, eye.add(Vec3.directionFromRotation(looks[i][0], looks[i][1]).scale(6.0))).orElse(null);
         out.append(i == 0 ? " Blick " : i == 1 ? ", halb alt " : ", alt ").append(p == null ? "daneben" : "trifft");

         for (net.minecraft.world.entity.player.Player o : mc.level.players()) {
            if (p != null && o != mc.player && o.getBoundingBox().clip(eye, p).isPresent()) {
               out.append(" durch ").append(o.getName().getString()).append(o.isSpectator() ? " (Zuschauer)" : "");
            }
         }
      }

      for (net.minecraft.world.entity.player.Player o : mc.level.players()) {
         if (o != mc.player && o != e && o.distanceToSqr(mc.player) < 64.0) {
            Vec3 told = Spots.target(o);
            out.append(String.format(java.util.Locale.ROOT, "; %s%s %.3f %.3f %.3f, gemeldet %.3f %.3f %.3f", o.getName().getString(), o.isSpectator() ? " (Zuschauer)" : "", o.getX(), o.getY(), o.getZ(), told.x, told.y, told.z));
         }
      }

      return out.toString();
   }

   public static void defer(Entity var0) {
      defer(var0, true);
   }

   /** told: Die Module wissen schon von diesem Schlag. */
   private static void defer(Entity var0, boolean told) {
      hold();
      later(() -> {
         if (var0.isAlive() && !var0.isRemoved() && var0.level() == mc.level) {
            if (var0 instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal && !aimed(var0)) {
               // Seit dem Klick ist der Blick weiter oder jemand davor geflogen: Von Hand ginge der Schlag jetzt auch daneben
               return;
            }

            replaying = told;
            late = true;

            try {
               attack(var0);
            } finally {
               replaying = false;
               late = false;
            }
         }
      });
   }

   public static void attack(Entity var0) {
      if (Eat.spoiled() || !replaying && var0 instanceof net.minecraft.world.entity.LivingEntity && methodclient.modules.Pvp.rests()) {
         return;
      }

      if (!Takt.free()) {
         if (LATER.isEmpty()) {
            defer(var0, replaying);
            deferred = false;
         }
      } else if (Inv.changed() && !replaying) {
         defer(var0);
         deferred = false;
      } else if (Spear.held()) {
         if (Spear.stab(var0)) {
            Inv.used();
         }
      } else {
         deferred = false;
         Spots.struck();
         if (DEBUG) {
            System.out.println("[SCHLAG] " + Inv.now() + " " + var0.getType().toShortString() + (late ? " einen Tick später" : "") + sight(var0));
         }

         mc.gameMode.attack(mc.player, var0);
         if (!deferred) {
            Compat.punch();
            Inv.used();
         }

         deferred = false;
      }
   }

   /** Schlägt noch in diesem Tick, auch direkt nach einem Wechsel. Nur wenn der nächste Tick zu spät wäre. */
   public static void attackNow(Entity e) {
      boolean was = replaying;
      replaying = true;

      try {
         attack(e);
      } finally {
         replaying = was;
      }
   }

   /** Nach einem Schlag mit Sprint nimmt der Server ihn mir weg, bis ich ihm sage, dass ich neu lossprinte. */
   private static boolean spent;

   /** Sprinte ich auch für den Server? Davon hängt ab, wie weit der nächste Schlag schiebt, und nicht davon, was mein Spiel gerade meint. */
   public static boolean sprints() {
      return ((ClientPlayerAccessor)mc.player).method$toldSprint() && !spent;
   }

   /** Einmal pro Tick: Hat der Server gehört, dass ich aufgehört habe, zählt der nächste Sprint wieder. */
   static void sprintTick() {
      spent &= ((ClientPlayerAccessor)mc.player).method$toldSprint();
   }

   /** Der Schlag eben hat mit Sprint geschoben. */
   static void sprintUsed() {
      spent = true;
   }

   /** Bis zu diesem Tick fange ich nicht von selbst wieder an zu sprinten. */
   private static long calm = -1L;

   public static boolean calm() {
      return Inv.now() <= calm;
   }

   /**
    * Der nächste Schlag soll ihn nur treffen und nicht noch weiter wegschieben. Dafür höre ich auf zu sprinten, und das erfährt der Server mit
    * meinem nächsten Schritt. Schlage ich davor, zählt der Schlag bei manchen Servern gar nicht. Wahr: Er weiß es schon, ich kann schlagen.
    */
   public static boolean jog() {
      calm = Inv.now() + 1L;
      mc.player.setSprinting(false);
      return !sprints();
   }

   /** Der nächste Schlag soll ihn wegschieben: Auch das muss der Server schon einen Schritt vorher wissen. Wahr, wenn er es weiß. */
   public static boolean dash() {
      if (sprints()) {
         return true;
      }

      if (spent) {
         // Den Sprint hat der Schlag davor verbraucht: erst kurz aufhören, dann neu los
         jog();
      } else {
         mc.player.setSprinting(true);
      }

      return false;
   }

   /** Sofort sprinten, wenn der Schlag genau jetzt kommt und nicht warten kann. */
   public static void dashNow() {
      // Gemeldet wird er wie immer mit dem nächsten Schritt, vor einem Schlag im selben Tick kommt er sonst in der falschen Reihenfolge an
      mc.player.setSprinting(true);
   }

   /** Wohin ich schaue, um diesen Block abzubauen: auf eine Stelle, die ich von hier sehe. */
   public static Vec3 dig(BlockPos b) {
      BlockHitResult h = touch(b);
      return h != null ? h.getLocation() : core(b);
   }

   /** Baut diesen Block weiter ab, so wie mit gedrückter Maustaste: nur wenn das Fadenkreuz wirklich auf ihm liegt, und von der Seite, die es trifft. */
   public static boolean mine(BlockPos b) {
      turning = false;
      Vec3 eye = mc.player.getEyePosition();
      BlockHitResult at = touch(b);
      // Steckt er ganz hinter anderen, reicht es, wenn der Blick durch ihn hindurchgeht
      BlockHitResult h = at != null ? under(b) : AABB.clip(java.util.List.of(new AABB(BlockPos.ZERO)), eye, eye.add(Rot.look().scale(mc.player.blockInteractionRange())), b);
      if (h == null) {
         toward(at != null ? at.getLocation() : core(b));
         return false;
      }

      if (Takt.full()) {
         return false;
      }

      dig(b, h.getDirection());
      return true;
   }

   private static long dug = -1L;

   /** Ein Tick abbauen. */
   static void dig(BlockPos b, Direction side) {
      dug = Inv.now();
      mc.gameMode.continueDestroyBlock(b, side);
      Compat.punch();
   }

   /** Baut in diesem Tick ein Modul etwas ab? Das Spiel sieht keine gedrückte Taste und bräche es sonst jeden Tick wieder ab. */
   public static boolean digs() {
      return dug == Inv.now();
   }

   /** Trifft der Blick, der mit diesem Schritt rausgeht, den angeklickten Block, und steht da überhaupt einer? air: Es darf auch keiner da stehen. */
   private static boolean meets(BlockHitResult h, boolean air) {
      BlockPos b = h.getBlockPos();
      if (!air && (state(b).isAir() || state(b).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) {
         return false;
      }

      Vec3 eye = mc.player.getEyePosition();
      AABB box = new AABB(b);
      return box.contains(eye) || box.clip(eye, eye.add(Rot.look().scale(mc.player.blockInteractionRange()))).isPresent();
   }

   /** Der Klick kommt gerade vom Client, nicht von der Maus. */
   static boolean clicking;

   private static final boolean DEBUG = Boolean.getBoolean("methodclient.ttapdebug"), PATH = !Boolean.getBoolean("methodclient.eng");
   private static BlockHitResult put;
   private static boolean putKnown;
   private static long putAt;
   /** Kommt mein Blick so viele Millisekunden nach dem Klick, zählt für manche Server noch der alte. Bei ihnen sind es 15, unterwegs schwankt es etwas. */
   private static final double LATE = 11.0;

   /** Einmal pro Tick: Stehen die Blöcke von eben auch für den Server? */
   public static void care() {
      Care.tick();
   }

   /** Der Server hat etwas von mir verworfen: ab jetzt eine Weile erst hinschauen, dann klicken. */
   public static void doubt() {
      Care.doubt();
   }

   /** Muss der Server gerade meinen Blick schon kennen, bevor ich klicke? */
   public static boolean wary() {
      return Care.on();
   }

   /** Gleich geht mein Schritt raus, und mit ihm der Blick zum Klick von eben. */
   static void check() {
      if (put != null && mc.player != null) {
         double ms = (System.nanoTime() - putAt) / 1.0E6;
         if (ms > LATE && !putKnown && !Takt.held()) {
            Care.doubt();
         }

         if (DEBUG) {
            System.out.println("[SETZEN] " + Inv.now() + " raus mit " + mc.player.getYRot() + " " + mc.player.getXRot() + (meets(put, true) ? "" : " DANEBEN") + (putKnown ? " bekannt" : " neu") + " nach " + Math.round(ms * 10.0) / 10.0 + " ms" + (Takt.held() ? " zusammen" : "") + (Care.on() ? ", erst hinschauen" : ""));
         }
      }

      put = null;
   }

   private static boolean turning;

   /** Ging der letzte Klick nur deshalb noch nicht raus, weil der Blick erst hin muss? Dann im nächsten Tick denselben noch einmal versuchen. */
   public static boolean turning() {
      return turning;
   }

   /** Schaut dorthin, wo gleich geklickt oder abgebaut wird. Dreht das Modul nicht schon selbst, bleibt das Bild stehen, und nur der Kopf geht hin. */
   private static void toward(Vec3 to) {
      turning = true;
      if (!Rot.self()) {
         Sight.hold();
      }

      Rot.help(() -> to);
   }

   /** So weit komme ich in diesem Tick ungefähr. */
   public static Vec3 step() {
      Vec3 m = new Vec3(mc.player.getX() - mc.player.xo, 0.0, mc.player.getZ() - mc.player.zo);
      double up = !mc.player.onGround() ? mc.player.getDeltaMovement().y : mc.options.keyJump.isDown() ? 0.42 : 0.0;
      return m.lengthSqr() > 9.0 ? new Vec3(0.0, up, 0.0) : new Vec3(m.x, up, m.z);
   }

   /** Und so weit im Tick danach. */
   public static Vec3 after(Vec3 step) {
      return new Vec3(step.x, mc.player.onGround() && step.y == 0.0 ? 0.0 : (step.y - 0.08) * 0.98, step.z);
   }

   /** Vorsichtig klicken: Der Server erfährt den Blick mit einem Schritt, und nach diesem Schritt muss er stimmen. Dann bleibt er still, bis im nächsten Tick geklickt wird. */
   private static void ahead(BlockHitResult want) {
      turning = true;
      if (!Rot.self()) {
         Sight.hold();
      }

      Vec3 eye = mc.player.getEyePosition().add(step());
      BlockHitResult h = ray(eye);
      if (h.getType() == Type.BLOCK && h.getBlockPos().equals(want.getBlockPos()) && h.getDirection() == want.getDirection() && open(eye, h.getLocation(), null)) {
         still();
      } else {
         // Steht jemand davor, dann daneben auf dieselbe Seite
         BlockHitResult free = touch(want) != null ? want : touch(want.getBlockPos(), want.getDirection());
         early((free != null ? free : want).getLocation(), Rot.pace());
      }
   }

   /** Der Blick bleibt genau so. */
   public static void still() {
      float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
      Rot.help(() -> Rot.far(yaw, pitch));
   }

   /** Dreht so, dass der Blick nach meinen nächsten beiden Schritten genau dorthin zeigt. Den ersten Schritt danach kennt ihn dann auch der Server. */
   public static void early(Vec3 to, double pace) {
      Vec3 step = step(), v = to.subtract(mc.player.getEyePosition().add(step).add(after(step)));
      float yaw = (float)Math.toDegrees(Math.atan2(-v.x, v.z)), pitch = (float)-Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z)));
      // Kleine Wege schafft jede Hand in einem Tick, und nur dann passt es auf den Punkt
      boolean near = Math.hypot(Mth.wrapDegrees(yaw - mc.player.getYRot()) * Math.cos(Math.toRadians(pitch)), pitch - mc.player.getXRot()) < 20.0;
      Rot.help(() -> Rot.far(yaw, pitch), near ? 1400.0 : pace, 0.0, near ? 1.0 : 0.0);
   }

   private static BlockHitResult ray(Vec3 eye) {
      return mc.level.clip(new ClipContext(eye, eye.add(Rot.look().scale(mc.player.blockInteractionRange())), Block.OUTLINE, Fluid.NONE, mc.player));
   }

   /** Bei diesen Modulen zählt jeder Tick. Alle anderen melden dem Server immer erst den Blick und klicken dann. */
   private static boolean swift(methodclient.core.Module m) {
      Class<?> c = m == null ? null : m.getClass().getEnclosingClass();
      return m == null || c == methodclient.modules.Crystal.class || c == methodclient.modules.Explosive.class || m instanceof methodclient.modules.Pvp.AutoClutch;
   }

   /** Womit genau geklickt wird: da, wo das Fadenkreuz liegt. Null: Der Blick zeigt noch nicht auf diese Seite, oder der Server kennt ihn noch nicht. Dann geht er jetzt hin. */
   private static BlockHitResult line(BlockHitResult want, InteractionHand hand, boolean air) {
      // Ein Crystal kommt immer oben drauf, egal auf welche Seite man klickt
      boolean any = hand != null && mc.player.getItemInHand(hand).is(net.minecraft.world.item.Items.END_CRYSTAL);
      BlockHitResult seen = air ? null : under(want.getBlockPos()), hit = seen != null && (any || seen.getDirection() == want.getDirection()) ? seen : want;
      boolean slow = Care.on() || !swift(methodclient.core.Modules.current);
      if (meets(hit, air) && (air || hit == seen || touch(want) == null) && (!slow || known(hit))) {
         return hit;
      }

      if (slow && !air) {
         ahead(want);
      } else {
         toward(want.getLocation());
      }

      return null;
   }

   /** Passt der Blick schon für diesen Klick? Wenn nicht, geht er jetzt hin. So kommt das Item erst in die Hand, wenn wirklich geklickt wird. */
   public static boolean ready(BlockHitResult want) {
      turning = false;
      return line(want, null, false) != null;
   }

   /** Falsch: Es ging kein Klick raus, oder er hat nichts bewirkt. Was von beidem, sagt {@link #turning()}. */
   public static boolean use(BlockHitResult var0, InteractionHand var1) {
      return use(var0, var1, false);
   }

   /** Klickt auch dorthin, wo gar kein Block ist. Nur für die Module, bei denen das dransteht. */
   public static boolean useAir(BlockHitResult h, InteractionHand hand) {
      return use(h, hand, true);
   }

   /** Ein gemerkter Klick. Das Modul hält ihn schon für erledigt, darum wartet er selbst noch kurz, bis der Blick da ist. */
   private static void again(BlockHitResult want, InteractionHand hand, boolean air, int more) {
      if (!use(want, hand, air) && turning && more > 0) {
         later(() -> again(want, hand, air, more - 1));
      }
   }

   private static boolean use(BlockHitResult want, InteractionHand var1, boolean air) {
      turning = false;
      if (Eat.keepsHand()) {
         return false;
      }

      if (!Takt.free() && !LATER.isEmpty()) {
         return false;
      } else if (!Takt.free() || Inv.blocked()) {
         later(() -> again(want, var1, air, 6));
         return true;
      }

      BlockHitResult var0 = line(want, var1, air);
      if (var0 == null) {
         return false;
      } else {
         net.minecraft.world.item.ItemStack held = mc.player.getItemInHand(var1);
         boolean crystal = held.is(net.minecraft.world.item.Items.END_CRYSTAL), block = held.getItem() instanceof net.minecraft.world.item.BlockItem;
         BlockPos at = state(var0.getBlockPos()).canBeReplaced() ? var0.getBlockPos() : var0.getBlockPos().relative(var0.getDirection());
         boolean empty = block && state(at).canBeReplaced();
         clicking = true;
         Takt.together();
         InteractionResult var2;

         try {
            var2 = mc.gameMode.useItemOn(mc.player, var1, var0);
         } finally {
            clicking = false;
         }

         put = var0;
         putAt = System.nanoTime();
         putKnown = known(var0);
         if (putKnown) {
            Care.clean();
         }

         if (empty && !state(at).canBeReplaced()) {
            Care.laid(at, state(at));
         }

         if (DEBUG) {
            System.out.println("[SETZEN] " + Inv.now() + " " + var0.getBlockPos().toShortString() + " Auge " + mc.player.getEyePosition() + " Blick " + mc.player.getYRot() + " " + mc.player.getXRot() + " gesendet " + Rot.sent() + " " + var2);
         }

         Inv.used();
         if (var2.consumesAction()) {
            if (crystal) {
               Spots.placed(var0.getBlockPos());
            } else {
               Grid.MAIN.next();
            }

            Compat.swingUse(var1, var2);
            return true;
         } else {
            return false;
         }
      }
   }

   public static void useItem(InteractionHand var0) {
      if (Eat.keepsHand()) {
         return;
      }

      if (!Takt.free() && !LATER.isEmpty()) {
         return;
      } else if (!Takt.free() || Inv.blocked()) {
         later(() -> useItem(var0));
      } else {
         Inv.used();
         Compat.swingUse(var0, mc.gameMode.useItem(mc.player, var0));
      }
   }

   public static void interact(Entity var0, InteractionHand var1) {
      if (Eat.keepsHand()) {
         return;
      }

      if (!Takt.free() && !LATER.isEmpty()) {
         return;
      } else if (!Takt.free() || Inv.blocked()) {
         later(() -> {
            if (var0.isAlive() && !var0.isRemoved()) {
               interact(var0, var1);
            }
         });
      } else {
         Inv.used();
//#if >=26.0
         InteractionResult r = mc.gameMode.interact(mc.player, var0, new EntityHitResult(var0), var1);
//#else
         InteractionResult r = mc.gameMode.interactAt(mc.player, var0, new EntityHitResult(var0), var1);
         if (!r.consumesAction()) {
            r = mc.gameMode.interact(mc.player, var0, var1);
         }
//#endif
         Compat.swingUse(var1, r);
      }
   }

   public static BlockState state(BlockPos var0) {
      return mc.level.getBlockState(var0);
   }

   public static Vec3 closest(AABB var0) {
      Vec3 var1 = mc.player.getEyePosition();
      return new Vec3(Compat.clamp(var1.x, var0.minX, var0.maxX), Compat.clamp(var1.y, var0.minY, var0.maxY), Compat.clamp(var1.z, var0.minZ, var0.maxZ));
   }

   public static double distance(Entity var0) {
      return closest(var0.getBoundingBox()).distanceTo(mc.player.getEyePosition());
   }

   public static boolean blocked(Vec3 var0) {
      return mc.level.clip(new ClipContext(mc.player.getEyePosition(), var0, Block.COLLIDER, Fluid.NONE, mc.player)).getType() == Type.BLOCK;
   }

   public static boolean blockedLook(Vec3 var0) {
      return mc.level.clip(new ClipContext(mc.player.getEyePosition(), var0, Block.OUTLINE, Fluid.NONE, mc.player)).getType() == Type.BLOCK;
   }

   public static boolean aimsAt(Entity var0, double var1, boolean var3) {
      Vec3 var4 = mc.player.getEyePosition();
      AABB var5 = Combat.Hitboxes.grow(var0, var0.getBoundingBox().inflate(var0.getPickRadius()));
      if (var5.contains(var4)) {
         return true;
      }

      Optional var6 = var5.clip(var4, var4.add(Rot.look().scale(var1)));
      return var6.isPresent() && (var3 || (Combat.Hitboxes.isOn() ? !blocked((Vec3)var6.get()) : !blockedLook((Vec3)var6.get())));
   }

   public static BlockHitResult placeHit(BlockPos var0) {
      if (!state(var0).canBeReplaced()) {
         return null;
      }

      BlockHitResult var1 = null;
      double var2 = Double.MAX_VALUE;

      for (Direction var7 : Direction.values()) {
         BlockPos var8 = var0.relative(var7);
         BlockState var9 = state(var8);
         if (!var9.canBeReplaced() && !var9.getShape(mc.level, var8).isEmpty()) {
            double u = off(var0, var7.ordinal(), 0.0), v = off(var0, var7.ordinal() + 8, 0.0);
            Vec3 var10 = Vec3.atCenterOf(var0)
               .add(
                  var7.getStepX() * 0.5 + (var7.getStepX() == 0 ? u : 0.0),
                  var7.getStepY() * 0.5 + (var7.getStepY() == 0 ? var7.getStepX() == 0 ? v : u : 0.0),
                  var7.getStepZ() * 0.5 + (var7.getStepZ() == 0 ? v : 0.0)
               );
            double var11 = var10.distanceToSqr(mc.player.getEyePosition());
            if (var11 < var2) {
               var2 = var11;
               var1 = new BlockHitResult(var10, var7.getOpposite(), var8, false);
            }
         }
      }

      return var1;
   }

   public static BlockHitResult legitHit(BlockPos var0) {
      return legitHit(var0, false);
   }

   /** Wo ich klicke, damit hier ein Block hinkommt: am liebsten auf eine Fläche, die ich wirklich sehe, sonst an irgendeinen Nachbarn. */
   public static BlockHitResult spot(BlockPos p) {
      BlockHitResult h = handHit(p, true);
      h = h != null ? h : handHit(p, false);
      return h != null ? h : placeHit(p);
   }

   /** Liegt zwischen Auge und Punkt kein anderes Wesen? In Vanilla träfe der Klick sonst das. */
   public static boolean open(Vec3 to, Entity ignore) {
      return open(mc.player.getEyePosition(), to, ignore);
   }

   private static boolean open(Vec3 eye, Vec3 to, Entity ignore) {
      for (Entity e : mc.level.getEntities(mc.player, new AABB(eye, to).inflate(1.0), x -> x != ignore && !x.isSpectator() && x.isPickable())) {
         AABB b = e.getBoundingBox().inflate(e.getPickRadius());
         if (b.contains(eye) || b.clip(eye, to).isPresent()) {
            return false;
         }
      }

      return true;
   }

   /** Ein kleines Stück hinter diesem Punkt auf derselben Sichtlinie. Sonst trifft ein flacher Blick den Block davor. */
   private static Vec3 beyond(Vec3 eye, Vec3 p) {
      return p.add(p.subtract(eye).normalize().scale(0.05));
   }

   /** Schaue ich dorthin, trifft das Fadenkreuz dann wirklich diese Seite dieses Blocks? Dann die genaue Stelle, sonst null. */
   public static BlockHitResult touch(BlockHitResult want) {
      Vec3 eye = mc.player.getEyePosition();
      BlockHitResult h = mc.level.clip(new ClipContext(eye, beyond(eye, want.getLocation()), Block.OUTLINE, Fluid.NONE, mc.player));
      return h.getType() == Type.BLOCK && h.getBlockPos().equals(want.getBlockPos()) && (want.isInside() || h.getDirection() == want.getDirection()) && open(h.getLocation(), null) ? h : null;
   }

   /** Wo man diesen Block von hier aus anklicken würde, auch wenn er flach oder schmal ist, zum Beispiel ein Verstärker oder eine Kiste. */
   public static BlockHitResult touch(BlockPos b) {
      return touch(b, null);
   }

   /** side: nur auf dieser Seite. */
   public static BlockHitResult touch(BlockPos b, Direction side) {
      net.minecraft.world.phys.shapes.VoxelShape s = state(b).getShape(mc.level, b);
      if (s.isEmpty()) {
         return null;
      }

      Vec3 eye = mc.player.getEyePosition();
      AABB a = s.bounds().move(b);
      double hx = a.getXsize() / 2.0, hy = a.getYsize() / 2.0, hz = a.getZsize() / 2.0, near = Double.MAX_VALUE;
      BlockHitResult best = null;

      for (Direction d : side == null ? Direction.values() : new Direction[]{side}) {
         Vec3 mid = a.getCenter().add(d.getStepX() * hx, d.getStepY() * hy, d.getStepZ() * hz);
         if (eye.subtract(mid).dot(Vec3.atLowerCornerOf(d.getUnitVec3i())) < 0.01) {
            continue;
         }

         for (double[] g : FACE) {
            double u = off(b, d.ordinal(), g[0]) * 2.0, v = off(b, d.ordinal() + 8, g[1]) * 2.0;
            Vec3 p = switch (d.getAxis()) {
               case X -> mid.add(0.0, u * hy, v * hz);
               case Y -> mid.add(u * hx, 0.0, v * hz);
               case Z -> mid.add(u * hx, v * hy, 0.0);
            };
            double w = Rot.angleTo(p) + 12.0 * Math.max(Math.abs(u), Math.abs(v));
            if (w < near && p.distanceTo(eye) <= mc.player.blockInteractionRange()) {
               BlockHitResult h = touch(new BlockHitResult(p, d, b, false));
               if (h != null) {
                  near = w;
                  best = h;
               }
            }
         }
      }

      return best;
   }

   private static final long SEED = System.nanoTime() * 0x9E3779B97F4A7C15L;

   /** Eine Hand klickt nie genau in die Mitte: für jeden Block ein anderer kleiner Versatz, der ein paar Sekunden gleich bleibt. */
   private static double off(BlockPos b, int axis, double f) {
      long h = (b.asLong() * 31L + axis + Inv.now() / 60L * 7919L ^ SEED) * 0xBF58476D1CE4E5B9L;
      h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
      h ^= h >>> 31;
      double r = ((h & 0xFFFFL) + (h >>> 16 & 0xFFFFL)) / 65535.0 - 1.0;
      return Compat.clamp(f + r * 0.14, -0.43, 0.43);
   }

   /** Fast die Mitte dieses Blocks, zum Abbauen: bei jedem Block etwas anders. */
   public static Vec3 core(BlockPos b) {
      return Vec3.atCenterOf(b).add(off(b, 1, 0.0), off(b, 2, 0.0), off(b, 3, 0.0));
   }

   /** Eine Stelle an diesem Block, die man wirklich anklicken kann. Oben zuerst. */
   public static BlockHitResult face(BlockPos b) {
      return face(b, mc.player.getEyePosition(), true);
   }

   /** Dasselbe von einer anderen Stelle aus, zum Beispiel wo ich gleich bin. */
   public static BlockHitResult face(BlockPos b, Vec3 eye, boolean entities) {
      BlockHitResult h = face(b, eye, entities, false);
      return h != null ? h : face(b, eye, entities, true);
   }

   private static BlockHitResult face(BlockPos b, Vec3 eye, boolean entities, boolean exact) {
      BlockHitResult best = null;
      double near = Double.MAX_VALUE;

      for (Direction d : Direction.values()) {
         Vec3 n = Vec3.atLowerCornerOf(d.getUnitVec3i());
         Vec3 mid = Vec3.atCenterOf(b).add(n.scale(0.5));
         if (eye.subtract(mid).dot(n) > 0.01) {
            for (double[] g : FACE) {
               double[] f = exact ? g : new double[]{off(b, d.ordinal(), g[0]), off(b, d.ordinal() + 8, g[1])};
               Vec3 p = switch (d.getAxis()) {
                  case X -> mid.add(0.0, f[0], f[1]);
                  case Y -> mid.add(f[0], 0.0, f[1]);
                  case Z -> mid.add(f[0], f[1], 0.0);
               };
               // Kleine Drehung ist gut, der Rand schlecht: dort rutscht der Blick beim Laufen leicht ab
               double w = Rot.angleTo(p) + 25.0 * Math.max(Math.abs(f[0]), Math.abs(f[1]));
               if (w < near && p.distanceTo(eye) <= mc.player.blockInteractionRange()) {
                  BlockHitResult h = mc.level.clip(new ClipContext(eye, beyond(eye, p), Block.OUTLINE, Fluid.NONE, mc.player));
                  if (h.getType() == Type.BLOCK && h.getBlockPos().equals(b) && h.getDirection() == d && (!entities || open(p, null))) {
                     near = w;
                     best = new BlockHitResult(p, d, b, false);
                  }
               }
            }
         }
      }

      return best;
   }

   /** Worauf das Fadenkreuz gerade liegt, wenn es dieser Block ist und nichts davor steht. */
   public static BlockHitResult under(BlockPos b) {
      Vec3 eye = mc.player.getEyePosition();
      BlockHitResult h = mc.level
         .clip(new ClipContext(eye, eye.add(Rot.look().scale(mc.player.blockInteractionRange())), Block.OUTLINE, Fluid.NONE, mc.player));
      return h.getType() == Type.BLOCK && h.getBlockPos().equals(b) && open(h.getLocation(), null) ? h : null;
   }

   /** Worauf das Fadenkreuz gerade liegt, wenn ein Klick damit genau hierhin einen Block setzt. Sonst null. */
   public static BlockHitResult aimed(BlockPos b) {
      return aimed(b, true);
   }

   /** entities: Auch ein Wesen im Weg zählt. */
   public static BlockHitResult aimed(BlockPos b, boolean entities) {
      return aimed(b, entities, mc.player.getEyePosition());
   }

   /** eye: von hier aus gesehen, mit dem Blick von jetzt. */
   public static BlockHitResult aimed(BlockPos b, boolean entities, Vec3 eye) {
      BlockHitResult h = ray(eye);
      if (h.getType() != Type.BLOCK || !state(b).canBeReplaced()) {
         return null;
      }

      BlockPos to = state(h.getBlockPos()).canBeReplaced() ? h.getBlockPos() : h.getBlockPos().relative(h.getDirection());
      return to.equals(b) && (!entities || open(h.getLocation(), null)) ? h : null;
   }

   /** Nicht zu knapp am Rand: Auch wenn ich mich etwas bewege, trifft der Blick diese Seite noch. */
   public static boolean firm(BlockHitResult h) {
      Vec3 q = h.getLocation().subtract(Vec3.atCenterOf(h.getBlockPos()));
      Direction.Axis a = h.getDirection().getAxis();
      return (a == Direction.Axis.X || Math.abs(q.x) < 0.4) && (a == Direction.Axis.Y || Math.abs(q.y) < 0.4) && (a == Direction.Axis.Z || Math.abs(q.z) < 0.4);
   }

   /** Zeigt das Fadenkreuz wirklich auf diese Seite dieses Blocks, ohne etwas dazwischen? */
   public static boolean looksAt(BlockHitResult want) {
      Vec3 eye = mc.player.getEyePosition();
      BlockHitResult h = mc.level
         .clip(new ClipContext(eye, eye.add(Rot.look().scale(mc.player.blockInteractionRange())), Block.OUTLINE, Fluid.NONE, mc.player));
      return h.getType() == Type.BLOCK && h.getBlockPos().equals(want.getBlockPos()) && h.getDirection() == want.getDirection() && open(h.getLocation(), null);
   }

   public static boolean looksAt(Entity e) {
      Vec3 eye = mc.player.getEyePosition();
      AABB b = e.getBoundingBox().inflate(e.getPickRadius());
      if (b.contains(eye)) {
         return true;
      }

      Vec3 p = b.clip(eye, eye.add(Rot.look().scale(mc.player.entityInteractionRange()))).orElse(null);
      return p != null && !blockedLook(p) && open(p, e);
   }

   /**
    * Steht auch für den Server niemand vor diesem Wesen? Er kennt meinen neuen Blick noch nicht. Und wo er den anderen gerade sieht, weiß ich nur
    * ungefähr: irgendwo zwischen der Stelle, an der er eben noch war, und der, die zuletzt gemeldet wurde. Auf diesem ganzen Weg darf er nicht
    * in der Linie sein.
    */
   public static boolean clear(Entity e) {
      Vec3 eye = mc.player.getEyePosition();
      AABB b = e.getBoundingBox();
      if (b.contains(eye)) {
         return true;
      }

      float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
      Vec3[] looks = {Vec3.directionFromRotation(pitch, yaw), Vec3.directionFromRotation(pitch, Rot.sent()), Vec3.directionFromRotation(Rot.sentPitch(), Rot.sent())};

      for (Vec3 l : looks) {
         Vec3 p = b.clip(eye, eye.add(l.scale(6.0))).orElse(null);
         if (p == null) {
            continue;
         }

         for (Entity o : mc.level.getEntities(mc.player, new AABB(eye, p).inflate(2.0), x -> x != e && x instanceof net.minecraft.world.entity.LivingEntity && !x.isSpectator() && x.isPickable())) {
            AABB now = o.getBoundingBox();
            Vec3 at = o.position(), told = Spots.target((net.minecraft.world.entity.LivingEntity)o).subtract(at), was = new Vec3(o.xo, o.yo, o.zo).subtract(at);
            if (was.lengthSqr() > 9.0) {
               // Gerade umgesetzt, nicht geflogen
               was = Vec3.ZERO;
            }

            for (int k = PATH ? -2 : 0; k <= 2; k += PATH ? 1 : 2) {
               AABB there = now.move((k < 0 ? was : told).scale(Math.abs(k) / 2.0));
               if (there.contains(eye) || there.clip(eye, p).isPresent()) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   /** Erst das Fadenkreuz drauf, dann klicken: Kennt der Server meinen Blick auf dieses Wesen schon? Sonst kann er den Schlag verwerfen. */
   public static boolean known(Entity e) {
      Vec3 eye = mc.player.getEyePosition();
      AABB b = e.getBoundingBox();
      return b.contains(eye) || b.clip(eye, eye.add(Rot.told().scale(mc.player.entityInteractionRange()))).isPresent();
   }

   /**
    * Trifft auch der Blick, den der Server schon kennt, den angeklickten Block? Dann passt der Klick immer, selbst wenn mein Bewegungs-Paket
    * einmal spät ankommt. Sonst kann er ihn verwerfen, und danach jeden weiteren, bis ich ein paarmal erst hinschaue und dann klicke.
    */
   public static boolean known(BlockHitResult h) {
      Vec3 eye = mc.player.getEyePosition();
      AABB box = new AABB(h.getBlockPos());
      return box.contains(eye) || box.clip(eye, eye.add(Rot.told().scale(mc.player.blockInteractionRange()))).isPresent();
   }

   /** Geht die Sichtlinie zu diesem Punkt in Schlagweite durch den Crystal, der auf dem Block steht oder gleich steht? */
   public static boolean over(BlockPos b, Vec3 eye, Vec3 to) {
      AABB c = new AABB(b.getX() - 0.4, b.getY() + 1.0, b.getZ() - 0.4, b.getX() + 1.4, b.getY() + 3.0, b.getZ() + 1.4);
      Vec3 p = c.contains(eye) ? eye : c.clip(eye, beyond(eye, to)).orElse(null);
      return p != null && p.distanceTo(eye) <= mc.player.entityInteractionRange() - 0.05;
   }

   /**
    * Eine Stelle oben auf diesem Block, über die der Blick auch schon auf dem Crystal liegt: So setzt und schlägt man, ohne die Maus dazwischen zu
    * bewegen. Null: Von hier geht das nicht.
    */
   public static BlockHitResult crown(BlockPos b, Vec3 eye, boolean entities) {
      Vec3 mid = Vec3.atCenterOf(b).add(0.0, 0.5, 0.0);
      BlockHitResult best = null;
      double near = Double.MAX_VALUE;
      if (eye.y - mid.y < 0.05) {
         return null;
      }

      for (double[] g : FACE) {
         double fx = off(b, 1, g[0]), fz = off(b, 9, g[1]);
         Vec3 p = mid.add(fx, 0.0, fz);
         double w = Rot.angleTo(p) + 25.0 * Math.max(Math.abs(fx), Math.abs(fz));
         if (w < near && p.distanceTo(eye) <= mc.player.blockInteractionRange() && over(b, eye, p)) {
            BlockHitResult h = mc.level.clip(new ClipContext(eye, beyond(eye, p), Block.OUTLINE, Fluid.NONE, mc.player));
            if (h.getType() == Type.BLOCK && h.getBlockPos().equals(b) && h.getDirection() == Direction.UP && (!entities || open(p, null))) {
               near = w;
               best = new BlockHitResult(p, Direction.UP, b, false);
            }
         }
      }

      return best;
   }

   /** Die Stelle an diesem Wesen, die man mit der kleinsten Drehung wirklich trifft. */
   public static Vec3 point(Entity e) {
      Vec3 eye = mc.player.getEyePosition();
      AABB b = e.getBoundingBox();
      Vec3 best = null;
      double near = Double.MAX_VALUE;
      BlockPos id = new BlockPos(e.getId(), 0, 0);
      double ox = off(id, 0, 0.0) * 0.5, oy = off(id, 1, 0.0) * 0.5, oz = off(id, 2, 0.0) * 0.5;

      for (double x = 0.12; x < 1.0; x += 0.19) {
         for (double y = 0.12; y < 1.0; y += 0.19) {
            for (double z = 0.12; z < 1.0; z += 0.19) {
               Vec3 p = new Vec3(b.minX + b.getXsize() * (x + ox), b.minY + b.getYsize() * (y + oy), b.minZ + b.getZsize() * (z + oz));
               // Lieber zur Mitte: am Rand rutscht der Blick beim Laufen leicht ab
               double w = Rot.angleTo(p) + 40.0 * Math.max(Math.abs(x - 0.5), Math.max(Math.abs(y - 0.5), Math.abs(z - 0.5)));
               if (w < near) {
                  Vec3 in = b.contains(eye) ? eye : b.clip(eye, p).orElse(p);
                  if (in.distanceTo(eye) <= mc.player.entityInteractionRange() - 0.02 && !blockedLook(in) && open(in, e)) {
                     near = w;
                     best = p;
                  }
               }
            }
         }
      }

      return best;
   }

   public static BlockHitResult legitHit(BlockPos var0, boolean entities) {
      return legitHit(var0, entities, mc.player.getEyePosition());
   }

   /** Dasselbe, aber von einer anderen Augenhöhe aus gerechnet, zum Beispiel oben im Sprung. */
   public static BlockHitResult legitHit(BlockPos var0, boolean entities, Vec3 var1) {
      return legitHit(var0, entities, var1, mc.player.blockInteractionRange());
   }

   public static BlockHitResult legitHit(BlockPos var0, boolean entities, Vec3 var1, double var2) {
      // Schaut nur ein schmaler Rand heraus, kann der Versatz genau daneben liegen: dann ohne
      BlockHitResult h = legitHit(var0, entities, var1, var2, false);
      return h != null ? h : legitHit(var0, entities, var1, var2, true);
   }

   private static AABB shade;

   /** Dasselbe für gleich: von da, wo meine Augen dann sind, und an ihm vorbei, wo er dann steht. */
   public static BlockHitResult legitHit(BlockPos b, Vec3 eye, AABB other) {
      shade = other;
      BlockHitResult h = legitHit(b, false, eye);
      shade = null;
      return h;
   }

   private static boolean shaded(Vec3 eye, Vec3 to) {
      return shade != null && (shade.contains(eye) || shade.clip(eye, to).isPresent());
   }

   private static BlockHitResult legitHit(BlockPos var0, boolean entities, Vec3 var1, double var2, boolean exact) {
      if (!state(var0).canBeReplaced()) {
         return null;
      }

      BlockHitResult var4 = null;
      double var5 = Double.MAX_VALUE;
      net.minecraft.world.phys.shapes.VoxelShape soft = state(var0).isAir() ? null : state(var0).getShape(mc.level, var0);
      if (soft != null && !soft.isEmpty()) {
         // Gras und Ähnliches: draufklicken ersetzt es
         Vec3 mid = soft.bounds().getCenter().add(var0.getX(), var0.getY(), var0.getZ());
         BlockHitResult h = mc.level.clip(new ClipContext(var1, mid.add(mid.subtract(var1).normalize().scale(0.3)), Block.OUTLINE, Fluid.NONE, mc.player));
         return h.getType() == Type.BLOCK && h.getBlockPos().equals(var0) && h.getLocation().distanceTo(var1) <= var2 && (!entities || open(h.getLocation(), null)) ? h : null;
      }

      for (Direction var10 : Direction.values()) {
         BlockPos var11 = var0.relative(var10);
         BlockState var12 = state(var11);
         if (!var12.canBeReplaced() && !var12.getShape(mc.level, var11).isEmpty()) {
            Direction var13 = var10.getOpposite();
            Vec3 var14 = Vec3.atCenterOf(var0).add(var10.getStepX() * 0.5, var10.getStepY() * 0.5, var10.getStepZ() * 0.5);
            if (!(var1.subtract(var14).dot(Vec3.atLowerCornerOf(var13.getUnitVec3i())) <= 0.01)) {
               for (double[] g : FACE) {
                  double[] var18 = exact ? g : new double[]{off(var0, var10.ordinal(), g[0]), off(var0, var10.ordinal() + 8, g[1])};
                  Vec3 var19 = switch (var10.getAxis()) {
                     case X -> var14.add(0.0, var18[0], var18[1]);
                     case Y -> var14.add(var18[0], 0.0, var18[1]);
                     case Z -> var14.add(var18[0], var18[1], 0.0);
                  };
                  if (!(var19.distanceTo(var1) > var2)) {
                     BlockHitResult var20 = mc.level
                        .clip(new ClipContext(var1, beyond(var1, var19), Block.OUTLINE, Fluid.NONE, mc.player));
                     if (var20.getType() == Type.BLOCK && var20.getBlockPos().equals(var11) && var20.getDirection() == var13 && !shaded(var1, var19) && (!entities || open(var19, null))) {
                        double var21 = var19.distanceToSqr(var1);
                        if (var21 < var5) {
                           var5 = var21;
                           var4 = new BlockHitResult(var19, var13, var11, false);
                        }
                        break;
                     }
                  }
               }
            }
         }
      }

      return var4;
   }

   /** Wo ich von Hand rechtsklicken würde, damit hier ein Block hinkommt: eine Fläche, die ich sehe, mit möglichst wenig Drehung. */
   public static BlockHitResult handHit(BlockPos b, boolean entities) {
      BlockHitResult h = handHit(b, entities, false);
      return h != null ? h : handHit(b, entities, true);
   }

   private static BlockHitResult handHit(BlockPos b, boolean entities, boolean exact) {
      Vec3 eye = mc.player.getEyePosition();
      double most = mc.player.blockInteractionRange(), near = Double.MAX_VALUE;
      BlockHitResult best = null;
      if (!state(b).canBeReplaced() || !state(b).isAir() && !state(b).getShape(mc.level, b).isEmpty()) {
         return legitHit(b, entities);
      }

      for (Direction d : Direction.values()) {
         BlockPos on = b.relative(d);
         BlockState s = state(on);
         Direction side = d.getOpposite();
         Vec3 mid = Vec3.atCenterOf(b).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
         if (s.canBeReplaced() || s.getShape(mc.level, on).isEmpty() || eye.subtract(mid).dot(Vec3.atLowerCornerOf(side.getUnitVec3i())) <= 0.01) {
            continue;
         }

         boolean opens = opens(on, s);

         for (double[] g : FACE) {
            double u = exact ? g[0] : off(b, d.ordinal(), g[0]), v = exact ? g[1] : off(b, d.ordinal() + 8, g[1]);
            Vec3 p = switch (d.getAxis()) {
               case X -> mid.add(0.0, u, v);
               case Y -> mid.add(u, 0.0, v);
               case Z -> mid.add(u, v, 0.0);
            };
            // Wenig drehen, aber nicht ganz am Rand. Truhen, Türen und so etwas nur, wenn es nichts anderes gibt
            double w = Rot.angleTo(p) + 25.0 * Math.max(Math.abs(u), Math.abs(v)) + (opens ? 1000.0 : 0.0);
            if (w < near && p.distanceTo(eye) <= most) {
               BlockHitResult h = mc.level.clip(new ClipContext(eye, beyond(eye, p), Block.OUTLINE, Fluid.NONE, mc.player));
               if (h.getType() == Type.BLOCK && h.getBlockPos().equals(on) && h.getDirection() == side && (!entities || open(p, null))) {
                  near = w;
                  best = new BlockHitResult(p, side, on, false);
               }
            }
         }
      }

      return best;
   }

   /** Macht ein Rechtsklick auf diesen Block etwas anderes, als dort einen Block hinzusetzen? */
   public static boolean opens(BlockPos p, BlockState s) {
      net.minecraft.world.level.block.Block b = s.getBlock();
      return b instanceof net.minecraft.world.level.block.RespawnAnchorBlock
         || b instanceof net.minecraft.world.level.block.BedBlock
         || b instanceof net.minecraft.world.level.block.DoorBlock
         || b instanceof net.minecraft.world.level.block.TrapDoorBlock
         || b instanceof net.minecraft.world.level.block.FenceGateBlock
         || b instanceof net.minecraft.world.level.block.LeverBlock
         || b instanceof net.minecraft.world.level.block.ButtonBlock
         || s.getMenuProvider(mc.level, p) != null;
   }

   public static boolean free(BlockPos var0) {
      return free(var0, null);
   }

   /** Ist hier Platz für einen Block? skip zählt nicht mit. */
   public static boolean free(BlockPos p, Entity skip) {
      return mc.level.getEntities((Entity)null, new AABB(p), e -> e != skip && !e.isSpectator() && !(e instanceof ItemEntity)).isEmpty();
   }

   /** Von meinem Auge bis zur nächsten Stelle dieses Felds. */
   public static double distanceTo(BlockPos p) {
      return closest(new AABB(p)).distanceTo(mc.player.getEyePosition());
   }

   public static EndCrystal crystalOn(BlockPos var0) {
      for (Entity var2 : mc.level.entitiesForRendering()) {
         if (var2 instanceof EndCrystal var3 && var3.isAlive() && var3.blockPosition().equals(var0.above())) {
            return var3;
         }
      }

      return null;
   }

   public static boolean crystalBase(BlockPos var0) {
      BlockState var1 = state(var0);
      return var1.is(Blocks.OBSIDIAN) || var1.is(Blocks.BEDROCK);
   }

   public static boolean canPlaceCrystal(BlockPos var0) {
      BlockPos var1 = var0.above();
      return crystalBase(var0)
         && state(var1).isAir()
         && mc.level.getEntities((Entity)null, new AABB(var1).expandTowards(0.0, 1.0, 0.0), var0x -> !var0x.isSpectator()).isEmpty();
   }

   public static boolean breakable(BlockPos var0) {
      Vec3 var1 = Vec3.atCenterOf(var0).add(0.0, 0.5, 0.0);
      return closest(new AABB(var1.x - 1.0, var1.y, var1.z - 1.0, var1.x + 1.0, var1.y + 2.0, var1.z + 1.0)).distanceTo(mc.player.getEyePosition())
         <= mc.player.entityInteractionRange() - 0.05;
   }

   /** Klick auf die Oberseite, fast nie genau in die Mitte. */
   public static BlockHitResult top(BlockPos var0) {
      return new BlockHitResult(near(var0, 0.5), Direction.UP, var0, false);
   }

   /** Fast die Mitte dieses Blocks, um so viel höher. Bei jedem Block etwas anders. */
   public static Vec3 near(BlockPos b, double up) {
      return Vec3.atCenterOf(b).add(off(b, 1, 0.0), up, off(b, 3, 0.0));
   }

   private record Later(long tick, Runnable run, methodclient.core.Module owner, int slot) {
   }
}
