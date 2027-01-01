package methclient.mixin;

import methclient.modules.Movement;
import methclient.modules.Visual;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
   private boolean meth$me() {
      Minecraft mc = Minecraft.getInstance();
      return mc != null && (Object)this == mc.player;
   }

   @ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
   private int meth$swing(int v) {
      Visual.ViewModel m = this.meth$me() ? Visual.ViewModel.on() : null;
      return m == null ? v : Math.max(1, Math.round(v * m.swing.f() / 100.0F));
   }

   @ModifyReturnValue(method = "getJumpPower()F", at = @At("RETURN"))
   private float meth$jump(float v) {
      return this.meth$me() ? v * Movement.HighJump.factor() : v;
   }

   @ModifyReturnValue(method = "canStandOnFluid", at = @At("RETURN"))
   private boolean meth$water(boolean v, FluidState f) {
      return v || this.meth$me() && Movement.Jesus.walks(f);
   }
}
