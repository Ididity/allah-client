package methodtest;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import methodclient.core.Category;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.gui.ClickGui;
import methodclient.gui.IntroScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Nur Bilder vom Aussehen, ohne Prüfungen: -Dprobe.look=titel,intro,laden,menue,himmel,hud,schirme,spiele, dazu cyber oder allah für den Stil und farbe0 bis farbe7 */
final class Look {
   private static final List<String> PARTS = Arrays.asList(System.getProperty("probe.look", "").split(","));
   private static int n;

   private Look() {
   }

   static boolean wanted() {
      return !PARTS.getFirst().isBlank();
   }

   private static void shot(ClientGameTestContext c, String name) {
      c.takeScreenshot(String.format("%02d-%s", ++n, name));
   }

   static void set(Object o, String field, Object v) {
      for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
         try {
            Field f = k.getDeclaredField(field);
            f.setAccessible(true);
            f.set(o, v);
            return;
         } catch (NoSuchFieldException e) {
            // steht weiter oben
         } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
         }
      }

      throw new IllegalArgumentException(field);
   }

   private static Module module(String name) {
      return Modules.ALL.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
   }

   static void setting(String module, String name, Object v) {
      for (Setting s : module(module).settings) {
         if (s.name.equals(name)) {
            switch (s) {
               case Setting.Bool b -> b.value = (Boolean)v;
               case Setting.Mode m -> m.value = (Integer)v;
               case Setting.Num m -> m.value = ((Number)v).doubleValue();
               default -> throw new IllegalArgumentException(name);
            }

            return;
         }
      }

      throw new IllegalArgumentException(module + "/" + name);
   }

   static void before(ClientGameTestContext c) {
      style(c, PARTS.contains("cyber") ? 1 : (PARTS.contains("allah") ? 2 : 0));

      for (String s : PARTS) {
         if (s.startsWith("farbe")) {
            c.runOnClient(mc -> setting("Menü und Design", "Farbe", Integer.parseInt(s.substring(5))));
         }
      }

      c.waitTicks(3);

      // Jeder Text in jedem Stil: Fehlt irgendwo das Englische?
      if (PARTS.contains("worte")) {
         c.runOnClient(mc -> {
            methodclient.core.Lang.MISSING.clear();
            setting("Menü und Design", "Sprache", 2);

            for (int i = 0; i < 3; i++) {
               setting("Menü und Design", "Stil", i);

               for (Module m : Modules.ALL) {
                  m.title();
                  m.text();

                  for (Setting q : java.util.stream.Stream.concat(m.settings.stream(), m.general.stream()).toList()) {
                     q.title();
                     methodclient.core.Lang.t(q.desc);
                     if (q instanceof Setting.Mode o) {
                        for (String t : o.options) {
                           methodclient.core.Lang.t(t);
                        }
                     }
                  }
               }
            }

            System.out.println("[PROBE] OHNE ENGLISCH " + methodclient.core.Lang.MISSING.size() + ": " + String.join(" | ", methodclient.core.Lang.MISSING));
            setting("Menü und Design", "Stil", 0);
         });
      }

      if (PARTS.contains("tempo")) {
         for (int i = 0; i < 6; i++) {
            style(c, i % 3);
            speed(c, "Startbildschirm, " + methodclient.render.Theme.STYLES[i % 3]);
         }

         style(c, 0);
      }

      if (PARTS.contains("bunt")) {
         // Der Startbildschirm in allen Farben
         for (int i = 0; i < 8; i++) {
            int k = i;
            c.runOnClient(mc -> setting("Menü und Design", "Farbe", k));
            c.waitTicks(1);
            shot(c, "farbe-titel" + i);
         }

         c.runOnClient(mc -> setting("Menü und Design", "Farbe", 0));
      }

      if (PARTS.contains("laden")) {
         for (float p : new float[]{0.18F, 0.45F, 0.8F, 1.0F}) {
            c.runOnClient(mc -> mc.gui.setScreen(new Loading(p)));
            c.waitTicks(1);
            shot(c, "laden" + Math.round(p * 100.0F));
         }

         c.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
         c.waitTicks(5);
      }

      if (PARTS.contains("titel")) {
         shot(c, "titel");
      }

      if (PARTS.contains("intro")) {
         c.runOnClient(mc -> mc.gui.setScreen(new IntroScreen(mc.gui.screen())));

         for (int i = 0; i < 9; i++) {
            c.waitTicks(8);
            shot(c, "intro" + i);
         }
      }
   }

   private static void style(ClientGameTestContext c, int i) {
      c.runOnClient(mc -> setting("Menü und Design", "Stil", i));
   }

   private static void speed(ClientGameTestContext c, String what) {
      c.waitTicks(30);
      int sum = 0;

      for (int i = 0; i < 3; i++) {
         c.waitTicks(21);
         sum += c.computeOnClient(mc -> mc.getFps());
      }

      System.out.println("[PROBE] TEMPO " + what + ": " + Math.round(sum / 3.0F) + " Bilder pro Sekunde");
   }

   /** Der Ladebildschirm, angehalten bei einem bestimmten Stand. */
   private static final class Loading extends Screen {
      private final float p;

      private Loading(float p) {
         super(net.minecraft.network.chat.Component.literal("Laden"));
         this.p = p;
      }

      @Override
      public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float delta) {
         methodclient.gui.LoadingLook.paint(g, this.p, 1.0F);
      }

      @Override
      public void extractBackground(GuiGraphicsExtractor g, int x, int y, float delta) {
      }
   }

   static void world(ClientGameTestContext c, TestSingleplayerContext w) {
      if (PARTS.contains("himmel")) {
         for (int i = 0; i < 3; i++) {
            int k = i;
            c.runOnClient(mc -> setting("Method-Himmel", "Motiv", k + 1));
            w.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 20 -12");
            c.waitTicks(12);
            shot(c, "himmel" + i);
         }
      }

      if (PARTS.contains("bunt")) {
         // Das Menü in allen Farben, dazu die Einstellungen mit der Farbwahl und das Fenster für die eigene Farbe
         c.runOnClient(mc -> mc.gui.setScreen(new ClickGui()));

         for (int i = 0; i < 8; i++) {
            int k = i;
            c.runOnClient(mc -> {
               setting("Menü und Design", "Farbe", k);
               set(mc.gui.screen(), "grow", 1.0F);
               set(mc.gui.screen(), "open", 1.0F);
            });
            c.waitTicks(1);
            shot(c, "farbe-menue" + i);
         }

         c.runOnClient(mc -> setting("Menü und Design", "Farbe", 0));
         c.runOnClient(mc -> ClickGui.show(module("Menü und Design")));
         c.waitTicks(4);
         c.runOnClient(mc -> {
            set(mc.gui.screen(), "grow", 1.0F);
            set(mc.gui.screen(), "open", 1.0F);
         });
         c.waitTicks(2);
         shot(c, "einstellungen");
      }

      if (PARTS.contains("menue")) {
         c.runOnClient(mc -> {
            mc.gui.setScreen(new ClickGui());
            setting("Menü und Design", "Animations-Tempo", 30);
         });

         for (int i = 0; i < 5; i++) {
            float g = 0.16F + 0.16F * i;
            c.runOnClient(mc -> set(mc.gui.screen(), "grow", g));
            shot(c, "menue-auf" + i);
         }

         c.runOnClient(mc -> setting("Menü und Design", "Animations-Tempo", 100));
         c.waitTicks(30);
         shot(c, "menue");
         c.runOnClient(mc -> {
            for (int i = 0; i < 4; i++) {
               Modules.ALL.stream().filter(m -> m.category == Category.COMBAT && m.switchable).skip(i * 2).findFirst().ifPresent(m -> m.set(true, false));
            }
         });

         for (Category k : new Category[]{Category.CRYSTAL, Category.RENDER, Category.CLIENT}) {
            c.runOnClient(mc -> ClickGui.openTab(k));
            c.waitTicks(25);
            shot(c, "menue-" + k.name().toLowerCase());
         }

         c.runOnClient(mc -> setting("Menü und Design", "Animations-Tempo", 30));
         c.runOnClient(mc -> mc.gui.screen().onClose());

         for (int i = 0; i < 4; i++) {
            c.waitTicks(1);
            shot(c, "menue-zu" + i);
         }

         c.runOnClient(mc -> setting("Menü und Design", "Animations-Tempo", 100));
      }

      if (PARTS.contains("schirme")) {
         for (String s : new String[]{"QuickMenu", "AiScreen", "SkyScreen", "HudEditor"}) {
            c.runOnClient(mc -> mc.gui.setScreen(make(s)));
            c.waitTicks(25);
            shot(c, s);
         }

         c.runOnClient(mc -> ClickGui.confirm("Bist du sicher?", "Das ist ein langer Text, der über mehrere Zeilen geht und zeigt, wie eine Frage im neuen Aussehen wirkt.", "Ja, weiter", () -> {}));
         c.waitTicks(20);
         shot(c, "frage");
         c.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
         c.waitTicks(20);
         shot(c, "pause");
         c.runOnClient(mc -> mc.gui.setScreen(null));
      }

      if (PARTS.contains("meldung")) {
         c.runOnClient(mc -> {
            mc.gui.setScreen(null);
            methodclient.core.Notify.LIST.clear();
            methodclient.core.Notify.warn("Auto Totem", "Läuft auf diesem Server nicht");
            methodclient.core.Notify.bad("Kill Aura", "Ausgeschaltet");
            methodclient.core.Notify.good("Crystal Aura", "Eingeschaltet");
         });

         for (int i = 0; i < 4; i++) {
            c.waitTicks(1);
            shot(c, "meldung" + i);
         }
      }

      // Wie viel Bilder pro Sekunde kostet welcher Stil? Nur vergleichen, allein laufen lassen: Hier rechnet der Prozessor statt einer Grafikkarte
      if (PARTS.contains("tempo")) {
         c.runOnClient(mc -> {
            mc.gui.setScreen(null);
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
         });
         Module sky = Modules.ALL.stream().filter(m -> m.name.equals("Method-Himmel")).findFirst().orElseThrow();

         for (int round = 0; round < 2; round++) {
            for (int i = -1; i < 3; i++) {
               int st = i;
               c.runOnClient(mc -> {
                  sky.set(st >= 0, false);
                  if (st >= 0) {
                     setting("Menü und Design", "Stil", st);
                  }
               });
               speed(c, "Welt, " + (st < 0 ? "ohne Himmel" : methodclient.render.Theme.STYLES[st]));
            }

            for (int i = 0; i < 3; i++) {
               int st = i;
               c.runOnClient(mc -> {
                  setting("Menü und Design", "Stil", st);
                  mc.gui.setScreen(new ClickGui(null));
               });
               speed(c, "Menü, " + methodclient.render.Theme.STYLES[st]);
               c.runOnClient(mc -> mc.gui.setScreen(null));
            }
         }
      }

      // Liegt die Modul-Liste unter den Trank-Symbolen von Minecraft, und rückt sie danach wieder hoch?
      if (PARTS.contains("symbole")) {
         String[][] todo = {{}, {"strength", "speed"}, {"slowness", "weakness", "poison"}};
         float[] rows = {0.0F, 25.0F, 51.0F};

         for (int i = 0; i < 4; i++) {
            if (i < 3) {
               for (String t : todo[i]) {
                  w.getServer().runCommand("effect give @p minecraft:" + t + " 200");
               }
            } else {
               w.getServer().runCommand("effect clear @p");
            }

            c.waitTicks(30);
            float[] at = c.computeOnClient(mc -> {
               methodclient.modules.Hud.Element e = Modules.get(methodclient.modules.Hud.ModuleList.class);
               return new float[]{e.y * methodclient.render.Draw.ratio(), (float)mc.getWindow().getGuiScale()};
            });
            float need = i < 3 ? rows[i] * at[1] : 0.0F;
            System.out.println("[PROBE] " + (at[0] >= need && (need > 0.0F || at[0] < 20.0F * at[1]) ? "OK  " : "FAIL") + " Modul-Liste bei " + Math.round(at[0]) + " Pixel, Symbole bis " + Math.round(need));
            shot(c, "symbole" + i);
         }
      }

      if (PARTS.contains("hud")) {
         for (String s : new String[]{"give @a netherite_sword", "give @a obsidian 64", "give @a end_crystal 64", "give @a totem_of_undying", "execute at @p run summon zombie ~3 ~ ~3"}) {
            w.getServer().runCommand(s);
         }

         c.runOnClient(mc -> Modules.ALL.stream().filter(m -> m.switchable && m.category == Category.HUD).forEach(m -> m.set(true, false)));
         c.waitTicks(50);
         shot(c, "hud");
      }

      if (PARTS.contains("spiele")) {
         for (Class<?> k : methodclient.gui.Minigame.class.getDeclaredClasses()) {
            if (Screen.class.isAssignableFrom(k) && !java.lang.reflect.Modifier.isAbstract(k.getModifiers())) {
               try {
                  c.runOnClient(mc -> mc.gui.setScreen(make("Minigame$" + k.getSimpleName())));
                  c.waitTicks(25);
                  shot(c, "spiel-" + k.getSimpleName());
               } catch (RuntimeException e) {
                  System.out.println("[PROBE] kein Bild von " + k.getSimpleName() + ": " + e);
               }
            }
         }

         c.runOnClient(mc -> mc.gui.setScreen(null));
      }
   }

   private static Screen make(String name) {
      try {
         Class<?> k = Class.forName("methodclient.gui." + name);

         for (var n : k.getDeclaredConstructors()) {
            n.setAccessible(true);
            Object[] a = new Object[n.getParameterCount()];
            boolean ok = true;

            for (Class<?> p : n.getParameterTypes()) {
               ok &= !p.isPrimitive();
            }

            if (ok && a.length <= 1) {
               return (Screen)n.newInstance(a);
            }
         }
      } catch (ReflectiveOperationException e) {
         throw new RuntimeException(name, e);
      }

      throw new IllegalArgumentException(name);
   }
}
