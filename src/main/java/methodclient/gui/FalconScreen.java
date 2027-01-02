package methodclient.gui;

import methodclient.MethodClient;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.render.Draw;
import methodclient.render.Hue;
import methodclient.render.Theme;
import methodclient.util.Favorites;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.input.KeyEvent;

/** Flappy Falke: Ein Falke mit Schal fliegt durch die Lücken zwischen den Säulen. Alle zehn Punkte wechselt die Tageszeit. */
public final class FalconScreen extends Minigame.Game {
   private static final float W = Flight.W;
   private static final float H = Flight.H;
   private static final float FLOOR = Flight.FLOOR;
   static final int TOP = 0;
   static final int MID = 1;
   static final int LOW = 2;
   static final int FAR = 3;
   static final int HILL = 4;
   static final int HILL_DARK = 5;
   static final int DUNE = 6;
   static final int DUNE_DARK = 7;
   static final int SAND = 8;
   static final int SAND_DARK = 9;
   static final int LIT = 10;
   static final int ROCK = 11;
   static final int DARK = 12;
   static final int SUN = 13;
   /** Tag, Abend, Nacht, Morgen. */
   private static final int[][] DAY = new int[][]{
      {
            0xFF3E8BC6, 0xFF8FC6DE, 0xFFF7E3B5, 0xFFD8B089, 0xFFF0C888, 0xFFCF9A5E, 0xFFE8B66B, 0xFFBB7E42, 0xFFF3D193, 0xFFC78C4B, 0xFFEBB878, 0xFFBE7B44, 0xFF74432A, 0xFFFFF3C4
      },
      {
            0xFF3D2E60, 0xFFC2584B, 0xFFFFBE66, 0xFF94525A, 0xFFDB844C, 0xFF8F463B, 0xFFC26A3C, 0xFF6C3231, 0xFFD27C4C, 0xFF77392F, 0xFFD98450, 0xFF8C4231, 0xFF4A2023, 0xFFFFD98A
      },
      {
            0xFF080C24, 0xFF1A1E4A, 0xFF4B3C6B, 0xFF2C2853, 0xFF534A78, 0xFF2F2A55, 0xFF423B67, 0xFF221E43, 0xFF5B507E, 0xFF2A2449, 0xFF7C6EA4, 0xFF453B6E, 0xFF1F1A3D, 0xFFE9ECFF
      },
      {
            0xFF2C4473, 0xFFB2778F, 0xFFFFD29C, 0xFF9C6F80, 0xFFE3AA7D, 0xFFA97164, 0xFFD09260, 0xFF8A5750, 0xFFDEA476, 0xFF925E4D, 0xFFDBA177, 0xFF9C6350, 0xFF553032, 0xFFFFE3B0
      }
   };
   private static final float[] SUN_Y = new float[]{58.0F, 190.0F, 268.0F, 196.0F, 58.0F};
   private static final float[] MOON_Y = new float[]{-50.0F, -50.0F, 60.0F, -50.0F, -50.0F};
   // Der Falke schaut nach rechts, der Nullpunkt liegt mitten im Körper
   private static final float[][] BODY = soft(
      -12.0F, 0.2F, -8.0F, -2.6F, -3.0F, -4.4F, 1.2F, -6.0F, 4.6F, -7.6F, 8.2F, -7.3F, 10.8F, -5.2F, 11.6F, -2.6F, 10.6F, 0.2F, 8.4F, 3.6F, 4.4F, 6.2F, -0.6F, 7.0F, -6.0F, 5.4F, -10.4F, 2.8F
   );
   private static final float[][] BELLY = soft(
      -9.0F, 2.6F, -3.0F, 1.8F, 3.0F, 0.6F, 7.4F, -1.5F, 10.9F, -2.3F, 10.3F, 0.2F, 8.1F, 3.3F, 4.2F, 5.6F, -0.6F, 6.3F, -5.6F, 4.9F
   );
   private static final float[][] CAP = soft(1.6F, -5.9F, 4.6F, -7.5F, 8.2F, -7.2F, 10.7F, -5.2F, 11.2F, -3.9F, 8.6F, -4.7F, 5.2F, -4.5F, 2.6F, -4.2F);
   private static final float[][] CHEEK = soft(7.3F, -2.9F, 9.5F, -2.7F, 9.0F, -0.6F, 8.0F, 1.3F, 7.2F, -0.6F);
   private static final float[][] BEAK = Draw.normals(new float[][]{{10.6F, -4.7F}, {13.2F, -4.2F}, {15.2F, -2.4F}, {15.0F, -0.3F}, {13.6F, -1.6F}, {11.0F, -1.6F}});
   private static final float[][] HOOK = Draw.normals(new float[][]{{13.2F, -4.2F}, {15.2F, -2.4F}, {15.0F, -0.3F}, {13.6F, -1.6F}, {12.9F, -2.8F}});
   private static final float[][] TAIL = Draw.normals(new float[][]{{-20.5F, -2.0F}, {-10.0F, -1.4F}, {-9.4F, 2.6F}, {-19.5F, 3.6F}, {-21.8F, 1.0F}});
   private static final float[][] COLLAR = soft(-0.9F, -5.2F, 1.9F, -6.5F, 5.4F, -2.0F, 8.5F, 3.2F, 5.7F, 5.8F, 2.3F, -0.2F);
   private static final float[][] WING = soft(-20.5F, -0.6F, -13.0F, -4.0F, -5.0F, -4.7F, 1.6F, -2.7F, 3.1F, 0.6F, 0.6F, 3.2F, -5.0F, 3.5F, -11.5F, 2.3F, -17.0F, 0.7F);
   private static final Path FILE = Favorites.FILE.resolveSibling("rekorde.txt");
   /** So hieß das Spiel zuerst. Die Datei bleibt dabei, damit niemand seinen Rekord verliert. */
   private static final String ENTRY = "Falkenflug=";
   /** -1: noch nicht nachgesehen. */
   private static int best = -1;

   public final Flight flight = new Flight(new Random());
   /** Wird gerade gedrückt gehalten. Die Tastatur wiederholt das, flattern soll er aber nur einmal. */
   private final Set<Integer> held = new HashSet<>();
   private final List<Bit> bits = new ArrayList<>();
   private final int[] pal = new int[14];
   private boolean neon;
   private boolean gem;
   /** Läuft in echten Sekunden, egal wie schnell die Animationen eingestellt sind. */
   private double clock;
   /** 0 Tag, 1 Abend, 2 Nacht, 3 Morgen, 4 wieder Tag. Dazwischen geht es fließend. */
   private float sky;
   private double flapAt = -10.0;
   private double scoreAt = -10.0;
   private double hitAt = -10.0;
   private double overAt = -10.0;
   private double newAt = -10.0;
   private float tilt;
   private float wing;
   private int shown;
   private boolean record;
   private boolean cheered;

