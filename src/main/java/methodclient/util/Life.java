package methodclient.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Das Leben anderer Spieler. Passt ein Wert vom Server nicht zu dem, was passiert ist, wird es aus Treffern, Heilung und Totems ausgerechnet. */
public final class Life {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Map<UUID, Life> ALL = new HashMap<>();
   /** So genau trifft die eigene Rechnung mindestens, wenn der Server die Wahrheit sagt. */
   private static final float NEAR = 1.5F;
   /** Wie oft ein Wert nicht stimmen konnte und wie oft er genau gepasst hat, über alle Spieler auf diesem Server. */
   private static float lies, truths;
   private static Object server;

   /** Mitgerechnet seit dem letzten Wert, der gepasst hat. */
   private final Sum near = new Sum();
   /** Mitgerechnet, seit er zu sehen ist. Da war er vermutlich voll. */
   private final Sum whole = new Sum();
   private float told = -1.0F;
   /** Der letzte Wert vom Server kann nicht stimmen. */
   private boolean odd;
   private int fits, known;
   private int hurtTime;
   private long hurtAt = -100L, popAt = -100L, seen = -100L;
   /** Bis dahin können Treffer und neues Leben noch unterwegs sein. */
   private long busy = -100L;
   /** In dieser Zeit ausgerechnet und wirklich verloren, und was sich seit der letzten Änderung angesammelt hat. */
   private float due, lost, silent;
   private boolean vague;
   /** Wann er zuletzt einen Heiltrank abbekommen hat. Der macht auf einen Schlag viel Leben. */
   private long healedAt = -100L;
   /** Wann zuletzt Schaden kam, und ob sich der Wert auch ohne Schaden ändert. */
   private long harmed = -100L;
   private boolean lively;

   /** Hier ist seit dem letzten Tick ein Wurftrank mit Heilung zerplatzt. */
   private static final List<Vec3> SPLASHES = new ArrayList<>();
   /** Wie viele Heiltränke ich schon zerplatzen sah. */
   public static int splashes;

   private static final class Sum {
      float hearts = 20.0F, gold, fast = 10.0F;
      long goldEnd, regenEnd;

      void hurt(float amount) {
         float first = Math.min(this.gold, amount);
         this.gold -= first;
         // Solange er steht, hat er noch etwas
         this.hearts = Math.max(0.5F, this.hearts - (amount - first));
      }

      void pop(long now) {
         this.hearts = 1.0F;
         this.gold = 8.0F;
         this.goldEnd = now + 100L;
         this.regenEnd = now + 900L;
      }

      void ate(float worth, long now) {
         this.fast = 10.0F;
         if (worth > 0.0F) {
            boolean big = worth > 10.0F;
            this.gold = Math.max(this.gold, big ? 16.0F : 4.0F);
            this.goldEnd = now + 2400L;
            this.regenEnd = Math.max(this.regenEnd, now + (big ? 400L : 100L));
         }
      }

      /**
       * Heilung durch Effekt und durch Sattsein. steps: Der Server meldet jede Änderung, nur mit falschem Wert. Dann heißt
       * eine Meldung ohne Schaden genau ein halbes Herz mehr.
       */
      void tick(long now, float most, boolean steps, boolean step) {
         if (now >= this.goldEnd) {
            this.gold = 0.0F;
         }

         if (steps) {
            if (step) {
               this.hearts = Math.min(this.hearts + 1.0F, most);
            }

            return;
         }

         if (now < this.regenEnd && now % 25L == 0L) {
            this.hearts++;
         }

         if (this.hearts < most && now % (this.fast > 0.0F ? 10L : 80L) == 0L) {
            this.hearts++;
            this.fast--;
         }

         this.hearts = Math.min(this.hearts, most);
      }

      void set(float hearts, float gold) {
         this.hearts = hearts;
         this.gold = gold;
      }
   }

   private Life() {
   }

   /** Ein Wurftrank, der sofort wirkt, ist zerplatzt. */
   public static void splash(BlockPos at, int color) {
      if (mc.level != null && (color & 0xFFFFFF) == (MobEffects.INSTANT_HEALTH.value().getColor() & 0xFFFFFF)) {
         SPLASHES.add(Vec3.atCenterOf(at));
         splashes++;
      }
   }

   /** So viel Leben hat er gerade auf einen Schlag bekommen. */
   static void healed(LivingEntity e, float amount) {
      if (e instanceof Player && e != mc.player) {
         Life l = get(e);
         l.healedAt = Inv.now();
         l.near.hearts = Math.min(e.getMaxHealth(), l.near.hearts + amount);
         l.whole.hearts = Math.min(e.getMaxHealth(), l.whole.hearts + amount);
      }
   }

