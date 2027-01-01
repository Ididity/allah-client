package methclient.ai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Zahlen und Zeiten, als Ziffern oder als Wort, auf Deutsch und Englisch. Dazu ein kleiner Taschenrechner. */
final class Numbers {
   private static final Map<String, Double> WORDS = new HashMap<>();

   static {
      String[] de = "null ein zwei drei vier funf sechs sieben acht neun zehn elf zwolf dreizehn vierzehn funfzehn sechzehn siebzehn achtzehn neunzehn".split(" ");
      String[] en = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(" ");
      for (int i = 0; i < 20; i++) {
         WORDS.put(de[i], (double)i);
         WORDS.put(en[i], (double)i);
      }

      String[] ten = "zwanzig dreissig vierzig funfzig sechzig siebzig achtzig neunzig".split(" "), tens = "twenty thirty forty fifty sixty seventy eighty ninety".split(" ");
      for (int i = 0; i < 8; i++) {
         WORDS.put(ten[i], i * 10.0 + 20.0);
         WORDS.put(tens[i], i * 10.0 + 20.0);
         for (int k = 1; k < 10; k++) {
            WORDS.put(de[k] + "und" + ten[i], i * 10.0 + 20.0 + k);
         }
      }

      for (String s : "eins eine einen einem einer a an".split(" ")) {
         WORDS.put(s, 1.0);
      }

      WORDS.put("zwo", 2.0);
      WORDS.put("hundert", 100.0);
      WORDS.put("einhundert", 100.0);
      WORDS.put("zweihundert", 200.0);
      WORDS.put("funfhundert", 500.0);
      WORDS.put("hundred", 100.0);
      WORDS.put("tausend", 1000.0);
      WORDS.put("thousand", 1000.0);
      WORDS.put("dutzend", 12.0);
      WORDS.put("dozen", 12.0);
      WORDS.put("halb", 0.5);
      WORDS.put("halbe", 0.5);
      WORDS.put("halben", 0.5);
      WORDS.put("half", 0.5);
      WORDS.put("paar", 3.0);
      WORDS.put("few", 3.0);
      WORDS.put("anderthalb", 1.5);
      WORDS.put("stack", 64.0);
   }

   private Numbers() {
   }

   private static String word(List<Grammar.Tok> w, int i) {
      return i < w.size() ? w.get(i).w() : "";
   }

   /** Eine einzelne Zahl. null: das ist keine. */
   static Double parse(String s) {
      if (s.matches("[-+]?\\d+([.,]\\d+)?")) {
         return Double.parseDouble(s.replace(',', '.'));
      }

      return WORDS.get(s);
   }

   static List<Grammar.Hit> number(List<Grammar.Tok> w, int i) {
      List<Grammar.Hit> l = new ArrayList<>();
      int p = i;
      double sign = 1.0;
      if (word(w, p).equals("minus") || word(w, p).equals("-")) {
         sign = -1.0;
         p++;
      }

      Double a = parse(word(w, p));
      if (a == null) {
         return l;
      }

      p++;
      String next = word(w, p);
      // Zwei Stacks, 3 dutzend, fünf hundert, 10k
      if (next.equals("stack") || next.equals("stacks") || next.equals("stapel")) {
         l.add(new Grammar.Hit(sign * a * 64.0, p + 1 - i));
      } else if ((next.equals("k") || next.equals("tausend") || next.equals("thousand")) && a < 1000.0) {
         l.add(new Grammar.Hit(sign * a * 1000.0, p + 1 - i));
      } else if ((next.equals("hundert") || next.equals("hundred")) && a < 20.0) {
         l.add(new Grammar.Hit(sign * a * 100.0, p + 1 - i));
      } else if (next.equals("paar") || next.equals("dutzend") || next.equals("dozen") || next.equals("few") || next.equals("halben") || next.equals("halbe") || next.equals("halb")) {
         l.add(new Grammar.Hit(sign * (a == 1.0 ? WORDS.get(next) : a * WORDS.get(next)), p + 1 - i));
      }

      l.add(new Grammar.Hit(sign * a, p - i));
      return l;
   }

   /** Ganze Zahlen für Koordinaten. Ein und eine zählen hier nicht. */
   static List<Grammar.Hit> whole(List<Grammar.Tok> w, int i) {
      String s = word(w, i);
      if (s.equals("ein") || s.equals("eine") || s.equals("a") || s.equals("an")) {
         return List.of();
      }

      List<Grammar.Hit> l = new ArrayList<>();
      for (Grammar.Hit h : number(w, i)) {
         double v = (Double)h.value();
         l.add(new Grammar.Hit((double)Math.round(v), h.words()));
      }

      return l;
   }

