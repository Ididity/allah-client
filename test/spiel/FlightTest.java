package methodclient.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Prüft die Regeln vom Falkenflug ohne Minecraft: Ist jede Strecke zu schaffen, zählen die Punkte richtig, und spielt es sich bei jeder Bildrate gleich?
 * javac -d out src/main/java/methodclient/gui/Flight.java test/spiel/FlightTest.java && java -cp out methodclient.gui.FlightTest
 */
public final class FlightTest {
   private static final int TICKS = 60;
   private static int bad;

   private static void check(boolean ok, String what) {
      System.out.println((ok ? "OK   " : "FAIL ") + what);
      bad += ok ? 0 : 1;
   }

   /** Ein Zustand auf dem Weg: wie hoch, wie schnell, seit wann kein Schlag mehr, und woher. */
   private record Node(double y, double vy, int since, boolean flap, Node from) {
   }

   /**
    * Sucht einen Weg durch die ersten so viele Säulen, mit höchstens acht Schlägen pro Sekunde. In jedem Sechzigstel: alles, was noch lebt, einmal mit und
    * einmal ohne Schlag. Heraus kommt, in welchem Sechzigstel man schlagen muss. null: diese Strecke geht nicht.
    */
   private static boolean[] way(long seed, int many) {
      Flight f = new Flight(new Random(seed));
      List<Flight.Column> l = new ArrayList<>();
      for (int i = 0; i < many + 3; i++) {
         l.add(f.next(l.isEmpty() ? null : l.get(l.size() - 1)));
      }

      // Die erste Säule entsteht beim ersten Schritt, der ist da schon geflogen
      double way = -104.0 * Flight.STEP;
      int score = 0;
      Map<Integer, Node> now = new HashMap<>();
      now.put(0, new Node(Flight.START_Y, 0.0, 99, false, null));
      int tick = 0;
      while (score < many) {
         Map<Integer, Node> next = new HashMap<>();
         double[] ways = new double[4];
         for (int k = 0; k < 4; k++) {
            way += (104.0 + Math.min(46.0, score * 0.9)) * Flight.STEP;
            ways[k] = way;
            if (l.get(score).x - way + Flight.WIDE / 2.0F < Flight.START_X) {
               score++;
            }
         }

         for (Node n : now.values()) {
            for (int c = tick == 0 ? 1 : 0; c < (n.since >= 8 ? 2 : 1); c++) {
               double y = n.y, vy = c == 1 ? -Flight.FLAP : n.vy;
               boolean ok = true;
               for (int k = 0; k < 4 && ok; k++) {
                  vy = Math.min(Flight.SINK, vy + Flight.GRAVITY * Flight.STEP);
                  y = Math.max(y + vy * Flight.STEP, Flight.R);
                  ok = y + Flight.R < Flight.FLOOR;
                  for (int i = Math.max(0, score - 1); i <= score + 1 && ok; i++) {
                     Flight.Column q = l.get(i);
                     double x = q.x - ways[k];
                     // Etwas strenger als das Spiel
                     ok = x - Flight.LIP > Flight.START_X + Flight.R + 0.5 || x + Flight.WIDE + Flight.LIP < Flight.START_X - Flight.R - 0.5 || y - Flight.R > q.top() + 0.5 && y + Flight.R < q.low() - 0.5;
                  }
               }

               if (ok) {
                  int since = c == 1 ? 1 : n.since + 1;
                  next.putIfAbsent((int)(y / 2.0) * 32 + Math.min(31, since), new Node(y, vy, since, c == 1, n));
               }
            }
         }

         if (next.isEmpty()) {
            return null;
         }

         now = next;
         tick++;
      }

      boolean[] o = new boolean[tick];
      for (Node n = now.values().iterator().next(); n.from != null; n = n.from) {
         o[--tick] = n.flap;
      }

      return o;
   }

   /** Spielt diese Schläge im echten Spiel nach. */
   private static int play(long seed, boolean[] flaps) {
      Flight f = new Flight(new Random(seed));
      for (boolean b : flaps) {
         if (b) {
            f.flap();
         }

         for (int k = 0; k < 4; k++) {
            f.advance(Flight.STEP);
         }
      }

      return f.phase == Flight.Phase.FLIES ? f.score : -1 - f.score;
   }

   /** Ein Mensch, der einfach auf die nächste Lücke zielt und mal zu früh, mal zu spät drückt. */
   private static int human(long seed, double miss) {
      Flight f = new Flight(new Random(seed));
      Random r = new Random(seed * 31 + 7);
      f.flap();
      double wait = 0.0, early = 0.0;
      while (f.phase == Flight.Phase.FLIES && f.score < 300) {
         Flight.Column next = f.columns.stream().filter(c -> f.x(c) + Flight.WIDE + Flight.LIP > f.x() - Flight.R).findFirst().orElse(null);
         double aim = next == null ? 140.0 : next.mid + Math.min(18.0, next.gap * 0.2);
         wait -= 1.0 / 60.0;
         if (wait <= 0.0 && f.y() + f.vy() * early > aim) {
            f.flap();
            wait = 0.13;
            early = r.nextGaussian() * miss;
         }

         f.advance(1.0 / 60.0);
      }

      return f.score;
   }

