package methodclient.modules;

import methodclient.core.Lang;
import methodclient.core.Setting;
import methodclient.render.Theme;
import methodclient.render.Draw;
import methodclient.util.Inv;
import methodclient.util.Life;
import methodclient.util.Seen;
import methodclient.util.Stats;
import methodclient.util.Tally;
import methodclient.util.Targets;
import methodclient.util.Totems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Alles über den Gegner: oben eine Leiste mit seinen Items, daneben eine Karte mit seinem Leben. Beide zeigen denselben Spieler. */
public final class Foe {
   private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static Player who;
   private static long until;

   private Foe() {
   }

   private static void show(Player p, double seconds) {
      who = p;
      until = Math.max(until, System.currentTimeMillis() + (long)(seconds * 1000.0));
   }

   private static Player now() {
      return who != null && who.isAlive() && !who.isRemoved() && System.currentTimeMillis() < until ? who : null;
   }

   private static void watch(boolean fight, boolean always) {
      Minecraft mc = Minecraft.getInstance();
      if (fight && Stats.target instanceof Player p && p != mc.player && Stats.fighting(6.0)) {
         show(p, 1.0);
      } else if (always && now() == null) {
         Player best = null;

         for (Player p : mc.level.players()) {
            if (p != mc.player && p.isAlive() && !p.isSpectator() && p.distanceTo(mc.player) < 48.0F && (best == null || p.distanceTo(mc.player) < best.distanceTo(mc.player))) {
               best = p;
            }
         }

         if (best != null) {
            show(best, 1.0);
         }
      }
   }

   /** Auto Fullbox baut ihn gerade ein. */
   static void boxed(LivingEntity e) {
      Bar b = methodclient.core.Modules.get(Bar.class);
      if (e instanceof Player p && (b == null || b.box.value)) {
         show(p, b == null ? 6.0 : b.keep.get());
      }
   }

   public static class Bar extends Hud.Element {
      private final Setting.Bool box = this.bool("Bei Auto Fullbox kurz Inventar zeigen", true);
      private final Setting.Num keep = this.num("So lange", 6.0, 1.0, 60.0, 1.0, "Sekunden").when(() -> this.box.value);
      private final Setting.Bool fight = this.bool("Im Kampf zeigen", true);
      private final Setting.Bool always = this.bool("Immer den nächsten Spieler zeigen", false);
      private final Setting.Num max = this.num("Höchstens", 14.0, 4.0, 27.0, 1.0, "Items");
      private final Setting.Bool totems = this.bool("Totems in eigenem Slot", true)
         .tip("Wie viele Totems er noch hat, dahinter die verbrauchten. 5: genau, das geht nur in deiner eigenen Welt. ≈5: ihr habt dasselbe Kit bekommen, davon sind seine verbrauchten abgezogen. 1+: mindestens so viele. ?: noch keins gesehen. In sein Inventar lässt dich kein Server schauen");
      private float open;

      public Bar() {
         super("Gegner-Leiste", "Zeigt oben alle Items, die dein Gegner schon in der Hand hatte, aufgehoben hat oder trägt, mit Anzahl. Ausführlicher: „Inv erkennen“.", 50.0, 3.0, true, true);
         this.words = "Inventar Inventory Gegner Items lesen Fullbox";
      }

      @Override
      public void onTick() {
         watch(this.fight.value, this.always.value);
      }

      /** Das Wichtigste im Crystal-Kampf zuerst, alles andere so, wie es zuerst zu sehen war. So springt nichts herum. */
      private static final List<Item> FIRST = List.of(Items.END_CRYSTAL, Items.TOTEM_OF_UNDYING), THEN = List.of(
         Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.OBSIDIAN, Items.COBWEB, Items.EXPERIENCE_BOTTLE, Items.RESPAWN_ANCHOR, Items.GLOWSTONE
      );

      private static void add(List<ItemStack> to, List<Seen.Entry> from, List<Item> what, int most) {
         for (Item i : what) {
            for (Seen.Entry e : from) {
               if (e.stack.is(i) && to.size() < most) {
                  to.add(e.stack);
               }
            }
         }
      }

      private static List<ItemStack> items(Player p, int most, boolean totems) {
         List<ItemStack> l = new ArrayList<>();
         List<Seen.Entry> seen = Seen.first(p);
         if (!totems) {
            seen.removeIf(e -> e.stack.is(Items.TOTEM_OF_UNDYING));
         }

         add(l, seen, FIRST, most);

         for (EquipmentSlot s : ARMOR) {
            if (!p.getItemBySlot(s).isEmpty() && l.size() < most) {
               l.add(p.getItemBySlot(s));
            }
         }

         add(l, seen, THEN, most);

         for (Seen.Entry e : seen) {
            // Was er gerade anhat, steht schon da
            if (l.size() < most && !FIRST.contains(e.stack.getItem()) && !THEN.contains(e.stack.getItem()) && l.stream().noneMatch(s -> s.is(e.stack.getItem()))) {
               l.add(e.stack);
            }
         }

         return l;
      }

