package methodclient.modules;

import methodclient.core.Category;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.util.Act;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Targets;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;

/** Nach einem Treffer nimmt der Gegner eine halbe Sekunde lang kaum Schaden. So lange hält das hier den Schlag auf den Crystal zurück. */
public class CrystalTiming extends Module {
   private final Setting.Bool mine = this.bool("Auch bei deinen eigenen Klicks", true);
   private final Setting.Num most = this.num("Höchstens warten", 11.0, 1.0, 20.0, 1.0, "Ticks");
   private final Setting.Num least = this.num("Nur ab diesem Schaden", 3.0, 0.0, 20.0, 0.5, "").tip("Macht der Crystal beim Gegner weniger Schaden, wird nicht gewartet");
   private Entity crystal;
   private LivingEntity prey;
   private long until, since;
   /** So lange schützt ihn sein letzter Treffer noch. */
   private int left;
   /** Der zurückgehaltene Schlag geht gerade raus. */
   private static boolean now;

   public CrystalTiming() {
      super("Crystal-Timing", Category.CRYSTAL, false, "Sprengt Crystals erst, wenn der Gegner nach einem Treffer wieder vollen Schaden nimmt. Schlägst du zu früh drauf, wartet der Client den kurzen Rest ab.");
      this.words = "Hit Protection Schutzzeit Iframes Hurttime Crystal warten";
      this.defaultOn();
   }

   @Override
   public void onDisable() {
      this.crystal = null;
   }

   /** Wer von diesem Crystal am meisten abbekommt. */
   private LivingEntity best(Entity c) {
      LivingEntity best = null;
      float top = this.least.f();

      for (Player p : mc.level.players()) {
         if (p != mc.player && p.isAlive() && Targets.foe(p) && p.distanceToSqr(c) < 144.0) {
            float d = Dmg.explosion(p, c.position(), 6.0F);
            if (d >= top) {
               top = d;
               best = p;
            }
         }
      }

      return best;
   }

   /** true: Dieser Schlag kommt erst gleich, wenn der Schaden wieder voll zählt. */
   public static boolean later(Entity e) {
      CrystalTiming m = Modules.get(CrystalTiming.class);
      if (now || m == null || !m.active() || !(e instanceof EndCrystal)) {
         return false;
      }

      Module by = Modules.current;
      // T-Tap und Dtap haben das schon in ihrem Plan
      if (by instanceof Crystal.AutoTTap || by instanceof Crystal.AutoDtap || by == null && !m.mine.value) {
         return false;
      }

      long tick = Inv.now();
      if (m.crystal == e) {
         if (tick < m.until && Dmg.protectedFor(m.prey) > 0) {
            return true;
         }

         m.crystal = null;
         return false;
      }

      LivingEntity p = m.best(e);
      int left = p == null ? 0 : Dmg.protectedFor(p);
      if (left <= 0 || left > Math.ceil(m.most.get() * methodclient.util.Pace.slow() - 0.01)) {
         return false;
      }

      // Reicht der Rest schon für ein Totem oder geht fast nichts verloren, dann sofort
      float raw = Dmg.explosionRaw(p, e.position(), 6.0F), rest = Dmg.counts(p, raw);
      if (rest > raw * 0.95F || rest > 0.0F && Dmg.reduce(p, rest) >= Dmg.health(p)) {
         return false;
      }

      m.crystal = e;
      m.prey = p;
      m.until = tick + left + 2L;
      m.since = tick;
      m.left = left;
      return true;
   }

   @Override
   public void onTick() {
      Entity c = this.crystal;
      if (c == null) {
         return;
      }

      int left = Dmg.protectedFor(this.prey);
      if (left > this.left && Inv.now() - this.since < 2L * this.most.i()) {
         // Inzwischen hat ihn noch jemand getroffen, der Schutz fängt von vorne an. Trifft ihn ständig einer, wartet der Crystal aber nicht ewig
         this.until = Inv.now() + left + 2L;
      }

      this.left = left;
      if (c.isRemoved() || c.level() != mc.level || Act.distance(c) > mc.player.entityInteractionRange()) {
         this.crystal = null;
      } else if (Inv.now() >= this.until || left <= 0) {
         this.crystal = null;
         now = true;

         try {
            Act.attack(c);
         } finally {
            now = false;
         }
      }
   }
}
