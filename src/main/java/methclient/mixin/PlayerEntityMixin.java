package methclient.mixin;

import methclient.core.Modules;
import methclient.modules.Movement;
import methclient.modules.Pvp;
import methclient.modules.World;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class PlayerEntityMixin {
   private boolean meth$me() {
      Minecraft mc = Minecraft.getInstance();
      return mc != null && (Object)this == mc.player;
   }

   @ModifyReturnValue(method = "isStayingOnGroundSurface", at = @At("RETURN"))
   private boolean meth$edge(boolean v) {
      if (!v && this.meth$me()) {
         World.Scaffold s = Modules.get(World.Scaffold.class);
         return Modules.active(Movement.SafeWalk.class) || s != null && s.active() && s.safe();
      } else {
         return v;
      }
   }

   @ModifyReturnValue(method = "entityInteractionRange", at = @At("RETURN"))
   private double meth$reach(double v) {
      return this.meth$me() ? Pvp.Reach.entity(v) : v;
   }

   @ModifyReturnValue(method = "blockInteractionRange", at = @At("RETURN"))
   private double meth$blockReach(double v) {
      return this.meth$me() ? Pvp.Reach.block(v) : v;
   }

   @ModifyReturnValue(method = "isPushedByFluid", at = @At("RETURN"))
   private boolean meth$current(boolean v) {
      return v && (!this.meth$me() || !Movement.NoPush.water());
   }

   @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
   private float meth$mining(float v, BlockState s) {
      return this.meth$me() ? v * World.FastBreak.factor() : v;
   }
}
