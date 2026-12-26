package allahclient.ai;

import java.util.List;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALUtil;
import org.lwjgl.openal.AL10;

/** Nimmt mit dem Mikrofon auf, solange die Sprechtaste gehalten wird. Danach ist es sofort wieder zu. */
public final class Mic {
   public static final int RATE = 16000;
   /** Länger hört das Modell nicht zu. */
   public static final int MOST = RATE * 30;
   private static long device;
   private static final short[] SOUND = new short[MOST];
   private static final short[] PIECE = new short[RATE / 2];
   private static int count;
   private static volatile float level;
   private static String why = "";

   private Mic() {
   }

   public static boolean on() {
      return device != 0L;
   }

   /** Lautstärke gerade, 0 bis 1. */
   public static float level() {
      return level;
   }

   public static float seconds() {
      return (float)count / RATE;
   }

   public static boolean full() {
      return count >= MOST;
   }

   public static String why() {
      return why;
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

   /** name leer: das Mikrofon, das in Windows eingestellt ist. */
   public static boolean start(String name) {
      if (on()) {
         return true;
      }

      count = 0;
      level = 0.0F;
      try {
         device = ALC11.alcCaptureOpenDevice(name == null || name.isEmpty() ? null : (CharSequence)name, RATE, AL10.AL_FORMAT_MONO16, RATE);
         if (device == 0L && name != null && !name.isEmpty()) {
            device = ALC11.alcCaptureOpenDevice((CharSequence)null, RATE, AL10.AL_FORMAT_MONO16, RATE);
         }

         if (device == 0L) {
            why = "Kein Mikrofon gefunden. Erlaubt Windows den Zugriff (Einstellungen, Datenschutz, Mikrofon)?";
            return false;
         }

         ALC11.alcCaptureStart(device);
         return true;
      } catch (Throwable t) {
         device = 0L;
         why = "Das Mikrofon geht gerade nicht";
         return false;
      }
   }

   /** Oft aufrufen, solange aufgenommen wird: holt ab, was sich angesammelt hat. */
   public static void poll() {
      if (on()) {
         int n = Math.min(Math.min(ALC10.alcGetInteger(device, ALC11.ALC_CAPTURE_SAMPLES), PIECE.length), MOST - count);
         if (n > 0) {
            ALC11.alcCaptureSamples(device, PIECE, n);
            System.arraycopy(PIECE, 0, SOUND, count, n);
            count += n;
            double sum = 0.0;
            for (int i = 0; i < n; i++) {
               sum += (double)PIECE[i] * PIECE[i];
            }

            float v = (float)Math.min(1.0, Math.sqrt(sum / n) / 6000.0);
            level += (v - level) * (v > level ? 0.6F : 0.2F);
         }
      }
   }

   /** Aufnahme zu Ende. Gibt null zurück, wenn nichts Hörbares dabei war. */
   public static short[] stop() {
      if (!on()) {
         return null;
      }

      poll();
      try {
         ALC11.alcCaptureStop(device);
         poll();
         ALC11.alcCaptureCloseDevice(device);
      } catch (Throwable t) {
         // war schon zu
      }

      device = 0L;
      level = 0.0F;
      int max = 0;
      for (int i = 0; i < count; i++) {
         max = Math.max(max, Math.abs(SOUND[i]));
      }

      if (count < RATE / 4 || max < 250) {
         why = count < RATE / 4 ? "Zu kurz: Taste halten, solange du redest" : "Ich höre nichts. Ist das richtige Mikrofon eingestellt?";
         return null;
      }

      // Leise Mikrofone lauter machen, sonst versteht das Modell schlecht
      short[] out = java.util.Arrays.copyOf(SOUND, count);
      float k = Math.min(8.0F, 26000.0F / max);
      if (k > 1.2F) {
         for (int i = 0; i < out.length; i++) {
            out[i] = (short)Math.max(-32767, Math.min(32767, Math.round(out[i] * k)));
         }
      }

      return out;
   }
}
