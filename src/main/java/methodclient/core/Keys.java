package methodclient.core;

import methodclient.util.Compat;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class Keys {
   public static final int NONE = -1;
   public static final int MOUSE = -100;

   private Keys() {
   }

   public static boolean raw(int key) {
      if (key == -1) {
         return false;
      } else {
         return key <= -100 ? Compat.buttonDown(-100 - key) : Compat.keyDown(key);
      }
   }

   public static String name(int key) {
      if (key == -1) {
         return Lang.t("Keine");
      }

      if (key <= -100) {
         return Lang.f("Maus %s", -100 - key + 1);
      }

      String s = Type.KEYSYM.getOrCreate(Compat.keyOut(key)).getDisplayName().getString();
      return s.length() == 1 ? s.toUpperCase(Locale.ROOT) : s;
   }
}
