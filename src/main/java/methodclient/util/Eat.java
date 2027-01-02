package methodclient.util;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.gui.HiddenInventory;
import methodclient.modules.Combat;
import methodclient.modules.Pvp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/** Kein Modul unterbricht das Essen oder Trinken, und bei offenem Inventar lässt jedes die Hand in Ruhe. Nur Auto D-Hand darf beides. */
public final class Eat {
   private static final Minecraft mc = Minecraft.getInstance();
   /** Ein Modul hält die Taste selbst und lässt sie auch selbst wieder los. */
   public static boolean own;
   private static boolean held;
   private static Module refused;
   private static long when = -100L;

   private Eat() {
   }

   /** Gerade am Kauen oder Trinken, egal mit welcher Hand. */
   public static boolean on() {
      return mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().has(DataComponents.CONSUMABLE);
   }

   private static boolean free() {
      return Modules.current instanceof Pvp.DoubleHand;
   }

   /** Isst die Haupthand? Auch in der kurzen Lücke zwischen zwei Bissen, solange die Taste gedrückt ist. */
   private static boolean main() {
      if (on()) {
         return mc.player.getUsedItemHand() == InteractionHand.MAIN_HAND;
      }

      if (mc.player == null || mc.player.isUsingItem() || !mc.options.keyUse.isDown() || mc.gui.screen() != null || Modules.current instanceof Combat.AutoHeal) {
         return false;
      }

      ItemStack s = mc.player.getMainHandItem();
      FoodProperties f = s.get(DataComponents.FOOD);
      return s.has(DataComponents.CONSUMABLE) && (f == null || mc.player.canEat(f.canAlwaysEat()));
   }

   /** Sind gerade Inventar oder Kiste offen? Das versteckte Inventar macht der Client selbst auf, das zählt nicht. */
   private static boolean sorting() {
      return mc.gui.screen() instanceof AbstractContainerScreen && !(mc.gui.screen() instanceof HiddenInventory);
   }

   /** Darf der Platz in der Leiste jetzt nicht wechseln? Merkt sich das, damit auch kein Schlag mit dem Essen folgt. */
   public static boolean keepsSlot() {
      if (free() || !main() && !sorting()) {
         return false;
      }

      refused = Modules.current;
      when = Inv.now();
      return true;
   }

   /** Benutzen und Bauen geht nicht mit dem Essen in der Hand und nicht bei offenem Inventar. */
   public static boolean keepsHand() {
      return !free() && (main() || sorting());
   }

   /** Der Schlag war mit einer anderen Waffe gedacht, die wegen dem Essen nicht in die Hand kam. */
   public static boolean spoiled() {
      return refused != null && refused == Modules.current && Inv.now() - when <= 3L && keepsHand();
   }

   /** Liegt an dieser Stelle im Inventar gerade das Essen in der Hand? */
   public static boolean keeps(int screenSlot, int button, boolean swap) {
      if (free()) {
         return false;
      }

      int hand = mc.player == null ? -1 : mc.player.getInventory().getSelectedSlot();
      return main() && (screenSlot == hand + 36 || swap && button == hand)
         || on() && mc.player.getUsedItemHand() == InteractionHand.OFF_HAND && (screenSlot == 45 || swap && button == 40);
   }

   /** Ein Modul will das Benutzen abbrechen. */
   public static boolean keepsUse() {
      return !own && Modules.current != null && !free() && on();
   }

   public static void before() {
      held = !own && on() && mc.options.keyUse.isDown();
   }

   public static void after() {
      // Lässt ein Modul die Taste los, würde Minecraft im nächsten Tick aufhören zu essen
      if (held && !own && on() && mc.gui.screen() == null && !mc.options.keyUse.isDown()) {
         Press.hold(mc.options.keyUse, true);
      }
   }
}
