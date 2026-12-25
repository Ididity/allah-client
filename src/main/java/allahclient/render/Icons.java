package allahclient.render;

import allahclient.core.Category;
import java.util.EnumMap;
import java.util.Map;

public final class Icons {
   private static final Path LOGO = Path.of(
      "M7.3 14.4C7.5 11.4 9.5 9.6 12 9.6C14.5 9.6 16.5 11.4 16.7 14.4M1.5 17.4C6.5 13 10 14.6 13.5 16.8C16.5 18.6 20 18 22.5 15.2M12 7.2V5.4M7 8.9L5.8 7.6M17 8.9L18.2 7.6"
   );
   /** Das Zeichen im Cyber-Stil: ein Sechseck, das ein C bildet. */
   private static final Path HEX = Path.of("M20.7 9.6V7L12 2L3.3 7V17L12 22L20.7 17V14.4M16.2 10L12 7.5L7.8 10V14L12 16.5L16.2 14M12 12H20.7");
   public static final Path STYLE = Path.of("M4 8H19M19 8L15.5 4.5M19 8L15.5 11.5M20 16H5M5 16L8.5 12.5M5 16L8.5 19.5");
   public static final Path SEARCH = Path.of("M10.5 4C14 4 17 7 17 10.5C17 14 14 17 10.5 17C7 17 4 14 4 10.5C4 7 7 4 10.5 4ZM15.4 15.4L21 21");
   public static final Path CHECK = Path.of("M5 12.5L10 17.5L19.5 7");
   public static final Path CROSS = Path.of("M6 6L18 18M18 6L6 18");
   public static final Path MOVE = Path.of(
      "M12 3V21M3 12H21M12 3L9.5 5.5M12 3L14.5 5.5M12 21L9.5 18.5M12 21L14.5 18.5M3 12L5.5 9.5M3 12L5.5 14.5M21 12L18.5 9.5M21 12L18.5 14.5"
   );
   public static final Path GLOBE = Path.of(
      "M12 3.5C16.7 3.5 20.5 7.3 20.5 12C20.5 16.7 16.7 20.5 12 20.5C7.3 20.5 3.5 16.7 3.5 12C3.5 7.3 7.3 3.5 12 3.5ZM3.5 12H20.5M12 3.5C8 7 8 17 12 20.5M12 3.5C16 7 16 17 12 20.5"
   );
   public static final Path DOWN = Path.of("M6 9.5L12 15.5L18 9.5");
   public static final Path BACK = Path.of("M14.5 5.5L8 12L14.5 18.5");
   public static final Path RESET = Path.of("M5 5V10H10M5.6 9.6C7 6.5 9.3 5 12.4 5C16.4 5 19.5 8 19.5 12C19.5 16 16.4 19 12.4 19C9.3 19 7 17.6 5.8 15.2");
   public static final Path PLUS = Path.of("M12 5V19M5 12H19");

   /** Die Arten von Modulen als Leuchtlinien: erst die Hauptform, dann die zweite Farbe. */
   private static final Map<Category, Path[]> LINES = new EnumMap<>(Category.class);

   private Icons() {
   }

   public static Path logo() {
      return Theme.cyber() ? HEX : LOGO;
   }

   /** Das Bild einer Modul-Art. Im Cyber-Stil gezeichnet, sonst das goldene Bild. lit: 0 normal bis 1 hell. */
   public static void category(Draw d, Category c, float x, float y, float size, float lit) {
      if (!Theme.cyber()) {
         d.image(c.image(), x, y, size, Draw.fade(-1, 0.84F + 0.16F * lit));
         return;
      }

      Path[] p = LINES.get(c);
      float q = size * 0.76F;
      x += (size - q) / 2.0F;
      y += (size - q) / 2.0F;
      float w = Math.max(1.1F, q * 0.052F);
      int one = Draw.mix(Draw.mix(Theme.text(), Theme.muted(), 0.3F), Draw.mix(Theme.on(), -1, 0.3F), lit);
      int two = Draw.mix(Draw.mix(Theme.second(), Theme.muted(), 0.2F), Draw.mix(Theme.second(), -1, 0.12F), lit);
      if (lit > 0.02F) {
         d.icon(p[0], x, y, q, w * 4.2F, Draw.fade(Theme.on(), 0.17F * lit));
         d.icon(p[1], x, y, q, w * 4.2F, Draw.fade(Theme.second(), 0.17F * lit));
      }

      d.icon(p[0], x, y, q, w, one);
      d.icon(p[1], x, y, q, w, two);
   }

