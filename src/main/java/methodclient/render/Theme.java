package methodclient.render;

import methodclient.core.Modules;
import methodclient.modules.Client;

public final class Theme {
   /** Die drei Gesichter des Clients. Die Reihenfolge steht in den gespeicherten Einstellungen. */
   public static final String[] STYLES = new String[]{"Method", "Cyber (Neon)", "Allah (Wüste)"};
   public static final int METHOD = 0, CYBER = 1, SAND = 2;
   /** Die Farben zum Anklicken. Alle gleich dunkel und satt wie das Orange vom Logo, damit jede dazu passt. */
   public static final String[] TINTS = new String[]{"Orange", "Rot", "Pink", "Lila", "Blau", "Türkis", "Grün", "Grau", "Eigene"};
   private static final int[] SEEDS = new int[]{0xFF6D3301, 0xFF782327, 0xFF732349, 0xFF50337A, 0xFF164383, 0xFF005054, 0xFF20522A, 0xFF3C3C42};
   public static final int OWN = SEEDS.length;
   /** Die Farben vom Stil Allah. */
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

   public static int style() {
      Client.Menu m = menu();
      return m == null ? METHOD : m.style.value;
   }

   public static boolean cyber() {
      return style() == CYBER;
   }

   /** Der Stil von früher: Wüste, Gold und Sand. */
   public static boolean sand() {
      return style() == SAND;
   }

   public static boolean method() {
      return style() == METHOD;
   }

   /** Je nach Stil eins von dreien, in der Reihenfolge von STYLES. */
   public static <T> T pick(T method, T cyber, T sand) {
      int s = style();
      return s == SAND ? sand : (s == CYBER ? cyber : method);
   }

   public static int pick(int method, int cyber, int sand) {
      int s = style();
      return s == SAND ? sand : (s == CYBER ? cyber : method);
   }

   /** Ist die gewählte Farbe grau? Dann braucht manches, was zwei Farben unterscheiden muss, noch eine dazu. */
   public static boolean grey() {
      return Hue.of(plate())[1] < 0.02;
   }

   /** Der Name, der überall steht. */
   public static String brand() {
      return pick("Method Client", "Cyber Client", "Allah Client");
   }

