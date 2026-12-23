package allahclient.gui;

import allahclient.core.Lang;
import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.modules.Client;
import allahclient.render.Draw;
import allahclient.render.Theme;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.PlayerInfo;

/** Alle Minispiele. Jedes bekommt sein Modul, damit es sich beim Schließen wieder ausschaltet. */
public final class Minigame {
   private Minigame() {
   }

   /** Gemeinsame Basis: Rahmen zeichnen, Knopf-Helfer, Modul beim Schließen aus. */
   public abstract static class Game extends UiScreen {
      final Module mod;

      Game(String title, Module mod) {
         super(title, null);
         this.mod = mod;
      }

      @Override
      public void removed() {
         if (this.mod != null && this.mod.active()) {
            this.mod.set(false, false);
         }

         super.removed();
      }

      float[] frame(float w, float h) {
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
         boolean h = this.hover(x, y, w, 24.0F);
         if (gold) {
            this.d.round(x, y, w, 24.0F, 6.0F, Draw.mix(Theme.on(), -1, h ? 0.6F : 0.5F));
            this.d.text(t, x + w / 2.0F, y + 12.5F, Draw.Font.BOLD, Theme.ink(), 0.5F);
         } else {
            this.d.round(x, y, w, 24.0F, 6.0F, h ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field());
            this.d.text(t, x + w / 2.0F, y + 12.5F, Draw.Font.BOLD, Theme.text(), 0.5F);
         }

         this.click(x, y, w, 24.0F, (b, p, q) -> {
            sound(1.0F);
            r.run();
         });
         return h;
      }
   }

   // ============ Coinflip ============
   public static class Coinflip extends Game {
      private long until;
      private boolean head = true;
      private String result = "";

      public Coinflip(Module mod) {
         super("Coinflip", mod);
      }

      @Override
      String titleText() {
         return "Coinflip";
      }

      @Override
      protected void paint() {
         float[] o = this.frame(300.0F, 240.0F);
         float cx = this.d.w / 2.0F;
         float cy = o[1] + 110.0F;
         boolean spinning = System.currentTimeMillis() < this.until;
         boolean face = spinning ? System.currentTimeMillis() / 80L % 2L == 0L : this.head;
         float sx = spinning ? (float)Math.abs(Math.cos(System.currentTimeMillis() / 50.0)) : 1.0F;
         float r = 56.0F;
         this.d.round(cx - r * sx, cy - r, r * 2.0F * sx, r * 2.0F, r, face ? Theme.on() : Draw.mix(Theme.on(), -16777216, 0.25F));
         if (sx > 0.35F) {
            this.d.text(face ? "K" : "Z", cx, cy + 9.0F, Draw.Font.HEAD, Theme.ink(), 0.5F);
         }

         if (!this.result.isEmpty() && !spinning) {
            this.d.text(this.result, cx, o[1] + 196.0F, Draw.Font.BODY, Theme.text(), 0.5F);
         }

         this.button(cx - 60.0F, o[1] + 210.0F, 120.0F, Lang.t(spinning ? "..." : "Werfen"), true, () -> {
            if (System.currentTimeMillis() >= this.until) {
               this.head = ThreadLocalRandom.current().nextBoolean();
               this.until = System.currentTimeMillis() + 1300L;
               this.result = Lang.t(this.head ? "Kopf!" : "Zahl!");
            }
         });
      }
   }

   // ============ Glücksrad ============
   public static class Wheel extends Game {
      private final String[] seg = {"x2", "x0", "x1.5", "Niete", "x3", "x1", "x5", "x0.5"};
      private double angle;
      private double speed;
      private int landed = -1;

      public Wheel(Module mod) {
         super("Glücksrad", mod);
      }

      @Override
      String titleText() {
         return "Glücksrad";
      }

