package methclient.mixin;

import methclient.core.Modules;
import methclient.modules.Pvp;
import methclient.modules.Render;
import methclient.modules.World;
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
   private void meth$clicks(CallbackInfo ci) {
      methclient.modules.Combat.ShieldGuard.clicks();
   }

   /** Vor den Tasten: Was hier rausgeht, liegt für den Server vor meinem Schritt, so wie bei jedem Klick von Hand. */
//#if >=26.0
   @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;pick(F)V", shift = At.Shift.AFTER))
//#else
   @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;pick(F)V", shift = At.Shift.AFTER))
//#endif
   private void meth$tick(CallbackInfo ci) {
      methclient.MethClient.tick();
   }

   /** Danach kommt nur noch mein Schritt. */
   @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V"))
   private void meth$step(CallbackInfo ci) {
      methclient.util.Takt.end();
   }

   @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
   private void meth$before(CallbackInfoReturnable<Boolean> cir) {
      if (methclient.util.Takt.full()) {
         cir.setReturnValue(false);
         return;
      }

      methclient.util.Act.click();
      if (Pvp.KbReplace.waits()) {
         cir.setReturnValue(false);
         return;
      }

      Pvp.HitThrough.beforeAttack();
      Pvp.KbReplace.before();
   }

   @Inject(method = "startAttack", at = @At("RETURN"))
   private void meth$after(CallbackInfoReturnable<Boolean> cir) {
      Pvp.KbReplace.after();
      Pvp.HitThrough.restore();
   }

//#if >=26.3
   /** Hat gerade erst die Waffe gewechselt, kommt der Schlag im nächsten Tick. Schwingen würde die Ladung schon vorher verbrauchen. */
   @com.llamalad7.mixinextras.injector.v2.WrapWithCondition(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
   private boolean meth$punch(net.minecraft.client.multiplayer.ClientPacketListener c, net.minecraft.network.protocol.Packet<?> p) {
      return !methclient.util.Act.held();
   }
//#endif

   @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
   private void meth$beforeUse(CallbackInfo ci) {
      if (methclient.util.Takt.full()) {
         ci.cancel();
         return;
      }

      Pvp.HitThrough.beforeUse();
   }

   @Inject(method = "startUseItem", at = @At("RETURN"))
   private void meth$afterUse(CallbackInfo ci) {
      Pvp.HitThrough.restore();
   }

   @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
   private void meth$breaking(boolean breaking, CallbackInfo ci) {
      if (breaking && (Pvp.HitThrough.stopBreaking() || World.ToolSaver.stop())) {
         ((Minecraft)(Object)this).gameMode.stopDestroyBlock();
         ci.cancel();
      } else if (!breaking && methclient.util.Act.digs()) {
         ci.cancel();
      }
   }

   @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
   private boolean meth$glow(boolean v, Entity e) {
      Render.Esp m = Modules.get(Render.Esp.class);
      return v || m != null && m.glows(e);
   }
}
