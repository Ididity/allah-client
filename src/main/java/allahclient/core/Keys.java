package allahclient.core;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class Keys {
   public static final int NONE = -1;
   public static final int MOUSE = -100;

   private Keys() {
   }

   public static boolean raw(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (key == -1) {
         return false;
      } else {
         return key <= -100 ? GLFW.glfwGetMouseButton(mc.getWindow().handle(), -100 - key) == 1 : InputConstants.isKeyDown(mc.getWindow(), key);
      }
   }

   public static String name(int key) {
      if (key == -1) {
         return Lang.t("Keine");
      }

      if (key <= -100) {
         return Lang.f("Maus %s", -100 - key + 1);
      }

      String s = Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
      return s.length() == 1 ? s.toUpperCase(Locale.ROOT) : s;
   }
}
