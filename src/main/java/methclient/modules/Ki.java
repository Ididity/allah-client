package methclient.modules;

import methclient.ai.Engine;
import methclient.ai.Facts;
import methclient.ai.Mic;
import methclient.ai.Talk;
import methclient.ai.Voice;
import methclient.ai.Wish;
import methclient.core.Category;
import methclient.core.Lang;
import methclient.core.Module;
import methclient.core.Modules;
import methclient.core.Notify;
import methclient.core.ServerGate;
import methclient.core.Setting;
import methclient.gui.AiScreen;
import methclient.render.Draw;
import methclient.render.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;

/** Eine KI, mit der man schreiben und reden kann. Sie rechnet nur auf dem eigenen PC. */
public final class Ki extends Module {
   public final Setting.Key talk;
   public final Setting.Mode size;
   public final Setting.Bool aloud;
   private final Setting.Num volume;
   private final Setting.Bool gpu;
   private final Setting.Bool switches;
   private final Setting.Mode show;
   private final Setting.Str role;
   private final Setting.Str mic;
   private final Setting.Pick mics;
   private boolean listening;
   private Talk.Line shown;
   private long since;

   public Ki() {
      super("KI", Category.CLIENT, true, "Rede oder schreib mit einer KI. Sie läuft komplett auf deinem PC: kein Konto, kein Schlüssel, und nichts davon geht ins Internet.");
      this.words = "AI Künstliche Intelligenz Chat Bot Sprache Voice Mikrofon Assistent Hilfe";
      this.action("Gespräch", "Öffnen", () -> mc.gui.setScreen(new AiScreen(mc.gui.screen()))).main();
      this.talk = this.bind("Sprechtaste", 75).tip("Halten, reden, loslassen. Die KI antwortet dann").main();
      this.aloud = this.bool("Antworten vorlesen", true).tip("Mit der Stimme, die in Windows eingestellt ist");
      this.volume = this.num("Lautstärke", 100.0, 10.0, 100.0, 5.0, "%").when(() -> this.aloud.value);
      this.show = this.mode("Antwort im Spiel zeigen", 0, "Unten in der Mitte", "Oben in der Mitte", "Gar nicht");
      this.switches = this.bool("Darf Module schalten", true).tip("Zum Beispiel: Mach Fullbright an");
      this.role = this.str("So soll sie sein", "", 200).tip("Zum Beispiel: Rede wie ein Pirat");
      this.mic = this.str("Gewähltes Mikrofon", "", 200);
      this.mic.when(() -> false);
      this.mics = this.add(new Setting.Pick("Mikrofon", Ki::mics, s -> this.mic.value = s.equals(Lang.t(MAIN)) ? "" : s));
      this.mics.tip("Standard ist das, was in Windows eingestellt ist").more();
      this.size = this.mode("Modell", 0, "Automatisch", "Klein", "Groß").tip("Das große ist schlauer, braucht aber mindestens 24 GB Arbeitsspeicher oder eine starke Grafikkarte").more();
      this.gpu = this.bool("Grafikkarte benutzen", true).tip("Viel schneller. Ruckelt das Spiel beim Antworten, schalte es aus").more();
      this.action("Von der Festplatte löschen", "Löschen", Ki::remove).more();
      Engine.words = Lang::t;
      Talk.role = this::role;
      Talk.speak = s -> {
         if (this.aloud.value) {
            Voice.volume = this.volume.f() / 100.0F;
            Voice.say(s);
         }
      };
      Talk.act = this::act;
      Talk.expect = () -> this.german == null ? Lang.german() || System.getProperty("user.language", "").equals("de") : this.german;
      Talk.unsure = s -> Wish.maybe(s) || System.currentTimeMillis() - this.askedAt < 60_000L;
      Talk.last = s -> Wish.boasts(s) ? s + " " + Lang.in(this.speaksGerman(), "Geschaltet habe ich aber nichts.") : s;
      Talk.check = this::check;
      Talk.facts = Facts::find;
      Talk.scene = () -> later(Ki::now, "");
   }

   private static final String MAIN = "Standard";
   private static volatile List<String> found = List.of();
   private static long searched;

   /** Alle Mikrofone. Das Suchen kann haken, darum nebenbei. */
   private static List<String> mics() {
      if (System.currentTimeMillis() - searched > 8000L) {
         searched = System.currentTimeMillis();
         Thread t = new Thread(() -> found = Mic.names(), "Methy-Mikrofone");
         t.setDaemon(true);
         t.start();
      }

      List<String> l = new ArrayList<>();
      l.add(Lang.t(MAIN));
      l.addAll(found);
      return l;
   }