      @Override
      protected void paint() {
         float[] o = this.frame(320.0F, 300.0F);
         float cx = this.d.w / 2.0F;
         float cy = o[1] + 150.0F;
         float r = 92.0F;
         if (this.speed > 0.001) {
            this.angle += this.speed;
            this.speed *= 0.982;
            if (this.speed < 0.004) {
               this.speed = 0.0;
               double a = (Math.toDegrees(-this.angle) - 90.0 + 3600.0) % 360.0;
               this.landed = (int)(a / (360.0 / this.seg.length)) % this.seg.length;
            }
         }

         int n = this.seg.length;
         for (int i = 0; i < n; i++) {
            double a0 = this.angle + i * (Math.PI * 2 / n);
            double a1 = a0 + Math.PI * 2 / n;
            int col = Draw.mix(Theme.on(), i % 2 == 0 ? -16777216 : -1, 0.2F + 0.1F * (i % 3));
            this.d.poly(
               col,
               cx,
               cy,
               cx + (float)Math.cos(a0) * r,
               cy + (float)Math.sin(a0) * r,
               cx + (float)Math.cos((a0 + a1) / 2) * r,
               cy + (float)Math.sin((a0 + a1) / 2) * r,
               cx + (float)Math.cos(a1) * r,
               cy + (float)Math.sin(a1) * r
            );
            double am = (a0 + a1) / 2;
            this.d.text(this.seg[i], cx + (float)Math.cos(am) * r * 0.62F, cy + (float)Math.sin(am) * r * 0.62F + 4.0F, Draw.Font.SMALL, Theme.ink(), 0.5F);
         }

         // Zeiger oben
         this.d.poly(Theme.head(), cx - 7.0F, cy - r - 10.0F, cx + 7.0F, cy - r - 10.0F, cx, cy - r + 6.0F);
         if (this.landed >= 0 && this.speed == 0.0) {
            this.d.text(Lang.t("Ergebnis") + ": " + this.seg[this.landed], cx, o[1] + 262.0F, Draw.Font.BODY, Theme.text(), 0.5F);
         }

         this.button(cx - 60.0F, o[1] + 272.0F, 120.0F, Lang.t("Drehen"), true, () -> {
            if (this.speed == 0.0) {
               this.speed = 0.35 + ThreadLocalRandom.current().nextDouble() * 0.15;
               this.landed = -1;
            }
         });
      }
   }

   // ============ Giveaway ============
   public static class Giveaway extends Game {
      private final Set<String> names = new LinkedHashSet<>();
      private final TextBox input = new TextBox(32);
      private boolean focus;
      private long until;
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

      @Override
      protected void paint() {
         float[] o = this.frame(320.0F, 330.0F);
         float x = o[0] + 20.0F;
         float w = 280.0F;
         float y = o[1] + 44.0F;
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
         boolean rolling = System.currentTimeMillis() < this.until;
         List<String> list = new ArrayList<>(this.names);
         this.d.text(Lang.f("%s Namen", this.names.size()), x, ly, Draw.Font.SMALL, Theme.muted(), 0.0F);
         ly += 14.0F;
         int show = Math.min(list.size(), 7);

         for (int i = 0; i < show; i++) {
            String nm = list.get(i);
            boolean hot = rolling && ThreadLocalRandom.current().nextInt(3) == 0;
            this.d.round(x, ly, w, 18.0F, 4.0F, hot ? Draw.mix(Theme.field(), Theme.on(), 0.3F) : Theme.field());
            this.d.text(nm, x + 8.0F, ly + 9.5F, Draw.Font.BODY, Theme.text(), 0.0F);
            float bx = x + w - 20.0F;
            this.d.text("x", bx, ly + 9.5F, Draw.Font.BODY, Theme.muted(), 0.5F);
            String fnm = nm;
            this.click(bx - 8.0F, ly, 16.0F, 18.0F, (b, p, q) -> this.names.remove(fnm));
            ly += 20.0F;
         }

         if (!this.winner.isEmpty() && !rolling) {
            this.d.text(Lang.t("Gewinner") + ": " + this.winner, this.d.w / 2.0F, o[1] + 300.0F, Draw.Font.BOLD, Theme.on(), 0.5F);
         } else if (rolling && !list.isEmpty()) {
            this.winner = list.get(ThreadLocalRandom.current().nextInt(list.size()));
         }

         this.button(this.d.w / 2.0F - 60.0F, o[1] + 310.0F, 120.0F, Lang.t("Ziehen"), true, () -> {
            if (!this.names.isEmpty() && System.currentTimeMillis() >= this.until) {
               this.until = System.currentTimeMillis() + 1800L;
            }
         });
      }
   }

