package methodclient.util;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.mixin.InteractionManagerAccessor;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class Inv {
   private static final Minecraft mc = Minecraft.getInstance();
   private static long now;
   private static long switchTick = -1L;
   private static int before = -1;
   private static int pending = -1;
   private static Module asked;
   private static long usedTick = -1L;
   private static long clickTick = -1L;
   public static boolean selfClick;

   private Inv() {
   }

   public static ItemStack get(int var0) {
      return mc.player.getInventory().getItem(var0);
   }

   public static int selected() {
      return mc.player.getInventory().getSelectedSlot();
   }

   public static void select(int var0) {
      if (var0 >= 0 && var0 < 9 && mc.player != null) {
         if (var0 == selected()) {
            pending = -1;
         } else if (Eat.keepsSlot()) {
            pending = -1;
         } else if ((switchTick != now || var0 != before) && !Act.waiting() && Takt.free()) {
            before = selected();
            switchTick = now;
            pending = -1;
            mc.player.getInventory().setSelectedSlot(var0);
            sync();
         } else {
            pending = var0;
            asked = Modules.current;
         }
      }
   }

   /** Wechselt sofort, auch zum zweiten Mal im selben Tick. Nur wenn der nächste Tick zu spät wäre. */
   public static void selectNow(int slot) {
      if (slot >= 0 && slot < 9 && mc.player != null) {
         pending = -1;
         if (slot != selected() && !Eat.keepsSlot()) {
            if (!Takt.free()) {
               pending = slot;
               asked = Modules.current;
               return;
            }

            before = selected();
            switchTick = now;
            mc.player.getInventory().setSelectedSlot(slot);
            sync();
         }
      }
   }

   /** Dieser Wechsel gehört zu dem, was gleich gemerkt wird. */
   static int claim() {
      int s = pending >= 0 && asked == Modules.current ? pending : -1;
      if (s >= 0) {
         pending = -1;
      }

      return s;
   }

   /** Nachgeholt, direkt bevor die gemerkte Handlung kommt. */
   static void force(int slot) {
      if (slot >= 0 && slot != selected() && !Eat.keepsSlot()) {
         before = selected();
         switchTick = now;
         mc.player.getInventory().setSelectedSlot(slot);
         sync();
      }
   }

   private static void sync() {
      try {
         if (mc.gameMode != null && mc.getConnection() != null) {
            ((InteractionManagerAccessor)mc.gameMode).method$sync();
         }
      } catch (RuntimeException var1) {
      }
   }

   public static long now() {
      return now;
   }

   public static boolean fresh() {
      return switchTick == now;
   }

   public static boolean clicked() {
      return clickTick == now;
   }

   /** Passt in diesen Tick keine Handlung mehr? Nach einem Wechsel, einem Klick im Inventar oder einer anderen Handlung erst im nächsten. */
   public static boolean changed() {
      return switchTick == now || clickTick == now || Takt.full();
   }

   /**
    * Klicken mit rechts geht auch im selben Tick wie der Wechsel in der Leiste: Minecraft liest erst die Zahlentasten und dann die Maustasten, genau so
    * kommt es auch beim Server an. Nur ein Schlag wartet, sonst wäre er ohne Ladung.
    */
   public static boolean blocked() {
      return pending >= 0 || clickTick == now || Takt.full();
   }

   /** Kann ich diesen Platz in diesem Tick noch in die Hand nehmen? */
   public static boolean can(int slot) {
      return slot >= 0 && slot < 9 && (slot == selected() || switchTick != now && !Act.waiting() && Takt.free() && !Eat.keepsSlot());
   }

   public static void used() {
      usedTick = now;
   }

   /** Holt einen Wechsel nach, der im letzten Tick nicht mehr ging. */
   public static void settle() {
      if (pending >= 0 && switchTick < now && !Act.waiting() && Takt.free() && mc.player != null) {
         int var0 = pending;
         Module was = Modules.current;
         Modules.current = asked;
         pending = -1;

         try {
            select(var0);
         } finally {
            Modules.current = was;
         }
      }
   }

   public static void tick() {
      settle();
      Takt.keys();
   }

   /**
    * Mein Schritt geht raus, damit ist dieser Tick vorbei. Vorher nicht: Was der Spieler nach den Modulen klickt, geht noch mit demselben Schritt
    * raus. Zählte es schon zum nächsten, wäre der gemessene Ping einen Tick zu kurz.
    */
   static void step() {
      now++;
   }

   public static int hotbar(Item var0) {
      return hotbar(var1 -> var1.is(var0));
   }

   public static int hotbar(Predicate<ItemStack> var0) {
      if (var0.test(get(selected()))) {
         return selected();
      }

      for (int var1 = 0; var1 < 9; var1++) {
         if (var0.test(get(var1))) {
            return var1;
         }
      }

      return -1;
   }

   public static int anywhere(Predicate<ItemStack> var0) {
      for (int var1 = 9; var1 < 36; var1++) {
         if (var0.test(get(var1))) {
            return var1;
         }
      }

      for (int var2 = 0; var2 < 9; var2++) {
         if (var0.test(get(var2))) {
            return var2;
         }
      }

      return -1;
   }

   public static int count(Item var0) {
      int var1 = mc.player.getOffhandItem().is(var0) ? mc.player.getOffhandItem().getCount() : 0;

      for (int var2 = 0; var2 < 36; var2++) {
         if (get(var2).is(var0)) {
            var1 += get(var2).getCount();
         }
      }

      return var1;
   }

   public static boolean ownInventory() {
      return mc.player.containerMenu == mc.player.inventoryMenu
         && (mc.gui.screen() == null || mc.gui.screen() instanceof InventoryScreen)
         && mc.player.inventoryMenu.getCarried().isEmpty();
   }

   private static int screenSlot(int var0) {
      return var0 < 9 ? var0 + 36 : var0;
   }

   public static void click(int var0, int var1, ContainerInput var2) {
      if (Eat.keeps(var0, var1, var2 == ContainerInput.SWAP)) {
         return;
      }

      if (mc.player != null && (var0 == screenSlot(selected()) || var0 == 45 || var2 == ContainerInput.SWAP && (var1 == selected() || var1 == 40))) {
         clickTick = now;
      }

      selfClick = true;

      try {
         mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, var0, var1, var2, mc.player);
      } finally {
         selfClick = false;
      }
   }

   private static boolean sorting;

   /**
    * Von Hand klickt niemand im Inventar, während er läuft: erst stehen bleiben, und erst wenn der Server das weiß, der Klick.
    * false: Der Klick ist vorgemerkt und kommt gleich.
    */
   private static boolean still(int slot, Runnable again) {
      methodclient.modules.Movement.freeze = Math.max(methodclient.modules.Movement.freeze, 1);
      if (Takt.free() && !Act.told() && mc.player.input.keyPresses.equals(net.minecraft.world.entity.player.Input.EMPTY)) {
         return true;
      }

      if (!sorting) {
         sorting = true;
         Item was = get(slot).getItem();
         Act.wait(() -> {
            sorting = false;
            if (get(slot).is(was) && ownInventory()) {
               again.run();
            }
         });
      }

      return false;
   }

   static void unsorted() {
      sorting = false;
   }

   public static void toOffhand(int var0) {
      if (!still(var0, () -> toOffhand(var0))) {
         return;
      }

      click(screenSlot(var0), 40, ContainerInput.SWAP);
   }

   public static void toHotbar(int var0, int var1) {
      if (!still(var0, () -> toHotbar(var0, var1))) {
         return;
      }

      click(screenSlot(var0), var1, ContainerInput.SWAP);
   }

   public static void quickMove(int var0) {
      if (!still(var0, () -> quickMove(var0))) {
         return;
      }

      click(screenSlot(var0), 0, ContainerInput.QUICK_MOVE);
   }

   public static void swap(int var0, int var1) {
      if (Eat.keeps(screenSlot(var0), 0, false) || Eat.keeps(var1, 0, false)) {
         return;
      }

      if (!still(var0, () -> swap(var0, var1))) {
         return;
      }

      click(screenSlot(var0), 0, ContainerInput.PICKUP);
      click(var1, 0, ContainerInput.PICKUP);
      click(screenSlot(var0), 0, ContainerInput.PICKUP);
   }

   public static int enchant(ItemStack var0, ResourceKey<Enchantment> var1) {
      ItemEnchantments var2 = EnchantmentHelper.getEnchantmentsForCrafting(var0);

      for (Holder var4 : var2.keySet()) {
         if (var4.is(var1)) {
            return var2.getLevel(var4);
         }
      }

      return 0;
   }

   public static double attribute(ItemStack var0, EquipmentSlot var1, Holder<Attribute> var2) {
      ItemAttributeModifiers var3 = var0.get(DataComponents.ATTRIBUTE_MODIFIERS);
      if (var3 == null) {
         return 0.0;
      }

      double[] var4 = new double[]{0.0};
      var3.forEach(var1, (var2x, var3x) -> {
         if (var2x.equals(var2)) {
            var4[0] += var3x.amount();
         }
      });
      return var4[0];
   }

   public static double durability(ItemStack var0) {
      return var0.isDamageableItem() ? 1.0 - (double)var0.getDamageValue() / var0.getMaxDamage() : 1.0;
   }
}
