package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.modules.Movement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public class ClientPlayerEntityMixin {
   @ModifyExpressionValue(method = "modifyInput", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
   private boolean allah$using(boolean v) {
      Movement.NoSlow n = Modules.get(Movement.NoSlow.class);
      return v && (!n.active() || !n.items.value);
   }

   /** Ohne Laufen nach vorne macht das Spiel den Sprint sofort wieder aus. */
   @ModifyExpressionValue(method = "shouldStopRunSprinting", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/ClientInput;hasForwardImpulse()Z"))
   private boolean allah$sprint(boolean v) {
      return v || Movement.Sprint.any();
   }

   /** Kurz vor einem Schlag ohne Sprint nur laufen, auch wenn die Sprint-Taste noch gehalten wird. */
   @ModifyReturnValue(method = "canStartSprinting", at = @At("RETURN"))
   private boolean allah$calm(boolean v) {
      return v && !allahclient.util.Act.calm();
   }

   @ModifyReturnValue(method = "isMovingSlowly", at = @At("RETURN"))
   private boolean allah$sneak(boolean v) {
      Movement.NoSlow n = Modules.get(Movement.NoSlow.class);
      return v && (!n.active() || !n.sneak.value);
   }

   @Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true)
   private void allah$blocks(double x, double z, CallbackInfo ci) {
      if (Movement.NoPush.blocks()) {
         ci.cancel();
      }
   }

//#if >=26.3
   @ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getY()D"))
   private double allah$lift(double v) {
      return v + allahclient.modules.Pvp.MaceDamage.lift();
   }

   @ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
   private net.minecraft.world.phys.Vec3 allah$lifted(net.minecraft.world.phys.Vec3 v) {
      return v.add(0.0, allahclient.modules.Pvp.MaceDamage.lift(), 0.0);
   }

   @ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;onGround()Z"))
   private boolean allah$stands(boolean v) {
      return v && !allahclient.modules.Pvp.MaceDamage.flying();
   }

   @Inject(method = "sendPosition", at = @At("TAIL"))
   private void allah$sent(CallbackInfo ci) {
      allahclient.modules.Pvp.MaceDamage.sent();
   }

   @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
   private void allah$totem(net.minecraft.world.item.ItemStack s, CallbackInfo ci) {
      if (s.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING) && allahclient.modules.Render.NoRender.on(n -> n.totem)) {
         ci.cancel();
      }
   }
//#endif
}