   private static Life get(LivingEntity e) {
      return ALL.computeIfAbsent(e.getUUID(), k -> new Life());
   }

   /** Auf diesem Server ist das Leben der anderen meistens erfunden. */
   private static boolean liar() {
      return lies >= 3.0F && lies > truths * 0.5F;
   }

   private static Sum sum(LivingEntity e) {
      if (!(e instanceof Player) || e == mc.player) {
         return null;
      }

      Life l = ALL.get(e.getUUID());
      return l == null ? null : liar() ? l.whole : l.odd ? l.near : null;
   }

   /** Herzen und gelbe Herzen zusammen, so gut man es wissen kann. */
   public static float of(LivingEntity e) {
      Sum s = sum(e);
      return s == null ? e.getHealth() + e.getAbsorptionAmount() : s.hearts + s.gold;
   }

   /** Nur die roten Herzen. */
   public static float red(LivingEntity e) {
      Sum s = sum(e);
      return s == null ? e.getHealth() : s.hearts;
   }

   /** Der Wert vom Server kann nicht stimmen, darum ist es ausgerechnet. */
   public static boolean counted(LivingEntity e) {
      return sum(e) != null;
   }

   /** Für den Test: Werte, die nicht stimmen konnten, und solche, die genau gepasst haben. */
   public static String score() {
      return Math.round(lies) + " falsch, " + Math.round(truths) + " richtig";
   }

   /** Ausgerechneter Schaden. sure: Es war mein Schlag oder eine Explosion, dann stimmt er ziemlich genau. at: seit wann er da ist. */
   static void hurt(LivingEntity e, float amount, boolean sure, long at) {
      if (e instanceof Player && e != mc.player) {
         Life l = get(e);
         if (l.popAt >= at) {
            // Genau dieser Treffer hat das Totem gekostet, danach hat er wieder ein halbes Herz
            l.open(Inv.now());
            l.harmed = Inv.now();
            return;
         }

         l.near.hurt(amount);
         l.whole.hurt(amount);
         l.open(Inv.now());
         l.due += amount;
         l.harmed = Inv.now();
         l.silent += amount;
         l.vague |= !sure;
      }
   }

   static void pop(LivingEntity e) {
      if (e instanceof Player && e != mc.player) {
         Life l = get(e);
         l.popAt = Inv.now();
         l.near.pop(l.popAt);
         l.whole.pop(l.popAt);
      }
   }

   static void ate(LivingEntity e, float worth) {
      if (e instanceof Player && e != mc.player) {
         Life l = get(e);
         l.near.ate(worth, Inv.now());
         l.whole.ate(worth, Inv.now());
      }
   }

   private void open(long now) {
      if (now > this.busy) {
         this.due = this.lost = 0.0F;
         this.vague = false;
      }

      this.busy = now + 6L;
   }

   public static void clear() {
      ALL.clear();
      SPLASHES.clear();
      lies = truths = 0.0F;
   }

   public static void tick() {
      if (mc.level == null || mc.player == null) {
         ALL.clear();
         return;
      }

      if (server != mc.getConnection()) {
         server = mc.getConnection();
         ALL.clear();
         lies = truths = 0.0F;
      }

      long now = Inv.now();

      for (Player p : mc.level.players()) {
         if (p != mc.player) {
            for (Vec3 s : SPLASHES) {
               double far = Math.sqrt(p.getBoundingBox().distanceToSqr(s));
               if (far < 4.5) {
                  // Meistens ist es Heilung II: acht Leben, weiter weg weniger
                  healed(p, (float)(8.0 * Math.max(0.1, 1.0 - far / 4.0)));
               }
            }

            Life l = get(p);
            long away = now - l.seen;
            if (away > 3L) {
               // Zwischendurch war er nicht zu sehen: Der alte Wert sagt nichts mehr, und geheilt hat er sich auch
               l.told = -1.0F;
               l.whole.hearts += Math.min(20L, away / 20L);
            }

            l.tick(p, now);
            l.seen = now;
         }
      }

      SPLASHES.clear();
      ALL.values().removeIf(l -> now - l.seen > 1200L || now < l.seen);
   }

   /** Nur die letzten Meldungen zählen, sonst dauert es ewig, bis auffällt, dass der Server jetzt anders antwortet. */
   private static void judge(boolean lie) {
      if (lies + truths > 40.0F) {
         lies *= 0.5F;
         truths *= 0.5F;
      }

      if (lie) {
         lies++;
      } else {
         truths++;
      }
   }

