package methodclient.gui;

import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.modules.Client;
import methodclient.render.Draw;
import methodclient.render.Theme;
import methodclient.util.Compat;
import methodclient.util.Pay;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Alle Minispiele. Jedes bekommt sein Modul, damit es sich beim Schließen wieder ausschaltet. */
public final class Minigame {
   private Minigame() {
   }

   /** Gemeinsame Basis: Rahmen zeichnen, Knopf-Helfer, Modul beim Schließen aus. */
   public abstract static class Game extends UiScreen {
      final Module mod;
      /** Eigene Uhr für die Animationen in Sekunden. Sie läuft nur, solange gemalt wird. */
      double time;
      private double party = -10.0;
      private float partyX;
      private float partyY;

      Game(String title, Module mod) {
         super(title, from());
         this.mod = mod;
      }

      /** Mit Esc geht es dahin zurück, wo man herkam: ins Menü oder direkt ins Spiel. */
      private static Screen from() {
         Screen s = mc.gui.screen();
         return s instanceof Game g ? g.parent : (s instanceof UiScreen ? s : null);
      }

      float[] frame(float w, float h) {
         this.time += this.dt * speed();
         float e = ease(this.open);
         this.d.alpha = e;
         float x = (this.d.w - w) / 2.0F;
         float y = (this.d.h - h) / 2.0F + (1.0F - e) * 10.0F;
         this.d.glow(x + 5.0F, y + 5.0F, w - 10.0F, h - 10.0F, 10.0F, 26.0F, -1610612736);
         this.d.roundV(x, y, w, h, 12.0F, Theme.bg(), Theme.deep());
         this.d.frame(x + 0.7F, y + 0.7F, w - 1.4F, h - 1.4F, 12.0F, 1.2F, 1.0F);
         this.d.text(Lang.t(this.titleText()), this.d.w / 2.0F, y + 24.0F, Draw.Font.HEAD, Theme.head(), 0.5F);
         return new float[]{x, y};
      }

      abstract String titleText();

      boolean button(float x, float y, float w, String t, boolean gold, Runnable r) {
         return this.button(x, y, w, t, gold, true, r);
      }

      /** ready: false zeigt den Knopf blass und ohne Klick, zum Beispiel solange Karten fliegen. */
      boolean button(float x, float y, float w, String t, boolean gold, boolean ready, Runnable r) {
         float a = this.d.alpha;
         boolean h = ready && this.hover(x, y, w, 24.0F);
         if (!ready) {
            this.d.alpha = a * 0.4F;
         }

         if (gold && Theme.method()) {
            this.d.text(t, x + w / 2.0F, y + 12.5F, Draw.Font.BOLD, this.lead(x, y, w, 24.0F, 6.0F, h), 0.5F);
         } else if (gold) {
            this.d.round(x, y, w, 24.0F, 6.0F, Draw.mix(Theme.on(), -1, h ? 0.6F : 0.5F));
            this.d.text(t, x + w / 2.0F, y + 12.5F, Draw.Font.BOLD, Theme.ink(), 0.5F);
         } else {
            this.d.round(x, y, w, 24.0F, 6.0F, h ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field());
            this.d.text(t, x + w / 2.0F, y + 12.5F, Draw.Font.BOLD, Theme.text(), 0.5F);
         }

         this.d.alpha = a;
         if (ready) {
            this.click(x, y, w, 24.0F, (b, p, q) -> {
               sound(1.0F);
               r.run();
            });
         }

         return h;
      }