   private static void remove() {
      methclient.gui.ClickGui.confirm(Lang.t("KI löschen?"), Lang.t("Das Sprachmodell wird von der Festplatte gelöscht. Du kannst es jederzeit wieder laden."), Lang.t("Löschen"), () -> {
         Talk.clear();
         new Thread(Engine::delete, "Methy-Löschen").start();
         Notify.good("KI", "Alles gelöscht");
      });
   }

   public Engine.Model model() {
      return this.size.is(1) ? Engine.Model.SMALL : (this.size.is(2) ? Engine.Model.BIG : Engine.fitting());
   }

   /** Startet das Modell, wenn es noch nicht läuft. */
   public void wake() {
      if (!Engine.alive() && Engine.state() != Engine.State.STARTING) {
         Engine.start(this.model(), this.gpu.value);
      }
   }

   public boolean ready() {
      return Engine.loaded(this.model());
   }

   @Override
   public void set(boolean on, boolean message) {
      boolean now = on && !this.enabled();
      super.set(on, message);
      // Nur wenn man sie gerade selbst einschaltet. Sonst ginge das Fenster bei jedem Betreten einer Welt wieder auf
      if (now && message && this.active() && !this.ready()) {
         mc.gui.setScreen(new AiScreen(mc.gui.screen()));
      }
   }

   @Override
   public void onDisable() {
      this.hush();
      Voice.close();
      Engine.stop();
   }

   /** Sofort still sein. */
   public void hush() {
      Mic.stop(null);
      this.listening = false;
      Talk.stop();
      Voice.quiet();
   }

   @Override
   public void onTick() {
      this.mics.last = this.mic.value.isEmpty() ? Lang.t(MAIN) : this.mic.value;
      boolean down = this.talk.down();
      if (down && !this.listening) {
         this.listening = true;
         if (!this.ready()) {
            mc.gui.setScreen(new AiScreen(null));
         } else {
            this.listen();
         }
      } else if (this.listening && (!down || Mic.full())) {
         this.send();
      }

      if (!down) {
         this.listening = false;
      }
   }

   public void listen() {
      Talk.stop();
      Voice.quiet();
      this.wake();
      Mic.start(this.mic.value, why -> mc.execute(() -> Notify.warn("KI", why)));
   }

   public void send() {
      Mic.stop(s -> mc.execute(() -> {
         if (!gone) {
            Talk.ask(s, s.length);
         }
      }));
   }

   /** Ein Auftrag aus einem Makro oder einer Regel. */
   public void order(String s) {
      this.write(s);
   }

   public void write(String s) {
      Voice.quiet();
      this.wake();
      Talk.ask(s);
   }

   /** Was gerade im Spiel los ist, damit sie passend antworten kann. */
   private static String now() {
      if (mc.player == null || mc.level == null) {
         return "";
      }

      BlockPos p = mc.player.blockPosition();
      ServerData s = mc.getCurrentServer();
      return String.format(Locale.ROOT, "[Spielstand, nur falls wichtig: Position %d %d %d, %s, %.0f von %.0f Leben, Hunger %d, in der Hand %s, %s]", p.getX(), p.getY(), p.getZ(),
         mc.level.dimension().identifier().getPath(), mc.player.getHealth(), mc.player.getMaxHealth(), mc.player.getFoodData().getFoodLevel(),
         mc.player.getMainHandItem().isEmpty() ? "nichts" : mc.player.getMainHandItem().getHoverName().getString(), ServerGate.singleplayer() || s == null ? "Einzelspieler" : "Server");
   }

   private String role() {
      StringBuilder b = new StringBuilder("Du bist die KI im Meth Client, einem Mod für Minecraft. Du läufst direkt auf dem PC des Spielers, hilfst ihm beim Spielen und redest mit ihm über alles, was er will.\n"
         + "Antworte locker und kurz, meistens ein bis drei Sätze, immer in der Sprache, in der er gerade mit dir redet. Deine Antwort wird vorgelesen: keine Listen, keine Sternchen, keine Smileys.\n"
         + "Weißt du etwas nicht, sag das ehrlich, statt es zu erfinden.\n");
      b.append("Stehen bei der Frage sichere Angaben, halte dich genau daran. Rezepte ohne sichere Angaben nennst du nicht aus dem Kopf.\n");
      if (this.switches.value) {
         b.append("Module an- und ausschalten kannst du nicht selbst, das macht der Client sofort, wenn er zum Beispiel sagt: Mach Fullbright an. Behaupte nie, du hättest etwas geschaltet.\n");
      }

      if (!this.role.value.isBlank()) {
         b.append("Wichtig, so sollst du sein: ").append(this.role.value.strip()).append('\n');
      }

      return b.toString();
   }