   public FalconScreen(Module mod) {
      super("Flappy Falke", mod);
   }

   @Override
   String titleText() {
      return "Flappy Falke";
   }

   /** So groß, wie es ins Fenster passt. Beim Spielen zählt jeder Pixel. */
   @Override
   protected float ratio() {
      return Math.max(0.5F, (float)Math.floor(Math.min(mc.getWindow().getHeight() / 398.0F, mc.getWindow().getWidth() / (W + 50.0F)) * 8.0F) / 8.0F);
   }

   // ---------------------------------------------------------------- Spielen

   @Override
   public boolean keyPressed(KeyEvent k) {
      int c = k.key();
      // Leertaste, W, Pfeil hoch, Enter
      if (c == 32 || c == 87 || c == 265 || c == 257) {
         if (this.held.add(c)) {
            this.press();
         }

         return true;
      }

      return super.keyPressed(k);
   }

   @Override
   public boolean keyReleased(KeyEvent k) {
      this.held.remove(k.key());
      return super.keyReleased(k);
   }

   private void press() {
      if (this.flight.phase == Flight.Phase.OVER) {
         // Wer noch wild weiterdrückt, soll sein Ergebnis trotzdem sehen
         if (this.clock - this.overAt > 0.7) {
            this.again();
         }
      } else if (this.flight.flap()) {
         this.flapAt = this.clock;
         play("entity.parrot.fly", 1.15F + 0.2F * (float)Math.random(), 0.4F);
         if (Math.random() < 0.3) {
            this.feather(this.flight.x() - 6.0F, this.flight.y() + 2.0F, -40.0F, 20.0F);
         }
      }
   }

   private void again() {
      this.flight.reset();
      this.bits.clear();
      this.shown = 0;
      this.sky = this.tilt = 0.0F;
      this.record = this.cheered = false;
      this.newAt = this.clock;
   }

   private void update() {
      this.clock += this.dt;
      Flight f = this.flight;
      Flight.Phase was = f.phase;
      double way = f.way();
      f.advance(this.dt);
      float moved = (float)(f.way() - way);
      if (f.score != this.shown) {
         this.shown = f.score;
         this.scoreAt = this.clock;
         play("entity.experience_orb.pickup", 0.9F + 0.07F * (f.score % 10), 0.25F);
      }

      if (was == Flight.Phase.FLIES && f.phase != Flight.Phase.FLIES) {
         this.hitAt = this.clock;
         play("entity.player.attack.knockback", 0.8F, 0.5F);

         for (int i = 0; i < 13; i++) {
            double a = Math.random() * Math.PI * 2.0;
            double v = 30.0 + Math.random() * 90.0;
            this.feather(f.x(), f.y(), (float)(Math.cos(a) * v), (float)(Math.sin(a) * v) - 30.0F);
         }
      }

      if (was != Flight.Phase.OVER && f.phase == Flight.Phase.OVER) {
         this.overAt = this.clock;
         play("entity.parrot.hurt", 0.75F, 0.35F);

         for (int i = 0; i < 12; i++) {
            float s = (float)(Math.random() * 2.0 - 1.0);
            this.bits.add(new Bit(false, f.x() + s * 8.0F, FLOOR - 1.0F, s * 46.0F, -14.0F - 24.0F * (float)Math.random(), 0.5F + 0.4F * (float)Math.random(), 5.0F + 6.0F * (float)Math.random()));
         }

         this.record = f.score > best();
         if (this.record) {
            best = f.score;
            save();
         }
      }

      float vy = f.vy();
      boolean down = f.phase == Flight.Phase.FALLS || f.phase == Flight.Phase.OVER;
      float want = down ? 1.3F : (f.phase == Flight.Phase.WAITS ? 0.0F : (vy < 0.0F ? vy / 238.0F * 0.42F : (float)Math.pow(vy / 340.0F, 1.4) * 1.1F));
      this.tilt += (want - this.tilt) * (1.0F - (float)Math.exp(-this.dt * (vy < 0.0F ? 20.0F : 9.0F)));
      this.wing += (this.beat(vy, down) - this.wing) * (1.0F - (float)Math.exp(-this.dt * 42.0F));
      float to = f.score / 10;
      this.sky = Math.min(Math.max(this.sky, to), this.sky + this.dt / 2.6F);

      for (Bit b : this.bits) {
         b.move(this.dt, moved);
      }

      this.bits.removeIf(b -> b.age > b.life);
   }

   /** Wo der Flügel gerade hin will: -1 ganz oben, 1 ganz unten. */
   private float beat(float vy, boolean down) {
      if (down) {
         return -0.5F + 0.25F * (float)Math.sin(this.clock * 31.0) * (1.0F - part(this.hitAt, 0.7, this.clock));
      }

      float t = (float)(this.flight.phase == Flight.Phase.WAITS ? this.clock % 0.62 : this.clock - this.flapAt);
      if (t < 0.1F) {
         return -1.0F + 2.0F * ease(t / 0.1F);
      } else if (t < 0.32F) {
         return 1.0F - 1.4F * ease((t - 0.1F) / 0.22F);
      } else {
         // Gleitet, und im Sturzflug zieht er die Flügel an
         return -0.4F + 0.07F * (float)Math.sin(this.clock * 7.0) - 0.45F * Math.max(0.0F, Math.min(1.0F, (vy - 120.0F) / 180.0F));
      }
   }

   private void feather(float x, float y, float vx, float vy) {
      this.bits.add(new Bit(true, x, y, vx, vy, 0.8F + 0.7F * (float)Math.random(), 2.2F + 1.6F * (float)Math.random()));
   }

   /** Eine Feder oder ein Staubwölkchen. */
   private static final class Bit {
      final boolean feather;
      final float life;
      final float size;
      final float phase = (float)(Math.random() * Math.PI * 2.0);
      float x;
      float y;
      float vx;
      float vy;
      float age;

