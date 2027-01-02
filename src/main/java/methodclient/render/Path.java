package methodclient.render;

import java.util.ArrayList;
import java.util.List;

public final class Path {
   public final List<float[][]> lines = new ArrayList<>();
   private final List<float[]> cur = new ArrayList<>();

   public static Path of(String d) {
      Path p = new Path();
      List<Float> n = new ArrayList<>();
      float x = 0.0F;
      float y = 0.0F;
      float sx = 0.0F;
      float sy = 0.0F;
      int i = 0;
      char cmd = ' ';

      while (i < d.length()) {
         char c = d.charAt(i);
         if (Character.isLetter(c)) {
            cmd = c;
            i++;
            n.clear();
            if (cmd == 'Z') {
               p.cur.add(new float[]{sx, sy});
               x = sx;
               y = sy;
            }
         } else if (c != ' ' && c != ',') {
            int j = i + 1;

            while (j < d.length() && (Character.isDigit(d.charAt(j)) || d.charAt(j) == '.')) {
               j++;
            }

            n.add(Float.parseFloat(d.substring(i, j)));
            i = j;
            int need = cmd == 'C' ? 6 : (cmd != 'H' && cmd != 'V' ? 2 : 1);
            if (n.size() >= need) {
               switch (cmd) {
                  case 'H':
                     x = n.get(0);
                     p.cur.add(new float[]{x, y});
                     break;
                  case 'L':
                     x = n.get(0);
                     y = n.get(1);
                     p.cur.add(new float[]{x, y});
                     break;
                  case 'M':
                     p.end();
                     x = sx = n.get(0);
                     y = sy = n.get(1);
                     p.cur.add(new float[]{x, y});
                     cmd = 'L';
                     break;
                  case 'V':
                     y = n.get(0);
                     p.cur.add(new float[]{x, y});
                     break;
                  default:
                     p.curve(x, y, n.get(0), n.get(1), n.get(2), n.get(3), n.get(4), n.get(5), 10);
                     x = n.get(4);
                     y = n.get(5);
               }

               n.clear();
            }
         } else {
            i++;
         }
      }

      p.end();
      return p;
   }

   private void end() {
      if (this.cur.size() > 1) {
         this.lines.add(this.cur.toArray(new float[0][]));
      }

      this.cur.clear();
   }

   private void curve(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int steps) {
      for (int i = 1; i <= steps; i++) {
         float t = (float)i / steps;
         float u = 1.0F - t;
         float a = u * u * u;
         float b = 3.0F * u * u * t;
         float c = 3.0F * u * t * t;
         float d = t * t * t;
         this.cur.add(new float[]{a * x0 + b * x1 + c * x2 + d * x3, a * y0 + b * y1 + c * y2 + d * y3});
      }
   }

   public static float[][] at(float[][] l, float x, float y, float sx, float sy) {
      float[][] o = new float[l.length][];

      for (int i = 0; i < l.length; i++) {
         o[i] = new float[]{x + l[i][0] * sx, y + l[i][1] * sy};
      }

      return o;
   }
}
