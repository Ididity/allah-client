package methodclient.mixer;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.resources.Identifier;

public class FabricEntry implements ClientModInitializer {
   private static KeyMapping open;

   @Override
   public void onInitializeClient() {
      Category cat = Category.register(Identifier.fromNamespaceAndPath("itemmixer", "main"));
      open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.itemmixer.open", Type.KEYSYM, methodclient.util.Compat.keyOut(74), cat));
      ClientTickEvents.END_CLIENT_TICK.register(mc -> {
         while (open.consumeClick()) {
            if (mc.gui.screen() == null) {
               mc.gui.setScreen(new MixerScreen(null));
            }
         }
      });
      ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
         var b = ItemMixer.button(screen);
         if (b != null) {
            Screens.getWidgets(screen).add(b);
         }
      });
      ItemMixer.LOG.info("Item Mixer bereit: Taste J oder Knopf im Texturpaket-Menü");
   }
}
