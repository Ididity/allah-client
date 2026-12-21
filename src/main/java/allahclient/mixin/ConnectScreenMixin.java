package allahclient.mixin;

import allahclient.core.Lang;
import allahclient.core.ServerGate;
import allahclient.gui.ConfirmScreen;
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
      } else if (ServerGate.mustWarn(address.getHost(), info)) {
         ci.cancel();
         String text = ServerGate.blocked(address.getHost(), info)
            ? "Auf diesem Server solltest du keinen Client benutzen. Cheat-Module bleiben hier aus. Ganz sicher bist du nur, wenn du die Mod vorher herausnimmst."
            : "Auf diesem Server laufen gleich alle eingeschalteten Module. Die meisten Server verbieten das, du kannst dauerhaft gebannt werden. Schalte vorher ab, was du dort nicht benutzen darfst.";
         mc.gui.setScreen(new ConfirmScreen(screen, Lang.t("Achtung!"), Lang.t(text), Lang.t("Zurück"), Lang.t("Trotzdem beitreten"), () -> {}, () -> {
            ServerGate.confirm(address.getHost(), info);
            allah$sure = true;
            ConnectScreen.startConnecting(screen, mc, address, info, quickPlay, cookies);
         }));
      }
   }
}