   // ============ Blackjack ============
   public static class Blackjack extends Game {
      private final List<Integer> me = new ArrayList<>();
      private final List<Integer> dealer = new ArrayList<>();
      private boolean over;
      private boolean myTurn;
      private String msg = "";

      public Blackjack(Module mod) {
         super("Blackjack", mod);
         this.deal();
      }

      @Override
      String titleText() {
         return "Blackjack";
      }

      private int card() {
         return 1 + ThreadLocalRandom.current().nextInt(13);
      }

      private void deal() {
         this.me.clear();
         this.dealer.clear();
         this.me.add(this.card());
         this.me.add(this.card());
         this.dealer.add(this.card());
         this.over = false;
         this.myTurn = true;
         this.msg = "";
      }

      private int value(List<Integer> h) {
         int sum = 0;
         int aces = 0;

         for (int c : h) {
            int v = Math.min(10, c);
            if (c == 1) {
               aces++;
               v = 11;
            }

            sum += v;
         }

         while (sum > 21 && aces > 0) {
            sum -= 10;
            aces--;
         }

         return sum;
      }

      private void stand() {
         this.myTurn = false;

         while (this.value(this.dealer) < 17) {
            this.dealer.add(this.card());
         }

         int m = this.value(this.me);
         int dd = this.value(this.dealer);
         this.over = true;
         this.msg = m > 21 ? Lang.t("Überkauft - verloren") : (dd > 21 || m > dd ? Lang.t("Du gewinnst!") : (m == dd ? Lang.t("Unentschieden") : Lang.t("Dealer gewinnt")));
      }

      private String cards(List<Integer> h, boolean hide) {
         StringBuilder b = new StringBuilder();

         for (int i = 0; i < h.size(); i++) {
            b.append(hide && i > 0 ? "?" : name(h.get(i))).append(' ');
         }

         return b.toString().trim();
      }

      private static String name(int c) {
         return c == 1 ? "A" : (c == 11 ? "B" : (c == 12 ? "D" : (c == 13 ? "K" : String.valueOf(c))));
      }

      @Override
      protected void paint() {
         float[] o = this.frame(320.0F, 250.0F);
         float cx = this.d.w / 2.0F;
         boolean hide = !this.over && this.myTurn;
         this.d.text(Lang.t("Dealer") + ": " + this.cards(this.dealer, hide), cx, o[1] + 56.0F, Draw.Font.BODY, Theme.text(), 0.5F);
         if (!hide) {
            this.d.text("(" + this.value(this.dealer) + ")", cx, o[1] + 74.0F, Draw.Font.SMALL, Theme.muted(), 0.5F);
         }

         this.d.text(Lang.t("Du") + ": " + this.cards(this.me, false), cx, o[1] + 118.0F, Draw.Font.BODY, Theme.text(), 0.5F);
         this.d.text("(" + this.value(this.me) + ")", cx, o[1] + 136.0F, Draw.Font.SMALL, Theme.muted(), 0.5F);
         if (!this.msg.isEmpty()) {
            this.d.text(this.msg, cx, o[1] + 168.0F, Draw.Font.BOLD, Theme.on(), 0.5F);
         }

         if (this.over) {
            this.button(cx - 60.0F, o[1] + 212.0F, 120.0F, Lang.t("Neu"), true, this::deal);
         } else {
            this.button(cx - 124.0F, o[1] + 212.0F, 120.0F, Lang.t("Karte"), true, () -> {
               this.me.add(this.card());
               if (this.value(this.me) >= 21) {
                  this.stand();
               }
            });
            this.button(cx + 4.0F, o[1] + 212.0F, 120.0F, Lang.t("Halten"), false, this::stand);
         }
      }
   }

