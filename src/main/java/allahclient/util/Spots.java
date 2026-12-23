package allahclient.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Spots {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Map<Integer, Spots.Track> tracks = new HashMap<>();
   static Vec3 walk = Vec3.ZERO;

   private Spots() {
   }

   public static double floor(AABB var0) {
      int var1 = Mth.floor(var0.minX + 1.0E-4);
      int var2 = Mth.floor(var0.maxX - 1.0E-4);
      int var3 = Mth.floor(var0.minZ + 1.0E-4);
      int var4 = Mth.floor(var0.maxZ - 1.0E-4);
      int var5 = Mth.floor(var0.minY + 0.5);
      MutableBlockPos var6 = new MutableBlockPos();

      for (int var7 = 0; var7 < 12; var5--) {
         double var8 = Double.NEGATIVE_INFINITY;

         for (int var10 = var1; var10 <= var2; var10++) {
            for (int var11 = var3; var11 <= var4; var11++) {
               var6.set(var10, var5, var11);
               VoxelShape var12 = mc.level.getBlockState(var6).getCollisionShape(mc.level, var6);
               if (!var12.isEmpty()) {
                  double var13 = var5 + var12.max(Axis.Y);
                  if (var13 <= var0.minY + 0.51 && var13 > var8) {
                     var8 = var13;
                  }
               }
            }
         }

         if (var8 > Double.NEGATIVE_INFINITY) {
            return var8;
         }

         var7++;
      }

      return var0.minY - 12.0;
   }

   public static double floor(LivingEntity var0) {
      return floor(var0.getBoundingBox());
   }

   public static BlockPos support(AABB var0) {
      double var1 = floor(var0);
      int var3 = Mth.floor(var1 - 0.001);
      int var4 = Mth.floor(var0.minX + 1.0E-4);
      int var5 = Mth.floor(var0.maxX - 1.0E-4);
      int var6 = Mth.floor(var0.minZ + 1.0E-4);
      int var7 = Mth.floor(var0.maxZ - 1.0E-4);
      Vec3 var8 = var0.getCenter();
      BlockPos var9 = BlockPos.containing(var8.x, var3, var8.z);
      double var10 = Double.MAX_VALUE;

      for (int var12 = var4; var12 <= var5; var12++) {
         for (int var13 = var6; var13 <= var7; var13++) {
            BlockPos var14 = new BlockPos(var12, var3, var13);
            if (!mc.level.getBlockState(var14).getCollisionShape(mc.level, var14).isEmpty()) {
               double var15 = (var12 + 0.5 - var8.x) * (var12 + 0.5 - var8.x) + (var13 + 0.5 - var8.z) * (var13 + 0.5 - var8.z);
               if (var15 < var10) {
                  var10 = var15;
                  var9 = var14;
               }
            }
         }
      }

      return var9;
   }

   private static Vec3 target(LivingEntity var0) {
      InterpolationHandler var1 = var0.getInterpolation();
      return var1 != null && var1.hasActiveInterpolation() ? Compat.target(var1) : var0.position();
   }

   public static void tick() {
      if (mc.level != null && mc.player != null) {
         long var0 = mc.level.getGameTime();

         for (Entity var3 : mc.level.entitiesForRendering()) {
            if (var3 instanceof LivingEntity var4 && var4 != mc.player && !(var4.distanceToSqr(mc.player) > 1024.0)) {
               Spots.Track var5 = tracks.computeIfAbsent(var4.getId(), var0x -> new Spots.Track());
               Vec3 var6 = target(var4);
               Vec3 var7 = var4.getDeltaMovement();
               if (var5.ground && !var4.onGround() && var5.last != null && var6.y > var5.last.y) {
                  var5.jump = var0;
               }

               var5.ground = var4.onGround();
               if (var5.last == null) {
                  var5.last = var6;
                  var5.tick = var0;
                  var5.clientVel = var7;
               } else {
                  boolean var8 = var7.distanceToSqr(var5.clientVel) > 0.0025;
                  var5.clientVel = var7;
                  if (var6.distanceToSqr(var5.last) > 1.0E-8) {
                     long var9 = Math.max(1L, var0 - var5.tick);
                     var5.vel = var8 ? var7 : (var9 <= 6L ? var6.subtract(var5.last).scale(1.0 / var9) : Vec3.ZERO);
                     var5.last = var6;
                     var5.tick = var0;
                  } else if (var8) {
                     var5.vel = var7;
                     var5.last = var6;
                     var5.tick = var0;
                  }
               }
            }
         }

         if (tracks.size() > 256) {
            tracks.keySet().removeIf(var0x -> mc.level.getEntity(var0x) == null);
         }
      } else {
         tracks.clear();
      }
   }

   public static Spots.State server(LivingEntity var0, int var1) {
      Vec3 var2 = target(var0);
      Spots.Track var3 = tracks.get(var0.getId());
      if (frozen(var0)) {
         return new Spots.State(var2, Vec3.ZERO);
      } else if (var3 != null && var3.last != null && mc.level != null) {
         long old = mc.level.getGameTime() - var3.tick;
         // Alte Meldungen nicht zu weit fortschreiben. Wer weiter vorausschaut, will aber die ganze Flugbahn
         int var4 = (int)(var1 <= 8 ? Math.min(8L, old + var1) : Math.min(8L, old) + var1);
         return var4 > 0 && !(var3.vel.lengthSqr() < 1.0E-6)
            ? fly(var0.getBoundingBox().move(var2.subtract(var0.position())), var2, var3.vel, var4)
            : new Spots.State(var2, var3.vel);
      } else {
         return new Spots.State(var2, var0.getDeltaMovement());
      }
   }

   public static Vec3 now(LivingEntity var0) {
      return server(var0, 0).pos();
   }

   public static Vec3 now(LivingEntity var0, int var1) {
      return server(var0, var1).pos();
   }

   public static AABB box(LivingEntity var0) {
      return var0.getBoundingBox().move(now(var0).subtract(var0.position()));
   }

   /** Ticks, bis der Server etwas von mir mitbekommt. */
   public static int lag() {
      PlayerInfo i = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
      return i == null ? 1 : Math.min(6, 1 + (int)Math.ceil(i.getLatency() / 50.0));
   }

   /** Steht oder fliegt gleich jemand in diesem Platz? Dann würde der Server den Block ablehnen und er verschwindet wieder. */
   public static boolean coming(BlockPos p) {
      AABB b = new AABB(p);
      int n = lag() + 1;

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof LivingEntity l && l.isAlive() && !l.isSpectator() && l.distanceToSqr(Vec3.atCenterOf(p)) < 64.0) {
            Vec3 v = l.getDeltaMovement();

            for (int k = 0; k <= n; k++) {
               Vec3 to = l == mc.player ? v.multiply(k, 0.0, k) : now(l, k).subtract(l.position());
               if (l.getBoundingBox().inflate(0.05, 0.0, 0.05).move(to).intersects(b)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean frozen(LivingEntity var0) {
      return var0 instanceof Mob var1 && var1.isNoAi();
   }

   public static Vec3 predict(LivingEntity var0, int var1, double var2, double var4) {
      return state(var0, var1, var2, var4).pos();
   }

   static Vec3 input(LivingEntity var0) {
      Vec3 var1 = server(var0, 0).vel();
      double var2 = Math.sqrt(var1.x * var1.x + var1.z * var1.z);
      return !frozen(var0) && !(var2 < 0.02) ? new Vec3(var1.x / var2 * 0.02, 0.0, var1.z / var2 * 0.02) : Vec3.ZERO;
   }

   public static List<Spots.State> path(LivingEntity var0, int var1, double var2, double var4) {
      ArrayList var6 = new ArrayList();
      Spots.State var7 = state(var0, 0, var2, var4);
      walk = input(var0);
      AABB var8 = var0.getBoundingBox().move(var7.pos().subtract(var0.position()));

      for (int var9 = 0; var9 < var1; var9++) {
         var7 = frozen(var0)
            ? var7
            : fly(var8.move(var7.pos().subtract(var8.getCenter().subtract(0.0, var8.getYsize() / 2.0, 0.0))), var7.pos(), var7.vel(), 1);
         var6.add(var7);
      }

      walk = Vec3.ZERO;
      return var6;
   }

   private static float hitYaw;
   private static long hitTick = -100L;

   /** Der Rückstoß geht dahin, wohin ich beim Schlag geschaut habe, auch wenn ich mich danach schon wegdrehe. */
   public static void struck() {
      hitYaw = mc.player.getYRot();
      hitTick = Inv.now();
   }

   public static Spots.State state(LivingEntity var0, int var1, double var2, double var4) {
      Spots.State var6 = server(var0, 0);
      Vec3 var7 = var6.pos();
      Vec3 var8 = var6.vel();
      if (frozen(var0)) {
         return new Spots.State(var7, Vec3.ZERO);
      }

      AABB var9 = var0.getBoundingBox().move(var7.subtract(var0.position()));
      double var10 = 1.0 - kbRes(var0);
      boolean var12 = var0.onGround() || var0.getY() - floor(var9) < 0.05;
      if (var2 > 0.0 && var10 > 0.0) {
         if (!var12 && var0 instanceof Player) {
            var8 = new Vec3(var8.x, leap(var0, 0), var8.z);
         }

         var8 = knockback(var8, var2 * var10, mc.player.getX() - var0.getX(), mc.player.getZ() - var0.getZ(), var12);
         if (var4 > 0.0) {
            float var13 = (Inv.now() - hitTick <= 5L ? hitYaw : mc.player.getYRot()) * (float) (Math.PI / 180.0);
            var8 = knockback(var8, var4 * var10, Mth.sin(var13), -Mth.cos(var13), var12);
         }
      }

      walk = input(var0);

      try {
         return fly(var9, var7, var8, var1);
      } finally {
         walk = Vec3.ZERO;
      }
   }

   public static Spots.State fly(AABB var0, Vec3 var1, Vec3 var2, int var3) {
      Vec3 var4 = var1;

      for (int var5 = 0; var5 < var3; var5++) {
         double var6 = floor(var0.move(var4.subtract(var0.getCenter().subtract(0.0, var0.getYsize() / 2.0, 0.0))));
         boolean var8 = var4.y <= var6 + 0.001;
         if (Minecraft.getInstance().level != null) {
            AABB var9 = var0.move(var4.subtract(var0.getCenter().subtract(0.0, var0.getYsize() / 2.0, 0.0))).deflate(0.001).move(0.0, 0.02, 0.0);
            if (var2.x != 0.0 && !Minecraft.getInstance().level.noCollision(var9.move(var2.x, 0.0, 0.0))) {
               var2 = new Vec3(0.0, var2.y, var2.z);
            }

            if (var2.z != 0.0 && !Minecraft.getInstance().level.noCollision(var9.move(var2.x, 0.0, var2.z))) {
               var2 = new Vec3(var2.x, var2.y, 0.0);
            }
         }

         var2 = var2.add(var8 ? walk.scale(5.0) : walk);
         if (var2.y > 0.0 && Minecraft.getInstance().level != null) {
            // Decke über ihm: nur bis dahin, dann fällt er
            AABB me = var0.move(var4.subtract(var0.getCenter().subtract(0.0, var0.getYsize() / 2.0, 0.0))).deflate(0.001);
            double up = var2.y;

            for (int k = 0; k < 5 && !Minecraft.getInstance().level.noCollision(me.move(0.0, up, 0.0)); k++) {
               up = k == 4 ? 0.0 : up / 2.0;
            }

            if (up < var2.y) {
               var4 = var4.add(0.0, up, 0.0);
               var2 = new Vec3(var2.x, 0.0, var2.z);
            }
         }

         Vec3 var15 = var4.add(var2);
         // Boden von der alten Höhe aus suchen: im schnellen Fall läge er sonst schon über den Füßen und er fiele hindurch
         double var10 = floor(var0.move(new Vec3(var15.x, Math.max(var15.y, var4.y), var15.z).subtract(var0.getCenter().subtract(0.0, var0.getYsize() / 2.0, 0.0))));
         double var12 = var8 ? 0.546 : 0.91;
         if (var15.y <= var10 && var2.y <= 0.0) {
            var15 = new Vec3(var15.x, var10, var15.z);
            var2 = new Vec3(var2.x * var12, 0.0, var2.z * var12);
         } else {
            var2 = new Vec3(var2.x * var12, (var2.y - 0.08) * 0.98, var2.z * var12);
         }

         var4 = var15;
      }

      return new Spots.State(var4, var2);
   }

   public static Spots.State blast(LivingEntity var0, Vec3 var1, Vec3 var2, Vec3 var3, float var4, int var5) {
      return blast(var0, var1, var2, var3, var4, var5, null);
   }

   public static Spots.State blast(LivingEntity var0, Vec3 var1, Vec3 var2, Vec3 var3, float var4, int var5, BlockPos var6) {
      if (frozen(var0)) {
         return new Spots.State(var1, Vec3.ZERO);
      }

      AABB var7 = var0.getBoundingBox().move(var1.subtract(var0.position()));
      double var8 = var1.distanceTo(var3) / (var4 * 2.0F);
      Vec3 var10 = new Vec3(var1.x - var3.x, var1.y + var0.getEyeHeight() - var3.y, var1.z - var3.z);
      if (var8 < 1.0 && var10.lengthSqr() > 1.0E-6) {
         double var11 = Dmg.exposure(var3, var7, var6);
         double var13 = 1.0 - Compat.clamp(var0.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0);
         var2 = var2.add(var10.normalize().scale((1.0 - var8) * var11 * var13));
      }

      return fly(var7, var1, var2, var5);
   }

   /**
    * Mit wie viel Schwung nach oben fliegt er los, wenn ihn mein Schlag in n Ticks trifft?
    * Der Server hebt nur an, wer am Boden steht. In der Luft bleibt der Schwung, den er schon hat.
    */
   public static double lift(LivingEntity e, int n, double extra) {
      Spots.State s = server(e, n);
      AABB b = e.getBoundingBox().move(s.pos().subtract(e.position()));
      double free = 1.0 - kbRes(e);
      if (s.vel().y <= 0.0 && s.pos().y - floor(b) < 0.05) {
         return hop(e, extra);
      }

      return e instanceof Player ? leap(e, n) : s.vel().y;
   }

   /** Der Schwung nach oben, wenn er beim Schlag am Boden steht. */
   public static double hop(LivingEntity e, double extra) {
      double free = 1.0 - kbRes(e), y = 0.4 * free;
      return extra > 0.0 ? Math.min(0.4, y / 2.0 + extra * free) : y;
   }

   /** Bei Spielern merkt sich der Server vom letzten Absprung den Schwung nach oben, er wird nur langsam kleiner. */
   private static double leap(LivingEntity e, int n) {
      Spots.Track t = tracks.get(e.getId());
      return t == null || t.jump < 0L ? 0.0 : 0.42 * Math.pow(0.98, mc.level.getGameTime() - t.jump + n);
   }

   public static double kbRes(LivingEntity var0) {
      double var1 = 0.0;

      for (EquipmentSlot var6 : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         var1 += Inv.attribute(var0.getItemBySlot(var6), var6, Attributes.KNOCKBACK_RESISTANCE);
      }

      return Compat.clamp(Math.max(var0.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), var1), 0.0, 1.0);
   }

   public static Vec3 knockback(Vec3 var0, double var1, double var3, double var5, boolean var7) {
      Vec3 var8 = new Vec3(var3, 0.0, var5);
      if (!(var8.lengthSqr() < 1.0E-6) && !(var1 <= 0.0)) {
         var8 = var8.normalize().scale(var1);
         return new Vec3(var0.x / 2.0 - var8.x, var7 ? Math.min(0.4, var0.y / 2.0 + var1) : var0.y, var0.z / 2.0 - var8.z);
      } else {
         return var0;
      }
   }

   public static double extraKnock() {
      if (mc.player == null) {
         return 0.0;
      }

      int var0 = (mc.player.isSprinting() ? 1 : 0) + Inv.enchant(mc.player.getMainHandItem(), Enchantments.KNOCKBACK);
      return var0 * 0.5;
   }

   public record State(Vec3 pos, Vec3 vel) {
   }

   private static final class Track {
      Vec3 last;
      long tick;
      long jump = -1L;
      boolean ground;
      Vec3 vel = Vec3.ZERO;
      Vec3 clientVel = Vec3.ZERO;
   }
}