      Bit(boolean feather, float x, float y, float vx, float vy, float life, float size) {
         this.feather = feather;
         this.x = x;
         this.y = y;
         this.vx = vx;
         this.vy = vy;
         this.life = life;
         this.size = size;
      }

      void move(float dt, float moved) {
         this.age += dt;
         float drag = (float)Math.exp(-dt * 3.0F);
         this.vx *= drag;
         // Federn segeln langsam herunter, Staub bleibt fast stehen
         this.vy = this.vy * drag + (this.feather ? 60.0F : 6.0F) * dt;
         this.x += this.vx * dt - moved;
         this.y += this.vy * dt;
      }
   }

   // ---------------------------------------------------------------- Rekord

   public static int best() {
      if (best < 0) {
         best = 0;

         try {
            if (Files.exists(FILE)) {
               for (String s : Files.readAllLines(FILE)) {
                  if (s.startsWith(ENTRY)) {
                     best = Math.max(0, Integer.parseInt(s.substring(ENTRY.length()).trim()));
                  }
               }
            }
         } catch (Exception e) {
            MethodClient.LOG.warn("Der Rekord konnte nicht gelesen werden", e);
         }
      }

      return best;
   }

   /** Liegt neben den Favoriten: in jeder Minecraft-Version und jedem Profil derselbe. */
   private static void save() {
      try {
         Files.createDirectories(FILE.getParent());
         Files.writeString(FILE, ENTRY + best + "\n");
      } catch (Exception e) {
         MethodClient.LOG.warn("Der Rekord konnte nicht gespeichert werden", e);
      }
   }

   // ---------------------------------------------------------------- Malen

   @Override
   protected void paint() {
      float[] o = this.frame(W + 32.0F, 384.0F);
      this.update();
      // Ein Klick zählt überall, nicht nur auf dem Spielfeld
      this.click(0.0F, 0.0F, this.d.w, this.d.h, (b, p, q) -> this.press());
      this.neon = Theme.cyber();
      this.gem = Theme.method();
      this.colors();
      float x = this.d.w / 2.0F - W / 2.0F;
      float y = o[1] + 44.0F;
      float cx = this.d.w / 2.0F;
      this.d.round(x - 4.0F, y - 4.0F, W + 8.0F, H + 8.0F, 6.0F, Theme.deep());
      this.clip(x, y, W, H);
      float shake = (1.0F - part(this.hitAt, 0.4, this.clock)) * 4.5F;
      this.at(x + shake * (float)Math.sin(this.clock * 83.0), y + shake * 0.6F * (float)Math.sin(this.clock * 67.0), 0.0F, 1.0F, 1.0F);
      double way = this.flight.way();
      if (this.gem) {
         CrystalFlight.heaven(this.d, this.pal, this.sky, this.clock);
         CrystalFlight.far(this.d, this.pal, way * 0.1);
         CrystalFlight.ridge(this.d, this.pal, way * 0.26, 74.0F, 18.0F, 50.0F, HILL, HILL_DARK, 11);
         CrystalFlight.ridge(this.d, this.pal, way * 0.52, 96.0F, 10.0F, 32.0F, DUNE, DUNE_DARK, 500);
         CrystalFlight.ground(this.d, this.pal, way);
      } else {
         this.heaven();
         this.mesas(way * 0.1);
         this.hills(way * 0.26, 118.0F, 20.0F, 42.0F, HILL, HILL_DARK, 11);
         this.hills(way * 0.52, 176.0F, 12.0F, 34.0F, DUNE, DUNE_DARK, 500);
         this.ground(way);
      }

      for (Flight.Column c : this.flight.columns) {
         this.column(c);
      }

      float by = this.flight.y();
      float high = Math.max(0.0F, Math.min(1.0F, (FLOOR - by) / 250.0F));
      this.blob(this.flight.x(), FLOOR + 7.0F, 15.0F - 7.0F * high, 2.6F - 1.2F * high, Draw.fade(0xFF000000, 0.34F - 0.24F * high));
      this.falcon(this.flight.x(), by);
      this.bits();
      this.d.rect(-10.0F, -10.0F, W + 20.0F, H + 20.0F, Draw.fade(0xFFFFFFFF, 0.55F * (1.0F - part(this.hitAt, 0.18, this.clock))));
      this.d.back();
      if (this.flight.phase == Flight.Phase.WAITS) {
         this.hint(cx, y);
      } else {
         this.points(cx, y + 34.0F);
      }

      if (this.flight.phase == Flight.Phase.OVER) {
         this.card(cx, y);
      }

      float fresh = part(this.newAt, 0.3, this.clock);
      if (this.newAt > 0.0 && fresh < 1.0F) {
         this.d.rect(x, y, W, H, Draw.fade(Theme.deep(), 1.0F - fresh));
      }

      this.unclip();
      boolean out = this.flight.phase == Flight.Phase.FALLS || this.flight.phase == Flight.Phase.OVER;
      this.d.border(x - 3.5F, y - 3.5F, W + 7.0F, H + 7.0F, 6.0F, 1.2F, Draw.fade(out ? 0xFFF5715E : Theme.on(), 0.6F));
      this.d.text(Lang.t("Leertaste oder Mausklick"), x, y + H + 21.0F, Draw.Font.SMALL, Theme.muted());
      this.d.text(Lang.f("Bestes: %s", best()), x + W, y + H + 21.0F, Draw.Font.BOLD, Theme.text(), 1.0F);
      this.confetti();
   }

   /** Ab hier zählen die Koordinaten ab (x, y), gedreht und gestaucht, bis d.back() kommt. */
   private void at(float x, float y, float angle, float sx, float sy) {
      this.d.flush();
      this.d.ctx.pose().pushMatrix();
      this.d.ctx.pose().translate(x, y).rotate(angle).scale(sx, sy);
   }

   private void colors() {
      int a = (int)this.sky;
      float t = this.sky - a;
      if (this.neon) {
         // Hellblau und Lila wechseln sich ab
         float k = 0.5F - 0.5F * (float)Math.cos(this.sky * Math.PI);
         int one = Draw.mix(Theme.on(), Theme.second(), k);
         int two = Draw.mix(Theme.second(), Theme.on(), k);
         int bg = Theme.bg();
         int deep = Theme.deep();
         int[] c = new int[]{
            Draw.mix(deep, 0xFF000000, 0.4F), Draw.mix(bg, two, 0.1F), Draw.mix(bg, one, 0.38F), Draw.mix(bg, two, 0.2F), Draw.mix(bg, one, 0.24F), Draw.mix(bg, two, 0.08F), Draw.mix(bg, one, 0.13F), deep,
            Draw.mix(bg, one, 0.2F), deep, one, Draw.mix(deep, one, 0.14F), deep, two
         };
         System.arraycopy(c, 0, this.pal, 0, c.length);
      } else {
         for (int i = 0; i < this.pal.length; i++) {
            this.pal[i] = this.gem ? Draw.mix(CrystalFlight.day(a)[i], CrystalFlight.day(a + 1)[i], t) : Draw.mix(DAY[a % 4][i], DAY[(a + 1) % 4][i], t);
         }
      }
   }

