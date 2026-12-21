package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.modules.Movement;
import allahclient.modules.Render;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Block.class)
public class BlockMixin {
   @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
   private static void allah$side(BlockState s, BlockState other, Direction d, CallbackInfoReturnable<Boolean> cir) {
      Render.XRay x = Modules.get(Render.XRay.class);
      if (x != null && x.active() && !x.hides(s)) {
         cir.setReturnValue(s.getBlock() != other.getBlock() || !s.getFluidState().is(other.getFluidState().getType()) || s.getFluidState().isEmpty());
      }
   }

   @ModifyReturnValue(method = "getFriction", at = @At("RETURN"))
   private float allah$slip(float v) {
      return Movement.Slippy.change(v);
   }
}
