package methodclient.render;

import methodclient.core.Modules;
import methodclient.modules.Client;

public final class Theme {
   /** Die beiden Gesichter des Clients. */
   public static final String[] STYLES = new String[]{"Method (Kristall)", "Cyber (Neon)"};
   public static final String[] NAMES = new String[]{"Eiskristall", "Smaragd", "Rubin", "Amethyst", "Frost", "Nacht", "Eigene"};
   private static final int[][] SETS = new int[][]{
      {0xFF0A1118, 0xFF111C27, 0xFF182735, 0xFF29435A, 0xFFEAF6FC, 0xFF8FA9BB, 0xFF4FC3F7, 0xFFB8ECFF},
      {0xFF0A1513, 0xFF10201C, 0xFF172C27, 0xFF27493F, 0xFFE9FAF4, 0xFF8DB2A6, 0xFF3FDDA5, 0xFFB4F7DD},
      {0xFF160C10, 0xFF211218, 0xFF2E1A22, 0xFF4C2B38, 0xFFFCEDF0, 0xFFBE97A2, 0xFFF25C7C, 0xFFFFC2CE},
      {0xFF110D1A, 0xFF1A1427, 0xFF251D38, 0xFF3E315C, 0xFFF3EEFC, 0xFFA79AC1, 0xFFA97BF5, 0xFFDCC8FF},
      {0xFF17232F, 0xFF1F2E3D, 0xFF2A3D50, 0xFF3E5A73, 0xFFF4FBFF, 0xFFA9C0D0, 0xFF9BE3FF, 0xFFE4F8FF},
      {0xFF0C0E11, 0xFF15181C, 0xFF1E2227, 0xFF31373F, 0xFFEFF2F5, 0xFF9AA4AE, 0xFFD5E2EC, 0xFF8FA6B8}
   };
   public static final String[] NEON = new String[]{"Blau und Lila", "Violett", "Eisblau", "Eigene"};
   private static final int[][] GLOW = new int[][]{
      {0xFF0A0E22, 0xFF111833, 0xFF192347, 0xFF2A3768, 0xFFEAF2FF, 0xFF8F9ECD, 0xFF45C8FF, 0xFF9A6BFF},
      {0xFF110A26, 0xFF1A1138, 0xFF251A4D, 0xFF3C2D70, 0xFFF3EDFF, 0xFFA799D2, 0xFFAB7BFF, 0xFF57C7FF},
      {0xFF071422, 0xFF0D1E33, 0xFF142B47, 0xFF21466F, 0xFFE8F7FF, 0xFF86A9C8, 0xFF74E2FF, 0xFF6D8CFF}
   };
   public static final int GOOD = -6501489;
   public static final int WARN = -998308;
   public static final int BAD = -685462;
   public static final int ENEMY = -892868;
   public static final int MOB = -1458590;
   public static final int PET = -7352152;
   public static final int ITEM = -6232;
   public static final int GEM = -2512912;
   public static final int TURQ = -10499656;

   private Theme() {
   }

   private static Client.Menu menu;

   private static Client.Menu menu() {
      if (menu == null) {
         menu = Modules.get(Client.Menu.class);
      }

      return menu;
   }

   /** Cyber statt Kristall? */
   public static boolean cyber() {
      Client.Menu m = menu();
      return m != null && m.style.value == 1;
   }

   /** Der Name, der überall steht. */
   public static String brand() {
      return cyber() ? "Cyber Client" : "Method Client";
   }

   /**
    * In den Voreinstellungen der Module stehen noch die Farben von früher, Gold und Sand. Sie sind nur Platzhalter für "Hauptfarbe", "zweite Farbe" und so
    * weiter: Was nicht verstellt ist, richtet sich nach dem Stil. Was etwas bedeutet, wie Rot für Gegner, bleibt.
    */
   public static int tone(int c) {
      int a = c & 0xFF000000;

      return switch (c & 0xFFFFFF) {
         case 0xE3B04B, 0xE9BE62 -> a | on() & 0xFFFFFF;
         case 0xF1D9A3, 0x5FC9B8, 0xD9A7F0 -> a | second() & 0xFFFFFF;
         case 0xFFF1C9, 0xFFE0A0, 0xFFE7A8 -> a | Draw.mix(on(), -1, 0.5F) & 0xFFFFFF;
         case 0xF7EEDD, 0xFFF3D6 -> a | text() & 0xFFFFFF;
         case 0xBFAE90 -> a | muted() & 0xFFFFFF;
         case 0xD6A46A -> a | (cyber() ? 0x5C86FF : Draw.mix(on(), bg(), 0.34F) & 0xFFFFFF);
         case 0xD8CAAC -> a | (cyber() ? 0xB9C8F2 : Draw.mix(muted(), text(), 0.5F) & 0xFFFFFF);
         case 0x1E160E, 0x120D09 -> a | bg() & 0xFFFFFF;
         default -> c;
      };
   }

