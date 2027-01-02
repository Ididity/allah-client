package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Wie schnell der Server gerade wirklich läuft und wie gleichmäßig alles ankommt.
 * Aufladen und Treffer-Schutz zählt er in seinen eigenen Ticks. Schafft er nur 18 in der Sekunde, dauert beides länger als in meinem Spiel,
 * und ein Schlag, der hier schon gehen würde, bringt dort noch nichts.
 */
public final class Pace {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final int KEEP = 6;
   /** Meine Zeit für einen Tick in Millisekunden. */
   private static final double TICK = 50.0;
   /** Steht es schlechter, warte ich lieber noch einen Tick: Ein Schlag ins Leere kostet viel mehr. */
   private static final double RISK = 0.1;
   private static final double CALM = 0.05;
   /** Aus den letzten Zeit-Paketen: so viele Ticks des Servers lagen dazwischen, und so lange hat ein Tick gedauert. */
   private static final int[] ticks = new int[KEEP];
   private static final double[] took = new double[KEEP];
   private static int heard;
   private static long lastGame = -1L, lastTime;
   private static volatile double slow = 1.0, shake = CALM;
   private static int charged;

   private Pace() {
   }

   /** Neuer Server: Alles Gemessene gilt nicht mehr. */
   public static void reset() {
      heard = 0;
      lastGame = -1L;
      slow = 1.0;
      shake = CALM;
   }

   /** Etwa jede Sekunde schickt der Server, bei welchem Tick er ist. */
   public static void heard(long game) {
      long t = Rot.clock.getAsLong(), n = game - lastGame;
      double one = (t - lastTime) / 1.0E6 / Math.max(1L, n);
      boolean known = lastGame >= 0L;
      lastGame = game;
      lastTime = t;
      // Neue Welt, Pause, oder die Zeit wurde verstellt: Daraus lässt sich nichts lesen
      if (known && n >= 1L && n <= 200L && one >= 5.0 && one <= 500.0) {
         ticks[heard % KEEP] = (int)n;
         took[heard % KEEP] = one;
         heard++;
         measure();
      }
   }

   private static void measure() {
      int n = Math.min(heard, KEEP), worst = 0;
      for (int i = 1; i < n; i++) {
         worst = took[i] > took[worst] ? i : worst;
      }

      // Ein einzelner Hänger soll mich nicht acht Sekunden lang bremsen
      double sum = 0.0, count = 0.0;
      for (int i = 0; i < n; i++) {
         if (n < 4 || i != worst) {
            sum += took[i] * ticks[i];
            count += ticks[i];
         }
      }

      double mean = sum / count, off = 0.0;
      if (n > 1) {
         // Was gerade war, sagt am meisten: Laufen die letzten beiden Sekunden schneller oder langsamer als der Schnitt, gilt das
         double a = took[(heard - 1) % KEEP], b = took[(heard - 2) % KEEP];
         mean = Math.max(Math.min(a, b), Math.min(mean, Math.max(a, b)));
      }

      for (int i = 0; i < n; i++) {
         if (n < 4 || i != worst) {
            off += Math.abs(took[i] - mean) * ticks[i];
         }
      }

      slow = Math.max(1.0, Math.min(5.0, mean / TICK));
      shake = Math.max(CALM, Math.min(0.5, 1.25 * off / (n < 4 ? n : n - 1) / TICK));
   }

   /** So viele von meinen Ticks dauert einer beim Server. Nie unter 1. */
   public static double slow() {
      return slow;
   }

   /** So viele Ticks schafft der Server gerade in der Sekunde. */
   public static double tps() {
      return 20.0 / slow;
   }

   /** Wie wahrscheinlich hat der Server nach k von meinen Ticks noch keine n von seinen geschafft? Seine Ticks fangen nicht dann an, wenn meine anfangen, und nicht jedes Paket braucht gleich lang. */
   public static double early(double n, double k) {
      double x = n - k / slow, z = x / shake;
      if (z < -4.0) {
         return 0.0;
      }

      double below = 1.0 / (1.0 + Math.exp(-1.702 * z)), bell = 0.3989 * Math.exp(-0.5 * z * z);
      return Math.max(0.0, Math.min(1.0, x * below + shake * bell));
   }

