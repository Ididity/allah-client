package allahclient.render;

import allahclient.core.Modules;
import allahclient.modules.Client;

public final class Theme {
   /** Die beiden Gesichter des Clients. */
   public static final String[] STYLES = new String[]{"Allah (Wüste)", "Cyber (Neon)"};
   public static final String[] NAMES = new String[]{"Wüste", "Oase", "Rubin", "Obsidian", "Eis", "Nacht", "Eigene"};
   private static final int[][] SETS = new int[][]{
      {-14805490, -14016748, -12965093, -11188945, -528675, -4215152, -1855413, -927325},
      {-15852518, -15456476, -14862541, -13675957, -1050898, -6440786, -2509734, -8400706},
      {-14544881, -13625578, -12312289, -10537165, -398108, -3561830, -2055606, -1539206},
      {-15330021, -14737882, -14014158, -13093311, -987403, -5659211, -35789, -3159329},
      {-15458261, -14996679, -14337717, -13547170, -1050369, -5915957, -10694401, -4597505},
      {-15197924, -14605529, -13816011, -12894651, -855051, -5656904, -1446929, -4208940}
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

   /** Cyber statt Wüste? */
   public static boolean cyber() {
      Client.Menu m = menu();
      return m != null && m.style.value == 1;
   }

   /** Der Name, der überall steht. */
   public static String brand() {
      return cyber() ? "Cyber Client" : "Allah Client";
   }

   /** Die Voreinstellungen der Module sind Gold und Sand. Im Cyber-Stil wird Hellblau und Lila daraus. Was etwas bedeutet, wie Rot für Gegner, bleibt. */
   public static int tone(int c) {
      if (!cyber()) {
         return c;
      }

      int a = c & 0xFF000000;

      return switch (c & 0xFFFFFF) {
         case 0xE3B04B, 0xE9BE62 -> a | on() & 0xFFFFFF;
         case 0xF1D9A3, 0x5FC9B8, 0xD9A7F0 -> a | second() & 0xFFFFFF;
         case 0xFFF1C9, 0xFFE0A0, 0xFFE7A8 -> a | Draw.mix(on(), -1, 0.5F) & 0xFFFFFF;
         case 0xF7EEDD, 0xFFF3D6 -> a | text() & 0xFFFFFF;
         case 0xBFAE90 -> a | muted() & 0xFFFFFF;
         case 0xD6A46A -> a | 0x5C86FF;
         case 0xD8CAAC -> a | 0xB9C8F2;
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
         return cyber && m.color1.same() ? GLOW[0][6] : m.color1.get() | 0xFF000000;
      }

      if (i == 7) {
         return cyber && m.color2.same() ? GLOW[0][7] : m.color2.get() | 0xFF000000;
      }

      int base = cyber && m.base.same() ? GLOW[0][0] : m.base.get() | 0xFF000000;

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

      int light = Draw.mix(on(), -1, 0.58F);
      int dark = Draw.mix(on(), -16777216, 0.24F);
      return t < 0.45F ? Draw.mix(light, dark, t / 0.45F) : Draw.mix(dark, light, (t - 0.45F) / 0.55F * 0.8F);
   }

   public static int corners() {
      Client.Menu m = menu();
      int c = m == null ? 0 : m.corners.value;
      return c == 0 && cyber() ? 4 : c;
   }

   public static int wave(float offset) {
      float t = (float)(System.currentTimeMillis() % 5000L) / 5000.0F + offset;
      if (cyber()) {
         return Draw.mix(on(), second(), (float)(Math.sin(t * Math.PI * 2.0) * 0.5 + 0.5));
      }

      return Draw.mix(on(), Draw.mix(second(), -1, 0.35F), (float)(Math.sin(t * Math.PI * 2.0) * 0.5 + 0.5));
   }
}
