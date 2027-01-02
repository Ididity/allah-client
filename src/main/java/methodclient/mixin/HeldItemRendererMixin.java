package methodclient.mixin;

import methodclient.modules.Visual;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
//#if >=26.3
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
//#else
import net.minecraft.client.renderer.ItemInHandRenderer;
//#endif
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//#if >=26.3
@Mixin(FirstPersonHandsAndItemsRenderer.class)
//#else
@Mixin(ItemInHandRenderer.class)
//#endif
public class HeldItemRendererMixin {
   @Inject(method = "submitArmWithItem", at = @At("HEAD"))
   private void method$push(
//#if >=26.3
      PlayerRenderState p,
      FirstPersonHandsAndItemsRenderState state,
//#else
      AbstractClientPlayer p,
//#endif
      float pt,
      float pitch,
      InteractionHand hand,
      float swing,
      ItemStack item,
      float equip,
      PoseStack m,
      SubmitNodeCollector q,
      int light,
      CallbackInfo ci
   ) {
      m.pushPose();
      Visual.ViewModel v = Visual.ViewModel.on();
      if (v != null) {
         v.apply(m, hand, hand == InteractionHand.MAIN_HAND == (net.minecraft.client.Minecraft.getInstance().player.getMainArm() == HumanoidArm.RIGHT));
      }
   }

   @Inject(method = "submitArmWithItem", at = @At("RETURN"))
   private void method$pop(
//#if >=26.3
      PlayerRenderState p,
      FirstPersonHandsAndItemsRenderState state,
//#else
      AbstractClientPlayer p,
//#endif
      float pt,
      float pitch,
      InteractionHand hand,
      float swing,
      ItemStack item,
      float equip,
      PoseStack m,
      SubmitNodeCollector q,
      int light,
      CallbackInfo ci
   ) {
      m.popPose();
   }

   @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
   private float method$swing(float v) {
      Visual.ViewModel m = Visual.ViewModel.on();
      return m != null && m.noSwing.value ? 0.0F : v;
   }

   @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
   private float method$equip(float v) {
      Visual.ViewModel m = Visual.ViewModel.on();
      return m == null ? v : v * m.equip.f() / 100.0F;
   }
}