   private static float key(float[] k, float sky) {
      int a = (int)sky % 4;
      float t = sky - (int)sky;
      return k[a] + (k[a + 1] - k[a]) * t * t * (3.0F - 2.0F * t);
   }

   private void blob(float x, float y, float rx, float ry, int c) {
      this.d.ellipse(x, y, rx, ry, new float[]{0.0F, 0.5F, 1.0F}, new int[]{c, Draw.fade(c, 0.7F), c & 0xFFFFFF});
   }

   private void heaven() {
      this.d.gradV(-10.0F, -10.0F, W + 20.0F, 130.0F, this.pal[TOP], this.pal[MID]);
      this.d.gradV(-10.0F, 120.0F, W + 20.0F, 120.0F, this.pal[MID], this.pal[LOW]);
      this.d.rect(-10.0F, 240.0F, W + 20.0F, 70.0F, this.pal[LOW]);
      int a = (int)this.sky % 4;
      float t = this.sky - (int)this.sky;
      float night = this.neon ? 0.8F : (a == 1 ? t : (a == 2 ? 1.0F - t : 0.0F));
      if (night > 0.0F) {
         for (int i = 0; i < 46; i++) {
            float glint = 0.55F + 0.45F * (float)Math.sin(this.clock * (1.0 + 2.0 * lot(i + 300)) + i);
            this.d.circle(W * lot(i + 900), 165.0F * lot(i + 1300), 0.5F + 0.7F * lot(i + 700), Draw.fade(0xFFFFFFFF, night * glint * 0.85F));
         }
      }

      float sx = W * 0.74F;
      if (this.neon) {
         // Halbe Neonsonne mit Streifen
         float y = 176.0F;
         this.d.orb(sx, y, 92.0F, Draw.fade(this.pal[SUN], 0.34F));
         this.d.circle(sx, y, 34.0F, Draw.mix(this.pal[SUN], -1, 0.16F));

         for (int i = 0; i < 5; i++) {
            this.d.rect(sx - 36.0F, y + 2.0F + i * 7.0F, 72.0F, 1.4F + i * 0.8F, Draw.mix(this.pal[MID], this.pal[LOW], 0.5F + i * 0.1F));
         }

         return;
      }

      float y = key(SUN_Y, this.sky);
      if (y < 262.0F) {
         float low = Math.max(0.0F, Math.min(1.0F, (y - 58.0F) / 130.0F));
         float r = 16.0F + 8.0F * low;
         this.d.orb(sx, y, r * 4.2F, Draw.fade(this.pal[SUN], 0.42F));
         this.d.circle(sx, y, r, this.pal[SUN]);
      }

      y = key(MOON_Y, this.sky);
      if (y > -30.0F) {
         this.d.orb(sx, y, 52.0F, Draw.fade(0xFFCFD6FF, 0.2F));
         this.d.circle(sx, y, 14.0F, 0xFFE6E9FA);
         int spot = 0xFFC6CBE6;
         this.d.circle(sx - 4.0F, y - 3.5F, 3.2F, spot);
         this.d.circle(sx + 4.6F, y + 1.0F, 2.2F, spot);
         this.d.circle(sx - 1.6F, y + 6.0F, 2.6F, spot);
      }
   }

   /** Tafelberge am Horizont. Im Cyber-Stil Hochhäuser. */
   private void mesas(double way) {
      int first = (int)Math.floor(way / 92.0) - 2;

      for (int i = first; i < first + 8; i++) {
         float x = (float)(i * 92 - way) + 36.0F * lot(i * 5);
         float w = 58.0F + 56.0F * lot(i * 5 + 1);
         float h = 30.0F + 38.0F * lot(i * 5 + 2);
         float y = 246.0F - h;
         float deep = h + 22.0F;
         int c = this.pal[FAR];
         int foot = Draw.mix(c, this.pal[LOW], 0.55F);
         if (this.neon) {
            w *= 0.42F;
            this.d.gradV(x, y - 22.0F, w, deep + 22.0F, c, foot);
            this.d.rect(x, y - 22.0F, w, 1.0F, Draw.fade(this.pal[LIT], 0.5F));

            for (int k = 0; k < 24; k++) {
               if (lot(i * 77 + k) > 0.55F) {
                  this.d.rect(x + 4.0F + k % 3 * (w - 8.0F) / 3.0F, y - 16.0F + k / 3 * 8.0F, 3.0F, 2.2F, Draw.fade(lot(i * 77 + k + 40) > 0.5F ? this.pal[LIT] : this.pal[SUN], 0.55F));
               }
            }

            continue;
         }

         float in = w * (0.16F + 0.3F * lot(i * 5 + 3));
         float up = 7.0F + 9.0F * lot(i * 5 + 4);
         this.mesa(x + in, y - up, w * 0.42F, up + 4.0F, c, c);
         this.mesa(x, y, w, deep, c, foot);
      }
   }

   private void mesa(float x, float y, float w, float h, int c, int foot) {
      float out = h * 0.3F;
      int lit = Draw.mix(c, this.pal[LOW], 0.34F);
      this.d.quad(x, y, c, x - out, y + h, foot, x + w + out, y + h, foot, x + w, y, c);
      this.d.quad(x + w * 0.66F, y, lit, x + w * 0.74F, y + h, foot, x + w + out, y + h, foot, x + w, y, lit);
      this.d.line(x, y, x - out, y + h, 1.0F, c, foot);
      this.d.line(x + w, y, x + w + out, y + h, 1.0F, lit, foot);
      this.d.line(x, y, x + w, y, 1.0F, c, lit);
   }

