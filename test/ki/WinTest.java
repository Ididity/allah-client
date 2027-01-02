package methodclient.ai;
import java.nio.file.*;
import java.util.*;

/** Startet das Modell mit dem Windows-Java, stellt eine geschriebene und eine gesprochene Frage. */
public class WinTest {
   static short[] wav(String f) throws Exception {
      byte[] b = Files.readAllBytes(Path.of(f));
      short[] s = new short[(b.length - 44) / 2];
      for (int i = 0; i < s.length; i++) s[i] = (short)((b[44 + 2 * i] & 255) | b[45 + 2 * i] << 8);
      return s;
   }

   static void wait(String was) throws Exception {
      long t = System.currentTimeMillis();
      while (Talk.busy()) {
         Thread.sleep(20);
         if (System.currentTimeMillis() - t > 25_000L) {
            Thread.getAllStackTraces().forEach((x, st) -> {
               if (x.getName().startsWith("Methy")) {
                  System.out.println("HÄNGT " + x.getName() + " " + x.getState());
                  for (int i = 0; i < Math.min(14, st.length); i++) System.out.println("   " + st[i]);
               }
            });
            System.exit(3);
         }
      }
      List<Talk.Line> l = Talk.LINES;
      System.out.println("--- " + was + " (" + (System.currentTimeMillis() - t) + " ms)");
      for (int i = Math.max(0, l.size() - 2); i < l.size(); i++) System.out.println((l.get(i).mine ? "ICH: " : "KI:  ") + l.get(i).text + (l.get(i).failed ? "  [FEHLER]" : ""));
   }

   static long servers() {
      return ProcessHandle.allProcesses().filter(h -> h.info().command().filter(c -> c.toLowerCase().contains("llama-server")).isPresent()).count();
   }

   public static void main(String[] a) throws Exception {
      System.out.println(System.getProperty("os.name") + " " + System.getProperty("java.version"));
      // Nur fürs simulierte Windows: Der normale Zufall fragt dort nach den Netzwerkkarten, und das fehlt in Wine
      java.security.Provider zufall = java.security.Security.getProvider("SunMSCAPI");
      System.out.println("Zufall von Windows: " + (zufall != null));
      if (zufall != null) {
         java.security.Security.removeProvider("SunMSCAPI");
         java.security.Security.insertProviderAt(zufall, 1);
      }

      Talk.role = () -> "Du bist die KI in einem Mod. Antworte kurz auf Deutsch.\n";
      Talk.unsure = Wish::maybe;
      Talk.check = (q, x) -> Wish.claims(x) ? "Geschaltet habe ich nichts. (" + x + ")" : x;
      System.out.println("da: " + Engine.loaded(Engine.Model.SMALL) + ", fehlt " + Engine.missing(Engine.Model.SMALL));
      if (!Engine.loaded(Engine.Model.SMALL)) {
         Engine.start(Engine.Model.SMALL, false);
         while (!Engine.loaded(Engine.Model.SMALL) && Engine.state() != Engine.State.ERROR) Thread.sleep(200);
         System.out.println("geladen: " + Engine.state() + " " + Engine.error());
      }
      long t = System.currentTimeMillis();
      Engine.start(Engine.Model.SMALL, false);
      while (Engine.state() != Engine.State.READY && Engine.state() != Engine.State.ERROR) Thread.sleep(100);
      System.out.println("Start: " + Engine.state() + " nach " + (System.currentTimeMillis() - t) + " ms " + Engine.error());
      if (Engine.state() == Engine.State.ERROR) System.exit(1);
      Talk.ask("Wie viele Herzen hat ein Spieler in Minecraft?");
      wait("Text");
      Talk.ask("Magiel Aura aus");
      wait("Behauptung");
      for (String f : a) {
         if (f.endsWith(".wav")) {
            short[] s = wav(f);
            Talk.ask(s, s.length);
            wait(f);
         }
      }
      System.out.println("Programme " + servers());
      if (List.of(a).contains("absturz")) {
         System.out.println("ABSTURZ");
         System.out.flush();
         Runtime.getRuntime().halt(7);
      }
      Engine.close();
      Thread.sleep(1500);
      System.out.println("Ende: läuft noch " + Engine.alive() + ", Programme " + servers());
      System.exit(0);
   }
}
