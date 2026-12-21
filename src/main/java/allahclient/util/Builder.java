package allahclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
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
      LocalPlayer player = Minecraft.getInstance().player;
      if (legit) {
         rotate = true;
         range = Math.min(range, player.blockInteractionRange());
      }

      BlockHitResult hit = legit ? Act.legitHit(p) : Act.placeHit(p);
      if (hit != null && Act.free(p) && !(hit.getLocation().distanceTo(player.getEyePosition()) > range)) {
         if (rotate) {
            Vec3 v = hit.getLocation();
            Rot.look(() -> v, speed, 0.0, 20);
            if (Rot.angleTo(v) > tolerance) {
               return Builder.Result.WAIT;
            }
         }

         Inv.select(slot);
         return Act.use(hit, InteractionHand.MAIN_HAND) ? Builder.Result.PLACED : Builder.Result.NO;
      } else {
         return Builder.Result.NO;
      }
   }

   public static BlockPos[] around(BlockPos p) {
      return new BlockPos[]{p.relative(Direction.NORTH), p.relative(Direction.EAST), p.relative(Direction.SOUTH), p.relative(Direction.WEST)};
   }

   public enum Result {
      PLACED,
      WAIT,
      NO;
   }
}
