package methodclient.ai;

import java.io.File;
import java.util.List;
import javax.sound.sampled.*;

/** Startet das Modell, stellt Fragen mit Text und mit Ton und misst die Zeiten. */
public class TalkTest {
   static short[] wav(String f) throws Exception {
      AudioInputStream in = AudioSystem.getAudioInputStream(new File(f));
      AudioFormat a = in.getFormat();
      byte[] b = in.readAllBytes();
      int n = b.length / 2;
      short[] s = new short[n];
      for (int i = 0; i < n; i++) s[i] = (short)((b[2 * i] & 255) | b[2 * i + 1] << 8);
      double k = a.getSampleRate() / 16000.0;
      short[] o = new short[(int)(n / k)];
      for (int i = 0; i < o.length; i++) {
         double p = i * k;
         int q = (int)p;
         o[i] = (short)(s[q] + (s[Math.min(n - 1, q + 1)] - s[q]) * (p - q));
      }
      return o;
   }

   static void wait(String was) throws Exception {
      long t = System.currentTimeMillis(), first = 0;
      while (Talk.busy()) {
         Talk.Line l = Talk.LINES.isEmpty() ? null : Talk.LINES.get(Talk.LINES.size() - 1);
         if (first == 0 && l != null && !l.mine && !l.text.isEmpty()) first = System.currentTimeMillis() - t;
         Thread.sleep(20);
      }
      long all = System.currentTimeMillis() - t;
      List<Talk.Line> l = Talk.LINES;
      System.out.println("--- " + was + ": erste Worte nach " + first + " ms, fertig nach " + all + " ms");
      for (int i = Math.max(0, l.size() - 2); i < l.size(); i++) System.out.println((l.get(i).mine ? "ICH: " : "KI:  ") + l.get(i).text + (l.get(i).failed ? "  [FEHLER]" : ""));
   }

   public static void main(String[] a) throws Exception {
      Talk.role = () -> new String(readAll(a[0]), java.nio.charset.StandardCharsets.UTF_8);
      Talk.speak = s -> System.out.println("  spricht: " + s);
      Talk.order = (n, on) -> System.out.println("  BEFEHL: " + n + " " + on);
      long t = System.currentTimeMillis();
      Engine.start(Engine.Model.SMALL, false);
      while (Engine.state() != Engine.State.READY && Engine.state() != Engine.State.ERROR) Thread.sleep(100);
      System.out.println("Start: " + Engine.state() + " nach " + (System.currentTimeMillis() - t) + " ms " + Engine.error());
      if (Engine.state() == Engine.State.ERROR) System.exit(1);
      t = System.currentTimeMillis();
      for (int i = 1; i < a.length; i++) {
         if (a[i].endsWith(".wav")) {
            short[] s = wav(a[i]);
            Talk.ask(s, s.length, "");
         } else {
            Talk.ask(a[i], "");
         }
         wait(a[i]);
      }
      Engine.close();
      Thread.sleep(500);
      System.out.println("Ende: läuft noch " + Engine.alive());
      System.exit(0);
   }

   static byte[] readAll(String f) {
      try { return java.nio.file.Files.readAllBytes(java.nio.file.Path.of(f)); } catch (Exception e) { throw new RuntimeException(e); }
   }
}
