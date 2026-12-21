package allahclient.mixin;

import allahclient.core.Lang;
import allahclient.core.Modules;
import allahclient.core.ServerGate;
import allahclient.gui.ConfirmScreen;
import allahclient.modules.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
   @Unique
   private static boolean allah$sure;

   @Inject(
      method = "startConnecting(Lnet/minecraft/client/gui/screens/Screen;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/multiplayer/resolver/ServerAddress;Lnet/minecraft/client/multiplayer/ServerData;ZLnet/minecraft/client/multiplayer/TransferState;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private static void allah$warn(
      Screen screen, Minecraft mc, ServerAddress address, ServerData info, boolean quickPlay, TransferState cookies, CallbackInfo ci
   ) {
      if (allah$sure) {
         allah$sure = false;
      } else {
         boolean blocked = ServerGate.blocked(address.getHost(), info);
         Client.Servers s = Modules.get(Client.Servers.class);
         if (blocked || s != null && s.always != null && s.always.value) {
            ci.cancel();
            String text = blocked
               ? "Auf diesem Server solltest du keinen Client benutzen. Cheat-Module laufen auf Servern sowieso nicht. Ganz sicher bist du nur, wenn du die Mod vorher herausnimmst."
               : "Du trittst einem Server bei. Dort laufen keine Cheat-Module, weil das unfair gegenüber den anderen Spielern wäre. Design und Anzeigen bleiben an.";
            mc.gui.setScreen(new ConfirmScreen(screen, Lang.t("Achtung!"), Lang.t(text), Lang.t("Zurück"), Lang.t("Trotzdem beitreten"), () -> {}, () -> {
               allah$sure = true;
               ConnectScreen.startConnecting(screen, mc, address, info, quickPlay, cookies);
            }));
         }
      }
   }
}