   /** Eine Reihe Dünen: rechts flach und hell, links steil und im Schatten. */
   private void hills(double way, float apart, float low, float high, int lit, int dark, int salt) {
      float base = FLOOR + 3.0F;
      int one = this.pal[lit];
      int two = this.pal[dark];
      this.d.gradV(-10.0F, base - low, W + 20.0F, low, Draw.mix(one, two, 0.35F), Draw.mix(one, two, 0.5F));
      int first = (int)Math.floor(way / apart) - 2;
      int last = (int)Math.floor((way + W) / apart) + 2;

      for (int i = first; i <= last; i++) {
         float h = low + 8.0F + (high - low) * lot(i * 3 + 1 + salt);
         this.dune((float)(i * apart - way) + lot(i * 3 + salt) * apart * 0.45F, base, h, apart * (0.5F + 0.25F * lot(i * 3 + 2 + salt)), apart * (1.2F + 0.35F * lot(i * 7 + salt)), one, two);
      }
   }

   private void dune(float cx, float base, float h, float left, float right, int lit, int dark) {
      if (cx - left > W + 12.0F || cx + right < -12.0F) {
         return;
      }

      int n = 12;
      float[] y = new float[n + 1];
      float[] l = new float[n + 1];
      float[] m = new float[n + 1];
      float[] r = new float[n + 1];
      int[] cold = new int[n + 1];
      int[] warm = new int[n + 1];

      for (int k = 0; k <= n; k++) {
         float s = (float)k / n;
         // Wie hoch es hier noch ist, 1 auf dem Kamm
         float q = 0.5F + 0.5F * (float)Math.cos(s * Math.PI);
         y[k] = base - h * q;
         l[k] = cx - left * (1.0F - (float)Math.pow(q, 0.8));
         m[k] = cx + left * (0.2F * (1.0F - q) + 0.09F * (float)Math.sin((1.0F - q) * 5.0F));
         r[k] = cx + right * s;
         cold[k] = Draw.mix(dark, lit, 0.45F * s);
         warm[k] = Draw.mix(lit, dark, 0.3F * s);
      }

      for (int k = 0; k < n; k++) {
         this.d.quad(l[k], y[k], cold[k], l[k + 1], y[k + 1], cold[k + 1], m[k + 1], y[k + 1], cold[k + 1], m[k], y[k], cold[k]);
         this.d.quad(m[k], y[k], warm[k], m[k + 1], y[k + 1], warm[k + 1], r[k + 1], y[k + 1], warm[k + 1], r[k], y[k], warm[k]);
      }

      int rim = this.neon ? Draw.fade(this.pal[LIT], 0.8F) : Draw.mix(lit, -1, 0.2F);
      int end = this.neon ? Draw.fade(this.pal[LIT], 0.3F) : warm[n];

      for (int k = 0; k < n; k++) {
         this.d.line(l[k], y[k], l[k + 1], y[k + 1], 1.0F, cold[k], cold[k + 1]);
         this.d.line(r[k], y[k], r[k + 1], y[k + 1], 1.2F, Draw.mix(rim, end, (float)k / n), Draw.mix(rim, end, (k + 1.0F) / n));
      }
   }

   private void ground(double way) {
      int a = this.pal[SAND];
      int b = this.pal[SAND_DARK];
      this.d.gradV(-10.0F, FLOOR, W + 20.0F, H - FLOOR + 10.0F, a, b);
      if (this.neon) {
         // Gitter, das auf einen zuläuft
         this.d.rect(-10.0F, FLOOR, W + 20.0F, 1.2F, this.pal[LIT]);

         for (int i = 1; i < 4; i++) {
            this.d.rect(-10.0F, FLOOR + i * i * 2.6F, W + 20.0F, 0.8F, Draw.fade(this.pal[LIT], 0.4F));
         }

         float gap = 24.0F;

         for (float x = -(float)(way % gap) - gap * 3.0F; x < W + gap * 4.0F; x += gap) {
            this.d.line(x, FLOOR, x + (x - W / 2.0F) * 0.34F, H + 2.0F, 0.9F, Draw.fade(this.pal[LIT], 0.45F));
         }

         return;
      }

      this.d.rect(-10.0F, FLOOR, W + 20.0F, 1.3F, Draw.mix(a, -1, 0.35F));
      int dent = Draw.fade(Draw.mix(a, b, 0.75F), 0.8F);
      int none = dent & 0xFFFFFF;
      int first = (int)Math.floor(way / 30.0) - 2;

      for (int i = first; i < first + 18; i++) {
         float x = (float)(i * 30 - way) + 22.0F * lot(i * 3 + 5);
         float y = FLOOR + 5.0F + 17.0F * lot(i * 3 + 6);
         float w = 12.0F + 20.0F * lot(i * 3 + 7);
         this.d.line(x, y, x + w * 0.5F, y - 1.3F, 1.0F, none, dent);
         this.d.line(x + w * 0.5F, y - 1.3F, x + w, y, 1.0F, dent, none);
      }
   }

   // ---- Säulen

   private void column(Flight.Column c) {
      float x = this.flight.x(c);
      if (x > W + 12.0F || x < -Flight.WIDE - 12.0F) {
         return;
      }

      if (!this.neon) {
         this.blob(x + Flight.WIDE / 2.0F + 9.0F, FLOOR + 6.5F, 40.0F, 4.0F, Draw.fade(0xFF000000, 0.3F));
      }

      this.shaft(c, x, c.top() - Flight.CAP, -1);
      this.shaft(c, x, c.low() + Flight.CAP, 1);
      this.plate(x, c.top() - Flight.CAP);
      this.plate(x, c.low());
      if (this.gem) {
         // Unten brechen kleine Steine heraus
         for (int i = 0; i < 5; i++) {
            float q = x - 5.0F + i * 13.0F, h = 5.0F + 7.0F * lot(c.n * 11 + i);
            this.d.poly(Draw.mix(this.pal[DUNE_DARK], this.pal[ROCK], 0.25F), q - 7.0F, FLOOR + 6.0F, q, FLOOR + 6.0F - h, q + 1.0F, FLOOR + 6.0F);
            this.d.poly(Draw.mix(this.pal[DUNE], this.pal[ROCK], 0.5F), q + 1.0F, FLOOR + 6.0F, q, FLOOR + 6.0F - h, q + 7.5F, FLOOR + 6.0F);
         }
      } else if (!this.neon) {
         // Unten liegt Sand davor
         int s = Draw.mix(this.pal[SAND], this.pal[SAND_DARK], 0.2F);
         this.d.ellipse(x + Flight.WIDE / 2.0F, FLOOR + 6.0F, 31.0F, 3.6F, new float[]{0.0F, 1.0F}, new int[]{s, s});
      }
   }