   /** Macht etwas auf dem Spiel-Thread und wartet darauf. */
   private static <T> T later(Supplier<T> s, T other) {
      try {
         return mc.isSameThread() ? s.get() : mc.submit(s).get(5L, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         return other;
      } catch (Exception e) {
         return other;
      }
   }

   /** Schaltet Module, wenn das gerade gewünscht war, und sagt, was passiert ist. null: Das war etwas anderes. */
   private String act(String s) {
      Boolean de = Talk.german(s);
      this.german = de == null ? this.german : de;
      if (this.role.value.isBlank()) {
         // Ein Rezept liest der Client lieber selbst vor, dann stimmt es immer
         String r = Facts.recipe(s, this.speaksGerman());
         if (r != null) {
            return r;
         }
      }

      if (!this.switches.value) {
         return null;
      }

      Map<String, Module> names = new LinkedHashMap<>();
      for (Module m : Modules.ALL) {
         if (m.switchable && m != this) {
            names.put(m.name, m);
            names.putIfAbsent(m.title(), m);
         }
      }

      for (Module m : Modules.ALL) {
         // Die meisten sagen einfach Totem oder Fullbox
         if (m.switchable && m.name.startsWith("Auto ") && m.name.length() > 8) {
            names.putIfAbsent(m.name.substring(5), m);
         }
      }

      Map<String, Boolean> w = Wish.read(s, names.keySet()), ask = this.meant;
      this.meant = null;
      if (ask != null && System.currentTimeMillis() - this.askedAt < 60_000L && Wish.yes(s)) {
         return later(() -> this.flip(ask, names), null);
      }

      String done = w.isEmpty() ? null : later(() -> this.flip(w, names), null);
      // Undeutlich gesprochen: lieber nachfragen als das Falsche schalten
      Map<String, Boolean> g = Wish.guess(s, names.keySet());
      if (done != null && Wish.lost(s, names.keySet())) {
         done += " " + Lang.in(this.speaksGerman(), "Das andere kenne ich nicht.");
      }

      if (g.isEmpty()) {
         return done == null && Wish.order(s) ? Lang.in(this.speaksGerman(), "Dazu kenne ich kein Modul. Sag es noch einmal oder schreib es mir.") : done;
      }

      this.meant = g;
      this.askedAt = System.currentTimeMillis();
      List<String> l = new ArrayList<>();
      g.keySet().forEach(n -> l.add(names.get(n).title()));
      return (done == null ? "" : done + " ") + Lang.in(this.speaksGerman(), "Meinst du %s?", String.join(", ", l));
   }

   /** Das Modell kann nichts schalten, behauptet es bei undeutlichen Bitten aber manchmal. */
   private String check(String asked, String answer) {
      return Wish.claims(answer) ? Lang.in(this.speaksGerman(), "Geschaltet habe ich nichts. Sag mir das Modul noch einmal oder schreib es mir.") : answer;
   }

   /** So wurde zuletzt mit ihr geredet. null: war noch nicht klar. */
   private volatile Boolean german;

   private boolean speaksGerman() {
      Boolean g = this.german;
      return g == null ? Lang.german() : g;
   }

   /** Danach habe ich gerade gefragt, ein Ja schaltet es. */
   private volatile Map<String, Boolean> meant;
   private volatile long askedAt;

   private String flip(Map<String, Boolean> w, Map<String, Module> names) {
      boolean de = this.speaksGerman();
      if (w.containsKey(Wish.ALL)) {
         int n = 0;
         for (Module m : Modules.ALL) {
            if (m.switchable && m.enabled() && m != this && m.category != Category.CLIENT) {
               m.set(false, false);
               n++;
            }
         }

         return n == 0 ? Lang.in(de, "Es war schon alles aus.") : Lang.in(de, "%s Module sind jetzt aus.", n);
      }

      Map<Module, Boolean> todo = new LinkedHashMap<>();
      w.forEach((n, on) -> todo.put(names.get(n), on));
      List<String> l = new ArrayList<>();
      todo.forEach((m, on) -> {
         if (m.enabled() == on) {
            l.add(Lang.in(de, on ? "%s war schon an" : "%s war schon aus", m.title()));
         } else {
            m.set(on, false);
            l.add(Lang.in(de, m.enabled() != on ? "%s lässt sich gerade nicht schalten" : on ? "%s ist jetzt an" : "%s ist jetzt aus", m.title()));
         }
      });
      return String.join(", ", l) + ".";
   }

   /** Der Client wird gerade entfernt. */
   private static volatile boolean gone;

   /** Alles aus und weg, beim Entfernen des Clients. */
   public static void close() {
      gone = true;
      Mic.stop(null);
      Talk.stop();
      Voice.close();
      Engine.close();
   }

   // ---------------------------------------------------------------- Anzeige im Spiel

   public boolean visible() {
      return this.active() && !this.show.is(2) && (Mic.on() || !Talk.LINES.isEmpty());
   }

   public void draw(Draw d) {
      List<Talk.Line> all = Talk.LINES;
      Talk.Line a = all.isEmpty() ? null : all.get(all.size() - 1);
      long now = System.currentTimeMillis();
      String title = null;
      String text = "";
      float alpha = 1.0F;
      int color = Theme.on();
      if (Mic.on()) {
         title = Mic.hears() ? Lang.t("Ich höre zu") + "  " + String.format(Locale.ROOT, "%.0f s", Mic.seconds()) : Lang.t("Mikrofon geht an");
         color = Theme.BAD;
      } else if (a != null && !a.mine) {
         if (a != this.shown || !a.done) {
            this.shown = a;
            this.since = now;
         }

         float left = this.since + 3000L + a.text.length() * 55L - now;
         if (left <= 0.0F) {
            return;
         }

         alpha = Math.min(1.0F, left / 400.0F);
         text = a.text;
         if (a.failed) {
            title = Lang.t("Das ging nicht");
            color = Theme.BAD;
         } else if (text.isEmpty() && !a.done) {
            title = status();
         }
      } else {
         return;
      }

      float w = 280.0F;
      List<String> rows = text.isEmpty() ? List.of() : lines(d, text, w - 24.0F);
      // Lange Antworten rutschen mit: man sieht immer die letzten Zeilen
      if (rows.size() > 7) {
         rows = rows.subList(rows.size() - 7, rows.size());
      }

      if (title != null) {
         w = rows.isEmpty() ? d.width(title, Draw.Font.BOLD) + 44.0F : w;
      } else {
         float most = 0.0F;
         for (String r : rows) {
            most = Math.max(most, d.width(r, Draw.Font.BODY));
         }

         w = most + 24.0F;
      }

      float h = (title == null ? 0.0F : 14.0F) + rows.size() * 13.0F + 10.0F;
      float x = (d.w - w) / 2.0F;
      float y = this.show.is(1) ? 34.0F : d.h - 92.0F - h;
      float old = d.alpha;
      d.alpha = alpha;
      d.glow(x + 2.0F, y + 2.0F, w - 4.0F, h - 4.0F, 6.0F, 9.0F, 1879048192);
      d.roundV(x, y, w, h, 6.0F, Draw.fade(Theme.bg(), 0.94F), Draw.fade(Theme.deep(), 0.94F));
      d.frame(x + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, 6.0F, 1.0F, 0.8F);
      float ty = y + 12.0F;
      if (title != null) {
         float r = 3.0F + (Mic.on() ? Mic.level() * 4.0F : (float)Math.sin(now / 180.0) * 0.8F);
         d.orb(x + 15.0F, ty, r * 3.0F, Draw.fade(color, 0.35F));
         d.pearl(x + 15.0F, ty, r, color);
         d.text(title, x + 28.0F, ty, Draw.Font.BOLD, Theme.head());
         ty += 14.0F;
      }

      for (String r : rows) {
         d.text(r, x + 12.0F, ty, Draw.Font.BODY, Theme.text());
         ty += 13.0F;
      }

      d.alpha = old;
   }

   /** Bricht Text um, auch bei Absätzen und bei Wörtern, die breiter sind als der Platz. */
   public static List<String> lines(Draw d, String text, float max) {
      List<String> out = new ArrayList<>();
      for (String part : text.split("\\R+")) {
         for (String row : d.wrap(part.replace('\t', ' '), max, Draw.Font.BODY)) {
            while (row.length() > 1 && d.width(row, Draw.Font.BODY) > max) {
               int n = row.length();
               while (n > 1 && d.width(row.substring(0, n), Draw.Font.BODY) > max) {
                  n = n > 40 ? n * 3 / 4 : n - 1;
               }

               if (Character.isHighSurrogate(row.charAt(n - 1)) && n > 1) {
                  n--;
               }

               out.add(row.substring(0, n));
               row = row.substring(n);
            }

            out.add(row);
         }
      }

      return out;
   }

   public static String status() {
      return switch (Engine.state()) {
         case LOADING -> Lang.t("Wird geladen") + "  " + (int)(Engine.progress() * 100.0F) + " %";
         case CHECKING -> Lang.t("Wird geprüft");
         case STARTING -> Lang.t("Wacht auf");
         case ERROR -> Lang.t("Das ging nicht");
         default -> Lang.t("Denkt nach");
      };
   }
}
