package methodclient.mixin;

import methodclient.core.Modules;
import methodclient.modules.Movement;
import methodclient.modules.Pvp;
import methodclient.modules.World;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class PlayerEntityMixin {
   private boolean method$me() {
      Minecraft mc = Minecraft.getInstance();
      return mc != null && (Object)this == mc.player;
   }

   @ModifyReturnValue(method = "isStayingOnGroundSurface", at = @At("RETURN"))
   private boolean method$edge(boolean v) {
      if (!v && this.method$me()) {
         World.Scaffold s = Modules.get(World.Scaffold.class);
         return Modules.active(Movement.SafeWalk.class) || s != null && s.active() && s.safe();
      } else {
         return v;
      }
   }

   @ModifyReturnValue(method = "entityInteractionRange", at = @At("RETURN"))
   private double method$reach(double v) {
      return this.method$me() ? Pvp.Reach.entity(v) : v;
   }

   @ModifyReturnValue(method = "blockInteractionRange", at = @At("RETURN"))
   private double method$blockReach(double v) {
      return this.method$me() ? Pvp.Reach.block(v) : v;
   }

   @ModifyReturnValue(method = "isPushedByFluid", at = @At("RETURN"))
   private boolean method$current(boolean v) {
      return v && (!this.method$me() || !Movement.NoPush.water());
   }

   @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
   private float method$mining(float v, BlockState s) {
      return this.method$me() ? v * World.FastBreak.factor() : v;
   }
}