   // ============ Snake ============
   public static class Snake extends Game {
      private static final int N = 15;
      private final List<int[]> body = new ArrayList<>();
      private int dx = 1;
      private int dy;
      private int ndx = 1;
      private int ndy;
      private int[] food;
      private boolean dead;
      private int score;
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
         this.dx = this.ndx = 1;
         this.dy = this.ndy = 0;
         this.score = 0;
         this.dead = false;
         this.spawnFood();
      }

      private void spawnFood() {
         this.food = new int[]{ThreadLocalRandom.current().nextInt(N), ThreadLocalRandom.current().nextInt(N)};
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

      private void advance() {
         this.dx = this.ndx;
         this.dy = this.ndy;
         int[] head = this.body.get(0);
         int nx = head[0] + this.dx;
         int ny = head[1] + this.dy;
         if (nx < 0 || ny < 0 || nx >= N || ny >= N) {
            this.dead = true;
            return;
         }

         for (int[] s : this.body) {
            if (s[0] == nx && s[1] == ny) {
               this.dead = true;
               return;
            }
         }

         this.body.add(0, new int[]{nx, ny});
         if (nx == this.food[0] && ny == this.food[1]) {
            this.score++;
            this.spawnFood();
         } else {
            this.body.remove(this.body.size() - 1);
         }
      }

      @Override
      protected void paint() {
         float[] o = this.frame(330.0F, 380.0F);
         if (!this.dead && System.currentTimeMillis() - this.last > 130L) {
            this.last = System.currentTimeMillis();
            this.advance();
         }

         float cell = 18.0F;
         float gx = this.d.w / 2.0F - N * cell / 2.0F;
         float gy = o[1] + 44.0F;
         this.d.round(gx - 4.0F, gy - 4.0F, N * cell + 8.0F, N * cell + 8.0F, 6.0F, Theme.field());
         this.d.round(gx + this.food[0] * cell + 2.0F, gy + this.food[1] * cell + 2.0F, cell - 4.0F, cell - 4.0F, 3.0F, -3407872);

         for (int i = 0; i < this.body.size(); i++) {
            int[] s = this.body.get(i);
            this.d.round(gx + s[0] * cell + 1.0F, gy + s[1] * cell + 1.0F, cell - 2.0F, cell - 2.0F, 3.0F, i == 0 ? Theme.head() : Theme.on());
         }

         this.d.text(Lang.t("Punkte") + ": " + this.score, this.d.w / 2.0F, gy + N * cell + 22.0F, Draw.Font.BOLD, Theme.text(), 0.5F);
         this.d.text(Lang.t(this.dead ? "Vorbei - Enter für neu" : "Pfeiltasten oder WASD"), this.d.w / 2.0F, gy + N * cell + 40.0F, Draw.Font.SMALL, Theme.muted(), 0.5F);
      }
   }

   // ============ Duell ============
   public static class Duel extends Game {
      private final TextBox who = new TextBox(32);
      private final TextBox stake = new TextBox(32);
      private int focus = -1;
      private final String[] games = {"Coinflip", "Blackjack", "Snake", "Glücksrad"};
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

         String amount = this.stake.text.replaceAll("[^0-9.]", "");
         if (amount.isBlank()) {
            this.status = Lang.t("Kein Einsatz-Betrag für /pay");
            return;
         }

         // /pay Name Betrag, danach dieselbe Nachricht mit confirm
         mc.getConnection().sendCommand("pay " + name.trim() + " " + amount);
         mc.getConnection().sendCommand("pay " + name.trim() + " " + amount + " confirm");
         this.status = Lang.f("%s ausgezahlt", name.trim());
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

         if (!this.status.isEmpty()) {
            this.d.text(this.status, this.d.w / 2.0F, o[1] + 308.0F, Draw.Font.SMALL, Theme.on(), 0.5F);
         }
      }
   }
}