   /** Der Schaft aus einzelnen Steinen, von der Lücke weg. way: -1 nach oben, 1 nach unten. */
   private void shaft(Flight.Column c, float x, float from, int way) {
      float end = way < 0 ? -12.0F : FLOOR + 5.0F;
      float w = Flight.WIDE;
      int lit = this.pal[LIT];
      int rock = this.pal[ROCK];
      int dark = this.pal[DARK];
      if (this.gem) {
         CrystalFlight.shaft(this.d, this.pal, c.n, x, from, way, end);
         return;
      }

      if (this.neon) {
         float a = Math.min(from, end);
         float h = Math.abs(end - from);
         this.d.grad(x, a, w, h, dark, rock, rock, dark);
         float run = (float)(this.clock * 46.0 + c.n * 37) % 64.0F;

         for (float y = run - 64.0F; y < h; y += 64.0F) {
            float p = Math.max(0.0F, y);
            float q = Math.min(h, y + 20.0F);
            if (q > p) {
               this.d.gradV(x + w / 2.0F - 1.2F, a + p, 2.4F, q - p, lit & 0xFFFFFF, Draw.fade(lit, 0.85F));
            }
         }

         for (int s = 0; s < 2; s++) {
            float e = x + (s == 0 ? 0.6F : w - 0.6F);
            this.d.line(e, a, e, a + h, 5.0F, Draw.fade(lit, 0.16F));
            this.d.line(e, a, e, a + h, 1.3F, lit);
         }

         return;
      }

      float y = from;

      for (int i = 0; way < 0 ? y > end : y < end; i++) {
         int s = c.n * 53 + i * 7 + (way < 0 ? 3 : 900);
         float to = y + way * (13.0F + 9.0F * lot(s));
         float a = Math.min(y, to);
         float b = way > 0 ? Math.min(end, to) : y;
         int tone = Draw.mix(rock, lot(s + 2) < 0.5F ? lit : dark, 0.05F + 0.16F * lot(s + 3));
         float l = x + 1.6F * lot(s + 1);
         float r = x + w - 1.6F * lot(s + 4);
         float m = l + (r - l) * 0.45F;
         int shade = Draw.mix(tone, dark, 0.66F);
         int shine = Draw.mix(tone, lit, 0.62F);
         this.d.grad(l, a, m - l, b - a, shade, tone, tone, shade);
         this.d.grad(m, a, r - m, b - a, tone, shine, shine, tone);
         this.d.rect(l, a, r - l, 0.7F, Draw.fade(lit, 0.35F));
         this.d.rect(l, b - 0.9F, r - l, 0.9F, Draw.fade(dark, 0.6F));
         if (lot(s + 5) > 0.66F) {
            // Ein Riss im Stein
            float q = l + 8.0F + (r - l - 18.0F) * lot(s + 6);
            this.d.line(q, a + 1.0F, q + 2.6F, (a + b) / 2.0F, 0.9F, Draw.fade(dark, 0.6F));
            this.d.line(q + 2.6F, (a + b) / 2.0F, q + 0.8F, b - 2.5F, 0.9F, Draw.fade(dark, 0.6F), Draw.fade(dark, 0.15F));
         }

         y = to;
      }

      // Das Band mit Zacken in der Farbe vom Client
      float top = way < 0 ? from - 12.0F : from + 4.0F;
      int gold = Draw.mix(Theme.on(), this.pal[DARK], 0.18F);
      this.d.rect(x + 1.2F, top, w - 2.4F, 8.0F, Draw.mix(dark, gold, 0.16F));
      this.d.rect(x + 1.2F, top, w - 2.4F, 1.1F, gold);
      this.d.rect(x + 1.2F, top + 6.9F, w - 2.4F, 1.1F, gold);

      for (int i = 0; i < 6; i++) {
         float q = x + 2.6F + i * 6.95F;
         this.d.poly(gold, q, top + 6.0F, q + 3.0F, top + 2.0F, q + 6.0F, top + 6.0F);
      }
   }

   /** Die Platte am Rand der Lücke. */
   private void plate(float x, float y) {
      float l = x - Flight.LIP;
      float w = Flight.WIDE + Flight.LIP * 2.0F;
      float h = Flight.CAP;
      int lit = this.pal[LIT];
      if (this.gem) {
         CrystalFlight.plate(this.d, this.pal, l, y, w, h);
         return;
      }

      if (this.neon) {
         this.d.glow(l + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F, 3.0F, 9.0F, Draw.fade(lit, 0.5F));
         this.d.form(l, y, w, h, 3.0F, Draw.mix(this.pal[DARK], lit, 0.24F), 4);
         this.d.border(l + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, 2.6F, 1.3F, lit, 4);
         return;
      }

      int rock = this.pal[ROCK];
      int dark = this.pal[DARK];
      this.d.form(l, y, w, h, 2.6F, (p, q) -> Draw.mix(Draw.mix(rock, dark, 0.34F), Draw.mix(rock, lit, 0.9F), (p - l) / w * 0.8F + (y + h - q) / h * 0.3F), 2);
      this.d.rect(l + 2.4F, y + 0.5F, w - 4.8F, 1.1F, Draw.fade(Draw.mix(lit, -1, 0.4F), 0.8F));
      this.d.rect(l + 2.0F, y + h - 1.5F, w - 4.0F, 1.1F, Draw.fade(dark, 0.55F));
   }

   // ---- Der Falke

   private static float[][] soft(float... p) {
      int n = p.length / 2;
      float[][] o = new float[n * 4][];

      for (int i = 0; i < n; i++) {
         for (int s = 0; s < 4; s++) {
            float t = s / 4.0F;
            o[i * 4 + s] = new float[]{curve(p, i, 0, t), curve(p, i, 1, t)};
         }
      }

      return Draw.normals(o);
   }

   /** Weiche Kurve durch alle Punkte, im Kreis herum. */
   private static float curve(float[] p, int i, int k, float t) {
      int n = p.length / 2;
      float a = p[(i + n - 1) % n * 2 + k];
      float b = p[i * 2 + k];
      float c = p[(i + 1) % n * 2 + k];
      float e = p[(i + 2) % n * 2 + k];
      return 0.5F * (2.0F * b + (c - a) * t + (2.0F * a - 5.0F * b + 4.0F * c - e) * t * t + (3.0F * b - a - 3.0F * c + e) * t * t * t);
   }

