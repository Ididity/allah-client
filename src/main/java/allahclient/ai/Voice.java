package allahclient.ai;

import com.mojang.text2speech.Narrator;
import java.util.concurrent.LinkedBlockingQueue;

/** Liest die Antworten vor, mit der Stimme, die in Windows eingestellt ist. */
public final class Voice {
   public static volatile float volume = 1.0F;
   private static Speaker now;

   private Voice() {
   }

   /** Windows verlangt, dass derselbe Thread die Stimme holt, benutzt und wieder freigibt. Darum lebt er, bis die KI ausgeht. */
   private static final class Speaker extends Thread {
      private static final String HUSH = new String("still");
      private static final String END = new String("ende");
      private final LinkedBlockingQueue<String> todo = new LinkedBlockingQueue<>();

      private Speaker() {
         super("Allah-KI-Stimme");
         this.setDaemon(true);
      }

      @Override
      @SuppressWarnings("StringEquality")
      public void run() {
         Narrator v = null;
         try {
            for (String s; (s = this.todo.take()) != END; ) {
               try {
                  if (s != HUSH) {
                     if (v == null) {
                        v = Narrator.getNarrator();
                     }

                     v.say(s, false, volume);
                  } else if (v != null) {
                     v.clear();
                  }
               } catch (Throwable t) {
                  // Dann steht die Antwort eben nur da
               }
            }
         } catch (InterruptedException e) {
            // Ende
         }

         if (v != null) {
            try {
               v.clear();
               v.destroy();
            } catch (Throwable t) {
               // egal
            }
         }
      }
   }

   public static synchronized void say(String s) {
      String t = plain(s);
      if (!t.isEmpty()) {
         if (now == null) {
            now = new Speaker();
            now.start();
         }

         now.todo.add(t);
      }
   }

   public static synchronized void quiet() {
      if (now != null) {
         now.todo.clear();
         now.todo.add(Speaker.HUSH);
      }
   }

   public static synchronized void close() {
      if (now != null) {
         now.todo.clear();
         now.todo.add(Speaker.END);
         now = null;
      }
   }

   /** Ohne Sternchen, Smileys und Links, die niemand vorgelesen haben will. */
   static String plain(String s) {
      return s.replaceAll("https?://\\S+", "").replaceAll("[*_`#>~|]+", "").replaceAll("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE0F}]", "").replaceAll("\\s+", " ").strip();
   }
}
