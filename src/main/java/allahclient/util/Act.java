package allahclient.util;

import allahclient.AllahClient;
import allahclient.modules.Combat;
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

   private Act() {
   }

   public static boolean waiting() {
      return !LATER.isEmpty();
   }

   public static void flush() {
      if (!LATER.isEmpty()) {
         if (mc.player != null && mc.level != null && mc.gameMode != null) {
            ArrayList<Act.Later> var0 = new ArrayList<>();
            LATER.removeIf(var1 -> var1.tick() < Inv.now() && var0.add(var1));

            for (Act.Later var2 : var0) {
               try {
                  var2.run().run();
               } catch (RuntimeException var4) {
                  AllahClient.LOG.warn("Verzögerte Aktion fehlgeschlagen", var4);
               }
            }
         } else {
            LATER.clear();
         }
      }
   }

   private static void later(Runnable var0) {
      LATER.add(new Act.Later(Inv.now(), var0));
   }

   public static void defer(Entity var0) {
      deferred = true;
      later(() -> {
         if (var0.isAlive() && !var0.isRemoved() && var0.level() == mc.level) {
            replaying = true;

            try {
               attack(var0);
            } finally {
               replaying = false;
            }
         }
      });
   }

   public static void attack(Entity var0) {
      if (Inv.changed() && !replaying) {
         defer(var0);
         deferred = false;
      } else {
         deferred = false;
         mc.gameMode.attack(mc.player, var0);
         if (!deferred) {
            Compat.punch();
            Inv.used();
         }

         deferred = false;
      }
   }

   public static boolean use(BlockHitResult var0, InteractionHand var1) {
      if (Inv.changed()) {
         later(() -> use(var0, var1));
         return true;
      } else {
         InteractionResult var2 = mc.gameMode.useItemOn(mc.player, var1, var0);
         Inv.used();
         if (var2.consumesAction()) {
            Compat.swingUse(var1);
            return true;
         } else {
            return false;
         }
      }
   }

   public static void useItem(InteractionHand var0) {
      if (Inv.changed()) {
         later(() -> useItem(var0));
      } else {
         Inv.used();
         if (mc.gameMode.useItem(mc.player, var0).consumesAction()) {
            Compat.swingUse(var0);
         }
      }
   }

   public static void interact(Entity var0, InteractionHand var1) {
      if (Inv.changed()) {
         later(() -> {
            if (var0.isAlive() && !var0.isRemoved()) {
               interact(var0, var1);
            }
         });
      } else {
         Inv.used();
//#if >=26.0
         mc.gameMode.interact(mc.player, var0, new EntityHitResult(var0), var1);
//#else
         if (!mc.gameMode.interactAt(mc.player, var0, new EntityHitResult(var0), var1).consumesAction()) {
            mc.gameMode.interact(mc.player, var0, var1);
         }
//#endif
         Compat.swingUse(var1);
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
            Vec3 var10 = Vec3.atCenterOf(var0).add(var7.getStepX() * 0.5, var7.getStepY() * 0.5, var7.getStepZ() * 0.5);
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
      if (!state(var0).canBeReplaced()) {
         return null;
      }

      Vec3 var1 = mc.player.getEyePosition();
      double var2 = mc.player.blockInteractionRange();
      BlockHitResult var4 = null;
      double var5 = Double.MAX_VALUE;

      for (Direction var10 : Direction.values()) {
         BlockPos var11 = var0.relative(var10);
         BlockState var12 = state(var11);
         if (!var12.canBeReplaced() && !var12.getShape(mc.level, var11).isEmpty()) {
            Direction var13 = var10.getOpposite();
            Vec3 var14 = Vec3.atCenterOf(var0).add(var10.getStepX() * 0.5, var10.getStepY() * 0.5, var10.getStepZ() * 0.5);
            if (!(var1.subtract(var14).dot(Vec3.atLowerCornerOf(var13.getUnitVec3i())) <= 0.01)) {
               for (double[] var18 : FACE) {
                  Vec3 var19 = switch (var10.getAxis()) {
                     case X -> var14.add(0.0, var18[0], var18[1]);
                     case Y -> var14.add(var18[0], 0.0, var18[1]);
                     case Z -> var14.add(var18[0], var18[1], 0.0);
                  };
                  if (!(var19.distanceTo(var1) > var2)) {
                     BlockHitResult var20 = mc.level
                        .clip(new ClipContext(var1, var19.add(Vec3.atLowerCornerOf(var10.getUnitVec3i()).scale(0.05)), Block.OUTLINE, Fluid.NONE, mc.player));
                     if (var20.getType() == Type.BLOCK && var20.getBlockPos().equals(var11) && var20.getDirection() == var13) {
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

   public static boolean free(BlockPos var0) {
      return mc.level.getEntities((Entity)null, new AABB(var0), var0x -> !var0x.isSpectator() && !(var0x instanceof ItemEntity)).isEmpty();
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

   public static BlockHitResult top(BlockPos var0) {
      return new BlockHitResult(Vec3.atCenterOf(var0).add(0.0, 0.5, 0.0), Direction.UP, var0, false);
   }

   private record Later(long tick, Runnable run) {
   }
}
