package methodclient.core;

import methodclient.modules.Pvp;
import methodclient.util.Dmg;
import methodclient.util.Targets;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class Rules {
   public final Setting.Mode keyMode;
   public final Setting.Bool inList;
   public final Setting.Bool message;
   public final Setting.Bool sound;
   public final Setting.Bool offDeath;
   public final Setting.Bool offLeave;
   public final Setting.Bool offHit;
   private final Setting.Mode sneak;
   private final Setting.Mode sprint;
   private final Setting.Mode ground;
   private final Setting.Mode water;
   private final Setting.Mode mouse;
   private final Setting.Mode screen;
   private final Setting.Mode dim;
   private final Setting.Mode mode;
   private final Setting.Num below;
   private final Setting.Num above;
   private final Setting.Num hunger;
   private final Setting.Num enemy;
   private final Setting.Num start;
   private final Setting.Bool eat;
   private final Setting.Bool mine;
   private final Setting.Bool glide;
   private final Setting.Bool ride;
   private final Setting.Bool swim;
   private final Setting.Bool macro;
   private final Setting.Listing hand;
   private int since;

   Rules(List<Setting> l) {
      l.add(new Setting.Header("Allgemein").closed());
      l.add(this.keyMode = new Setting.Mode("Taste wirkt", 0, "Umschalten", "An solange gehalten", "Aus solange gehalten"));
      l.add(this.message = new Setting.Bool("Meldung beim Umschalten", true));
      l.add(this.sound = new Setting.Bool("Ton beim Umschalten", false));
      l.add(this.inList = new Setting.Bool("In der Modul-Liste zeigen", true));
      l.add(this.offDeath = new Setting.Bool("Beim Tod ausschalten", false));
      l.add(this.offLeave = new Setting.Bool("Beim Verlassen der Welt ausschalten", false));
      l.add(this.offHit = new Setting.Bool("Ausschalten, wenn ich Schaden nehme", false));
      l.add(new Setting.Header("Nur aktiv, wenn …").closed());
      l.add(this.sneak = new Setting.Mode("Schleichen", 0, "Egal", "Nur beim Schleichen", "Nicht beim Schleichen"));
      l.add(this.sprint = new Setting.Mode("Sprinten", 0, "Egal", "Nur beim Sprinten", "Nicht beim Sprinten"));
      l.add(this.ground = new Setting.Mode("Boden", 0, "Egal", "Nur am Boden", "Nur in der Luft"));
      l.add(this.water = new Setting.Mode("Wasser", 0, "Egal", "Nur im Wasser", "Nicht im Wasser"));
      l.add(this.mouse = new Setting.Mode("Maustaste gedrückt", 0, "Egal", "Linke", "Rechte", "Eine von beiden"));
      l.add(this.screen = new Setting.Mode("Menüs", 0, "Egal", "Nur ohne offenes Menü", "Nur mit offenem Menü"));
      l.add(this.dim = new Setting.Mode("Dimension", 0, "Überall", "Oberwelt", "Nether", "Ende"));
      l.add(this.mode = new Setting.Mode("Spielmodus", 0, "Egal", "Überleben", "Kreativ"));
      l.add(this.below = new Setting.Num("Nur unter", 0.0, 0.0, 40.0, 0.5, "Leben").zero("Aus"));
      l.add(this.above = new Setting.Num("Nur über", 0.0, 0.0, 40.0, 0.5, "Leben").zero("Aus"));
      l.add(this.hunger = new Setting.Num("Nur ab", 0.0, 0.0, 20.0, 1.0, "Hunger").zero("Aus"));
      l.add(this.enemy = new Setting.Num("Nur mit Gegner näher als", 0.0, 0.0, 64.0, 1.0, "Blöcke").zero("Aus"));
      l.add(this.hand = new Setting.Listing("Nur mit diesen Items in der Hand (leer = egal)", Setting.Kind.ITEM));
      l.add(this.start = new Setting.Num("Erst starten nach", 0.0, 0.0, 100.0, 1.0, "Ticks").zero("Sofort"));
      l.add(new Setting.Header("Pause machen …").closed());
      l.add(this.eat = new Setting.Bool("Beim Essen und Blocken", false));
      l.add(this.mine = new Setting.Bool("Beim Abbauen", false));
      l.add(this.glide = new Setting.Bool("Beim Elytra-Flug", false));
      l.add(this.ride = new Setting.Bool("Beim Reiten", false));
      l.add(this.swim = new Setting.Bool("Beim Schwimmen", false));
      l.add(this.macro = new Setting.Bool("Während ein Makro läuft", false));
   }

   private static boolean no(Setting.Mode m, boolean state) {
      return m.is(1) && !state || m.is(2) && state;
   }

   boolean ok() {
      if (this.check()) {
         return ++this.since > this.start.i();
      }

      this.since = 0;
      return false;
   }

   private boolean check() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (no(this.sneak, p.isShiftKeyDown()) || no(this.sprint, p.isSprinting()) || no(this.ground, p.onGround()) || no(this.water, p.isInWater())) {
         return false;
      }

      if ((!this.screen.is(1) || mc.gui.screen() == null) && (!this.screen.is(2) || mc.gui.screen() != null)) {
         if ((!this.mode.is(1) || !p.isCreative()) && (!this.mode.is(2) || p.isCreative())) {
            boolean l = mc.options.keyAttack.isDown();
            boolean r = mc.options.keyUse.isDown();
            if ((!this.mouse.is(1) || l) && (!this.mouse.is(2) || r) && (!this.mouse.is(3) || l || r)) {
               if (!this.dim.is(0) && mc.level.dimension() != (this.dim.is(1) ? Level.OVERWORLD : (this.dim.is(2) ? Level.NETHER : Level.END))) {
                  return false;
               }

               if ((this.below.off() || !(Dmg.health(p) >= this.below.get())) && (this.above.off() || !(Dmg.health(p) <= this.above.get()))) {
                  if (!this.hunger.off() && p.getFoodData().getFoodLevel() < this.hunger.get()) {
                     return false;
                  }

                  if (!this.hand.ids.isEmpty() && !this.hand.has(p.getMainHandItem().getItem())) {
                     return false;
                  }

                  if ((!this.eat.value || !p.isUsingItem())
                     && (!this.mine.value || mc.gameMode == null || !mc.gameMode.isDestroying())
                     && (!this.glide.value || !p.isFallFlying())
                     && (!this.ride.value || !p.isPassenger())
                     && (!this.swim.value || !p.isSwimming())
                     && (!this.macro.value || Pvp.busy <= 0)) {
                     if (!this.enemy.off()) {
                        for (Player e : mc.level.players()) {
                           if (e != p && !e.isSpectator() && !Targets.friend(e) && e.distanceTo(p) < this.enemy.get()) {
                              return true;
                           }
                        }

                        return false;
                     } else {
                        return true;
                     }
                  } else {
                     return false;
                  }
               } else {
                  return false;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