   public static void main(String[] a) {
      int many = 160, runs = 48;
      int[] got = IntStream.range(0, runs).parallel().map(i -> {
         boolean[] w = way(i, many);
         return w == null ? -999 : play(i, w);
      }).toArray();
      check(Arrays.stream(got).noneMatch(g -> g == -999), runs + " Strecken mit je " + many + " Säulen sind alle zu schaffen, mit höchstens acht Schlägen pro Sekunde");
      check(Arrays.stream(got).allMatch(g -> g == many), "im echten Spiel nachgespielt kommen genau " + many + " Punkte heraus, kleinster Wert " + Arrays.stream(got).min().getAsInt());

      for (double miss : new double[]{0.02, 0.05, 0.08}) {
         int[] s = IntStream.range(0, 2000).parallel().map(i -> human(i, miss)).sorted().toArray();
         System.out.printf(Locale.ROOT, "     wer im Schnitt %.0f ms danebendrückt, schafft meistens %d Punkte (jeder Zehnte weniger als %d, jeder Zehnte mehr als %d)%n", miss * 1000, s[1000], s[200], s[1800]);
      }

      // Dieselben Tastendrücke zu denselben Zeiten, aber ganz andere Bildlängen: er muss immer an derselben Stelle sein
      boolean[] w = way(5, 12);
      double off = 0.0;
      for (int per : new int[]{1, 2, 4, 8, 12}) {
         Flight f = new Flight(new Random(5)), g = new Flight(new Random(5));
         for (int t = 0; t + 24 < w.length * 4; t += 24) {
            // Alle 0,1 Sekunden ein Schlag oder keiner
            if (w[t / 4] || w[t / 4 + 1] || w[t / 4 + 2] || w[t / 4 + 3] || w[t / 4 + 4] || w[t / 4 + 5]) {
               f.flap();
               g.flap();
            }

            for (int k = 0; k < 24; k++) {
               f.advance(Flight.STEP);
            }

            for (int k = 0; k < 24; k += per) {
               g.advance(Flight.STEP * per);
            }

            off = Math.max(off, Math.abs(f.y() - g.y()) + Math.abs(f.way() - g.way()) + Math.abs(f.score - g.score));
         }
      }

      check(off < 0.01, String.format(Locale.ROOT, "mit 20 bis 240 Bildern pro Sekunde derselbe Flug, größter Unterschied %.4f", off));

      Flight f = new Flight(new Random(3));
      f.advance(5.0);
      check(f.phase == Flight.Phase.WAITS && f.score == 0 && f.columns.isEmpty(), "wartet, bis man flattert");
      f.flap();
      double t = 0.0;
      while (f.phase != Flight.Phase.OVER && t < 10.0) {
         f.advance(0.01);
         t += 0.01;
      }

      check(t < 1.6 && f.score == 0 && f.y() == Flight.FLOOR - Flight.R, String.format(Locale.ROOT, "ohne Flattern liegt er nach %.2f s im Sand", t));
      check(!f.flap() && f.phase == Flight.Phase.OVER, "danach flattert nichts mehr");
      f.reset();
      check(f.phase == Flight.Phase.WAITS && f.columns.isEmpty() && f.x() == Flight.START_X, "neue Runde fängt von vorne an");
      f.flap();
      for (t = 0.0; f.phase == Flight.Phase.FLIES && t < 20.0; t += 0.05) {
         f.flap();
         f.advance(0.05);
      }

      check(f.score == 0 && t > 2.0 && f.y() < 40.0F, String.format(Locale.ROOT, "wer nur hochfliegt, prallt nach %.2f s gegen die erste Säule", t));

      float top = 999.0F, floor = 0.0F, tight = 999.0F, far = 0.0F;
      for (int i = 0; i < 500; i++) {
         Flight g = new Flight(new Random(i));
         Flight.Column last = null;
         for (int n = 0; n < 200; n++) {
            Flight.Column c = g.next(last);
            top = Math.min(top, c.top());
            floor = Math.max(floor, c.low());
            tight = Math.min(tight, c.gap);
            far = last == null ? far : Math.max(far, Math.abs(c.mid - last.mid));
            last = c;
         }
      }

      check(top >= 25.9F && floor <= Flight.FLOOR - 21.9F, "Lücken bleiben im Feld: oberste Kante " + top + ", unterste " + floor);
      check(tight == 74.0F && far <= 95.01F, "engste Lücke " + tight + ", größter Sprung zur nächsten " + far);
      System.out.println("ENDE Fehler=" + bad);
      System.exit(bad);
   }
}
