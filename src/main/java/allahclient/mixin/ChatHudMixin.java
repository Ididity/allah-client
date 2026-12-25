package allahclient.mixin;

import allahclient.modules.Client;
import allahclient.modules.Hud;
import allahclient.modules.Render;
import allahclient.util.Pay;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public class ChatHudMixin {
//#if >=26.0
   @Inject(method = {"addClientSystemMessage", "addServerSystemMessage"}, at = @At("HEAD"), cancellable = true)
   private void allah$system(Component t, CallbackInfo ci) {
      Pay.chat(t);
      if (allah$hide(t)) {
         ci.cancel();
      }
   }

//#endif
//#if >=26.0
   @Inject(method = "addPlayerMessage", at = @At("HEAD"), cancellable = true)
//#else
   @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), cancellable = true)
//#endif
   private void allah$player(Component t, MessageSignature s, GuiMessageTag i, CallbackInfo ci) {
//#if <26.0
      if (s == null) {
         Pay.chat(t);
      }

//#endif
      if (allah$hide(t)) {
         ci.cancel();
      }
   }

//#if >=26.0
   @ModifyVariable(method = {"addClientSystemMessage", "addServerSystemMessage", "addPlayerMessage"}, at = @At("HEAD"), argsOnly = true)
//#else
   @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true)
//#endif
   private Component allah$text(Component t) {
      return Client.Chat.change(t);
   }

   @Unique
   private static boolean allah$hide(Component t) {
      Render.AntiVanish.chat(t.getString());
      if (Client.Chat.hide(t)) {
         return true;
      }

      Hud.chat(t);
      return false;
   }
}
