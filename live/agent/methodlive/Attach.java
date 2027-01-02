package methodlive;

import com.sun.tools.attach.VirtualMachine;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Läuft kurz außerhalb des Spiels: Attach (status|inject|eject) pid agent.jar ordner. Ausgabe: Zustand, Tabulator, Meldung. */
public final class Attach {
   private Attach() {
   }

   public static void main(String[] a) throws Exception {
      String s;
      try {
         VirtualMachine vm = VirtualMachine.attach(a[1]);
         try {
            if (!a[0].equals("status")) {
               vm.loadAgent(a[2], a[0] + "|" + a[3]);
            }

            Properties p = vm.getSystemProperties();
            s = p.getProperty(Agent.STATE, "off") + "\t" + (a[0].equals("status") ? "" : p.getProperty(Agent.STATE + ".msg", "Keine Antwort vom Spiel"));
         } finally {
            vm.detach();
         }
      } catch (Exception e) {
         s = "?\t" + e;
      }

      System.out.write((s.replace('\n', ' ') + "\n").getBytes(StandardCharsets.UTF_8));
      System.out.flush();
   }
}
