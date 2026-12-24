package allahclient.ai;

import com.mojang.text2speech.Narrator;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Liest die Antworten vor, mit der Stimme, die in Windows eingestellt ist. */
public final class Voice {
   private static final LinkedBlockingQueue<String> TODO = new LinkedBlockingQueue<>();
   private static Narrator voice;
   private static volatile Thread worker;
   public static volatile float volume = 1.0F;

   private Voice() {
   }

   public static synchronized void say(String s) {
      String t = plain(s);
      if (!t.isEmpty()) {
         TODO.add(t);
         if (worker == null || !worker.isAlive()) {
            worker = new Thread(Voice::run, "Allah-KI-Stimme");
            worker.setDaemon(true);
            worker.start();
         }
      }
   }

   private static void run() {
      try {
         if (voice == null) {
            voice = Narrator.getNarrator();
         }

         for (String s; (s = TODO.poll(20L, TimeUnit.SECONDS)) != null; ) {
            voice.say(s, false, volume);
         }
      } catch (InterruptedException e) {
         // Ende
      } catch (Throwable t) {
         TODO.clear();
      }
   }

   public static void quiet() {
      TODO.clear();
      Narrator v = voice;
      if (v != null) {
         try {
            v.clear();
         } catch (Throwable t) {
            // dann redet sie eben zu Ende
         }
      }
   }

   public static void close() {
      quiet();
      Thread w = worker;
      worker = null;
      if (w != null) {
         w.interrupt();
      }

      Narrator v = voice;
      voice = null;
      if (v != null) {
         try {
            v.destroy();
         } catch (Throwable t) {
            // egal
         }
      }
   }

   /** Ohne Sternchen, Smileys und Links, die niemand vorgelesen haben will. */
   static String plain(String s) {
      return s.replaceAll("https?://\\S+", "").replaceAll("[*_`#>~|]+", "").replaceAll("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE0F}]", "").replaceAll("\\s+", " ").strip();
   }
}
