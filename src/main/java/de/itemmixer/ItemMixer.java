package de.itemmixer;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ItemMixer implements ClientModInitializer {
   public static final String ID = "itemmixer";
   public static final Logger LOG = LoggerFactory.getLogger("Item Mixer");
   public static final String BUTTON = "Item Mixer";
   private static KeyMapping open;

   @Override
   public void onInitializeClient() {
      Category cat = Category.register(Identifier.fromNamespaceAndPath("itemmixer", "main"));
      open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.itemmixer.open", Type.KEYSYM, allahclient.util.Compat.keyOut(74), cat));
      ClientTickEvents.END_CLIENT_TICK.register(mc -> {
         while (open.consumeClick()) {
            if (mc.gui.screen() == null) {
               mc.gui.setScreen(new MixerScreen(null));
            }
         }
      });
      ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
         if (screen instanceof PackSelectionScreen && resourcePacks(screen)) {
            Screens.getWidgets(screen).add(Button.builder(Component.literal("Item Mixer"), b -> {
               screen.onClose();
               mc.gui.setScreen(new MixerScreen(mc.gui.screen()));
            }).bounds(8, 28, 80, 20).tooltip(Tooltip.create(Component.literal("Einzelne Items aus deinen Packs zu einem eigenen Pack mischen"))).build());
         }
      });
      LOG.info("Item Mixer bereit: Taste J oder Knopf im Texturpaket-Menü");
   }

   static boolean resourcePacks(Screen s) {
      return s.getTitle().getContents() instanceof TranslatableContents t && t.getKey().equals("resourcePack.title");
   }
}
