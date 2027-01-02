package methodclient.modules;

import methodclient.core.Category;
import methodclient.core.Module;
import methodclient.core.Setting;
import methodclient.mixin.MinecraftClientAccessor;
import methodclient.util.Act;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ThrowablePotionItem;

public final class Fast {
   private Fast() {
   }

   private abstract static class Base extends Module {
      protected final Setting.Num delay;
      private final Setting.Bool sneak;

      protected Base(String name, Category c, String desc, int normal) {
         super(name, c, false, desc);
         this.delay = this.num("Pause", normal, 0.0, 4.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).tip("Vanilla sind 4 Ticks");
         this.sneak = this.bool("Nicht beim Schleichen", false);
      }

      protected abstract boolean ok(ItemStack var1);

      protected void extra() {
      }

      @Override
      public String info() {
         return this.delay.text();
      }

      @Override
      public void onTick() {
         if ((!this.sneak.value || !mc.player.isShiftKeyDown()) && (this.ok(mc.player.getMainHandItem()) || this.ok(mc.player.getOffhandItem()))) {
            MinecraftClientAccessor a = (MinecraftClientAccessor)mc;
            if (a.method$useCooldown() > this.delay.i()) {
               a.method$setUseCooldown(this.delay.i());
            }

            if (mc.gui.screen() == null && mc.options.keyUse.isDown()) {
               this.extra();
            }
         }
      }

      protected void more(int n) {
         for (int i = 1; i < n; i++) {
            Act.useItem(this.ok(mc.player.getMainHandItem()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
         }
      }
   }

   public static class FastCrystal extends Fast.Base {
      public FastCrystal() {
         super("Fast Crystal", Category.CRYSTAL, "Rechtsklick halten setzt Crystals viel schneller.", 1);
      }

      @Override
      protected boolean ok(ItemStack s) {
         return s.is(Items.END_CRYSTAL);
      }
   }

   public static class FastPlace extends Fast.Base {
      private final Setting.Listing only = this.list("Nur diese Blöcke (leer = alle)", Setting.Kind.BLOCK);
      private final Setting.Listing never = this.list("Diese Blöcke nie", Setting.Kind.BLOCK, "minecraft:tnt", "minecraft:respawn_anchor");

      public FastPlace() {
         super("Fast Place", Category.WORLD, "Rechtsklick halten setzt Blöcke viel schneller.", 2);
      }

      @Override
      protected boolean ok(ItemStack s) {
         return s.getItem() instanceof BlockItem b && (this.only.ids.isEmpty() || this.only.has(b.getBlock())) && !this.never.has(b.getBlock());
      }
   }

   public static class FastThrow extends Fast.Base {
      private final Setting.Num count;
      private final Setting.Bool snow = this.bool("Schneebälle", true);
      private final Setting.Bool egg = this.bool("Eier", true);
      private final Setting.Bool potion = this.bool("Wurftränke", true);
      private final Setting.Bool wind = this.bool("Windkugeln", true);

      public FastThrow() {
         super("Fast Throw", Category.WORLD, "Wirft Schneebälle, Eier, Tränke und Windkugeln schneller.", 1);
         this.count = this.num("Würfe pro Tick", 1.0, 1.0, 8.0, 1.0, "").lv(1.0, 4.0);
      }

      @Override
      protected boolean ok(ItemStack s) {
         return this.snow.value && s.is(Items.SNOWBALL)
            || this.egg.value && (s.is(Items.EGG) || s.is(Items.BLUE_EGG) || s.is(Items.BROWN_EGG))
            || this.potion.value && s.getItem() instanceof ThrowablePotionItem
            || this.wind.value && s.is(Items.WIND_CHARGE);
      }

      @Override
      protected void extra() {
         this.more(this.count.i());
      }
   }

   public static class FastUse extends Fast.Base {
      private final Setting.Listing only = this.list("Nur diese Items (leer = alle)", Setting.Kind.ITEM);
      private final Setting.Listing never = this.list("Diese Items nie", Setting.Kind.ITEM, "minecraft:ender_pearl", "minecraft:firework_rocket");

      public FastUse() {
         super("Fast Use", Category.WORLD, "Benutzt jedes Item ohne Zwangspause: Eimer, Feuerzeug, Knochenmehl und so weiter.", 1);
      }

      @Override
      protected boolean ok(ItemStack s) {
         return !s.isEmpty() && !(s.getItem() instanceof BlockItem) && (this.only.ids.isEmpty() || this.only.has(s.getItem())) && !this.never.has(s.getItem());
      }
   }

   public static class FastXp extends Fast.Base {
      private final Setting.Num count = this.num("Flaschen pro Tick", 1.0, 1.0, 8.0, 1.0, "").lv(2.0, 5.0);
      private final Setting.Bool down = this.bool("Nur wenn ich nach unten schaue", false);

      public FastXp() {
         super("Fast XP", Category.CRYSTAL, "Wirft XP-Flaschen viel schneller, solange du Rechtsklick hältst.", 1);
      }

      @Override
      protected boolean ok(ItemStack s) {
         return s.is(Items.EXPERIENCE_BOTTLE) && (!this.down.value || mc.player.getXRot() > 60.0F);
      }

      @Override
      protected void extra() {
         this.more(this.count.i());
      }
   }
}
