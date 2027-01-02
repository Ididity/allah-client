package methodfern.mixin;

import methodfern.Fern;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class LevelMixin {
   /** Der Server sieht einen Block anders, als ich ihn gesetzt habe: ein Ghostblock. */
   @Inject(method = "syncBlockState", at = @At("HEAD"))
   private void fern$sync(BlockPos p, BlockState s, Vec3 v, CallbackInfo ci) {
      BlockState now = ((ClientLevel)(Object)this).getBlockState(p);
      if (now != s) Fern.ghost(p, now, s);
   }
}