   private static void lines(Category c, String one, String two) {
      LINES.put(c, new Path[]{Path.of(one), Path.of(two)});
   }

   static {
      lines(
         Category.FAVORITES,
         "M12 3.1L14.35 9.36L21.04 9.66L15.8 13.84L17.58 20.29L12 16.6L6.42 20.29L8.2 13.84L2.96 9.66L9.65 9.36Z",
         "M12 9.4L13.9 12.2L12 14.6L10.1 12.2Z"
      );
      lines(
         Category.COMBAT,
         "M3.5 3.5L7.6 4.3L16 12.7L12.7 16L4.3 7.6ZM10.8 17.9L17.9 10.8M15.6 15.6L20.4 20.4",
         "M20.5 3.5L16.4 4.3L12.9 7.8M20.5 3.5L19.7 7.6L16.2 11.1M6.1 10.8L9.1 13.8M10.2 14.9L13.2 17.9M8.4 15.6L3.6 20.4"
      );
      lines(Category.CRYSTAL, "M7 3.5H17L21.5 9L12 21L2.5 9Z", "M2.5 9H21.5M9.4 9L12 3.5L14.6 9M9.4 9L12 21L14.6 9");
      lines(
         Category.MACRO,
         "M6.5 6.5H17.5V17.5H6.5ZM9 6.5V3.2M12 6.5V3.2M15 6.5V3.2M9 17.5V20.8M12 17.5V20.8M15 17.5V20.8M6.5 9H3.2M6.5 12H3.2M6.5 15H3.2M17.5 9H20.8M17.5 12H20.8M17.5 15H20.8",
         "M12.9 8.6L10.2 12.4H13.8L11.1 15.8"
      );
      lines(Category.MOVEMENT, "M13 4.5L20.5 12L13 19.5M7.5 4.5L15 12L7.5 19.5", "M2.5 8H7M2.5 12H10M2.5 16H7");
      lines(
         Category.BARITONE,
         "M17 2.8C19.8 2.8 21.6 4.9 21.6 7.4C21.6 10.6 17 14.4 17 14.4C17 14.4 12.4 10.6 12.4 7.4C12.4 4.9 14.2 2.8 17 2.8Z",
         "M17 5.9L18.6 7.5L17 9.1L15.4 7.5ZM14 20.6H16.4C19 20.6 19 17.4 16.4 17.4H7.4C4.8 17.4 4.8 13.8 7.4 13.8H10M10.6 20.6H7.6M4.8 20.6H2.6"
      );
      lines(
         Category.MINIGAMES,
         "M7.6 7H16.4C20 7 21.6 11 21.6 15C21.6 18.2 19.3 19 17.6 17.2L15.6 15.2H8.4L6.4 17.2C4.7 19 2.4 18.2 2.4 15C2.4 11 4 7 7.6 7Z",
         "M8 8.9V12.7M6.1 10.8H9.9M17.6 8.6L18.8 9.8L17.6 11L16.4 9.8ZM15 10.8L16.2 12L15 13.2L13.8 12Z"
      );
      lines(Category.WORLD, "M12 2.5L20.5 7.2V16.8L12 21.5L3.5 16.8V7.2Z", "M3.5 7.2L12 12L20.5 7.2M12 12V21.5");
      lines(
         Category.RENDER,
         "M2 12C5 7.2 8.5 5 12 5C15.5 5 19 7.2 22 12C19 16.8 15.5 19 12 19C8.5 19 5 16.8 2 12Z",
         "M12 8.4C14 8.4 15.6 10 15.6 12C15.6 14 14 15.6 12 15.6C10 15.6 8.4 14 8.4 12C8.4 10 10 8.4 12 8.4ZM12 11.2V12.8"
      );
      lines(Category.HUD, "M3 8V3H8M16 3H21V8M21 16V21H16M8 21H3V16", "M12 7V10.4M12 13.6V17M7 12H10.4M13.6 12H17");
      lines(
         Category.ACTIVE, "M7.2 6.2C5.2 7.6 4 9.9 4 12.5C4 17 7.6 20.5 12 20.5C16.4 20.5 20 17 20 12.5C20 9.9 18.8 7.6 16.8 6.2", "M12 3V11.6"
      );
      lines(
         Category.CLIENT,
         "M3.5 6H11.2M15.8 6H20.5M3.5 12H6.7M11.3 12H20.5M3.5 18H12.7M17.3 18H20.5",
         "M13.5 3.7L15.8 6L13.5 8.3L11.2 6ZM9 9.7L11.3 12L9 14.3L6.7 12ZM15 15.7L17.3 18L15 20.3L12.7 18Z"
      );
   }
}
