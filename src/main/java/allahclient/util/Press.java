package allahclient.util;

import allahclient.core.Keys;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.KeyMapping;

/** Drückt Tasten für den Spieler. Klappt auch, wenn Sprinten, Schleichen oder die Maustasten im Spiel auf "Umschalten" stehen. */
public final class Press {
   /** Tasten, die der Client gedrückt hat und nicht der Spieler. */
   private static final Set<KeyMapping> mine = new HashSet<>();

   private Press() {
   }

   public static void hold(KeyMapping k, boolean on) {
      if (k.isDown() == on) {
         return;
      }

      k.setDown(on);
      if (k.isDown() != on) {
         // Beim Umschalten lässt erst noch einmal Drücken los
         k.setDown(true);
      }

      if (on) {
         mine.add(k);
      } else {
         mine.remove(k);
      }
   }

   /** Lässt los, was der Client gedrückt hat. Was der Spieler selbst hält oder eingeschaltet hat, bleibt. */
   public static void free(KeyMapping k) {
      if (mine.remove(k) && k.isDown()) {
         hold(k, held(k));
         mine.remove(k);
      }
   }

   /** true drückt, false überlässt die Taste wieder dem Spieler. */
   public static void set(KeyMapping k, boolean on) {
      if (on) {
         hold(k, true);
      } else {
         free(k);
      }
   }

   /** Hält der Spieler die Taste gerade wirklich? */
   public static boolean held(KeyMapping k) {
      InputConstants.Key key = InputConstants.getKey(k.saveString());
      if (key == InputConstants.UNKNOWN) {
         return false;
      }

      int c = key.getValue();
      return Keys.raw(key.getType() == InputConstants.Type.MOUSE ? -100 - Compat.buttonIn(c) : Compat.keyIn(c));
   }
}