      static void play(String id, float pitch, float volume) {
         if (menu().sounds.value) {
            mc.getSoundManager().play(Compat.ui(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id)), pitch, volume));
         }
      }

      /** Zufall, der für dieselbe Zahl immer gleich ist. */
      static float lot(int i) {
         i *= 0x9E3779B1;
         i ^= i >>> 15;
         i *= 0x85EBCA77;
         i ^= i >>> 13;
         return (i & 0xFFFFFF) / 16777216.0F;
      }

      static float part(double from, double length, double now) {
         return (float)Math.max(0.0, Math.min(1.0, (now - from) / length));
      }

      /** Schießt kurz über das Ziel hinaus und federt zurück. */
      static float spring(float t) {
         float q = t - 1.0F;
         return t >= 1.0F ? 1.0F : (t <= 0.0F ? 0.0F : 1.0F + 2.7F * q * q * q + 1.7F * q * q);
      }

      /** Text, der beim Erscheinen kurz aufspringt. */
      void pop(String s, float x, float y, Draw.Font f, int c, double since) {
         float t = part(since, 0.35, this.time);
         if (t > 0.0F) {
            float k = 0.6F + 0.4F * spring(t);
            this.d.turn(x, y, 0.0F, k, k);
            this.d.text(s, x, y, f, Draw.fade(c, (c >>> 24) / 255.0F * Math.min(1.0F, t * 2.5F)), 0.5F);
            this.d.back();
         }
      }

      void party(float x, float y) {
         this.party = this.time;
         this.partyX = x;
         this.partyY = y;
         play("entity.player.levelup", 1.5F, 0.3F);
      }

      /** Konfetti nach einem Gewinn. Ganz zum Schluss malen. */
      void confetti() {
         float t = (float)(this.time - this.party);
         if (t > 2.6F) {
            return;
         }

         int[] all = new int[]{Theme.on(), Theme.second(), Draw.mix(Theme.on(), -1, 0.55F), Theme.head(), Draw.mix(Theme.second(), -1, 0.4F)};
         float air = (1.0F - (float)Math.exp(-1.9F * t)) / 1.9F;

         for (int i = 0; i < 80; i++) {
            float a = lot(i);
            float b = lot(i + 100);
            float c = lot(i + 200);
            double way = -Math.PI / 2.0 + (a - 0.5) * 2.7;
            float v = 120.0F + 260.0F * b;
            float x = this.partyX + (float)Math.cos(way) * v * air + (float)Math.sin(t * 5.0F + c * 6.0F) * 5.0F;
            float y = this.partyY + (float)Math.sin(way) * v * air + 74.0F * t * t;
            float s = 2.0F + 2.4F * c;
            double r = t * 9.0F * (a - 0.5F) + c * 6.28F;
            float flat = 0.6F * (float)Math.abs(Math.cos(t * 9.0F * (0.5F + b) + a * 6.0F)) + 0.08F;
            float ux = (float)Math.cos(r) * s;
            float uy = (float)Math.sin(r) * s;
            float wx = -uy * flat;
            float wy = ux * flat;
            int col = Draw.fade(all[i % all.length], Math.min(1.0F, (2.6F - t) * 1.6F));
            this.d.quad(x - ux - wx, y - uy - wy, col, x + ux - wx, y + uy - wy, col, x + ux + wx, y + uy + wy, col, x - ux + wx, y - uy + wy, col);
         }
      }
   }

   // ============ Coinflip ============
   public static class Coinflip extends Game {
      private static final float FLY = 1.2F;
      private static final float HOP = 0.5F;
      private double start = -10.0;
      /** Was oben liegt, was davor oben lag. */
      private boolean head = true;
      private boolean from = true;
      private int landed = 2;
      private int heads;
      private int tails;

      public Coinflip(Module mod) {
         super("Coinflip", mod);
      }

      @Override
      String titleText() {
         return "Coinflip";
      }

      private void toss() {
         if (this.landed >= 2) {
            this.from = this.head;
            this.head = ThreadLocalRandom.current().nextBoolean();
            this.start = this.time;
            this.landed = 0;
            play("entity.experience_orb.pickup", 1.7F, 0.25F);
         }
      }

      @Override
      protected void paint() {
         float[] o = this.frame(320.0F, 330.0F);
         float cx = this.d.w / 2.0F;
         float ground = o[1] + 182.0F;
         float t = (float)(this.time - this.start);
         float up = 0.0F;
         double angle = this.head == this.from ? 0.0 : Math.PI;
         if (t < FLY) {
            float u = t / FLY;
            up = 74.0F * 4.0F * u * (1.0F - u);
            angle = (this.head == this.from ? 8 : 9) * Math.PI * u;
         } else if (t < FLY + HOP) {
            // Springt nach dem Aufkommen noch zweimal kurz hoch
            float v = (t - FLY) / HOP;
            float q = v < 0.62F ? v / 0.62F : (v - 0.62F) / 0.38F;
            up = (v < 0.62F ? 11.0F : 3.5F) * 4.0F * q * (1.0F - q);
            angle += Math.sin(v * Math.PI * 4.0) * (1.0F - v) * 0.4;
            if (this.landed == 0) {
               this.landed = 1;
               play("entity.arrow.hit_player", 1.3F, 0.3F);
            }
         } else if (this.landed < 2) {
            this.landed = 2;
            if (this.head) {
               this.heads++;
            } else {
               this.tails++;
            }
         }

         float far = 1.0F - Math.min(1.0F, up / 130.0F);
         this.d
            .ellipse(
               cx,
               ground + 62.0F,
               30.0F + 26.0F * far,
               5.0F + 4.0F * far,
               new float[]{0.0F, 0.6F, 1.0F},
               new int[]{Draw.fade(0xFF000000, 0.2F + 0.35F * far), Draw.fade(0xFF000000, 0.14F + 0.2F * far), 0}
            );
         this.coin(cx, ground - up, 50.0F * (1.0F + up / 420.0F), angle);
         this.click(cx - 50.0F, ground - 50.0F, 100.0F, 100.0F, (b, p, q) -> this.toss());
         if (this.start > 0.0 && this.landed >= 2) {
            this.pop(Lang.t(this.head ? "Kopf!" : "Zahl!"), cx, o[1] + 262.0F, Draw.Font.HEAD, Theme.head(), this.start + FLY + HOP);
         }

         if (this.heads + this.tails > 0) {
            this.d.text(Lang.f("Kopf: %s   Zahl: %s", this.heads, this.tails), cx, o[1] + 46.0F, Draw.Font.SMALL, Theme.muted(), 0.5F);
         }

         this.button(cx - 60.0F, o[1] + 290.0F, 120.0F, Lang.t("Werfen"), true, this.landed >= 2, this::toss);
      }

      private void coin(float x, float y, float r, double angle) {
         float cos = (float)Math.cos(angle);
         float flat = Math.max(0.02F, Math.abs(cos));
         boolean face = cos >= 0.0F == this.from;
         int base = face ? Theme.on() : Theme.pick(Theme.facet(0.34F), Theme.second(), Draw.mix(Theme.on(), 0xFF7A3D1C, 0.42F));
         int rim = Draw.mix(base, 0xFF000000, 0.45F);
         float thick = r * 0.12F * (float)Math.abs(Math.sin(angle));
         float side = Math.sin(angle) * cos > 0.0 ? 1.0F : -1.0F;
         float[] one = new float[]{0.0F, 1.0F};
         if (Theme.cyber()) {
            this.d.orb(x, y, r * 1.7F, Draw.fade(base, 0.4F));
         }

         for (int i = 0; i <= 6; i++) {
            float k = (i / 3.0F - 1.0F) * thick;
            this.d.ellipse(x, y + k, r, r * flat, one, new int[]{rim, rim});
         }

         float cy = y - thick * side;
         this.d.ellipse(x, cy, r, r * flat, one, new int[]{Draw.mix(base, -1, 0.42F), base});
         int dark = Draw.mix(base, 0xFF000000, 0.32F);

         for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12.0;
            this.d.ellipse(x + (float)Math.cos(a) * r * 0.88F, cy + (float)Math.sin(a) * r * 0.88F * flat, r * 0.03F, r * 0.03F * flat, one, new int[]{dark, dark});
         }

         this.d.turn(x, cy, 0.0F, r / 50.0F, r / 50.0F * flat);
         this.d.ring(x, cy, 38.0F, 1.4F, dark);
         this.d.back();
         this.d.turn(x, cy, 0.0F, r / 50.0F * 1.7F, r / 50.0F * 1.7F * flat);
         String s = Lang.german() ? (face ? "K" : "Z") : (face ? "H" : "T");
         this.d.text(s, x + 0.5F, cy + 0.6F, Draw.Font.TITLE, Draw.mix(base, -1, 0.7F), 0.5F);
         this.d.text(s, x, cy, Draw.Font.TITLE, Draw.mix(base, 0xFF000000, 0.62F), 0.5F);
         this.d.back();
      }
   }

   // ============ Glücksrad ============
   public static class Wheel extends Game {
      private static final int[] SAND = new int[]{0xFFE0A93F, 0xFF8C4A24, 0xFFC9793A, 0xFF5E3018};
      private static final int[] NEON = new int[]{0xFF2A7CF0, 0xFF6A3FE0, 0xFF1FA8E0, 0xFFA04FF0};
      private final String[] seg = {"x2", "x0", "x1.5", "Niete", "x3", "x1", "x5", "x0.5"};
      private double angle = 0.4;
      private double from;
      private double way;
      private double start = -100.0;
      private double length = 1.0;
      private double tick = -10.0;
      private boolean spins;
      private int landed = -1;
      private int under;

      public Wheel(Module mod) {
         super("Glücksrad", mod);
      }

      @Override
      String titleText() {
         return "Glücksrad";
      }

      private void spin() {
         if (!this.spins) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            this.from = this.angle % (Math.PI * 2.0);
            this.way = Math.PI * 2.0 * (5.0 + r.nextDouble() * 3.0);
            this.length = 4.6 + r.nextDouble();
            this.start = this.time;
            this.spins = true;
            this.landed = -1;
         }
      }

      private int marked() {
         double a = (Math.toDegrees(-this.angle) - 90.0 + 36000.0) % 360.0;
         return (int)(a / (360.0 / this.seg.length)) % this.seg.length;
      }

      @Override
      protected void paint() {
         float[] o = this.frame(340.0F, 370.0F);
         float cx = this.d.w / 2.0F;
         float cy = o[1] + 170.0F;
         float r = 104.0F;
         if (this.spins) {
            float t = part(this.start, this.length, this.time);
            this.angle = this.from + this.way * (1.0 - Math.pow(1.0F - t, 3.1));
            int now = this.marked();
            if (now != this.under) {
               this.under = now;
               this.tick = this.time;
               play("block.note_block.hat", 1.1F + 0.5F * (1.0F - t), 0.22F);
            }

            if (t >= 1.0F) {
               this.spins = false;
               this.landed = now;
               if (now == 1 || now == 3 || now == 7) {
                  play("block.note_block.bass", 0.7F, 0.5F);
               } else {
                  this.party(cx, cy - 60.0F);
               }
            }
         }

         int n = this.seg.length;
         int[] cols = Theme.pick(new int[]{Theme.facet(0.5F), Theme.facet(0.16F), Theme.facet(0.62F), Theme.facet(0.28F)}, NEON, SAND);
         if (Theme.cyber()) {
            this.d.orb(cx, cy, r * 1.45F, Draw.fade(Theme.on(), 0.22F));
         }

         for (int i = 0; i < n; i++) {
            double a0 = this.angle + i * (Math.PI * 2.0 / n);
            int col = cols[i % 4];
            if (i == this.landed) {
               col = Draw.mix(col, -1, 0.3F + 0.22F * (float)Math.sin((this.time - this.start) * 7.0));
            }

            float[][] p = new float[14][];
            int[] c = new int[14];
            p[0] = new float[]{cx, cy};
            c[0] = Draw.mix(col, 0xFF000000, 0.35F);

            for (int k = 0; k < 13; k++) {
               double a = a0 + k * (Math.PI * 2.0 / n) / 12.0;
               p[k + 1] = new float[]{cx + (float)Math.cos(a) * r, cy + (float)Math.sin(a) * r};
               c[k + 1] = col;
            }

            this.d.fan(p, c);
         }

         int gold = Theme.pick(Theme.facet(0.9F), Draw.mix(Theme.on(), -1, 0.35F), 0xFFF0CD86);

         for (int i = 0; i < n; i++) {
            double a0 = this.angle + i * (Math.PI * 2.0 / n);
            this.d.line(cx, cy, cx + (float)Math.cos(a0) * r, cy + (float)Math.sin(a0) * r, 1.2F, Draw.fade(gold, 0.75F));
            double am = a0 + Math.PI / n;
            float tx = cx + (float)Math.cos(am) * r * 0.68F;
            float ty = cy + (float)Math.sin(am) * r * 0.68F;
            this.d.turn(tx, ty, (float)(am + Math.PI / 2.0), 1.0F, 1.0F);
            this.d.shadow(this.seg[i].startsWith("x") ? this.seg[i] : Lang.t(this.seg[i]), tx, ty, Draw.Font.NAME, -1, 0.5F);
            this.d.back();
         }

         this.d.ring(cx, cy, r + 3.0F, 6.0F, Theme.pick(Theme.facet(0.12F), 0xFF141A44, 0xFF6B3A1C));
         this.d.ring(cx, cy, r + 6.2F, 1.2F, gold);
         this.d.ring(cx, cy, r, 1.2F, gold);

         for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12.0;
            boolean lit = this.spins ? ((int)(this.time * 9.0) + i) % 3 == 0 : (this.landed >= 0 ? (int)(this.time * 4.0) % 2 == i % 2 : i % 2 == 0);
            this.d.circle(cx + (float)Math.cos(a) * (r + 3.0F), cy + (float)Math.sin(a) * (r + 3.0F), 1.6F, lit ? 0xFFFFFFFF : Draw.fade(gold, 0.4F));
         }

         this.d.circle(cx, cy, 17.0F, Theme.deep());
         this.d.ring(cx, cy, 17.0F, 1.6F, gold);
         methodclient.render.Icons.mark(this.d, cx - 10.0F, cy - 10.0F, 20.0F, Theme.on());
         // Zeiger oben: jedes Feld drückt ihn kurz weg
         float bend = this.time - this.tick < 1.0 ? (float)Math.exp(-(this.time - this.tick) * 15.0) * 0.5F : 0.0F;
         this.d.turn(cx, cy - r - 14.0F, -bend, 1.0F, 1.0F);
         this.d.poly(Theme.head(), cx - 8.0F, cy - r - 16.0F, cx + 8.0F, cy - r - 16.0F, cx, cy - r + 9.0F);
         this.d.circle(cx, cy - r - 14.5F, 8.2F, Theme.head());
         this.d.circle(cx, cy - r - 14.5F, 3.2F, Theme.deep());
         this.d.back();
         if (this.landed >= 0) {
            String s = this.seg[this.landed];
            this.pop(Lang.t("Ergebnis") + ": " + (s.startsWith("x") ? s : Lang.t(s)), cx, o[1] + 306.0F, Draw.Font.HEAD, Theme.head(), this.start + this.length);
         }

         this.button(cx - 60.0F, o[1] + 330.0F, 120.0F, Lang.t("Rad drehen"), true, !this.spins, this::spin);
         this.confetti();
      }
   }

   // ============ Giveaway ============
   public static class Giveaway extends Game {
      private static final int STOP = 30;
      private static final float LENGTH = 3.6F;
      private final Set<String> names = new LinkedHashSet<>();
      private final TextBox input = new TextBox(32);
      private final List<String> reel = new ArrayList<>();
      private boolean focus;
      private double start = -100.0;
      private boolean rolls;
      private int under;
      private String winner = "";

      public Giveaway(Module mod) {
         super("Giveaway", mod);
      }

      @Override
      String titleText() {
         return "Giveaway";
      }

      @Override
      public boolean charTyped(CharacterEvent c) {
         return this.focus ? this.input.type(c) : super.charTyped(c);
      }

      @Override
      public boolean keyPressed(KeyEvent k) {
         if (this.focus) {
            if (k.key() == 257 || k.key() == 335) {
               this.add();
               return true;
            }

            if (this.input.key(k)) {
               return true;
            }
         }

         return super.keyPressed(k);
      }

      private void add() {
         if (!this.input.text.isBlank()) {
            this.names.add(this.input.text.trim());
            this.input.set("");
         }
      }

      /** Der Gewinner steht schon fest, die Rolle läuft nur noch auf ihn zu. */
      private void draw() {
         if (!this.names.isEmpty() && !this.rolls) {
            List<String> all = new ArrayList<>(this.names);
            this.winner = all.get(ThreadLocalRandom.current().nextInt(all.size()));
            this.reel.clear();

            for (int i = 0; i < STOP + 4; i++) {
               String s = all.get(ThreadLocalRandom.current().nextInt(all.size()));
               if (all.size() > 1 && i > 0 && s.equals(this.reel.get(i - 1))) {
                  s = all.get((all.indexOf(s) + 1) % all.size());
               }

               this.reel.add(s);
            }

            this.reel.set(STOP, this.winner);
            this.start = this.time;
            this.rolls = true;
         }
      }

      @Override
      protected void paint() {
         float[] o = this.frame(330.0F, 372.0F);
         float x = o[0] + 20.0F;
         float w = 290.0F;
         float y = o[1] + 44.0F;
         float cx = this.d.w / 2.0F;
         this.d.round(x, y, w - 92.0F, 22.0F, 5.0F, Theme.field());
         this.input.draw(this.d, x + 8.0F, y + 11.0F, w - 108.0F, Draw.Font.BODY, Theme.text(), this.focus, Lang.t("Name eintippen"));
         this.click(x, y, w - 92.0F, 22.0F, (b, p, q) -> this.focus = true);
         this.button(x + w - 86.0F, y - 1.0F, 40.0F, "+", true, this::add);
         this.button(x + w - 42.0F, y - 1.0F, 42.0F, Lang.t("Online"), false, () -> {
            if (mc.getConnection() != null) {
               for (PlayerInfo pi : mc.getConnection().getOnlinePlayers()) {
                  this.names.add(pi.getProfile().name());
               }
            }
         });

         float ly = y + 30.0F;
         List<String> list = new ArrayList<>(this.names);
         this.d.text(Lang.f("%s Namen", this.names.size()), x, ly + 3.0F, Draw.Font.SMALL, Theme.muted(), 0.0F);
         ly += 14.0F;
         int show = Math.min(list.size(), 6);

         for (int i = 0; i < show; i++) {
            String nm = list.get(i);
            boolean mine = !this.rolls && nm.equals(this.winner);
            this.d.round(x, ly, w, 18.0F, 4.0F, mine ? Draw.mix(Theme.field(), Theme.on(), 0.3F) : Theme.field());
            this.d.text(nm, x + 8.0F, ly + 9.5F, Draw.Font.BODY, Theme.text(), 0.0F);
            float bx = x + w - 14.0F;
            if (!this.rolls) {
               this.d.text("x", bx, ly + 9.5F, Draw.Font.BODY, Theme.muted(), 0.5F);
               this.click(bx - 8.0F, ly, 16.0F, 18.0F, (b, p, q) -> this.names.remove(nm));
            }

            ly += 20.0F;
         }

         // Die Rolle: läuft schnell an den Namen vorbei und bremst beim Gewinner
         float ry = o[1] + 222.0F;
         float rh = 78.0F;
         float mid = ry + rh / 2.0F;
         this.d.roundV(x, ry, w, rh, 6.0F, Theme.deep(), Draw.mix(Theme.deep(), Theme.field(), 0.6F));
         this.d.border(x + 0.5F, ry + 0.5F, w - 1.0F, rh - 1.0F, 6.0F, 1.0F, Draw.fade(Theme.on(), 0.5F));
         float glow = !this.rolls && !this.winner.isEmpty() ? 0.26F + 0.12F * (float)Math.sin((this.time - this.start) * 6.0) : 0.14F;
         this.d.round(x + 5.0F, mid - 13.0F, w - 10.0F, 26.0F, 5.0F, Draw.fade(Theme.on(), glow));
         if (this.reel.isEmpty()) {
            this.d.text(Lang.t("Wer gewinnt?"), cx, mid, Draw.Font.NAME, Theme.muted(), 0.5F);
         } else {
            float t = part(this.start, LENGTH, this.time);
            float at = STOP * (1.0F - (float)Math.pow(1.0F - t, 3.4));
            if (this.rolls && Math.round(at) != this.under) {
               this.under = Math.round(at);
               play("block.note_block.hat", 1.2F, 0.18F);
            }

            if (this.rolls && t >= 1.0F) {
               this.rolls = false;
               this.party(cx, mid - 20.0F);
            }

            this.clip(x + 2.0F, ry + 2.0F, w - 4.0F, rh - 4.0F);

            for (int i = Math.max(0, (int)at - 2); i < Math.min(this.reel.size(), (int)at + 4); i++) {
               float off = i - at;
               float near = Math.max(0.0F, 1.0F - Math.abs(off) * 0.62F);
               if (near > 0.0F) {
                  int c = Draw.mix(Theme.muted(), Theme.head(), near);
                  this.d.text(this.reel.get(i), cx, mid + off * 25.0F, near > 0.6F ? Draw.Font.HEAD : Draw.Font.NAME, Draw.fade(c, near), 0.5F);
               }
            }

            this.unclip();
         }

         if (!this.rolls && !this.winner.isEmpty()) {
            this.pop(Lang.t("Gewinner") + ": " + this.winner, cx, o[1] + 316.0F, Draw.Font.BOLD, Theme.on(), this.start + LENGTH);
         }

         this.button(cx - 60.0F, o[1] + 334.0F, 120.0F, Lang.t("Ziehen"), true, !this.rolls && !this.names.isEmpty(), this::draw);
         this.confetti();
      }
   }

   // ============ Blackjack ============
   public static class Blackjack extends Game {
      private static final int DEAL = 0;
      private static final int MINE = 1;
      private static final int DEALER = 2;
      private static final int OVER = 3;
      private static final double NEVER = 1.0E9;
      private final List<Integer> deck = new ArrayList<>();
      private final List<Sheet> me = new ArrayList<>();
      private final List<Sheet> dealer = new ArrayList<>();
      private final List<Sheet> gone = new ArrayList<>();
      /** Was der Reihe nach passiert: austeilen, aufdecken, ziehen. next sagt, wann das Nächste dran ist. */
      private final ArrayDeque<Runnable> plan = new ArrayDeque<>();
      private double next;
      private double mixed = -10.0;
      private double told;
      private int phase = DEAL;
      private int won;
      private int lost;
      private String msg = "";
      private final int[] seen = new int[2];
      private final double[] seenAt = new double[2];

      public Blackjack(Module mod) {
         super("Blackjack", mod);
         this.deal();
      }

      @Override
      String titleText() {
         return "Blackjack";
      }

      /** Eine Karte auf dem Tisch. */
      private static final class Sheet {
         final int rank;
         final int suit;
         final double start;
         final float tilt;
         double flip;
         double leave = NEVER;
         float x = Float.NaN;
         float y;

         Sheet(int id, double start, double flip) {
            this.rank = 1 + id % 13;
            this.suit = id / 13;
            this.start = start;
            this.flip = flip;
            this.tilt = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.07F;
         }

         /** 0 Rückseite, 1 Vorderseite. */
         float turned(double now) {
            float t = part(this.flip, 0.3, now);
            return t * t * (3.0F - 2.0F * t);
         }
      }

      private void deal() {
         float late = 0.0F;

         for (List<Sheet> h : List.of(this.me, this.dealer)) {
            for (Sheet s : h) {
               s.leave = this.time + late;
               late += 0.05F;
               this.gone.add(s);
            }

            h.clear();
         }

         this.msg = "";
         this.phase = DEAL;
         this.plan.clear();
         this.next = this.time + (late > 0.0F ? 0.4 : 0.3);
         if (this.deck.size() < 16) {
            this.deck.clear();

            for (int i = 0; i < 52; i++) {
               this.deck.add(i);
            }

            Collections.shuffle(this.deck, ThreadLocalRandom.current());
            this.mixed = this.time + late;
            this.next += 0.9;
         }

         this.plan.add(() -> this.give(this.me, true));
         this.plan.add(() -> this.give(this.dealer, true));
         this.plan.add(() -> this.give(this.me, true));
         this.plan.add(() -> this.give(this.dealer, false));
         this.plan.add(() -> {
            if (value(this.me) == 21 || value(this.dealer) == 21) {
               this.reveal();
            } else {
               this.phase = MINE;
            }
         });
      }

      private void give(List<Sheet> h, boolean open) {
         h.add(new Sheet(this.deck.remove(this.deck.size() - 1), this.time, open ? this.time + 0.24 : NEVER));
         this.next = this.time + 0.34;
         play("item.book.page_turn", 1.5F + 0.2F * ThreadLocalRandom.current().nextFloat(), 0.45F);
      }

      private static int value(List<Sheet> h) {
         int sum = 0;
         int aces = 0;

         for (Sheet s : h) {
            sum += s.rank == 1 ? 11 : Math.min(10, s.rank);
            aces += s.rank == 1 ? 1 : 0;
         }

         while (sum > 21 && aces > 0) {
            sum -= 10;
            aces--;
         }

         return sum;
      }

      private void hit() {
         if (this.phase == MINE) {
            this.phase = DEAL;
            this.give(this.me, true);
            this.next = this.time + 0.6;
            this.plan.add(() -> {
               if (value(this.me) >= 21) {
                  this.reveal();
               } else {
                  this.phase = MINE;
               }
            });
         }
      }

      /** Der Dealer ist dran: erst die verdeckte Karte umdrehen, dann eine nach der anderen ziehen. */
      private void reveal() {
         this.phase = DEALER;
         this.dealer.get(1).flip = this.time + 0.15;
         play("item.book.page_turn", 1.9F, 0.45F);
         this.next = this.time + 0.85;
         this.plan.add(this::draw);
      }

      private void draw() {
         boolean done = value(this.me) > 21 || value(this.me) == 21 && this.me.size() == 2;
         if (!done && value(this.dealer) < 17) {
            this.give(this.dealer, true);
            this.next = this.time + 0.9;
            this.plan.add(this::draw);
         } else {
            this.finish();
         }
      }

      private void finish() {
         int m = value(this.me);
         int dd = value(this.dealer);
         boolean mine = m == 21 && this.me.size() == 2;
         boolean his = dd == 21 && this.dealer.size() == 2;
         this.phase = OVER;
         this.told = this.time;
         if (m > 21) {
            this.msg = Lang.t("Überkauft - verloren");
         } else if (mine && !his) {
            this.msg = Lang.t("Blackjack!");
         } else if (dd > 21 || m > dd) {
            this.msg = Lang.t("Du gewinnst!");
         } else {
            this.msg = Lang.t(m == dd && mine == his ? "Unentschieden" : "Dealer gewinnt");
         }

         if (m <= 21 && (mine && !his || dd > 21 || m > dd)) {
            this.won++;
            this.party(this.d.w / 2.0F, this.d.h / 2.0F);
         } else if (m != dd || mine != his || m > 21) {
            this.lost++;
            play("block.note_block.bass", 0.7F, 0.5F);
         }
      }

      @Override
      protected void paint() {
         float[] o = this.frame(450.0F, 350.0F);
         float cx = o[0] + 212.0F;
         float up = o[1] + 104.0F;
         float low = o[1] + 248.0F;
         float px = o[0] + 402.0F;

         while (!this.plan.isEmpty() && this.time >= this.next) {
            this.plan.poll().run();
         }

         this.table(o, cx);
         this.pile(px, up);
         this.place(this.dealer, cx, up);
         this.place(this.me, cx, low);
         this.gone.removeIf(s -> this.time > s.leave + 0.5);

         for (Sheet s : this.gone) {
            this.card(s, px, up, px, low);
         }

         for (Sheet s : this.dealer) {
            this.card(s, px, up, px, low);
         }

         for (Sheet s : this.me) {
            this.card(s, px, up, px, low);
         }

         this.count(0, Lang.t("Dealer"), this.dealer, o[0] + 42.0F, up, this.phase == DEALER);
         this.count(1, Lang.t("Du"), this.me, o[0] + 42.0F, low, this.phase == MINE);
         float my = o[1] + 176.0F;
         if (this.phase == OVER) {
            this.pop(this.msg, cx, my, Draw.Font.HEAD, Theme.head(), this.told);
            this.button(o[0] + 165.0F, o[1] + 308.0F, 120.0F, Lang.t("Neu"), true, this::deal);
         } else {
            String s = this.time - this.mixed < 1.0 ? "Karten werden gemischt …" : (this.phase == MINE ? "Du bist dran" : (this.phase == DEALER ? "Dealer ist dran" : ""));
            if (!s.isEmpty()) {
               this.d.text(Lang.t(s), cx, my, Draw.Font.BODY, Theme.muted(), 0.5F);
            }

            this.button(o[0] + 101.0F, o[1] + 308.0F, 120.0F, Lang.t("Karte"), true, this.phase == MINE, this::hit);
            this.button(o[0] + 229.0F, o[1] + 308.0F, 120.0F, Lang.t("Halten"), false, this.phase == MINE, this::reveal);
         }

         if (this.won + this.lost > 0) {
            this.d.text(Lang.f("Gewonnen: %s   Verloren: %s", this.won, this.lost), this.d.w / 2.0F, o[1] + 44.0F, Draw.Font.SMALL, Theme.muted(), 0.5F);
         }

         this.confetti();
      }

      private void table(float[] o, float cx) {
         float x = o[0] + 12.0F;
         float y = o[1] + 54.0F;
         float w = 426.0F;
         float h = 244.0F;
         // Der Tisch: im Stil Allah grüner Filz mit Goldrand
         int edge = Theme.sand() ? 0xFFD9A84E : Theme.on();
         this.d.roundV(
            x, y, w, h, 10.0F,
            Theme.pick(Draw.mix(Theme.raised(), Theme.on(), 0.16F), 0xFF0D1236, 0xFF2C4A35), Theme.pick(Draw.mix(Theme.deep(), Theme.on(), 0.07F), 0xFF080B22, 0xFF1B3024)
         );
         this.d.border(x + 0.5F, y + 0.5F, w - 1.0F, h - 1.0F, 10.0F, 1.2F, Draw.fade(edge, 0.55F));
         this.d.ellipse(cx, y + h / 2.0F, 190.0F, 110.0F, new float[]{0.0F, 1.0F}, new int[]{Draw.fade(Theme.sand() ? 0xFFFFF1C9 : Theme.second(), 0.1F), 0});
         this.d.line(x + 70.0F, y + h / 2.0F - 14.0F, x + w - 90.0F, y + h / 2.0F - 14.0F, 0.8F, Draw.fade(edge, 0.25F));
         this.d.line(x + 70.0F, y + h / 2.0F + 14.0F, x + w - 90.0F, y + h / 2.0F + 14.0F, 0.8F, Draw.fade(edge, 0.25F));
      }

      /** Der Stapel. Beim Mischen teilt er sich und schiebt sich wieder ineinander. */
      private void pile(float x, float y) {
         float t = part(this.mixed, 0.9, this.time);
         float apart = t < 1.0F ? (float)Math.abs(Math.sin(t * Math.PI * 3.0)) * 17.0F : 0.0F;
         int n = Math.max(2, Math.min(6, this.deck.size() / 8));

         for (int i = 0; i < n; i++) {
            float s = i % 2 == 0 ? -1.0F : 1.0F;
            Cards.card(this.d, 1, 0, x + s * apart - i * 0.5F, y - i * 1.3F, s * apart * 0.012F, 0.0F, 1.0F, 0.0F);
         }
      }

      private void place(List<Sheet> h, float cx, float y) {
         int n = h.size();
         float step = n < 2 ? 0.0F : Math.min(Cards.W + 7.0F, (268.0F - Cards.W) / (n - 1));

         for (int i = 0; i < n; i++) {
            Sheet s = h.get(i);
            float to = cx + (i - (n - 1) / 2.0F) * step;
            s.x = Float.isNaN(s.x) ? to : s.x + (to - s.x) * (1.0F - (float)Math.exp(-this.dt * speed() * 11.0F));
            s.y = y;
         }
      }

      /** Fliegt vom Stapel an ihren Platz und dreht sich dabei um, am Ende geht sie auf die Ablage. */
      private void card(Sheet s, float fromX, float fromY, float toX, float toY) {
         float p = part(s.start, 0.44, this.time);
         float e = ease(p);
         float q = part(s.flip, 0.3, this.time);
         float high = (float)Math.sin(Math.PI * p) * 15.0F + (q < 1.0F ? (float)Math.sin(Math.PI * q) * 7.0F : 0.0F);
         float x = fromX + (s.x - fromX) * e;
         float y = fromY + (s.y - fromY) * e - high;
         float turn = s.tilt * e + (float)Math.sin(Math.PI * p) * (s.y > fromY + 1.0F ? 0.5F : -0.32F);
         float flip = s.turned(this.time);
         float a = this.d.alpha;
         if (s.leave < NEVER && this.time > s.leave) {
            float g = part(s.leave, 0.45, this.time);
            float k = g * g * (3.0F - 2.0F * g);
            x += (toX - x) * k;
            y += (toY - y) * k;
            turn += 0.6F * k;
            flip *= 1.0F - k;
            high = (float)Math.sin(Math.PI * g) * 9.0F;
            this.d.alpha = a * (1.0F - k * k * k);
         }

         Cards.card(this.d, s.rank, s.suit, x, y, turn, flip, 1.0F + high * 0.006F, high);
         this.d.alpha = a;
      }

      /** Punkte links neben den Karten. Gezählt wird nur, was schon offen liegt. */
      private void count(int who, String name, List<Sheet> h, float x, float y, boolean turn) {
         List<Sheet> open = new ArrayList<>();

         for (Sheet s : h) {
            if (s.turned(this.time) > 0.5F) {
               open.add(s);
            }
         }

         int v = value(open);
         if (v != this.seen[who]) {
            this.seen[who] = v;
            this.seenAt[who] = this.time;
         }

         this.d.text(name, x, y - 21.0F, Draw.Font.BOLD, turn ? Theme.head() : Theme.muted(), 0.5F);
         if (turn) {
            this.d.orb(x, y + 4.0F, 27.0F, Draw.fade(Theme.on(), 0.22F + 0.1F * (float)Math.sin(this.time * 5.0)));
         }

         this.d.circle(x, y + 4.0F, 15.0F, Theme.deep());
         this.d.ring(x, y + 4.0F, 15.0F, 1.2F, v > 21 ? 0xFFF58A6E : (v == 21 || turn ? Theme.on() : Draw.fade(Theme.on(), 0.4F)));
         if (v > 0) {
            float k = 1.0F + 0.35F * (1.0F - part(this.seenAt[who], 0.25, this.time));
            this.d.turn(x, y + 4.0F, 0.0F, k, k);
            this.d.text(String.valueOf(v), x, y + 4.2F, Draw.Font.NAME, v > 21 ? 0xFFF58A6E : Theme.text(), 0.5F);
            this.d.back();
         }
      }
   }

   // ============ Snake ============
   public static class Snake extends Game {
      private static final int N = 15;
      private static final long STEP = 130L;
      private static final float CELL = 18.0F;
      private final List<int[]> body = new ArrayList<>();
      /** Wo das Ende vor dem letzten Schritt war, dazwischen gleitet die Schlange. */
      private int[] tail = new int[]{6, 7};
      private int dx = 1;
      private int dy;
      private int ndx = 1;
      private int ndy;
      private int[] food;
      private int[] eaten;
      private double eatenAt = -10.0;
      private double foodAt;
      private double deadAt;
      private boolean dead;
      private int score;
      private int best;
      private long last;

      public Snake(Module mod) {
         super("Snake", mod);
         this.reset();
      }

      @Override
      String titleText() {
         return "Snake";
      }

      private void reset() {
         this.body.clear();
         this.body.add(new int[]{7, 7});
         this.body.add(new int[]{6, 7});
         this.body.add(new int[]{5, 7});
         this.tail = new int[]{4, 7};
         this.dx = this.ndx = 1;
         this.dy = this.ndy = 0;
         this.score = 0;
         this.dead = false;
         this.last = System.currentTimeMillis() + 500L;
         this.spawnFood();
      }

      private void spawnFood() {
         do {
            this.food = new int[]{ThreadLocalRandom.current().nextInt(N), ThreadLocalRandom.current().nextInt(N)};
         } while (this.body.size() < N * N && this.on(this.food[0], this.food[1]));

         this.foodAt = this.time;
      }

      private boolean on(int x, int y) {
         for (int[] s : this.body) {
            if (s[0] == x && s[1] == y) {
               return true;
            }
         }

         return false;
      }

      @Override
      public boolean keyPressed(KeyEvent k) {
         switch (k.key()) {
            case 87, 265 -> {
               if (this.dy == 0) {
                  this.ndx = 0;
                  this.ndy = -1;
               }
            }
            case 83, 264 -> {
               if (this.dy == 0) {
                  this.ndx = 0;
                  this.ndy = 1;
               }
            }
            case 65, 263 -> {
               if (this.dx == 0) {
                  this.ndx = -1;
                  this.ndy = 0;
               }
            }
            case 68, 262 -> {
               if (this.dx == 0) {
                  this.ndx = 1;
                  this.ndy = 0;
               }
            }
            case 257 -> {
               if (this.dead) {
                  this.reset();
               }
            }
            default -> {
               return super.keyPressed(k);
            }
         }

         return true;
      }

      private void die() {
         this.dead = true;
         this.deadAt = this.time;
         this.best = Math.max(this.best, this.score);
         play("block.note_block.bass", 0.6F, 0.6F);
      }

      private void advance() {
         this.dx = this.ndx;
         this.dy = this.ndy;
         int[] head = this.body.get(0);
         int nx = head[0] + this.dx;
         int ny = head[1] + this.dy;
         int[] end = this.body.get(this.body.size() - 1);
         boolean eats = nx == this.food[0] && ny == this.food[1];
         // Auf das eigene Ende darf der Kopf, es rückt im selben Schritt weiter
         if (nx < 0 || ny < 0 || nx >= N || ny >= N || this.on(nx, ny) && (eats || nx != end[0] || ny != end[1])) {
            this.die();
            return;
         }

         this.body.add(0, new int[]{nx, ny});
         this.tail = end;
         if (eats) {
            this.score++;
            this.eaten = this.food;
            this.eatenAt = this.time;
            this.spawnFood();
            play("entity.generic.eat", 1.5F, 0.35F);
         } else {
            this.body.remove(this.body.size() - 1);
         }
      }

      @Override
      protected void paint() {
         float[] o = this.frame(330.0F, 384.0F);
         long now = System.currentTimeMillis();
         if (!this.dead && now - this.last > STEP) {
            this.last = now - this.last > STEP * 2L ? now : this.last + STEP;
            this.advance();
         }

         float f = this.dead ? 1.0F : Math.max(0.0F, Math.min(1.0F, (float)(now - this.last) / STEP));
         float gx = this.d.w / 2.0F - N * CELL / 2.0F;
         float gy = o[1] + 44.0F;
         float shake = this.dead ? (1.0F - part(this.deadAt, 0.45, this.time)) * 4.0F * (float)Math.sin(this.time * 70.0) : 0.0F;
         this.d.round(gx - 4.0F, gy - 4.0F, N * CELL + 8.0F, N * CELL + 8.0F, 6.0F, Theme.deep());

         for (int i = 0; i < N * N; i++) {
            if (i % 2 == 0) {
               this.d.rect(gx + i % N * CELL, gy + i / N * CELL, CELL, CELL, Draw.fade(Theme.field(), 0.6F));
            }
         }

         this.d.border(gx - 3.5F, gy - 3.5F, N * CELL + 7.0F, N * CELL + 7.0F, 6.0F, 1.2F, Draw.fade(this.dead ? 0xFFF5715E : Theme.on(), 0.6F));
         this.apple(gx + (this.food[0] + 0.5F) * CELL, gy + (this.food[1] + 0.5F) * CELL);
         this.snake(gx + shake, gy, f);
         float t = part(this.eatenAt, 0.55, this.time);
         if (this.eaten != null && t < 1.0F) {
            float ex = gx + (this.eaten[0] + 0.5F) * CELL;
            float ey = gy + (this.eaten[1] + 0.5F) * CELL;
            this.d.ring(ex, ey, 7.0F + 17.0F * ease(t), 1.6F * (1.0F - t) + 0.2F, Draw.fade(Theme.head(), 1.0F - t));
            this.d.shadow("+1", ex, ey - 12.0F - 13.0F * ease(t), Draw.Font.BOLD, Draw.fade(Theme.head(), 1.0F - t), 0.5F);
         }

         float cx = this.d.w / 2.0F;
         this.d.text(Lang.f("Punkte: %s", this.score) + (this.best > 0 ? "   " + Lang.f("Bestes: %s", this.best) : ""), cx, gy + N * CELL + 22.0F, Draw.Font.BOLD, Theme.text(), 0.5F);
         this.d.text(Lang.t(this.dead ? "Vorbei - Enter für neu" : "Pfeiltasten oder WASD"), cx, gy + N * CELL + 40.0F, Draw.Font.SMALL, Theme.muted(), 0.5F);
      }

      private void apple(float x, float y) {
         float k = spring(part(this.foodAt, 0.35, this.time)) * (1.0F + 0.06F * (float)Math.sin(this.time * 5.0));
         if (k <= 0.0F) {
            return;
         }

         if (Theme.sand()) {
            // Ein Apfel
            int c = 0xFFD8402F;
            this.d.circle(x, y + 0.8F, 6.2F * k, c);
            this.d.circle(x - 2.0F * k, y - 1.6F * k, 1.7F * k, Draw.mix(c, -1, 0.7F));
            this.d.line(x, y - 4.6F * k, x + 1.6F * k, y - 8.2F * k, 1.4F, 0xFF6B3F1D);
            this.d.ellipse(x + 4.2F * k, y - 7.4F * k, 3.0F * k, 1.6F * k, new float[]{0.0F, 1.0F}, new int[]{0xFF7FB04A, 0xFF5C8C33});
            return;
         }

         boolean neon = Theme.cyber();
         int c = neon ? 0xFFFF6FC4 : Theme.second();
         this.d.orb(x, y, 17.0F * k, Draw.fade(c, neon ? 0.5F : 0.3F));
         if (neon) {
            this.d.circle(x, y, 6.2F * k, c);
            this.d.circle(x - 2.0F * k, y - 1.6F * k, 1.7F * k, Draw.mix(c, -1, 0.7F));
         } else {
            this.d.gem(x, y, 6.4F * k, 7.8F * k, c);
         }
      }

      /** Kopf und Ende gleiten von Feld zu Feld, dazwischen liegt der Körper fest auf seinen Feldern. */
      private void snake(float gx, float gy, float f) {
         int n = this.body.size();
         int[] h = this.body.get(0);
         int[] neck = n > 1 ? this.body.get(1) : this.tail;
         int[] end = this.body.get(n - 1);
         List<float[]> p = new ArrayList<>();
         p.add(new float[]{neck[0] + (h[0] - neck[0]) * f, neck[1] + (h[1] - neck[1]) * f});

         for (int i = 1; i < n; i++) {
            p.add(new float[]{this.body.get(i)[0], this.body.get(i)[1]});
         }

         p.add(new float[]{this.tail[0] + (end[0] - this.tail[0]) * f, this.tail[1] + (end[1] - this.tail[1]) * f});
         int from = this.dead ? 0xFFF5715E : Draw.mix(Theme.on(), -1, 0.25F);
         int to = this.dead ? 0xFF8C3328 : (Theme.cyber() ? Theme.second() : Draw.mix(Theme.on(), 0xFF000000, 0.42F));

         for (int i = p.size() - 2; i >= 0; i--) {
            float[] a = p.get(i);
            float[] b = p.get(i + 1);
            float q = (float)i / p.size();
            float r = 7.6F - 2.4F * q;
            float x0 = gx + (Math.min(a[0], b[0]) + 0.5F) * CELL - r;
            float y0 = gy + (Math.min(a[1], b[1]) + 0.5F) * CELL - r;
            this.d.form(x0, y0, Math.abs(a[0] - b[0]) * CELL + r * 2.0F, Math.abs(a[1] - b[1]) * CELL + r * 2.0F, r, Draw.mix(from, to, q), 2);
         }

         float[] a = p.get(0);
         float x = gx + (a[0] + 0.5F) * CELL;
         float y = gy + (a[1] + 0.5F) * CELL;
         if (Theme.cyber()) {
            this.d.orb(x, y, 18.0F, Draw.fade(from, 0.4F));
         }

         this.d.circle(x, y, 8.3F, from);
         float lx = this.dx * 2.6F;
         float ly = this.dy * 2.6F;

         for (int s = -1; s <= 1; s += 2) {
            float ex = x + lx - this.dy * 3.3F * s;
            float ey = y + ly + this.dx * 3.3F * s;
            this.d.circle(ex, ey, 2.4F, 0xFFFFFFFF);
            this.d.circle(ex + this.dx * 0.9F, ey + this.dy * 0.9F, 1.2F, 0xFF12101A);
         }
      }
   }

   // ============ Duell ============
   public static class Duel extends Game {
      private final TextBox who = new TextBox(32);
      private final TextBox stake = new TextBox(32);
      private int focus = -1;
      private final String[] games = {"Coinflip", "Blackjack", "Snake", "Flappy Falke", "Glücksrad"};
      private int game;
      private String status = "";

      public Duel(Module mod) {
         super("Duell", mod);
      }

      @Override
      String titleText() {
         return "Duell";
      }

      @Override
      public boolean charTyped(CharacterEvent c) {
         return this.focus == 0 ? this.who.type(c) : (this.focus == 1 ? this.stake.type(c) : super.charTyped(c));
      }

      @Override
      public boolean keyPressed(KeyEvent k) {
         // Tab vervollständigt mit dem ersten passenden Freund/Spieler
         if (this.focus == 0 && k.key() == 258) {
            String m = this.match();
            if (m != null) {
               this.who.set(m);
            }

            return true;
         }

         if (this.focus == 0 && this.who.key(k)) {
            return true;
         }

         if (this.focus == 1 && this.stake.key(k)) {
            return true;
         }

         return super.keyPressed(k);
      }

      /** Namen aus Freundesliste und Tab-Liste, die zum Getippten passen. */
      private List<String> suggestions() {
         String q = this.who.text.toLowerCase(Locale.ROOT);
         LinkedHashSet<String> out = new LinkedHashSet<>();
         Client.Friends f = Modules.get(Client.Friends.class);
         if (f != null) {
            for (String n : f.names()) {
               if (!n.isBlank() && (q.isEmpty() || n.toLowerCase(Locale.ROOT).startsWith(q))) {
                  out.add(n);
               }
            }
         }

         if (mc.getConnection() != null) {
            for (PlayerInfo pi : mc.getConnection().getOnlinePlayers()) {
               String n = pi.getProfile().name();
               if (n != null && mc.player != null && !n.equals(mc.player.getGameProfile().name()) && (q.isEmpty() || n.toLowerCase(Locale.ROOT).startsWith(q))) {
                  out.add(n);
               }
            }
         }

         return new ArrayList<>(out);
      }

      private String match() {
         List<String> s = this.suggestions();
         return s.isEmpty() ? null : s.get(0);
      }

      private void send(String s) {
         if (mc.getConnection() != null) {
            mc.getConnection().sendChat(s);
         }
      }

      private void pay(String name) {
         if (mc.getConnection() == null || name.isBlank()) {
            return;
         }

         String amount = Pay.amount(this.stake.text);
         if (amount.isEmpty()) {
            this.status = Lang.t("Kein Einsatz-Betrag für /pay");
            return;
         }

         this.status = "";
         Pay.send(name.trim(), amount);
      }

      @Override
      protected void paint() {
         float[] o = this.frame(330.0F, 320.0F);
         float x = o[0] + 20.0F;
         float w = 290.0F;
         float y = o[1] + 46.0F;
         // Gegner
         this.d.text(Lang.t("Gegner"), x, y - 4.0F, Draw.Font.SMALL, Theme.muted(), 0.0F);
         this.d.round(x, y + 4.0F, w, 22.0F, 5.0F, Theme.field());
         this.who.draw(this.d, x + 8.0F, y + 15.0F, w - 16.0F, Draw.Font.BODY, Theme.text(), this.focus == 0, Lang.t("Name (Tab vervollständigt)"));
         this.click(x, y + 4.0F, w, 22.0F, (b, p, q) -> this.focus = 0);

         float sy = y + 30.0F;
         if (this.focus == 0) {
            List<String> sug = this.suggestions();
            int show = Math.min(sug.size(), 4);

            for (int i = 0; i < show; i++) {
               String nm = sug.get(i);
               this.d.round(x, sy, w, 17.0F, 4.0F, this.hover(x, sy, w, 17.0F) ? Draw.mix(Theme.field(), Theme.on(), 0.2F) : Theme.deep());
               this.d.text(nm, x + 8.0F, sy + 9.0F, Draw.Font.SMALL, Theme.text(), 0.0F);
               String fnm = nm;
               this.click(x, sy, w, 17.0F, (b, p, q) -> {
                  this.who.set(fnm);
                  this.focus = -1;
               });
               sy += 18.0F;
            }
         }

         // Spiel wählen
         float gy = o[1] + 150.0F;
         this.d.text(Lang.t("Spiel"), x, gy - 4.0F, Draw.Font.SMALL, Theme.muted(), 0.0F);
         this.button(x, gy + 2.0F, w, this.games[this.game], false, () -> this.game = (this.game + 1) % this.games.length);

         // Einsatz / Gewinn-Info
         float ty = gy + 36.0F;
         this.d.text(Lang.t("Einsatz / Gewinn (frei)"), x, ty - 4.0F, Draw.Font.SMALL, Theme.muted(), 0.0F);
         this.d.round(x, ty + 4.0F, w, 22.0F, 5.0F, Theme.field());
         this.stake.draw(this.d, x + 8.0F, ty + 15.0F, w - 16.0F, Draw.Font.BODY, Theme.text(), this.focus == 1, Lang.t("z.B. 1000 oder \"3 Totems\""));
         this.click(x, ty + 4.0F, w, 22.0F, (b, p, q) -> this.focus = 1);

         // Herausfordern + Auszahlen
         float by = ty + 40.0F;
         this.button(x, by, w, Lang.t("Herausfordern"), true, () -> {
            if (!this.who.text.isBlank()) {
               this.send(Lang.f("[Duell] %s, ich fordere dich zu %s heraus. Einsatz: %s", this.who.text.trim(), this.games[this.game], this.stake.text.isBlank() ? Lang.t("Ehre") : this.stake.text.trim()));
               this.status = Lang.t("Herausforderung gesendet");
            }
         });

         float wy = by + 30.0F;
         this.d.text(Lang.t("Gewinner auszahlen:"), x, wy + 2.0F, Draw.Font.SMALL, Theme.muted(), 0.0F);
         this.button(x, wy + 10.0F, w, Lang.f("%s auszahlen", this.who.text.isBlank() ? Lang.t("Gegner") : this.who.text.trim()), true, () -> this.pay(this.who.text));

         String state = this.status.isEmpty() ? Pay.status() : this.status;
         if (!state.isEmpty()) {
            this.d.text(state, this.d.w / 2.0F, o[1] + 308.0F, Draw.Font.SMALL, Theme.on(), 0.5F);
         }
      }
   }
}
