package allahclient.ai;

import java.util.List;
import java.util.function.Consumer;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALUtil;

/** Nimmt mit dem Mikrofon auf, solange die Sprechtaste gehalten wird. Danach ist es sofort wieder zu. */
public final class Mic {
   public static final int RATE = 16000;
   /** Länger hört das Modell nicht zu. */
   public static final int MOST = RATE * 30;
   /** So lange läuft die Aufnahme nach dem Loslassen weiter. Das letzte Wort kommt erst etwas später aus dem Mikrofon. */
   private static final long TAIL = 220_000_000L;
   private static volatile Take now;

   private Mic() {
   }

   /** Eine Aufnahme. Ein Mikrofon zu öffnen und zu schließen kann kurz dauern, darum läuft das neben dem Spiel. */
   private static final class Take extends Thread {
      private final String name;
      private final Consumer<String> wrong;
      private final short[] sound = new short[MOST];
      private final short[] piece = new short[RATE / 2];
      private volatile int count;
      private volatile float level;
      private final long began = System.nanoTime();
      private volatile long ended;
      private volatile boolean done;
      /** Bekommt den Ton. null: niemand will ihn mehr. */
      private volatile Consumer<short[]> to;

      private Take(String name, Consumer<String> wrong) {
         super("Allah-KI-Aufnahme");
         this.name = name;
         this.wrong = wrong;
         this.setDaemon(true);
      }

      @Override
      public void run() {
         long d = 0L;
         try {
            d = open(this.name);
            if (d == 0L) {
               this.fail("Kein Mikrofon gefunden. Erlaubt Windows den Zugriff (Einstellungen, Datenschutz, Mikrofon)?");
               return;
            }

            ALC11.alcCaptureStart(d);
            while (!this.done || this.to != null && System.nanoTime() - this.ended < TAIL) {
               this.read(d);
               Thread.sleep(15L);
            }

            this.read(d);
            ALC11.alcCaptureStop(d);
            this.read(d);
            this.level = 0.0F;
            this.finish();
         } catch (InterruptedException e) {
            // Ende
         } catch (Throwable t) {
            this.fail("Das Mikrofon geht gerade nicht");
         } finally {
            if (d != 0L) {
               try {
                  ALC11.alcCaptureCloseDevice(d);
               } catch (Throwable t) {
                  // war schon zu
               }
            }
         }
      }

      private static long open(String name) {
         long d = 0L;
         if (name != null && !name.isEmpty()) {
            d = ALC11.alcCaptureOpenDevice((CharSequence)name, RATE, AL10.AL_FORMAT_MONO16, RATE);
         }

         return d != 0L ? d : ALC11.alcCaptureOpenDevice((CharSequence)null, RATE, AL10.AL_FORMAT_MONO16, RATE);
      }

      private void fail(String why) {
         this.level = 0.0F;
         boolean mine = now == this;
         if (mine) {
            now = null;
         }

         if (mine || this.to != null) {
            this.wrong.accept(why);
         }
      }

      private void read(long d) {
         int n = Math.min(Math.min(ALC10.alcGetInteger(d, ALC11.ALC_CAPTURE_SAMPLES), this.piece.length), MOST - this.count);
         if (n > 0) {
            ALC11.alcCaptureSamples(d, this.piece, n);
            System.arraycopy(this.piece, 0, this.sound, this.count, n);
            this.count += n;
            double sum = 0.0;
            for (int i = 0; i < n; i++) {
               sum += (double)this.piece[i] * this.piece[i];
            }

            float v = (float)Math.min(1.0, Math.sqrt(sum / n) / 6000.0);
            this.level += (v - this.level) * (v > this.level ? 0.6F : 0.2F);
         }
      }

      private void finish() {
         Consumer<short[]> to = this.to;
         if (to == null) {
            return;
         }

         int max = 0;
         for (int i = 0; i < this.count; i++) {
            max = Math.max(max, Math.abs(this.sound[i]));
         }

         if (this.ended - this.began < 300_000_000L) {
            this.wrong.accept("Zu kurz: Taste halten, solange du redest");
         } else if (this.count < RATE * 3 / 10) {
            this.wrong.accept("Das Mikrofon war noch nicht an. Rede erst, wenn „Ich höre zu“ dasteht");
         } else if (max < 250) {
            this.wrong.accept("Ich höre nichts. Ist das richtige Mikrofon eingestellt?");
         } else {
            // Leise Mikrofone lauter machen, sonst versteht das Modell schlecht
            short[] out = java.util.Arrays.copyOf(this.sound, this.count);
            float k = Math.min(8.0F, 26000.0F / max);
            if (k > 1.2F) {
               for (int i = 0; i < out.length; i++) {
                  out[i] = (short)Math.max(-32767, Math.min(32767, Math.round(out[i] * k)));
               }
            }

            to.accept(out);
         }
      }
   }

   public static boolean on() {
      return now != null;
   }

   /** Kommt schon Ton? Kabellose Kopfhörer brauchen nach dem Einschalten manchmal ein bis zwei Sekunden. */
   public static boolean hears() {
      Take t = now;
      return t != null && t.count > 0;
   }

   /** Lautstärke gerade, 0 bis 1. */
   public static float level() {
      Take t = now;
      return t == null ? 0.0F : t.level;
   }

   public static float seconds() {
      Take t = now;
      return t == null ? 0.0F : (float)t.count / RATE;
   }

   public static boolean full() {
      Take t = now;
      return t != null && t.count >= MOST;
   }

   /** Namen aller Mikrofone. */
   public static List<String> names() {
      try {
         List<String> l = ALUtil.getStringList(0L, ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
         return l == null ? List.of() : l;
      } catch (Throwable t) {
         return List.of();
      }
   }

   /** name leer: das Mikrofon, das in Windows eingestellt ist. wrong sagt, was nicht ging, und kommt von einem anderen Thread. */
   public static synchronized void start(String name, Consumer<String> wrong) {
      if (now == null) {
         now = new Take(name, wrong);
         now.start();
      }
   }

   /** Aufnahme zu Ende. take bekommt den Ton gleich danach von einem anderen Thread, null wirft ihn weg. */
   public static synchronized void stop(Consumer<short[]> take) {
      Take t = now;
      if (t != null) {
         now = null;
         t.to = take;
         t.ended = System.nanoTime();
         t.done = true;
      }
   }
}
