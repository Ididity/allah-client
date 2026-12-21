package allahclient.mixin;

import allahclient.modules.Client;
import allahclient.modules.Hud;
import allahclient.modules.Render;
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
   @Inject(method = {"addClientSystemMessage", "addServerSystemMessage"}, at = @At("HEAD"), cancellable = true)
   private void allah$system(Component t, CallbackInfo ci) {
      if (allah$hide(t)) {
         ci.cancel();
      }
   }

   @Inject(method = "addPlayerMessage", at = @At("HEAD"), cancellable = true)
   private void allah$player(Component t, MessageSignature s, GuiMessageTag i, CallbackInfo ci) {
      if (allah$hide(t)) {
         ci.cancel();
      }
   }

   @ModifyVariable(method = {"addClientSystemMessage", "addServerSystemMessage", "addPlayerMessage"}, at = @At("HEAD"), argsOnly = true)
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
