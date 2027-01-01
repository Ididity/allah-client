package methclient.mixin;

import methclient.core.Modules;
import methclient.modules.Render;
import methclient.modules.Visual;
import methclient.util.Rot;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
   @Inject(method = "extract", at = @At("HEAD"))
   private void meth$frame(DeltaTracker counter, boolean tick, CallbackInfo ci) {
      Rot.frame();
      Visual.FreeLook f = Modules.get(Visual.FreeLook.class);
      if (f != null) {
         f.frame();
      }
   }

   @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
//#if >=26.0
   private void meth$hurt(CameraRenderState s, PoseStack m, CallbackInfo ci) {
//#else
   private void meth$hurt(PoseStack m, float pt, CallbackInfo ci) {
//#endif
      if (Render.NoRender.on(n -> n.hurt)) {
         ci.cancel();
      }
   }

   @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
//#if >=26.0
   private void meth$bob(CameraRenderState s, PoseStack m, CallbackInfo ci) {
//#else
   private void meth$bob(PoseStack m, float pt, CallbackInfo ci) {
//#endif
      if (Render.NoRender.on(n -> n.bob)) {
         ci.cancel();
      }
   }

//#if <26.3
   @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
   private void meth$totem(ItemStack s, CallbackInfo ci) {
      if (s.is(Items.TOTEM_OF_UNDYING) && Render.NoRender.on(n -> n.totem)) {
         ci.cancel();
      }
   }
//#endif
}
