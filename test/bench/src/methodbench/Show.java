package methodbench;

import methodclient.core.Category;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.gui.ClickGui;
import methodclient.gui.ConfirmScreen;
import methodclient.gui.HudEditor;
import methodclient.gui.IntroScreen;
import methodclient.gui.LoadingLook;
import methodclient.gui.QuickMenu;
import methodclient.gui.SkyScreen;
import methodclient.modules.Client;
import methodclient.mixer.MixerScreen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;

/** Jeder Bildschirm des Clients als Bild, in jedem Stil. Gerade Nummern = Wüste, ungerade = Cyber. */
final class Show {
   /** type: danach getippter Text. time: Uhrzeit für Bilder aus der Welt, sonst -1. */
   private record Pic(String name, Consumer<Minecraft> open, int ticks, String type, int time) {
      Pic(String name, Consumer<Minecraft> open) {
         this(name, open, 25, null, -1);
      }

      Pic(String name, Consumer<Minecraft> open, int ticks) {
         this(name, open, ticks, null, -1);
      }
   }

   private static final List<Pic> ALL = List.of(
      new Pic("titel", mc -> mc.gui.setScreen(new TitleScreen())),
      intro(0.1F), intro(0.3F), intro(0.5F), intro(0.6F), intro(0.7F), intro(0.8F), intro(0.9F),
      new Pic("optionen", mc -> mc.gui.setScreen(new OptionsScreen(new TitleScreen(), mc.options))),
      new Pic("regler", mc -> mc.gui.setScreen(new SoundOptionsScreen(new TitleScreen(), mc.options))),
      new Pic("menue-kampf", mc -> menu(Category.COMBAT)),
      new Pic("menue-ttap", mc -> menu("Auto T-Tap")),
      new Pic("menue-design", mc -> menu("Menü und Design")),
      new Pic("menue-himmel", mc -> menu("Wüstenhimmel")),
      new Pic("menue-aktiv", mc -> menu(Category.ACTIVE)),
      new Pic("menue-spiele", mc -> menu(Category.MINIGAMES)),
      new Pic("menue-suche", mc -> menu(Category.COMBAT), 25, "totem", -1),
      new Pic("uebersicht", mc -> mc.gui.setScreen(new QuickMenu(null))),
      new Pic("uebersicht-suche", mc -> mc.gui.setScreen(new QuickMenu(null)), 25, "auto", -1),
      new Pic("hud-editor", mc -> { shows(true); mc.gui.setScreen(new HudEditor()); }),
      new Pic("warnung", mc -> mc.gui.setScreen(new ConfirmScreen(null, "Alle Einstellungen löschen?", "Das setzt jedes Modul auf den Anfang zurück. Deine Profile bleiben.", "Löschen", "Abbrechen", () -> {}, null))),
      new Pic("himmel-auswahl", mc -> mc.gui.setScreen(new SkyScreen(null))),
      new Pic("mixer", mc -> mc.gui.setScreen(new MixerScreen(null)), 60, null, -1),
      new Pic("laden", mc -> mc.gui.setScreen(new Loading())),
      game("Blackjack", 14, ""), game("Snake", 160, "lenken"), game("Coinflip", 14, "toss"), game("Glücksrad", 30, "spin"),
      new Pic("welt-tag", mc -> mc.gui.setScreen(null), 40, null, 6000),
      new Pic("welt-morgen", mc -> mc.gui.setScreen(null), 40, null, 23300),
      new Pic("welt-abend", mc -> mc.gui.setScreen(null), 40, null, 12700),
      new Pic("welt-nacht", mc -> mc.gui.setScreen(null), 40, null, 18000),
      new Pic("welt-anzeigen", mc -> { mc.gui.setScreen(null); shows(true); }, 40, null, 6000),
      new Pic("welt-anzeigen-nacht", mc -> { mc.gui.setScreen(null); shows(true); }, 40, null, 18000),
      game("Blackjack", 19, ""), game("Blackjack", 24, ""), game("Blackjack", 90, ""), game("Blackjack", 110, "hit"), game("Blackjack", 100, "reveal"), game("Blackjack", 125, "reveal"), game("Blackjack", 170, "hit,reveal"),
      game("Coinflip", 45, "toss"), game("Glücksrad", 150, "spin"), game("Giveaway", 24, "name,draw"), game("Giveaway", 120, "name,draw"), game("Duell", 20, "")
   );

   private Show() {
   }

   static int size() {
      return ALL.size() * 2;
   }

   private static Pic intro(float p) {
      return new Pic("start-" + Math.round(p * 100.0F), mc -> {
         IntroScreen.freeze = p;
         mc.gui.setScreen(new IntroScreen(null));
      });
   }

   /** Öffnet ein Minispiel. act: Methoden, die nacheinander aufgerufen werden, sobald das Spiel es zulässt. */
   private static Pic game(String name, int ticks, String act) {
      return new Pic("spiel-" + name.toLowerCase(java.util.Locale.ROOT) + (act.isEmpty() ? "" : "-" + act.replaceAll("[^a-z]", "")) + "-" + ticks, mc -> {
         for (Module m : Modules.ALL) {
            if (m.name.equals(name)) {
               m.set(false, false);
               m.set(true, false);
               todo.clear();
               if (!act.isEmpty()) todo.addAll(List.of(act.split(",")));
               return;
            }
         }
      }, ticks);
   }

   private static final java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();

