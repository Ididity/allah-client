package allahclient.mixin;

import allahclient.core.Lang;
import allahclient.core.ServerGate;
import allahclient.gui.ConfirmScreen;
import allahclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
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
      if (ServerGate.noJoin(address.getHost(), info)) {
         ci.cancel();
         allah$sure = false;
         mc.gui.setScreen(new DisconnectedScreen(screen, Component.literal(Theme.brand()), Component.literal(Lang.t(ServerGate.OUT_TEXT))));
      } else if (allah$sure) {
         allah$sure = false;
      } else if (ServerGate.mustWarn(address.getHost(), info)) {
         ci.cancel();
         String text = ServerGate.warning(address.getHost(), info);
         mc.gui.setScreen(new ConfirmScreen(screen, Lang.t("Achtung!"), Lang.t(text), Lang.t("Zurück"), Lang.t("Trotzdem beitreten"), () -> {}, () -> {
            ServerGate.confirm(address.getHost(), info);
            allah$sure = true;
            ConnectScreen.startConnecting(screen, mc, address, info, quickPlay, cookies);
         }));
      }
   }
}
