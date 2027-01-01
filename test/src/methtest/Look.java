package methtest;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import methclient.core.Category;
import methclient.core.Module;
import methclient.core.Modules;
import methclient.core.Setting;
import methclient.gui.ClickGui;
import methclient.gui.IntroScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.Screen;

/** Nur Bilder vom Aussehen, ohne Prüfungen: -Dprobe.look=titel,intro,menue,himmel,hud,schirme,spiele,cyber. namen schreibt das Wörterbuch für test/ki/OrdersTest */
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
      if (PARTS.contains("namen")) {
         c.runOnClient(mc -> methclient.ai.KnownDump.write(java.nio.file.Path.of("namen.json")));
      }

      if (PARTS.contains("cyber")) {
         c.runOnClient(mc -> setting("Menü und Design", "Stil", 1));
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

   static void world(ClientGameTestContext c, TestSingleplayerContext w) {
      if (PARTS.contains("himmel")) {
         for (int i = 0; i < 3; i++) {
            int k = i;
            c.runOnClient(mc -> setting("Kristall-Himmel", "Motiv", k + 1));
            w.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 20 -12");
            c.waitTicks(12);
            shot(c, "himmel" + i);
         }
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

      if (PARTS.contains("hud")) {
         for (String s : new String[]{"give @a netherite_sword", "give @a obsidian 64", "give @a end_crystal 64", "give @a totem_of_undying", "execute at @p run summon zombie ~3 ~ ~3"}) {
            w.getServer().runCommand(s);
         }

         c.runOnClient(mc -> Modules.ALL.stream().filter(m -> m.switchable && m.category == Category.HUD).forEach(m -> m.set(true, false)));
         c.waitTicks(50);
         shot(c, "hud");
      }

      if (PARTS.contains("spiele")) {
         for (Class<?> k : methclient.gui.Minigame.class.getDeclaredClasses()) {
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
         Class<?> k = Class.forName("methclient.gui." + name);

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