   private void falcon(float x, float y) {
      // Im Stil Method dunkel mit Schal in der gewählten Farbe, im Stil Allah braun mit rotem Schal
      int ink = Theme.pick(Hue.dark(this.pal[SAND_DARK], 0.5F), Theme.on(), 0xFF33201A);
      int back = Theme.pick(Draw.mix(Theme.muted(), Theme.bg(), 0.42F), Draw.mix(Theme.bg(), Theme.on(), 0.34F), 0xFF8F5E36);
      int pale = Theme.pick(Draw.mix(Theme.text(), Theme.second(), 0.16F), Draw.mix(Theme.bg(), Theme.on(), 0.72F), 0xFFF6E6C8);
      int crown = Theme.pick(Draw.mix(Theme.muted(), Theme.bg(), 0.68F), Draw.mix(Theme.bg(), Theme.second(), 0.7F), 0xFF6E4528);
      int cloth = Theme.pick(Theme.on(), Theme.second(), 0xFFD13F35);
      int horn = Theme.pick(Theme.second(), 0xFFEFF6FF, 0xFFF0B432);
      if (!Theme.sand()) {
         this.d.orb(x, y, 34.0F, Draw.fade(Theme.on(), this.neon ? 0.3F : 0.22F));
      }

      boolean out = this.flight.phase == Flight.Phase.FALLS || this.flight.phase == Flight.Phase.OVER;
      this.at(x, y, this.tilt, 1.12F, 1.12F);
      float turn = -this.wing * 0.78F;
      // Der Flügel dahinter
      this.wing(4.2F, -2.6F, turn + 0.16F, Draw.mix(back, 0xFF000000, 0.38F), ink);
      this.d.fill(-15.0F, 0.6F, TAIL, (p, q) -> Draw.mix(back, 0xFF000000, 0.16F));

      for (int i = 0; i < 3; i++) {
         this.d.line(-18.9F + i * 2.9F, -1.7F + i * 0.1F, -18.4F + i * 2.9F, 3.2F - i * 0.2F, 0.9F, Draw.fade(ink, 0.55F));
      }

      this.d.stroke(TAIL, true, 0.9F, (p, q) -> ink);
      this.ribbon(cloth, 0.0F, 15.0F);
      this.ribbon(Draw.mix(cloth, 0xFF000000, 0.2F), 1.7F, 11.0F);
      // Krallen
      this.d.line(-0.5F, 6.4F, -4.6F, 7.9F, 1.5F, horn);
      this.d.line(2.0F, 6.2F, -1.8F, 7.9F, 1.5F, horn);
      this.d.fill(0.0F, 0.0F, BODY, (p, q) -> Draw.mix(Draw.mix(back, -1, 0.14F), Draw.mix(back, 0xFF000000, 0.12F), (q + 7.0F) / 12.0F));
      this.d.fill(1.0F, 3.2F, BELLY, (p, q) -> Draw.mix(pale, Draw.mix(pale, back, 0.45F), (q - 1.0F) / 7.0F));

      for (int i = 0; i < 7; i++) {
         float px = -4.6F + i * 1.9F;
         float py = 3.5F + (i % 2 == 0 ? 0.0F : 1.3F) - i * 0.12F;
         this.d.line(px, py, px - 0.5F, py + 1.1F, 0.9F, Draw.fade(ink, 0.6F));
      }

      this.d.fill(6.6F, -5.8F, CAP, (p, q) -> crown);
      this.d.fill(8.3F, -1.2F, CHEEK, (p, q) -> crown);
      this.d.fill(12.6F, -3.0F, BEAK, (p, q) -> horn);
      this.d.fill(14.0F, -2.5F, HOOK, (p, q) -> this.neon ? Theme.second() : 0xFF3A302E);
      this.d.stroke(BODY, true, 0.9F, (p, q) -> ink);
      if (out) {
         this.d.line(7.2F, -5.0F, 9.6F, -2.8F, 1.1F, 0xFF1A1210);
         this.d.line(9.6F, -5.0F, 7.2F, -2.8F, 1.1F, 0xFF1A1210);
      } else {
         this.d.circle(8.4F, -3.8F, 2.1F, horn);
         this.d.circle(8.6F, -3.8F, 1.55F, 0xFF17100E);
         this.d.circle(9.2F, -4.4F, 0.55F, 0xFFFFFFFF);
      }

      this.d.fill(3.6F, -0.6F, COLLAR, (p, q) -> Draw.mix(cloth, 0xFF000000, Math.max(0.0F, (q + 2.0F) / 24.0F)));
      // Oben sieht man die helle Unterseite, unten die dunkle Oberseite
      this.wing(1.4F, -1.2F, turn, Draw.mix(Draw.mix(back, pale, 0.34F), Draw.mix(back, 0xFF000000, 0.1F), this.wing * 0.5F + 0.5F), ink);
      this.d.back();
   }

   private void wing(float x, float y, float angle, int c, int ink) {
      this.at(x, y, angle, 1.0F, 1.0F - 0.22F * Math.abs(this.wing));
      this.d.fill(-6.0F, -0.4F, WING, (p, q) -> Draw.mix(c, Draw.mix(c, 0xFF000000, 0.42F), -p / 22.0F));
      int line = Draw.fade(ink, 0.5F);
      this.d.line(-17.0F, 0.4F, -6.0F, -1.7F, 0.8F, line, line & 0xFFFFFF);
      this.d.line(-13.0F, 1.6F, -4.0F, -0.6F, 0.8F, line, line & 0xFFFFFF);
      this.d.line(-8.6F, 2.7F, -2.0F, 0.4F, 0.8F, line, line & 0xFFFFFF);
      this.d.stroke(WING, true, 0.9F, (p, q) -> ink);
      this.d.back();
   }

