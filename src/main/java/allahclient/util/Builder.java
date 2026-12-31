package allahclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class Builder {
   private Builder() {
   }

   public static Builder.Result place(BlockPos p, int slot, boolean rotate, double speed, double range) {
      return place(p, slot, rotate, speed, range, false);
   }

   public static Builder.Result place(BlockPos p, int slot, boolean rotate, double speed, double range, boolean legit) {
      return place(p, slot, rotate, speed, range, legit, 8.0);
   }

   public static Builder.Result place(BlockPos p, int slot, boolean rotate, double speed, double range, boolean legit, double tolerance) {
      return place(p, slot, rotate, speed, range, legit, tolerance, null);
   }

   /** skip: Dieses Wesen ist nicht im Weg, das hat der Aufrufer schon geprüft. */
   public static Builder.Result place(BlockPos p, int slot, boolean rotate, double speed, double range, boolean legit, double tolerance, Entity skip) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (legit) {
         rotate = true;
         range = Math.min(range, player.blockInteractionRange());
      }

      BlockHitResult seen = rotate ? hand(p) : null;
      BlockHitResult hit = seen != null ? seen : legit ? null : Act.placeHit(p);
      if (hit != null && Act.free(p, skip) && !(hit.getLocation().distanceTo(player.getEyePosition()) > range)) {
         if (rotate) {
            Vec3 v = hit.getLocation();
            Rot.look(() -> v, speed, 0.0, 20);
            // Den Block schon beim Hinschauen in die Hand nehmen. Er zählt erst im nächsten Tick, so lange bleibt der Blick hier
            Inv.select(slot);
            if (Inv.changed()) {
               return Builder.Result.WAIT;
            }

            if (seen != null) {
               // Erst klicken, wenn das Fadenkreuz wirklich dort ist, und dann genau da, wo es hinzeigt
               hit = Act.aimed(p, false);
               if (hit == null) {
                  return Builder.Result.WAIT;
               }
            } else if (Rot.angleTo(v) > tolerance) {
               return Builder.Result.WAIT;
            }

            if (Act.wary() && !Act.known(hit)) {
               // Auf diesem Block bleiben, bis auch der Server den Blick kennt. Sonst springt die Kamera jeden Tick zum nächsten
               return Builder.Result.WAIT;
            }
         }

         Inv.select(slot);
         return Act.use(hit, InteractionHand.MAIN_HAND) ? Builder.Result.PLACED : skip != null && !Act.free(p) ? Builder.Result.SENT : Builder.Result.NO;
      } else {
         return Builder.Result.NO;
      }
   }

   /** Wo man für diesen Block von Hand rechtsklicken würde. Am liebsten an einem Wesen vorbei. */
   private static BlockHitResult hand(BlockPos p) {
      BlockHitResult h = Act.handHit(p, true);
      return h != null ? h : Act.handHit(p, false);
   }

   /** Schon zu der Stelle schwenken, an der der nächste Block angeklickt wird. Falsch: Hier geht es gerade nicht. */
   public static boolean aim(BlockPos p, double speed, double range, boolean legit) {
      BlockHitResult h = hand(p);
      if (h == null && !legit) {
         h = Act.placeHit(p);
      }

      if (h == null || h.getLocation().distanceTo(Minecraft.getInstance().player.getEyePosition()) > range) {
         return false;
      }

      Vec3 v = h.getLocation();
      Rot.look(() -> v, speed, 0.0, 20);
      return true;
   }

   public static BlockPos[] around(BlockPos p) {
      return new BlockPos[]{p.relative(Direction.NORTH), p.relative(Direction.EAST), p.relative(Direction.SOUTH), p.relative(Direction.WEST)};
   }

   public enum Result {
      PLACED,
      /** Geklickt, aber im eigenen Bild stand das Wesen noch da. */
      SENT,
      WAIT,
      NO;
   }
}
