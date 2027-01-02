package methodclient.mixin;

import methodclient.core.Modules;
import methodclient.modules.Render;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionCompiler.class)
public class SectionBuilderMixin {
   @WrapOperation(
      method = "compile",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"
      )
   )
   private BlockState method$xray(RenderSectionRegion r, BlockPos p, Operation<BlockState> op) {
      BlockState s = op.call(r, p);
      Render.XRay x = Modules.get(Render.XRay.class);
      return x != null && x.active() && x.hides(s) ? Blocks.AIR.defaultBlockState() : s;
   }
}
