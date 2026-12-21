package allahclient.render;

import allahclient.core.Modules;
import allahclient.modules.Client;

public final class Theme {
   public static final String[] NAMES = new String[]{"Wüste", "Oase", "Rubin", "Obsidian", "Eis", "Nacht", "Eigene"};
   private static final int[][] SETS = new int[][]{
      {-14805490, -14016748, -12965093, -11188945, -528675, -4215152, -1855413, -927325},
      {-15852518, -15456476, -14862541, -13675957, -1050898, -6440786, -2509734, -8400706},
      {-14544881, -13625578, -12312289, -10537165, -398108, -3561830, -2055606, -1539206},
      {-15330021, -14737882, -14014158, -13093311, -987403, -5659211, -35789, -3159329},
      {-15458261, -14996679, -14337717, -13547170, -1050369, -5915957, -10694401, -4597505},
      {-15197924, -14605529, -13816011, -12894651, -855051, -5656904, -1446929, -4208940}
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

   private static Client.Menu menu() {
      return Modules.get(Client.Menu.class);
   }

   private static int get(int i) {
      Client.Menu m = menu();
      int t = m == null ? 0 : m.theme.value;
      if (t < SETS.length) {
         return SETS[t][i];
      }

      if (i == 6) {
         return m.color1.get() | 0xFF000000;
      }

      if (i == 7) {
         return m.color2.get() | 0xFF000000;
      }

      int base = m.base.get() | 0xFF000000;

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
      int light = Draw.mix(on(), -1, 0.58F);
      int dark = Draw.mix(on(), -16777216, 0.24F);
      return t < 0.45F ? Draw.mix(light, dark, t / 0.45F) : Draw.mix(dark, light, (t - 0.45F) / 0.55F * 0.8F);
   }

   public static int corners() {
      Client.Menu m = menu();
      return m == null ? 0 : m.corners.value;
   }

   public static int wave(float offset) {
      float t = (float)(System.currentTimeMillis() % 5000L) / 5000.0F + offset;
      return Draw.mix(on(), Draw.mix(second(), -1, 0.35F), (float)(Math.sin(t * Math.PI * 2.0) * 0.5 + 0.5));
   }
}
