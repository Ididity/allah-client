package methodclient.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;

/** Liest die Seitenleiste des Scoreboards aus, so wie sie im Spiel steht. */
public final class Scores {
   private static final Minecraft mc = Minecraft.getInstance();

   private Scores() {
   }

   /** Eine Zeile der Seitenleiste: Schlüssel (bleibt gleich, auch wenn sich die Zahl ändert), Text und die Zahl dahinter. */
   public record Line(String key, String text, double value) {
   }

   /** Der Titel oben über der Seitenleiste, oder leer. */
   public static String title() {
      Objective o = sidebar();
      return o == null ? "" : o.getDisplayName().getString();
   }

   private static Objective sidebar() {
      if (mc.level == null) {
         return null;
      }

      Scoreboard s = mc.level.getScoreboard();
      return s.getDisplayObjective(DisplaySlot.SIDEBAR);
   }

   /** Alle Zeilen der Seitenleiste von oben nach unten (höchste Zahl oben, wie Vanilla). */
   public static List<Line> lines() {
      List<Line> out = new ArrayList<>();
      Objective o = sidebar();
      if (o == null) {
         return out;
      }

      List<PlayerScoreEntry> entries = new ArrayList<>(mc.level.getScoreboard().listPlayerScores(o));
      entries.removeIf(PlayerScoreEntry::isHidden);
      entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
      int top = Math.min(entries.size(), 15);

      for (int i = 0; i < top; i++) {
         PlayerScoreEntry e = entries.get(i);
         String text = e.ownerName().getString();
         out.add(new Line(e.owner(), text, pickNumber(text, e.value())));
      }

      return out;
   }

   /** Die Zahl, die eine Zeile gerade zeigt: eine Zahl im Text, sonst die Zahl in der Spalte rechts. */
   private static double pickNumber(String text, int column) {
      double inText = number(text);
      return Double.isNaN(inText) ? column : inText;
   }

   /** Findet die erste Zahl in einem Text, auch mit Tausenderpunkten/Kommas und k/m/b dahinter. Sonst NaN. */
   public static double number(String s) {
      if (s == null) {
         return Double.NaN;
      }

      s = s.replace('\u00a0', ' ');
      int i = 0;
      int n = s.length();

      while (i < n) {
         char c = s.charAt(i);
         if (c >= '0' && c <= '9') {
            int start = i;
            boolean dot = false;
            boolean comma = false;

            while (i < n) {
               char d = s.charAt(i);
               if (d >= '0' && d <= '9') {
                  i++;
               } else if (d == '.' && i + 1 < n && Character.isDigit(s.charAt(i + 1))) {
                  dot = true;
                  i++;
               } else if (d == ',' && i + 1 < n && Character.isDigit(s.charAt(i + 1))) {
                  comma = true;
                  i++;
               } else {
                  break;
               }
            }

            String raw = s.substring(start, i);
            long dots = raw.chars().filter(ch -> ch == '.').count();
            long commas = raw.chars().filter(ch -> ch == ',').count();
            // Tausendertrennung weg; das letzte Trennzeichen kann das Dezimalzeichen sein
            String clean;
            if (dot && comma) {
               clean = raw.lastIndexOf(',') > raw.lastIndexOf('.') ? raw.replace(".", "").replace(',', '.') : raw.replace(",", "");
            } else if (comma) {
               // mehrere Kommas, oder genau 3 Stellen dahinter: Tausendertrennung; sonst Dezimalkomma
               clean = commas > 1 || raw.matches(".*,\\d{3}$") ? raw.replace(",", "") : raw.replace(',', '.');
            } else if (dot) {
               // mehrere Punkte: Tausendertrennung; ein Punkt: Dezimalpunkt
               clean = dots > 1 ? raw.replace(".", "") : raw;
            } else {
               clean = raw;
            }

            double v;

            try {
               v = Double.parseDouble(clean);
            } catch (NumberFormatException var12) {
               continue;
            }

            double mult = i < n ? suffix(s.charAt(i)) : 1.0;
            return v * mult;
         }

         i++;
      }

      return Double.NaN;
   }

   private static double suffix(char c) {
      return switch (Character.toLowerCase(c)) {
         case 'k' -> 1000.0;
         case 'm' -> 1000000.0;
         case 'b' -> 1000000000.0;
         default -> 1.0;
      };
   }

   /** Die aktuelle Zahl der Zeile mit diesem Schlüssel, oder von der Zeile an dieser Stelle, sonst NaN. */
   public static Scores.Line find(String key, int index) {
      List<Line> l = lines();

      for (Line line : l) {
         if (line.key().equals(key)) {
            return line;
         }
      }

      return index >= 0 && index < l.size() ? l.get(index) : null;
   }
}
