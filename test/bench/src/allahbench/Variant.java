package allahbench;

import java.util.Locale;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Eine Variante: alles, was den Ablauf beeinflusst, fest aus der Nummer gewürfelt. Dieselbe Nummer ist immer dieselbe Lage. */
final class Variant {
   static final String[] KIND = {"Husk", "Bot", "Mensch"};
   static final String[] MOVE = {"steht", "auf mich zu", "von mir weg", "nach links", "nach rechts", "hüpft", "läuft und springt", "Zickzack"};
   static final String[] LAND = {
      "flach", "auf einem Block", "Kante", "Ecke außen", "Loch daneben", "Grube daneben", "er im Loch", "Stufe hoch", "Wand", "Ecke mit Wänden",
      "Steg", "Hügel und Dellen", "Krater", "Decke", "Obsidian liegt da", "er höher oder tiefer"
   };
   static final String[] BLOCK = {"stone", "obsidian", "end_stone", "netherrack", "dirt", "deepslate"};

   /** Ab dieser Nummer kommt zu jeder Lage noch etwas Besonderes dazu. */
   static final int WILD = 10000;
   static final String[] EXTRA = {
      "Goldapfel", "Zauberapfel", "er schnell", "er Sprungkraft", "er sanfter Fall", "Diamant", "Explosionsschutz", "er schleicht", "er schlägt zurück", "zweiter Gegner",
      "hoher Ping", "Ping schwankt", "wenig Crystals", "nur Totem in der Nebenhand", "ich schnell", "ich verletzt",
      "Gras", "Stufen", "Eis", "Spinnweben", "Wasser", "Bäume", "Zäune", "Schnee"
   };
   final java.util.Set<String> extra = new java.util.LinkedHashSet<>();

   final int id;
   final Random r;
   final int kind;
   final int in;
   final int out;
   final boolean late;
   final int up;
   final int down;
   final int prot;
   final float life;
   final int strength;
   final boolean hard;
   final double want;
   final double angle;
   final double ox;
   final double oz;
   final int move;
   final int turn;
   final boolean run;
   final int land;
   final int block;
   /** Seine Laufrichtung, wenn sie nichts mit mir zu tun hat. */
   final Vec3 way;
   /** So viele Ticks ist er schon unterwegs, bevor ich loslaufe. */
   final int lead;

   Variant(int id) {
      this.id = id;
      Random q = new Random(id * 7919L + 17L);
      q.nextLong();
      this.r = new Random(q.nextLong());
      double k = q.nextDouble();
      this.kind = k < 0.06 ? 0 : k < 0.53 ? 1 : 2;
      int ping = this.kind == 2 ? pick(q, 30, 35, 22, 13) : 0;
      this.in = (ping + 1) / 2;
      this.out = ping / 2;
      this.late = q.nextBoolean();
      int mine = pick(q, 55, 30, 15);
      this.up = mine / 2;
      this.down = mine - mine / 2;
      this.prot = pick(q, 0, 0, 0, 10, 80) == 3 ? 3 : q.nextDouble() < 0.12 ? 0 : 4;
      this.life = q.nextDouble() < 0.6 ? 20.0F : 9.0F + q.nextInt(11);
      this.strength = pick(q, 25, 15, 60);
      this.hard = q.nextDouble() < 0.75;
      this.want = 2.0 + q.nextDouble();
      this.angle = q.nextDouble() * 360.0;
      this.ox = (q.nextDouble() - 0.5) * 0.96;
      this.oz = (q.nextDouble() - 0.5) * 0.96;
      int m = this.kind == 0 ? 0 : pick(q, 36, 9, 9, 8, 8, 8, 12, 10);
      this.turn = 4 + q.nextInt(7);
      this.run = q.nextDouble() < 0.7;
      this.land = pick(q, 16, 9, 17, 6, 8, 6, 5, 5, 6, 3, 4, 5, 4, 3, 5, 5);
      this.block = pick(q, 55, 25, 6, 4, 5, 5);
      // Auf einem einzelnen Block oder im Loch kann er nur stehen oder hüpfen
      this.move = (this.land == 1 || this.land == 6) && m != 5 ? 0 : m;
      double a = q.nextDouble() * Math.PI * 2.0;
      this.way = new Vec3(Math.cos(a), 0.0, Math.sin(a));
      this.lead = Boolean.getBoolean("bench.kurz") || this.move == 0 ? 0 : 6 + new Random(id * 31337L + 5L).nextInt(12);
      if (id >= WILD) {
         Random e = new Random(id * 52361L + 11L);
         e.nextLong();
         int n = e.nextDouble() < 0.7 ? 1 : 2;

         while (this.extra.size() < n) this.extra.add(EXTRA[e.nextInt(EXTRA.length)]);
      }
   }

   boolean is(String what) {
      return this.extra.contains(what);
   }

   /** So weit kommt er in n Ticks, wenn er aus dem Stand losläuft. */
   double way(int n) {
      boolean fast = this.run && (this.move == 1 || this.move == 2 || this.move == 6), hop = this.move == 6, ground = true;
      double x = 0.0, s = 0.0, y = 0.0, vy = 0.0;

      for (int i = 0; i < n; i++) {
         boolean was = ground;
         if (hop && ground) {
            vy = 0.42;
            s += fast ? 0.2 : 0.0;
         }

         s += (ground ? 0.098 : 0.0196) * (fast ? 1.3 : 1.0) * (this.move == 7 && i / this.turn % 2 == 1 ? -1.0 : 1.0);
         x += s;
         if (hop) {
            y += vy;
            ground = y <= 0.0;
            if (ground) y = vy = 0.0;
            else vy = (vy - 0.08) * 0.98;
         }

         s *= was ? 0.546 : 0.91;
      }

      return x;
   }

   static int pick(Random r, int... share) {
      int sum = 0;

      for (int s : share) sum += s;

      int x = r.nextInt(sum);

      for (int i = 0; i < share.length; i++) {
         if ((x -= share[i]) < 0) return i;
      }

      return 0;
   }

   String text() {
      return String.format(
         Locale.ROOT, "%d|%s|%d+%d%s|%d|p%d|%.0f|s%d|%s|%.2f|%.0f|%.2f %.2f|%s|%s|%s", this.id, KIND[this.kind], this.in, this.out, this.late ? "s" : "", this.up + this.down,
         this.prot, this.life, this.strength, this.hard ? "schwer" : "normal", this.want, this.angle, this.ox, this.oz, MOVE[this.move], LAND[this.land], BLOCK[this.block]
      );
   }
}
