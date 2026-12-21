package allahclient.mixin;

import allahclient.modules.Visual;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class HeldItemRendererMixin {
   @Inject(method = "submitArmWithItem", at = @At("HEAD"))
   private void allah$push(
      AbstractClientPlayer p,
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
         v.apply(m, hand, hand == InteractionHand.MAIN_HAND == (p.getMainArm() == HumanoidArm.RIGHT));
      }
   }

   @Inject(method = "submitArmWithItem", at = @At("RETURN"))
   private void allah$pop(
      AbstractClientPlayer p,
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
   private float allah$swing(float v) {
      Visual.ViewModel m = Visual.ViewModel.on();
      return m != null && m.noSwing.value ? 0.0F : v;
   }

   @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
   private float allah$equip(float v) {
      Visual.ViewModel m = Visual.ViewModel.on();
      return m == null ? v : v * m.equip.f() / 100.0F;
   }
}
