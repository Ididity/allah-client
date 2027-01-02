package methodclient.util;

import java.util.Arrays;
import java.util.Locale;

public final class Perf {
   public static final int SKY = 0;
   public static final int WORLD = 1;
   public static final int HUD = 2;
   public static final int NOTES = 3;
   public static final int TICK = 4;
   public static final int MENU = 5;
   private static final String[] NAMES = new String[]{"Himmel", "Welt-Anzeigen", "HUD", "Meldungen", "Module pro Tick", "Menü-Hintergrund"};
   private static final long[] SUM = new long[NAMES.length];
   private static final long[] MAX = new long[NAMES.length];
   private static final int[] COUNT = new int[NAMES.length];

   private Perf() {
   }

   public static long start() {
      return System.nanoTime();
   }

   public static void end(int slot, long start) {
      long d = System.nanoTime() - start;
      SUM[slot] = SUM[slot] + d;
      COUNT[slot]++;
      if (d > MAX[slot]) {
         MAX[slot] = d;
      }
   }

   public static void reset() {
      Arrays.fill(SUM, 0L);
      Arrays.fill(MAX, 0L);
      Arrays.fill(COUNT, 0);
   }

   public static String report() {
      StringBuilder b = new StringBuilder();

      for (int i = 0; i < NAMES.length; i++) {
         if (COUNT[i] != 0) {
            if (b.length() > 0) {
               b.append(" | ");
            }

            b.append(String.format(Locale.ROOT, "%s %.3f ms (max %.2f, %dx)", NAMES[i], SUM[i] / 1000000.0 / COUNT[i], MAX[i] / 1000000.0, COUNT[i]));
         }
      }

      return b.length() == 0 ? "nichts gemessen" : b.toString();
   }

   public static double average(int slot) {
      return COUNT[slot] == 0 ? 0.0 : SUM[slot] / 1000000.0 / COUNT[slot];
   }
}