      @Override
      protected void paint(Draw d, boolean preview) {
         Player p = now();
         this.open += ((p != null || preview ? 1.0F : 0.0F) - this.open) * 0.2F;
         p = p == null ? preview ? mc.player : who : p;
         if (p == null || this.open < 0.02F) {
            this.idle = true;
            return;
         }

         List<ItemStack> l = items(p, this.max.i(), !this.totems.value);
         String left = Totems.left(p), gone = Tally.of(p).total > 0 ? "-" + Tally.of(p).total : "";
         float many = d.width(left, Hud.F), slot = this.totems.value ? 29.0F + many + (gone.isEmpty() ? 0.0F : 5.0F + d.width(gone, Hud.F)) : 0.0F, wide = slot + (slot > 0.0F && !l.isEmpty() ? 5.0F : 0.0F) + l.size() * 20.0F, was = d.alpha;
         d.alpha *= this.open;
         this.panel(d, Math.max(90.0F, 14.0F + wide), 40.0F);
         this.txt(d, d.clip(p.getName().getString(), this.w - 16.0F, Hud.N), this.x + this.w / 2.0F, this.y + 9.5F, Hud.N, Targets.friend(p) ? -6501489 : Theme.head(), 0.5F);
         float at = this.x + (this.w - wide) / 2.0F;
         if (slot > 0.0F) {
            d.round(at, this.y + 16.0F, slot, 20.0F, 5.0F, Draw.fade(Theme.line(), 0.5F));
            d.item(Items.TOTEM_OF_UNDYING.getDefaultInstance(), at + 4.0F, this.y + 18.0F, 16.0F, false);
            this.txt(d, left, at + 23.0F, this.y + 26.0F, Hud.F, left.equals("0") ? -6501489 : left.equals("?") ? Theme.muted() : Theme.text(), 0.0F);
            this.txt(d, gone, at + 28.0F + many, this.y + 26.0F, Hud.F, -998308, 0.0F);
            at += slot + 5.0F;
         }

         at += 2.0F;

         for (ItemStack s : l) {
            d.item(s, at, this.y + 18.0F, 16.0F, s.getCount() > 1);
            at += 20.0F;
         }

         d.alpha = was;
      }
   }

   public static class Card extends Hud.Element {
      private final Setting.Bool head = this.bool("Kopf zeigen", true);
      private final Setting.Bool armor = this.bool("Rüstung mit Haltbarkeit", true);
      private final Setting.Bool pops = this.bool("Verbrauchte Totems", true);
      private float open, bar = 1.0F;

      public Card() {
         super("Gegner-Karte", "Zeigt Kopf, Name, Leben, Rüstung und verbrauchte Totems von deinem Gegner. ≈ vor dem Leben heißt: Der Server schickt falsche Werte, darum ist es ausgerechnet.", 78.0, 55.0, true, true);
         this.words = "Leben Health Gegner Target HP";
      }

      @Override
      public void onTick() {
         // Ist die Leiste aus, schaut die Karte selbst, wer der Gegner ist
         Bar b = methodclient.core.Modules.get(Bar.class);
         if (b == null || !b.active()) {
            watch(true, false);
         }
      }

      @Override
      protected void paint(Draw d, boolean preview) {
         Player p = now();
         this.open += ((p != null || preview ? 1.0F : 0.0F) - this.open) * 0.2F;
         p = p == null ? preview ? mc.player : who : p;
         if (p == null || this.open < 0.02F) {
            this.idle = true;
            return;
         }

         float was = d.alpha;
         d.alpha *= this.open;
         this.panel(d, 150.0F, this.armor.value ? 56.0F : 38.0F);
         float left = this.x + 7.0F;
         if (this.head.value) {
            d.face(p, left, this.y + 6.0F, 26.0F);
            left += 33.0F;
         }

         float wide = this.x + this.w - 8.0F - left, hp = Life.of(p), part = Math.max(0.0F, Math.min(1.0F, Life.red(p) / p.getMaxHealth()));
         this.bar += (part - this.bar) * 0.15F;
         int n = this.pops.value ? methodclient.util.Tally.of(p).total : 0;
         this.txt(d, d.clip(p.getName().getString(), wide - (n > 0 ? 50.0F : 0.0F), Hud.N), left, this.y + 10.5F, Hud.N, Targets.friend(p) ? -6501489 : Theme.head(), 0.0F);
         if (n > 0) {
            this.txt(d, Lang.f(n == 1 ? "%s Totem" : "%s Totems", "-" + n), this.x + this.w - 8.0F, this.y + 10.5F, Hud.S, -998308, 1.0F);
         }

         d.round(left, this.y + 18.0F, wide, 5.0F, 2.5F, Draw.fade(Theme.line(), 0.7F));
         d.round(left, this.y + 18.0F, Math.max(5.0F, wide * this.bar), 5.0F, 2.5F, Render.healthColor(part));
         // Das Zeichen davor heißt: selbst ausgerechnet, der Server schickt falsche Werte
         this.txt(d, (Life.counted(p) ? "≈ " : "") + Lang.num(hp, 1) + " HP", left, this.y + 30.0F, Hud.F, Theme.text(), 0.0F);
         if (this.armor.value) {
            float at = this.x + 8.0F;

            for (EquipmentSlot s : ARMOR) {
               ItemStack i = p.getItemBySlot(s);
               if (!i.isEmpty()) {
                  d.item(i, at, this.y + 36.0F, 14.0F, false);
                  if (i.isDamageableItem()) {
                     float k = (float)Inv.durability(i);
                     d.rect(at + 17.0F, this.y + 38.0F + 10.0F * (1.0F - k), 2.0F, 10.0F * k, Render.healthColor(k));
                  }
               }

               at += 33.0F;
            }
         }

         d.alpha = was;
      }
   }
}
