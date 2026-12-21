package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.modules.Movement;
import allahclient.modules.Pvp;
import allahclient.modules.World;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class PlayerEntityMixin {
   private boolean allah$me() {
      Minecraft mc = Minecraft.getInstance();
      return mc != null && (Object)this == mc.player;
   }

   @ModifyReturnValue(method = "isStayingOnGroundSurface", at = @At("RETURN"))
   private boolean allah$edge(boolean v) {
      if (!v && this.allah$me()) {
         World.Scaffold s = Modules.get(World.Scaffold.class);
         return Modules.active(Movement.SafeWalk.class) || s != null && s.active() && s.safe();
      } else {
         return v;
      }
   }

   @ModifyReturnValue(method = "entityInteractionRange", at = @At("RETURN"))
   private double allah$reach(double v) {
      return this.allah$me() ? Pvp.Reach.entity(v) : v;
   }

   @ModifyReturnValue(method = "blockInteractionRange", at = @At("RETURN"))
   private double allah$blockReach(double v) {
      return this.allah$me() ? Pvp.Reach.block(v) : v;
   }

   @ModifyReturnValue(method = "isPushedByFluid", at = @At("RETURN"))
   private boolean allah$current(boolean v) {
      return v && (!this.allah$me() || !Movement.NoPush.water());
   }

   @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
   private float allah$mining(float v, BlockState s) {
      return this.allah$me() ? v * World.FastBreak.factor() : v;
   }
}
