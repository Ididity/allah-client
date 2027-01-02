package methodclient.util;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

/**
 * Alles, was ich tue, geht in der Reihenfolge von Minecraft selbst zum Server: erst der Platz in der Leiste, dann höchstens eine Handlung, dann mein
 * Schritt. Zwischen dem Schritt und dem nächsten Tick geht nichts raus, das wartet bis dahin.
 */
public final class Takt {
   private static boolean open;
   private static boolean acted;

   private Takt() {
   }

   /** Der Tick fängt an, die Tasten werden gleich gelesen. */
   public static void begin() {
      if (open) {
         // Ohne Welt gibt es keinen Schritt
         Inv.step();
      }

      Beat.begin();
      open = true;
      acted = false;
      keys = false;
      waits = held = false;
   }

   /** Gleich geht mein Schritt raus. */
   public static void end() {
      if (open) {
         open = false;
         Act.check();
         Rot.went();
         Beat.sent();
         Inv.step();
      }
   }

   private static boolean waits;
   private static boolean held;

   /**
    * Was ab jetzt rausgeht, wartet auf meinen Schritt aus demselben Tick und kommt mit ihm zusammen an. Hängt es unterwegs dazwischen auch nur kurz,
    * rechnet der Server den Klick sonst noch mit meinem alten Blick.
    */
   static void together() {
      waits = open;
   }

   /** Geht dieses Paket sofort raus? */
   public static boolean goes(Packet<?> p) {
      if (waits && (p instanceof ServerboundMovePlayerPacket || p instanceof ServerboundClientTickEndPacket)) {
         waits = false;
      }

      held |= waits;
      return !waits;
   }

   /** Hat in diesem Tick wirklich etwas auf den Schritt gewartet? */
   static boolean held() {
      return held;
   }

   /** Geschlagen, benutzt, gesetzt oder abgebaut. */
   public static void did() {
      acted = true;
   }

   /** Ist in diesem Tick noch etwas möglich? */
   public static boolean free() {
      return open && !acted;
   }

   /** Mitten im Tick, und die eine Handlung ist schon weg. */
   public static boolean full() {
      return open && acted;
   }

   private static boolean keys;

   /** Die Module sind durch, jetzt sind die Tasten vom Spieler dran. */
   static void keys() {
      keys = true;
   }

   /** Mein Schritt für diesen Tick steht noch aus. */
   static boolean open() {
      return open;
   }

   /** Laufen gerade die Module? */
   static boolean modules() {
      return open && !keys;
   }
}
