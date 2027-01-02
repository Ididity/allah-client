package methodclient.util;

import methodclient.core.Modules;
import methodclient.modules.Client;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Schlägt zufällig etwas später, aber nur so lange der Treffer (oder Crit) dabei sicher bleibt. */
public final class Human {
   private static final Minecraft mc = Minecraft.getInstance();
   public static final int FREE = 99;
   private static final int LOOK = 6;

   private Human() {
   }

   private static Client.Timing cfg() {
      Client.Timing t = Modules.get(Client.Timing.class);
      return t != null && t.active() ? t : null;
   }

   /** Zufällige Ticks von 0 bis zur Einstellung, die Mitte am häufigsten. */
   private static int roll(int most) {
      Client.Timing t = cfg();
      if (t == null) {
         return 0;
      }

      ThreadLocalRandom r = ThreadLocalRandom.current();
      return (int)Math.round((r.nextDouble() + r.nextDouble()) / 2.0 * Math.min(most, t.most.i()));
   }

   /** Wie oft eine Drehung von selbst nicht zu Ende geht, von 0 bis 1. */
   static double lazy() {
      Client.Timing t = cfg();
      return t != null && t.lazy.value ? t.often.get() / 100.0 : 0.0;
   }

   /** Eine feste Pause plus Zufall. */
   public static int pause(int base) {
      return base + roll(FREE);
   }

   /** Um diese Pause herum: mal etwas kürzer, mal etwas länger, im Schnitt genau so lang. */
   public static int around(int base) {
      if (base <= 0 || cfg() == null) {
         return base;
      }

      ThreadLocalRandom r = ThreadLocalRandom.current();
      return (int)(base * (0.65 + 0.35 * (r.nextDouble() + r.nextDouble())) + r.nextDouble());
   }

   /** Nur der Zufall, höchstens so viele Ticks wie noch sicher sind. */
   public static int extra(int slack) {
      return Math.min(roll(FREE), Math.max(0, slack));
   }

   /** Schwankt um 1, im Schnitt bleibt es gleich schnell. */
   public static double wobble() {
      return cfg() == null ? 1.0 : 0.55 + 0.9 * ThreadLocalRandom.current().nextDouble();
   }

   /** So viele Ticks fällt man noch, bevor man landet. Danach wäre es kein Crit mehr. */
   public static int fallSlack() {
      double vy = mc.player.getDeltaMovement().y;
      double vx = mc.player.getDeltaMovement().x;
      double vz = mc.player.getDeltaMovement().z;
      AABB box = mc.player.getBoundingBox();

      for (int k = 0; k < LOOK; k++) {
         if (!mc.level.noCollision(mc.player, box.expandTowards(0.0, vy, 0.0)) || !mc.level.noCollision(mc.player, box.expandTowards(vx, vy, vz))) {
            return k;
         }

         box = box.move(vx, vy, vz);
         vy = (vy - 0.08) * 0.98;
      }

      return LOOK;
   }

   /** So viele Ticks bleibt das Ziel noch in Reichweite, wenn beide sich weiter bewegen wie jetzt. */
   public static int reachSlack(Entity e, double range) {
      Vec3 eye = mc.player.getEyePosition();
      Vec3 v = mc.player.getDeltaMovement();

      for (int k = 1; k <= LOOK; k++) {
         eye = eye.add(v);
         if (!mc.player.onGround()) {
            v = new Vec3(v.x, (v.y - 0.08) * 0.98, v.z);
         }

         if (dist(eye, box(e, k)) > range - 0.1) {
            return k - 1;
         }
      }

      return LOOK;
   }

   /** Wie reachSlack, aber auch das Fadenkreuz muss draufbleiben, wenn die Maus sich weiter bewegt wie jetzt. */
   public static int aimSlack(Entity e, double range) {
      Vec3 eye = mc.player.getEyePosition();
      Vec3 v = mc.player.getDeltaMovement();
      float dy = mc.player.getYRot() - mc.player.yRotO;
      float dp = mc.player.getXRot() - mc.player.xRotO;

      for (int k = 1; k <= LOOK; k++) {
         eye = eye.add(v);
         AABB b = box(e, k).inflate(e.getPickRadius());
         Vec3 look = Vec3.directionFromRotation(mc.player.getXRot() + dp * k, mc.player.getYRot() + dy * k);
         if (dist(eye, b) > range - 0.1 || !b.contains(eye) && b.clip(eye, eye.add(look.scale(range + 1.0))).isEmpty()) {
            return k - 1;
         }
      }

      return LOOK;
   }

   /** Für normale Schläge: in Reichweite bleiben, und ein Crit soll einer bleiben. */
   public static int slack(Entity e, double range, boolean crit) {
      int s = reachSlack(e, range);
      return crit ? Math.min(s, fallSlack()) : s;
   }

   public static AABB box(Entity e, int ticks) {
      Vec3 move = e instanceof LivingEntity l ? Spots.now(l, ticks).subtract(l.position()) : e.getDeltaMovement().scale(ticks);
      return e.getBoundingBox().move(move);
   }

   public static double dist(Vec3 eye, AABB b) {
      return new Vec3(Compat.clamp(eye.x, b.minX, b.maxX), Compat.clamp(eye.y, b.minY, b.maxY), Compat.clamp(eye.z, b.minZ, b.maxZ)).distanceTo(eye);
   }

   private static Entity critted;
   private static long critTick = -100L;

   /** Bei jedem eigenen Schlag, kurz bevor er rausgeht. */
   public static void struck(Entity e, boolean crit) {
      critted = crit ? e : null;
      critTick = Inv.now();
   }

   /** Crit-Kette: Der letzte Schlag war schon ein Crit auf ihn und ist gerade erst her. Ab da wird perfekt geschlagen. */
   public static boolean chain(Entity e) {
      return e != null && e == critted && Inv.now() - critTick <= 30L;
   }

   private static Entity aimed;
   private static int since;

   /** Jeden Tick: Wie lange liegt das Fadenkreuz schon auf demselben Gegner? */
   public static void tick() {
      Entity e = mc.level != null && mc.hitResult instanceof EntityHitResult h ? h.getEntity() : null;
      since = e != null && e == aimed ? since + 1 : 0;
      aimed = e;
   }

   /** Hält einen Schlag ein paar Ticks zurück. Jeden Tick fragen, sobald er möglich wäre. */
   public static final class Gate {
      private int left = -1;
      private long last = -100L;

      /** slack = so viele Ticks wäre der Schlag danach noch sicher möglich. */
      public boolean go(int slack) {
         return this.go(slack, FREE);
      }

      public boolean go(int slack, int most) {
         long n = Inv.now();
         if (this.left < 0 || n - this.last > 4L) {
            this.left = roll(most);
         }

         this.last = n;
         if (this.left <= 0 || slack <= 0 || cfg() == null) {
            this.left = -1;
            return true;
         }

         this.left--;
         return false;
      }

      /** Wenn man selbst zielt: Bleibt das Fadenkreuz auf ihm, sofort. Sonst höchstens ein Tick später. */
      public boolean aimed(Entity e, int slack) {
         return e == aimed && since > 0 || this.go(slack, 1);
      }

      /** Bei Kombos: höchstens einen Tick am Stück und nur, wenn der nächste Tick genauso gut ist. */
      public boolean combo(boolean safe) {
         Client.Timing t = cfg();
         return t == null || !t.combos.value || this.go(safe ? 1 : 0, 1);
      }
   }
}