   /** So viele von meinen Ticks muss ich warten, bis der Server n geschafft hat. safe: auch wenn ein Paket mal schneller oder langsamer ist. */
   public static int wait(int n, boolean safe) {
      int k = n;
      while (k < 6 * n && early(n, k) > (safe ? 0.012 : RISK)) {
         k++;
      }

      return k;
   }

   /** Nach so vielen von meinen Ticks ist der Schutz nach einem Treffer eher schon vorbei als noch an. */
   public static int likely() {
      return (int)Math.ceil(9.5 * slow - 1.0E-6);
   }

   /** Wie wahrscheinlich ist der Schutz schon nach k von meinen Ticks vorbei? */
   public static double over(double k) {
      double x = 10.0 - k / slow;
      return 1.0 - Math.max(0.0, Math.min(1.0, lift(x) - lift(x - 1.0)));
   }

   private static double lift(double x) {
      double z = x / shake;
      return z < -4.0 ? 0.0 : z > 4.0 ? x : x / (1.0 + Math.exp(-1.702 * z)) + shake * 0.3989 * Math.exp(-0.5 * z * z);
   }

   /** So lange zählt nach einem Treffer der nächste sicher noch nicht voll. Der Server zählt zehn Ticks. */
   public static int gap() {
      return wait(10, true);
   }

   /** Um so viele Ticks früher ist der nächste Treffer auch schon ziemlich sicher drin, null oder eins. */
   public static int brave() {
      return Math.min(1, gap() - wait(10, false));
   }

   // ---- Aufladen

   /** Zählt mit, seit wann meine Waffe lädt. Das Spiel selbst hört auf zu zählen, sobald sie bei ihm voll ist. */
   public static void tick() {
      if (mc.player == null) {
         charged = 0;
         return;
      }

      if (mc.player.getMainHandItem().getItem() != held) {
         held = mc.player.getMainHandItem().getItem();
         heldAt = Inv.now();
      }

      float f = mc.player.getAttackStrengthScale(0.0F);
      int raw = Math.round(f * mc.player.getCurrentItemAttackStrengthDelay());
      charged = f < 1.0F ? raw : Math.min(200, Math.max(raw, charged + 1));
   }

   private static net.minecraft.world.item.Item held;
   private static long heldAt = -100L;

   /** So viele Ticks lädt das, was ich in der Hand habe. Nach einem Wechsel erfährt mein Spiel das neue Tempo erst einen Ping später vom Server, bis dahin rechne ich es selbst aus. */
   private static float full() {
      if (mc.player.getMainHandItem().getItem() == held && Inv.now() - heldAt > Spots.ping() + 3L) {
         return mc.player.getCurrentItemAttackStrengthDelay();
      }

      double v = mc.player.getAttributeBaseValue(Attributes.ATTACK_SPEED) + Inv.attribute(mc.player.getMainHandItem(), EquipmentSlot.MAINHAND, Attributes.ATTACK_SPEED);
      if (mc.player.hasEffect(MobEffects.HASTE)) {
         v *= 1.0 + 0.1 * (mc.player.getEffect(MobEffects.HASTE).getAmplifier() + 1);
      }

      if (mc.player.hasEffect(MobEffects.MINING_FATIGUE)) {
         v *= 1.0 - 0.1 * (mc.player.getEffect(MobEffects.MINING_FATIGUE).getAmplifier() + 1);
      }

      return (float)(20.0 / Math.max(0.1, v));
   }

   private static int since() {
      float f = mc.player.getAttackStrengthScale(0.0F);
      int raw = Math.round(f * mc.player.getCurrentItemAttackStrengthDelay());
      return f < 1.0F ? raw : Math.max(raw, charged);
   }

   /** So weit ist mein Schlag beim Server aufgeladen, 0 bis 1. sure: Er soll es ziemlich sicher sein, sonst nur im Schnitt. */
   public static float charge(boolean sure) {
      int v = since(), n = v;
      while (n > 0 && early(n + 1, v + 1) > (sure ? RISK : 0.5)) {
         n--;
      }

      return Math.min(1.0F, (n + 0.5F) / full());
   }

   /** So viele Ticks noch, bis der Server meinen Schlag für über want aufgeladen hält. Ab 0.9 gibt es den Rückstoß vom Sprint. */
   public static int until(double want) {
      int n = (int)Math.floor(want * full() - 0.5 + 1.0E-3) + 1, v = since(), k = 0;
      while (k < 80 && (v + k < n || early(n + 1, v + 1 + k) > RISK)) {
         k++;
      }

      return k;
   }
}