   private void lie() {
      judge(true);
      this.fits = 0;
      this.silent = 0.0F;
      if (!this.odd) {
         this.odd = true;
         if (this.known < 2) {
            // Noch nie hat etwas gepasst: dann war auch der erste Wert schon falsch
            this.near.set(this.whole.hearts, this.whole.gold);
         }
      }
   }

   private void truth() {
      judge(false);
      this.fits++;
      this.known++;
   }

   private void tick(Player p, long now) {
      float h = p.getHealth(), gold = p.getAbsorptionAmount(), most = p.getMaxHealth();
      if (!p.isAlive() || h <= 0.0F) {
         this.told = -1.0F;
         this.odd = false;
         this.known = this.fits = 0;
         this.lively = false;
         this.due = this.lost = this.silent = 0.0F;
         this.busy = -100L;
         this.near.set(most, 0.0F);
         this.whole.set(most, 0.0F);
         this.near.fast = this.whole.fast = 10.0F;
         return;
      }

      if (p.hurtTime > this.hurtTime) {
         this.hurtAt = this.harmed = now;
         this.open(now);
      }

      if (now - Dmg.blastTick(p) <= 1L && Dmg.lastBlast(p) > 0.0F) {
         // Eben ist an ihm etwas explodiert. Das neue Leben ist schon da, ausgerechnet ist der Schaden erst im nächsten Tick
         this.open(now);
      }

      this.hurtTime = p.hurtTime;
      float d = this.told < 0.0F ? 0.0F : h - this.told;
      boolean step = Math.abs(d) > 0.01F && now - this.harmed > 1L && now - this.popAt > 3L;
      this.lively |= step;
      this.near.tick(now, most, this.lively, step);
      this.whole.tick(now, most, this.lively, step);
      boolean fits = Math.abs(h - this.near.hearts) <= NEAR, popped = now - this.popAt <= 3L;
      if (Math.abs(d) > 0.01F) {
         this.silent = 0.0F;
         if (!popped) {
            if (d < 0.0F) {
               this.lost -= d;
               // Wer Leben verliert, wird rot. Nur in der Schutzzeit danach geht es ohne
               if (now - this.hurtAt > 12L && !fits) {
                  this.lie();
               }
            } else if (d <= 1.01F) {
               this.truth();
            } else if (d > 2.5F && now - this.healedAt <= 3L) {
               // Der Trank. Wie stark er war, weiß der Server besser
               if (!this.odd) {
                  this.near.set(h, gold);
               }
            } else if (d > 2.5F && !fits && h >= most - 0.01F && now - this.popAt > 8L && !liar()) {
               // Auf einen Schlag ganz voll: So heilen Befehle, Kits und Übungs-Bots nach jeder Runde. Wer das nicht glaubt, nimmt danach zu schwache Crystals
               this.near.set(h, gold);
               this.whole.set(h, gold);
               this.odd = false;
            } else if (d > 2.5F && !fits) {
               // Von selbst heilt man nur in kleinen Schritten
               this.lie();
            }
         }
      }

      // Nach einem Totem hat er genau ein halbes Herz. Steht da etwas anderes, ist es erfunden
      if (now - this.popAt == 4L && h > this.near.hearts + 2.5F) {
         this.lie();
      }

      boolean quiet = now > this.busy;
      if (quiet && this.busy > 0L) {
         this.busy = -100L;
         if (now - this.popAt > 8L && this.due > 0.0F && !this.vague) {
            if (this.lost > this.due * 1.6F + 4.0F) {
               this.lie();
            } else if (this.lost > 0.05F && Math.abs(this.lost - this.due) <= 1.0F + this.due * 0.3F) {
               this.truth();
            }
         }

         // Mehrere sichere Treffer, und das Leben hat sich nicht gerührt
         if (this.silent > 2.5F && gold <= 0.0F && this.near.gold <= 0.0F && now - this.popAt > 8L) {
            this.lie();
         }
      }

      // Hat sonst immer alles gepasst, war es wohl doch keine Lüge, sondern etwas, das ich nicht kenne
      // Passt der Wert zu allem, seit er zu sehen ist, war der Wert davor die Lüge, auf die ich hereingefallen bin
      boolean right = fits || Math.abs(h - this.whole.hearts) <= NEAR;
      if (this.odd && (quiet && right || this.fits >= (truths > lies * 5.0F + 5.0F ? 1 : 3))) {
         this.odd = false;
      }

      if (!this.odd && quiet || popped && !liar() && fits) {
         this.near.set(h, gold);
      }

      this.told = h;
   }
}
