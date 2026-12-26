package allahbench;

import allahclient.ai.Engine;
import allahclient.ai.Facts;
import allahclient.ai.Talk;
import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.Setting;
import allahclient.gui.AiScreen;
import allahclient.modules.Ki;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Probiert die KI im Spiel aus: was sie nachschlägt, was sie schaltet, was sie antwortet und wie das Fenster aussieht. */
final class Chat {
   private Chat() {
   }

   static int size() {
      return 4;
   }

   private static void shot(ClientGameTestContext c, String name) throws Exception {
      Path p = c.takeScreenshot(name), to = Path.of(System.getProperty("bench.bilder", "bilder"), name + ".png");
      Files.createDirectories(to.getParent());
      Files.copy(p, to, StandardCopyOption.REPLACE_EXISTING);
      System.out.println("[BENCH] KI Bild " + to);
   }

   private static void put(Module m, String name, int v) {
      for (Setting x : m.settings) {
         if (x.name.equals(name) && x instanceof Setting.Mode o) {
            o.value = v;
         }
      }
   }

   private static String wait(ClientGameTestContext c, int most) {
      for (int t = 0; t < most; t += 5) {
         c.waitTicks(5);
         try {
            Thread.sleep(100L);
         } catch (InterruptedException e) {
            break;
         }

         if (!Talk.busy()) {
            break;
         }
      }

      return Talk.LINES.isEmpty() ? "" : Talk.LINES.get(Talk.LINES.size() - 1).text;
   }

   static void round(ClientGameTestContext c, int id) throws Exception {
      Ki k = Modules.get(Ki.class);
      if (id == 0) {
         java.util.List<String> all = Files.readAllLines(Path.of(System.getProperty("bench.fragen")));
         c.runOnClient(mc -> {
            long t0 = System.nanoTime();
            Facts.warm();
            System.out.println("[BENCH] KI Einlesen " + (System.nanoTime() - t0) / 1000000L + " ms");
            for (String q : all) {
               if (!q.isBlank()) {
                  long t = System.nanoTime();
                  String f = Facts.find(q);
                  System.out.println("[BENCH] KI FRAGE " + q + "  (" + (System.nanoTime() - t) / 1000L + " us, " + f.length() + " Zeichen)");
                  f.lines().forEach(l -> System.out.println("[BENCH] KI   " + l));
                  Boolean de = Talk.german(q);
                  String r = Facts.recipe(q, de == null || de);
                  if (r != null) {
                     System.out.println("[BENCH] KI   REZEPT " + r);
                  }
               }
            }
         });
      } else if (id == 1) {
         // Vor dem ersten Mal: das große Modell liegt nicht da
         c.runOnClient(mc -> {
            put(k, "Modell", 2);
            mc.gui.setScreen(new AiScreen(null));
         });
         c.waitTicks(30);
         shot(c, "ki-angebot");
         c.runOnClient(mc -> mc.gui.setScreen(null));
      } else if (id == 2) {
         // Ein Gespräch, ganz ohne Modell gemalt
         c.runOnClient(mc -> {
            put(k, "Modell", 1);
            k.set(true, false);
            Talk.clear();
            try {
               java.lang.reflect.Constructor<Talk.Line> n = Talk.Line.class.getDeclaredConstructor(boolean.class, boolean.class, String.class, boolean.class);
               n.setAccessible(true);
               String[] l = {"Mach Fullbright an", "Fullbright ist jetzt an.", "Wie baue ich einen Seelenanker?", "Dafür brauchst du 6 weinenden Obsidian und 3 Glowstone. Der weinende Obsidian kommt in die obere und die untere Reihe, der Glowstone in die Mitte. Außerhalb vom Nether explodiert er, wenn du ihn geladen benutzt, also pass auf.", "Was macht der Stun Slam?", "Erst schaltet ein Axttreffer den Schild deines Gegners aus, und im selben Moment triffst du mit dem Streitkolben aus dem Fall."};
               for (int i = 0; i < l.length; i++) {
                  Talk.LINES.add(n.newInstance(i % 2 == 0, i == 2, l[i], true));
               }
            } catch (ReflectiveOperationException e) {
               throw new RuntimeException(e);
            }

            mc.gui.setScreen(new AiScreen(null));
         });
         c.waitTicks(40);
         shot(c, "ki-chat");
         c.runOnClient(mc -> mc.gui.setScreen(null));
         c.waitTicks(10);
         shot(c, "ki-im-spiel");
      } else {
         // Mit dem echten Modell
         c.runOnClient(mc -> {
            put(k, "Modell", 1);
            put(k, "Antwort im Spiel zeigen", 0);
            for (Setting x : k.settings) {
               if (x instanceof Setting.Bool b && (x.name.equals("Grafikkarte benutzen") || x.name.equals("Antworten vorlesen"))) {
                  b.value = false;
               }
            }

            k.set(true, false);
            Talk.clear();
            mc.gui.setScreen(new AiScreen(null));
         });
         for (String q : new String[]{"Mach Fullbright an", "Wie baue ich einen Seelenanker?", "Auf welcher Höhe finde ich Diamanten?", "Was macht der Stun Slam?", "Mach Fullbright aus und Kill Aura an", "Ist Kill Aura gerade an?", "How do I craft a torch?", "Turn on kill alarm please", "ja", "What is the best sword enchantment?", "Welche Module sind gerade an?", "Erzähl mir einen kurzen Witz über Creeper"}) {
            long t = System.currentTimeMillis();
            c.runOnClient(mc -> k.write(q));
            String a = wait(c, 2400);
            System.out.println("[BENCH] KI GESPRÄCH " + q + " -> " + a.replace('\n', ' ') + "  (" + (System.currentTimeMillis() - t) + " ms, " + Engine.state() + (Engine.error() == null ? "" : " " + Engine.error()) + ")");
         }

         shot(c, "ki-echt");
         c.runOnClient(mc -> {
            mc.gui.setScreen(null);
            for (String n : new String[]{"Fullbright", "Kill Aura"}) {
               for (Module m : Modules.ALL) if (m.name.equals(n)) System.out.println("[BENCH] KI " + n + " an: " + m.enabled());
            }
         });
         c.waitTicks(10);
         c.runOnClient(mc -> k.set(false, false));
         Engine.close();
      }

      System.out.println("[BENCH] KI fertig " + id);
   }
}