   private static int get(int i) {
      Client.Menu m = menu();
      boolean cyber = cyber();
      int[][] sets = cyber ? GLOW : SETS;
      int t = m == null ? 0 : (cyber ? m.neon.value : m.theme.value);
      if (t < sets.length) {
         return sets[t][i];
      }

      if (i == 6) {
         return m.color1.same() ? sets[0][6] : m.color1.get() | 0xFF000000;
      }

      if (i == 7) {
         return m.color2.same() ? sets[0][7] : m.color2.get() | 0xFF000000;
      }

      int base = m.base.same() ? sets[0][0] : m.base.get() | 0xFF000000;

      return switch (i) {
         case 0 -> base;
         case 1 -> Draw.mix(base, -1, 0.05F);
         case 2 -> Draw.mix(base, -1, 0.11F);
         case 3 -> Draw.mix(base, -1, 0.2F);
         case 4 -> -1;
         default -> Draw.mix(base, -1, 0.68F);
      };
   }

   public static int bg() {
      return get(0);
   }

   public static int deep() {
      return Draw.mix(get(0), -16777216, 0.4F);
   }

   public static int raised() {
      return get(1);
   }

   public static int field() {
      return get(2);
   }

   public static int line() {
      return get(3);
   }

   public static int text() {
      return get(4);
   }

   public static int muted() {
      return get(5);
   }

   public static int dim() {
      return Draw.mix(get(5), get(0), 0.4F);
   }

   public static int on() {
      return get(6);
   }

   public static int second() {
      return get(7);
   }

   public static int head() {
      return Draw.mix(get(4), get(7), 0.45F);
   }

   public static int ink() {
      return Draw.mix(get(0), -16777216, 0.2F);
   }

   public static int metal(float t) {
      if (cyber()) {
         // Neon: hellblau, lila und wieder zurück
         return t < 0.55F ? Draw.mix(Draw.mix(on(), -1, 0.22F), second(), t / 0.55F) : Draw.mix(second(), on(), (t - 0.55F) / 0.45F);
      }

      // Kanten von geschliffenem Kristall: hell, satt, im Schatten und am Ende noch ein Widerschein
      int light = Draw.mix(second(), -1, 0.4F);
      int dark = Draw.mix(on(), bg(), 0.5F);
      return t < 0.3F
         ? Draw.mix(light, on(), t / 0.3F)
         : (t < 0.72F ? Draw.mix(on(), dark, (t - 0.3F) / 0.42F) : Draw.mix(dark, Draw.mix(on(), second(), 0.3F), (t - 0.72F) / 0.28F));
   }

   /** Eine Kristallfläche in der Hauptfarbe: 0 liegt im Schatten, 1 im vollen Licht. */
   public static int facet(float v) {
      return facet(on(), v);
   }

   public static int facet(int c, float v) {
      c |= 0xFF000000;
      if (v < 0.45F) {
         return Draw.mix(Draw.mix(c, 0xFF020912, 0.8F), Draw.mix(c, 0xFF04121F, 0.3F), Math.max(0.0F, v) / 0.45F);
      }

      return v < 0.75F ? Draw.mix(Draw.mix(c, 0xFF04121F, 0.3F), Draw.mix(c, -1, 0.34F), (v - 0.45F) / 0.3F) : Draw.mix(Draw.mix(c, -1, 0.34F), Draw.mix(c, -1, 0.9F), (v - 0.75F) / 0.25F);
   }

   /** 1 alle Ecken angeschnitten, 2 rund, 3 eckig, 4 nur links oben und rechts unten angeschnitten. */
   public static int corners() {
      Client.Menu m = menu();
      int c = m == null ? 0 : m.corners.value;
      return c == 0 ? (cyber() ? 4 : 1) : c;
   }

   public static int wave(float offset) {
      float t = (float)(System.currentTimeMillis() % 5000L) / 5000.0F + offset;
      if (cyber()) {
         return Draw.mix(on(), second(), (float)(Math.sin(t * Math.PI * 2.0) * 0.5 + 0.5));
      }

      return Draw.mix(on(), Draw.mix(second(), -1, 0.35F), (float)(Math.sin(t * Math.PI * 2.0) * 0.5 + 0.5));
   }
}