   /**
    * In den Voreinstellungen der Module stehen die Farben vom ersten Stil, Gold und Sand. In den anderen Stilen sind sie nur Platzhalter für "Hauptfarbe",
    * "zweite Farbe" und so weiter: Was nicht verstellt ist, richtet sich nach dem Stil. Was etwas bedeutet, wie Rot für Gegner, bleibt.
    */
   public static int tone(int c) {
      if (sand()) {
         return c;
      }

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

   private static int from;
   private static int[] set;

   /** Die gewählte Farbe im Stil Method, genau so wie ausgesucht. */
   public static int plate() {
      Client.Menu m = menu();
      if (m == null) {
         return SEEDS[0];
      }

      return seed(m.tint.value);
   }

   /** Die i-te Farbe zum Anklicken. Die letzte ist die eigene, als Regenbogen läuft sie langsam einmal durch alle Töne. */
   public static int seed(int i) {
      if (i < OWN) {
         return SEEDS[i];
      }

      Client.Menu m = menu();
      return m.paint.rainbow ? Hue.rgb(0.392, 0.105, System.currentTimeMillis() % 24000L / 24000.0 * Math.PI * 2.0) : m.paint.value | 0xFF000000;
   }

   /** Alle Farben vom Stil Method, gerechnet aus der einen gewählten. Neu gerechnet wird nur, wenn sie sich geändert hat. */
   private static int[] own() {
      int c = plate();
      if (set == null || c != from) {
         from = c;
         set = derive(c);
      }

      return set;
   }

   static int[] derive(int c) {
      double[] q = Hue.of(c);
      double h = q[2];
      // Graue Farben bleiben grau, sonst bekäme Schwarz plötzlich einen zufälligen Ton
      double k = Math.min(1.0, Math.max(0.0, q[1] - 0.008) / 0.05);
      boolean grey = q[1] < 0.02;
      return new int[]{
         Hue.rgb(0.188, 0.008 * k, h),
         Hue.rgb(0.228, 0.010 * k, h),
         Hue.rgb(0.270, 0.012 * k, h),
         Hue.rgb(0.368, 0.020 * k, h),
         Hue.rgb(0.955, 0.006 * k, h),
         Hue.rgb(0.700, 0.018 * k, h),
         grey ? Hue.rgb(0.860, q[1], h) : Hue.rgb(Math.max(0.690, Math.min(0.860, q[0])), Math.max(q[1], 0.155), h),
         grey ? Hue.rgb(0.950, q[1] * 0.5, h) : Hue.rgb(0.860, 0.078 * k, h)
      };
   }

   /** Schrift auf der gewählten Farbe: hell auf dunklem, dunkel auf hellem Grund. */
   public static int onPlate() {
      return on(plate());
   }

   /** Lesbare Schrift auf dieser Farbe. */
   public static int on(int c) {
      return Hue.of(c)[0] > 0.64 ? Draw.mix(c | 0xFF000000, 0xFF000000, 0.88F) : Draw.mix(c | 0xFF000000, -1, 0.93F);
   }

   private static int get(int i) {
      Client.Menu m = menu();
      int style = style();
      if (style == METHOD) {
         return own()[i];
      }

      boolean cyber = style == CYBER;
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

      if (sand()) {
         int light = Draw.mix(on(), -1, 0.58F);
         int dark = Draw.mix(on(), -16777216, 0.24F);
         return t < 0.45F ? Draw.mix(light, dark, t / 0.45F) : Draw.mix(dark, light, (t - 0.45F) / 0.55F * 0.8F);
      }

      // Kanten von geschliffenem Stein: hell, satt, im Schatten und am Ende noch ein Widerschein
      int light = Draw.mix(second(), -1, 0.25F);
      int dark = Draw.mix(on(), bg(), 0.5F);
      return t < 0.3F
         ? Draw.mix(light, on(), t / 0.3F)
         : (t < 0.72F ? Draw.mix(on(), dark, (t - 0.3F) / 0.42F) : Draw.mix(dark, Draw.mix(on(), second(), 0.3F), (t - 0.72F) / 0.28F));
   }

   /** Eine geschliffene Fläche in der Hauptfarbe: 0 liegt im Schatten, 1 im vollen Licht. */
   public static int facet(float v) {
      return facet(on(), v);
   }

   public static int facet(int c, float v) {
      c |= 0xFF000000;
      if (v < 0.45F) {
         return Draw.mix(Draw.mix(c, Hue.dark(c, 0.07F), 0.82F), Draw.mix(c, Hue.dark(c, 0.14F), 0.34F), Math.max(0.0F, v) / 0.45F);
      }

      return v < 0.75F
         ? Draw.mix(Draw.mix(c, Hue.dark(c, 0.14F), 0.34F), Draw.mix(c, -1, 0.3F), (v - 0.45F) / 0.3F)
         : Draw.mix(Draw.mix(c, -1, 0.3F), Draw.mix(c, -1, 0.88F), (v - 0.75F) / 0.25F);
   }

   private static final int[] ICE_KEY = new int[256], ICE = new int[256];
   private static int iceOf;

   /** Wie Hue.ice für die gerade gewählte Farbe, mit Gedächtnis: Dieselben paar Farben kommen in jedem Bild wieder. */
   public static int ice(int c) {
      int p = plate();
      if (p != iceOf) {
         iceOf = p;
         java.util.Arrays.fill(ICE_KEY, -1);
      }

      int i = c * 0x9E3779B1 >>> 24;
      if (ICE_KEY[i] != c) {
         ICE_KEY[i] = c;
         ICE[i] = Hue.ice(c, p) & 0xFFFFFF;
      }

      return ICE[i];
   }

   /** 0 nach innen geschwungen, 1 alle Ecken angeschnitten, 2 rund, 3 eckig, 4 nur links oben und rechts unten angeschnitten. */
   public static int corners() {
      Client.Menu m = menu();
      int c = m == null ? 0 : m.corners.value;
      return c == 0 ? corner() : c;
   }

   /** Die Ecken, die zum Stil gehören. */
   public static int corner() {
      return cyber() ? 4 : (sand() ? 0 : 1);
   }

   public static int wave(float offset) {
      float t = (float)(System.currentTimeMillis() % 5000L) / 5000.0F + offset;
      if (cyber()) {
         return Draw.mix(on(), second(), (float)(Math.sin(t * Math.PI * 2.0) * 0.5 + 0.5));
      }

      return Draw.mix(on(), Draw.mix(second(), -1, 0.35F), (float)(Math.sin(t * Math.PI * 2.0) * 0.5 + 0.5));
   }
}
