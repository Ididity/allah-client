package methodclient.mixin;

import methodclient.core.Modules;
import methodclient.modules.Pvp;
import methodclient.modules.Render;
import methodclient.modules.World;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftClientMixin {
   @Inject(method = "handleKeybinds", at = @At("HEAD"))
   private void method$clicks(CallbackInfo ci) {
      methodclient.modules.Combat.ShieldGuard.clicks();
   }

   /** Vor den Tasten: Was hier rausgeht, liegt für den Server vor meinem Schritt, so wie bei jedem Klick von Hand. */
//#if >=26.0
   @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;pick(F)V", shift = At.Shift.AFTER))
//#else
   @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;pick(F)V", shift = At.Shift.AFTER))
//#endif
   private void method$tick(CallbackInfo ci) {
      methodclient.MethodClient.tick();
   }

   /** Danach kommt nur noch mein Schritt. */
   @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V"))
   private void method$step(CallbackInfo ci) {
      methodclient.util.Takt.end();
   }

   @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
   private void method$before(CallbackInfoReturnable<Boolean> cir) {
      if (methodclient.util.Takt.full()) {
         cir.setReturnValue(false);
         return;
      }

      methodclient.util.Act.click();
      if (Pvp.KbReplace.waits()) {
         cir.setReturnValue(false);
         return;
      }

      Pvp.HitThrough.beforeAttack();
      Pvp.KbReplace.before();
   }

   @Inject(method = "startAttack", at = @At("RETURN"))
   private void method$after(CallbackInfoReturnable<Boolean> cir) {
      Pvp.KbReplace.after();
      Pvp.HitThrough.restore();
   }

//#if >=26.3
   /** Hat gerade erst die Waffe gewechselt, kommt der Schlag im nächsten Tick. Schwingen würde die Ladung schon vorher verbrauchen. */
   @com.llamalad7.mixinextras.injector.v2.WrapWithCondition(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
   private boolean method$punch(net.minecraft.client.multiplayer.ClientPacketListener c, net.minecraft.network.protocol.Packet<?> p) {
      return !methodclient.util.Act.held();
   }
//#endif

   @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
   private void method$beforeUse(CallbackInfo ci) {
      if (methodclient.util.Takt.full()) {
         ci.cancel();
         return;
      }

      Pvp.HitThrough.beforeUse();
   }

   @Inject(method = "startUseItem", at = @At("RETURN"))
   private void method$afterUse(CallbackInfo ci) {
      Pvp.HitThrough.restore();
   }

   @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
   private void method$breaking(boolean breaking, CallbackInfo ci) {
      if (breaking && (Pvp.HitThrough.stopBreaking() || World.ToolSaver.stop())) {
         ((Minecraft)(Object)this).gameMode.stopDestroyBlock();
         ci.cancel();
      } else if (!breaking && methodclient.util.Act.digs()) {
         ci.cancel();
      }
   }

   @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
   private boolean method$glow(boolean v, Entity e) {
      Render.Esp m = Modules.get(Render.Esp.class);
      return v || m != null && m.glows(e);
   }
}