   /** Jeden Tick: den nächsten Klick im Spiel nachmachen. */
   private static void act(Minecraft mc) {
      Screen s = mc.gui.screen();
      if (s == null || todo.isEmpty()) return;
      try {
         String k = todo.peek();
         if (k.startsWith("name")) {
            java.lang.reflect.Field f = s.getClass().getDeclaredField("names");
            f.setAccessible(true);
            @SuppressWarnings("unchecked") java.util.Set<String> n = (java.util.Set<String>)f.get(s);
            n.addAll(List.of("Steve", "Alex", "Notch", "Herobrine", "Technoblade", "Dream"));
            todo.poll();
            return;
         }

         if (k.equals("lenken")) {
            steer(s);
            return;
         }

         if (s.getClass().getSimpleName().equals("Blackjack")) {
            java.lang.reflect.Field f = s.getClass().getDeclaredField("phase");
            f.setAccessible(true);
            int phase = f.getInt(s);
            if (phase == 3) todo.clear();
            if (phase != 1) return;
         }

         java.lang.reflect.Method m = s.getClass().getDeclaredMethod(todo.poll());
         m.setAccessible(true);
         m.invoke(s);
      } catch (ReflectiveOperationException e) {
         System.out.println("[BENCH] STIL Klick geht nicht: " + e);
         todo.clear();
      }
   }

   /** Lenkt die Schlange zum Futter, ohne in Wand oder Körper zu laufen. */
   private static void steer(Screen s) throws ReflectiveOperationException {
      Class<?> k = s.getClass();
      java.util.function.Function<String, Object> get = n -> {
         try {
            java.lang.reflect.Field f = k.getDeclaredField(n);
            f.setAccessible(true);
            return f.get(s);
         } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
         }
      };
      @SuppressWarnings("unchecked") List<int[]> body = (List<int[]>)get.apply("body");
      int[] food = (int[])get.apply("food");
      int dx = (int)get.apply("dx"), dy = (int)get.apply("dy");
      int[] h = body.get(0);
      int best = 9999, bx = dx, by = dy;
      for (int[] w : new int[][]{{dx, dy}, {dy, -dx}, {-dy, dx}}) {
         int x = h[0] + w[0], y = h[1] + w[1];
         boolean free = x >= 0 && y >= 0 && x < 15 && y < 15;
         for (int[] b : body) free &= b[0] != x || b[1] != y;
         int far = Math.abs(food[0] - x) + Math.abs(food[1] - y);
         if (free && far < best) { best = far; bx = w[0]; by = w[1]; }
      }
      for (String n : new String[]{"ndx", "ndy"}) {
         java.lang.reflect.Field f = k.getDeclaredField(n);
         f.setAccessible(true);
         f.setInt(s, n.equals("ndx") ? bx : by);
      }
   }

   private static void menu(Category c) {
      ClickGui.show(c);
      Minecraft.getInstance().gui.setScreen(new ClickGui());
   }

   private static void menu(String module) {
      for (Module m : Modules.ALL) if (m.name.equals(module)) ClickGui.show(m);
      Minecraft.getInstance().gui.setScreen(new ClickGui());
   }

   private static void shows(boolean on) {
      for (Module m : Modules.ALL) if (m instanceof methodclient.modules.Hud.Element && m.enabled() != on) m.set(on, false);
   }

   /** Der Ladebildschirm liegt sonst nur kurz über allem. */
   private static final class Loading extends Screen {
      Loading() {
         super(Component.literal("laden"));
      }

      @Override
      public void extractRenderState(GuiGraphicsExtractor g) {
         LoadingLook.paint(g, 0.63F, 1.0F);
      }

      @Override
      public void extractBackground(GuiGraphicsExtractor g) {
      }
   }

   static Setting.Mode style() {
      for (Setting s : Modules.get(Client.Menu.class).settings) if (s.name.equals("Stil") && s instanceof Setting.Mode m) return m;
      return null;
   }

   static void round(ClientGameTestContext c, TestSingleplayerContext w, int id) throws Exception {
      Pic q = ALL.get(id / 2);
      boolean cyber = id % 2 == 1;
      if (cyber && style() == null) return;
      w.getServer().runOnServer(x -> {
         Mods.say("gamerule advance_time false");
         Mods.say("gamerule advance_weather false");
         Mods.say("weather clear");
         Mods.say("time set " + (q.time < 0 ? 6000 : q.time));
         Mods.say("fill -2 139 -2 2 139 2 barrier");
         Mods.me.connection.teleport(new PositionMoveRotation(new Vec3(0.5, 140.0, 0.5), Vec3.ZERO, q.time == 12700 ? 90.0F : q.time == 23300 ? -90.0F : 25.0F, -9.0F), Set.of());
         Mods.me.fallDistance = 0.0;
      });
      c.runOnClient(mc -> {
         Setting.Mode m = style();
         if (m != null) m.value = cyber ? 1 : 0;
         shows(false);
         q.open.accept(mc);
      });
      if (todo.isEmpty()) {
         c.waitTicks(q.type == null ? q.ticks : 8);
      } else {
         for (int i = 0; i < q.ticks; i++) {
            c.runOnClient(Show::act);
            c.waitTicks(1);
         }
      }

      if (q.type != null) {
         c.getInput().typeChars(q.type);
         c.waitTicks(q.ticks);
      }

      Path p = c.takeScreenshot("stil-" + id);
      Path to = Path.of(System.getProperty("bench.bilder", "bilder"), (cyber ? "cyber-" : "wueste-") + String.format("%02d", id / 2) + "-" + q.name + ".png");
      Files.createDirectories(to.getParent());
      Files.copy(p, to, StandardCopyOption.REPLACE_EXISTING);
      c.runOnClient(mc -> {
         IntroScreen.freeze = -1.0F;
         mc.gui.setScreen(null);
         shows(false);
      });
      c.waitTicks(2);
      System.out.println("[BENCH] STIL " + id + "|" + q.name + "|" + (cyber ? "Cyber" : "Wüste"));
   }
}