   /** Ein Ende vom Schal. Es weht entgegen der Flugrichtung. */
   private void ribbon(int c, float shift, float length) {
      boolean over = this.flight.phase == Flight.Phase.OVER;
      double to = over ? Math.PI - 0.2 : Math.atan2(-this.flight.vy() * 0.45, -130.0) - this.tilt;
      float ux = (float)Math.cos(to);
      float uy = (float)Math.sin(to);
      float px = -0.4F;
      float py = -5.0F + shift * 0.6F;
      float lx = 0.0F;
      float ly = 0.0F;

      for (int i = 0; i <= 8; i++) {
         float s = i / 8.0F;
         float sway = (over ? 0.25F : 1.0F) * (float)Math.sin(this.clock * 12.0 - s * 5.0F + shift) * 2.4F * s;
         float x = -0.4F + ux * length * s - uy * sway;
         float y = -5.0F + shift * 0.6F + uy * length * s + ux * sway;
         float w = 1.7F - 0.8F * s;
         float nx = -uy * w;
         float ny = ux * w;
         if (i > 0) {
            int a = Draw.mix(c, 0xFF000000, 0.3F * s);
            this.d.quad(px - lx, py - ly, a, px + lx, py + ly, a, x + nx, y + ny, a, x - nx, y - ny, a);
         }

         px = x;
         py = y;
         lx = nx;
         ly = ny;
      }
   }

   private void bits() {
      for (Bit b : this.bits) {
         float left = 1.0F - b.age / b.life;
         if (b.feather) {
            int c = Theme.pick(Draw.mix(Theme.text(), Theme.second(), 0.3F), Theme.on(), 0xFFF0DDB8);
            this.at(b.x, b.y, b.phase + (float)Math.sin(b.age * 6.0F + b.phase) * 0.9F, 1.0F, 1.0F);
            this.d.ellipse(0.0F, 0.0F, b.size * 1.5F, b.size * 0.5F, new float[]{0.0F, 1.0F}, new int[]{Draw.fade(c, left), Draw.fade(Draw.mix(c, 0xFF7A4E2B, 0.3F), left)});
            this.d.line(-b.size * 2.0F, 0.0F, b.size * 1.2F, 0.0F, 0.6F, Draw.fade(0xFF7A4E2B, left * 0.8F));
            this.d.back();
         } else {
            this.blob(b.x, b.y, b.size * (1.6F - left * 0.8F), b.size * (1.1F - left * 0.5F), Draw.fade(Draw.mix(this.pal[SAND], -1, 0.2F), 0.6F * left));
         }
      }
   }

   // ---- Schrift

   private void points(float cx, float y) {
      float k = 1.0F + 0.35F * (1.0F - ease(part(this.scoreAt, 0.28, this.clock)));
      String s = String.valueOf(this.flight.score);
      this.d.zoom(cx, y, 1.5F);
      this.d.turn(cx, y, 0.0F, k, k);
      this.d.text(s, cx + 0.9F, y + 1.2F, Draw.Font.TITLE, Draw.fade(0xFF000000, 0.55F), 0.5F);
      this.d.text(s, cx, y, Draw.Font.TITLE, 0xFFFFFFFF, 0.5F);
      this.d.back();
      this.d.unzoom(1.5F);
   }

   private void hint(float cx, float y) {
      // Die Taste geht im Takt der Flügel herunter
      float down = this.clock % 0.62 < 0.16 ? 2.0F : 0.0F;
      float w = this.d.width(Lang.t("Leertaste"), Draw.Font.BOLD) + 44.0F;
      float x = cx - w / 2.0F;
      float top = y + 182.0F;
      this.d.round(x, top + 2.5F, w, 21.0F, 5.0F, Theme.deep());
      this.d.round(x, top + down, w, 20.0F, 5.0F, Theme.raised());
      this.d.border(x + 0.5F, top + down + 0.5F, w - 1.0F, 19.0F, 5.0F, 1.0F, Draw.fade(Theme.on(), down > 0.0F ? 1.0F : 0.6F));
      this.d.text(Lang.t("Leertaste"), cx, top + down + 10.5F, Draw.Font.BOLD, Theme.text(), 0.5F);
      this.d.shadow(Lang.t("Flattern und durch die Lücken fliegen"), cx, y + 164.0F, Draw.Font.BOLD, 0xFFFFFFFF, 0.5F);
   }

   private String rank() {
      int s = this.flight.score;
      return s >= 100 ? "König der Lüfte" : (s >= 50 ? "Wüstenfalke" : (s >= 25 ? "Jäger" : (s >= 10 ? "Flugschüler" : "Küken")));
   }

   private void card(float cx, float y) {
      double from = this.overAt + 0.3;
      float t = part(from, 0.4, this.clock);
      if (t <= 0.0F) {
         return;
      }

      float k = 0.8F + 0.2F * spring(t);
      float w = 214.0F;
      float h = 150.0F;
      float x = cx - w / 2.0F;
      float top = y + 62.0F;
      float a = this.d.alpha;
      this.d.alpha = a * Math.min(1.0F, t * 2.2F);
      this.d.turn(cx, top + h / 2.0F, 0.0F, k, k);
      this.d.glow(x + 4.0F, top + 4.0F, w - 8.0F, h - 8.0F, 8.0F, 20.0F, 0xA0000000);
      this.d.roundV(x, top, w, h, 9.0F, Theme.bg(), Theme.deep());
      this.d.frame(x + 0.7F, top + 0.7F, w - 1.4F, h - 1.4F, 9.0F, 1.1F, 1.0F);
      this.d.text(Lang.t(this.record ? "Neuer Rekord!" : "Vorbei!"), cx, top + 22.0F, Draw.Font.HEAD, this.record ? Theme.on() : Theme.head(), 0.5F);
      this.d.text(Lang.t(this.rank()), cx, top + 42.0F, Draw.Font.BODY, Theme.muted(), 0.5F);

      for (int i = 0; i < 2; i++) {
         float bx = x + 16.0F + i * 94.0F;
         this.d.round(bx, top + 56.0F, 88.0F, 46.0F, 6.0F, Theme.field());
         this.d.text(Lang.t(i == 0 ? "Diesmal" : "Bestes"), bx + 44.0F, top + 67.0F, Draw.Font.SMALL, Theme.muted(), 0.5F);
         int v = Math.round((i == 0 ? this.flight.score : best()) * ease(part(from + 0.2, 0.6, this.clock)));
         this.d.text(String.valueOf(v), bx + 44.0F, top + 86.0F, Draw.Font.TITLE, i == 1 && this.record ? Theme.on() : Theme.text(), 0.5F);
      }

      this.button(cx - 62.0F, top + 114.0F, 124.0F, Lang.t("Nochmal"), true, this.clock - this.overAt > 0.7, this::again);
      this.d.back();
      this.d.alpha = a;
      if (this.record && !this.cheered && this.clock > from + 0.4) {
         this.cheered = true;
         this.party(cx, top + 30.0F);
      }
   }
}
