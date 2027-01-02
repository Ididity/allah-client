package methodclient.render;

/**
 * Rechnet mit Farben so, wie das Auge sie sieht (OKLCH): Helligkeit, Sattheit und Farbton getrennt. Damit wird aus einer einzigen gewählten Farbe alles
 * andere abgeleitet, und jede wirkt danach gleich hell, egal ob Orange, Blau oder Grün.
 */
public final class Hue {
   private Hue() {
   }

   private static double lin(int c) {
      double v = c / 255.0;
      return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
   }

   private static int gam(double c) {
      c = Math.max(0.0, Math.min(1.0, c));
      return (int)Math.round(255.0 * (c <= 0.0031308 ? 12.92 * c : 1.055 * Math.pow(c, 1.0 / 2.4) - 0.055));
   }

   /** Helligkeit 0 bis 1, Sattheit ab 0, Farbton in Bogenmaß. */
   public static double[] of(int rgb) {
      double r = lin(rgb >> 16 & 0xFF), g = lin(rgb >> 8 & 0xFF), b = lin(rgb & 0xFF);
      double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
      double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
      double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
      double light = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s;
      double x = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s;
      double y = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s;
      return new double[]{light, Math.hypot(x, y), Math.atan2(y, x)};
   }

   private static double[] linear(double light, double rich, double hue) {
      double x = rich * Math.cos(hue), y = rich * Math.sin(hue);
      double l = light + 0.3963377774 * x + 0.2158037573 * y, m = light - 0.1055613458 * x - 0.0638541728 * y, s = light - 0.0894841775 * x - 1.2914855480 * y;
      l = l * l * l;
      m = m * m * m;
      s = s * s * s;
      return new double[]{
         4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s, -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s, -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
      };
   }

   private static boolean fits(double[] c) {
      return c[0] > -0.0005 && c[1] > -0.0005 && c[2] > -0.0005 && c[0] < 1.0005 && c[1] < 1.0005 && c[2] < 1.0005;
   }

   /** Zurück zu Rot, Grün und Blau. Was der Bildschirm so satt nicht zeigen kann, wird nur blasser, Ton und Helligkeit bleiben. */
   public static int rgb(double light, double rich, double hue) {
      double[] c = linear(light, rich, hue);
      if (!fits(c)) {
         double lo = 0.0, hi = rich;

         for (int i = 0; i < 14; i++) {
            double q = (lo + hi) / 2.0;
            if (fits(linear(light, q, hue))) {
               lo = q;
            } else {
               hi = q;
            }
         }

         c = linear(light, lo, hue);
      }

      return 0xFF000000 | gam(c[0]) << 16 | gam(c[1]) << 8 | gam(c[2]);
   }

   /** Der Ton, in dem Eis gemischt ist. */
   private static final double ICE = of(0x4FC3F7)[2];

   /** Dreht eine Farbe, die für blaues Eis gemischt wurde, in den Ton von tint. Helligkeit und Sattheit bleiben, kleine Unterschiede im Ton auch. */
   public static int ice(int c, int tint) {
      double[] q = of(c), t = of(tint);
      double off = Math.IEEEremainder(q[2] - ICE, Math.PI * 2.0);
      // Warmes Licht im Eis wird einfach Licht im neuen Ton
      off = Math.abs(off) > 1.25 ? 0.0 : off * 0.35;
      return rgb(q[0], q[1] * 1.12 * Math.min(1.0, Math.max(0.0, t[1] - 0.008) / 0.05), t[2] + off);
   }

   /** Jeder Anteil mal k: dieselbe Farbe, nur dunkler. */
   public static int dark(int c, float k) {
      return c & 0xFF000000 | Math.round((c >> 16 & 0xFF) * k) << 16 | Math.round((c >> 8 & 0xFF) * k) << 8 | Math.round((c & 0xFF) * k);
   }
}
