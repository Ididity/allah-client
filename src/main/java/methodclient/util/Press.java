package methodclient.util;

import methodclient.core.Keys;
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

   /** Wohin der Client im nächsten Tick läuft: vor, zurück, links, rechts. null: Der Spieler läuft selbst. */
   private static boolean[] way;

   /** Im nächsten Tick zählen nur diese Richtungen, auch wenn der Spieler selbst noch W hält. Alles false: stehen bleiben. */
   public static void go(boolean forward, boolean back, boolean left, boolean right) {
      way = new boolean[]{forward, back, left, right};
   }

   public static void stay() {
      way = null;
   }

   /** Läuft der Spieler im nächsten Tick vor (1) oder zurück (-1)? */
   public static double ahead() {
      net.minecraft.client.Options o = net.minecraft.client.Minecraft.getInstance().options;
      boolean f = way != null ? way[0] : o.keyUp.isDown(), b = way != null ? way[1] : o.keyDown.isDown();
      return f == b ? 0.0 : f ? 1.0 : -1.0;
   }

   /** Und nach links (1) oder rechts (-1)? */
   public static double aside() {
      net.minecraft.client.Options o = net.minecraft.client.Minecraft.getInstance().options;
      boolean l = way != null ? way[2] : o.keyLeft.isDown(), r = way != null ? way[3] : o.keyRight.isDown();
      return l == r ? 0.0 : l ? 1.0 : -1.0;
   }

   public static net.minecraft.world.entity.player.Input way(net.minecraft.world.entity.player.Input i) {
      boolean[] w = way;
      way = null;
      return w == null ? i : new net.minecraft.world.entity.player.Input(w[0], w[1], w[2], w[3], i.jump(), i.shift(), i.sprint());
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