   private static double unit(String s) {
      if (s.startsWith("sekunde") || s.startsWith("second") || s.equals("sek") || s.equals("sec") || s.equals("secs") || s.equals("s")) {
         return 1.0;
      } else if (s.startsWith("minute") || s.equals("min") || s.equals("mins") || s.equals("m")) {
         return 60.0;
      } else if (s.startsWith("stunde") || s.startsWith("hour") || s.equals("std") || s.equals("h")) {
         return 3600.0;
      } else if (s.startsWith("tick")) {
         return 0.05;
      } else {
         return 0.0;
      }
   }

   /** Eine Dauer in Sekunden: 5 minuten, 1 stunde und 30 minuten, 90s. */
   static List<Grammar.Hit> time(List<Grammar.Tok> w, int i) {
      double all = 0.0;
      int p = i, end = i;
      while (p < w.size()) {
         String s = word(w, p);
         if (s.matches("viertelstunde\\w*")) {
            all += 900.0;
            end = ++p;
            continue;
         }

         boolean quarter = s.equals("einer") || s.equals("eine") || s.equals("ner") || s.equals("ne");
         if (quarter && word(w, p + 1).startsWith("viertelstunde")) {
            p++;
            continue;
         }

         Grammar.Hit best = null;
         double u = 0.0;
         for (Grammar.Hit h : number(w, p)) {
            u = unit(word(w, p + h.words()));
            if (u > 0.0) {
               best = h;
               break;
            }
         }

         if (best == null) {
            break;
         }

         all += (Double)best.value() * u;
         p += best.words() + 1;
         end = p;
         if (word(w, p).equals("und") || word(w, p).equals("and")) {
            p++;
         }
      }

      return end == i || all <= 0.0 ? List.of() : List.of(new Grammar.Hit(all, end - i));
   }

   // ---------------------------------------------------------------- Rechnen

   /** Rechnet etwas wie (64*9+12)/2 aus. null: das ist keine Rechnung. */
   static Double calc(String s) {
      String t = Wish.fold(s).replaceAll("\\bmal\\b|\\btimes\\b|×|·", "*").replaceAll("\\bplus\\b", "+").replaceAll("\\bminus\\b|–", "-").replaceAll("\\bgeteilt durch\\b|\\bdurch\\b|\\bdivided by\\b|÷", "/").replaceAll("\\bhoch\\b", "^")
         .replaceAll("\\bprozent von\\b|\\bpercent of\\b|% von|% of", "/100*").replaceAll("[?=\\s]+$", "").replaceAll("(\\d),(\\d)", "$1.$2");
      t = t.replaceAll("(?<=\\d)\\s*x\\s*(?=\\d)", "*");
      StringBuilder b = new StringBuilder();
      for (String p : t.split("\\s+")) {
         Double v = p.matches("[a-z]+") ? WORDS.get(p) : null;
         b.append(v == null ? p : String.valueOf(v));
      }

      t = b.toString();
      if (!t.matches("[-+*/^().0-9]+") || !t.matches(".*\\d[)]*[-+*/^].*\\d.*")) {
         return null;
      }

      int[] at = new int[1];
      try {
         double v = sum(t, at);
         return at[0] == t.length() && !Double.isNaN(v) && !Double.isInfinite(v) ? v : null;
      } catch (RuntimeException e) {
         return null;
      }
   }

   private static double sum(String s, int[] at) {
      double v = product(s, at);
      while (at[0] < s.length() && (s.charAt(at[0]) == '+' || s.charAt(at[0]) == '-')) {
         boolean plus = s.charAt(at[0]++) == '+';
         double o = product(s, at);
         v += plus ? o : -o;
      }

      return v;
   }

   private static double product(String s, int[] at) {
      double v = power(s, at);
      while (at[0] < s.length() && (s.charAt(at[0]) == '*' || s.charAt(at[0]) == '/')) {
         boolean times = s.charAt(at[0]++) == '*';
         double o = power(s, at);
         v = times ? v * o : v / o;
      }

      return v;
   }

   private static double power(String s, int[] at) {
      double v = single(s, at);
      if (at[0] < s.length() && s.charAt(at[0]) == '^') {
         at[0]++;
         v = Math.pow(v, power(s, at));
      }

      return v;
   }

   private static double single(String s, int[] at) {
      if (s.charAt(at[0]) == '-') {
         at[0]++;
         return -single(s, at);
      }

      if (s.charAt(at[0]) == '(') {
         at[0]++;
         double v = sum(s, at);
         if (s.charAt(at[0]++) != ')') {
            throw new IllegalArgumentException();
         }

         return v;
      }

      int a = at[0];
      while (at[0] < s.length() && (Character.isDigit(s.charAt(at[0])) || s.charAt(at[0]) == '.')) {
         at[0]++;
      }

      return Double.parseDouble(s.substring(a, at[0]));
   }
}
