package methodclient.mixer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ItemMixer {
   public static final String ID = "itemmixer";
   public static final Logger LOG = LoggerFactory.getLogger("Item Mixer");
   public static final String BUTTON = "Item Mixer";

   /** Knopf für das Texturpaket-Menü, sonst null. */
   public static Button button(Screen screen) {
      Minecraft mc = Minecraft.getInstance();
      return screen instanceof PackSelectionScreen && resourcePacks(screen) ? Button.builder(Component.literal(BUTTON), b -> {
         screen.onClose();
         mc.gui.setScreen(new MixerScreen(mc.gui.screen()));
      }).bounds(8, 28, 80, 20).tooltip(Tooltip.create(Component.literal("Einzelne Items aus deinen Packs zu einem eigenen Pack mischen"))).build() : null;
   }

   static boolean resourcePacks(Screen s) {
      return s.getTitle().getContents() instanceof TranslatableContents t && t.getKey().equals("resourcePack.title");
   }
}
