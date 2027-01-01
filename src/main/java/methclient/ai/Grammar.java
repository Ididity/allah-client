package methclient.ai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kleine Muster für Sätze: {@code (geh|lauf) [zu] <x:int> <z:int>}. Runde Klammern: eins davon. Eckige: eins davon oder keins. Ein Stern am Wortende: egal, wie es weitergeht.
 * Spitze Klammern: hier steht etwas Bestimmtes, zum Beispiel eine Zahl oder ein Item. Höfliche und kleine Wörter dürfen überall dazwischen stehen.
 */
final class Grammar {
   /** Ein Wort vom Satz. w ist klein und ohne Umlaute, from und to zeigen auf das Original. */
   record Tok(String w, int from, int to) {
   }

   /** Ein Fund ab einer Stelle: was es ist und wie viele Wörter dazugehören. */
   record Hit(Object value, int words) {
   }

   /** Findet Dinge, deren Namen nur das Spiel kennt. */
   interface Finder {
      /** Alles von dieser Art, das ab Wort i steht, das Längste zuerst. */
      List<Hit> find(String kind, List<Tok> w, int i);
   }

   private static final Set<String> FILL = Set.copyOf(java.util.List.of(("bitte mal doch eben kurz gerade jetzt einfach schnell sofort hey ey yo ok okay also denn so methy mety meti methi metty please just now quickly mir mich uns me us kannst konntest wurdest du can could you would will "
      + "ich mochte dass das i want to der die den dem ein eine einen einem einer the a an my mein meine meinen meiner meinem dann then auch too also noch hier nun wieder again aber mit from bei und and los go ja yes na komm digga bro alter man").split(" ")));
   private static final Pattern WORD = Pattern.compile("(?<![\\p{L}\\p{N}])[-+]?\\d+(?:[.,]\\d+)?|\\d+(?:[.,]\\d+)?|[\\p{L}_]+[\\p{L}\\p{N}_]*(?:['’][\\p{L}]+)?|[/%=*+:^~()]|-(?=\\s|$)");

   private interface Node {
   }

   private record Lit(String[] words) implements Node {
   }

   private record Slot(String name, String kind) implements Node {
   }

   private record Group(List<List<Node>> ways, boolean optional) implements Node {
   }

   /** Was noch zu prüfen ist, als Kette. */
   private record Chain(Node head, Chain tail) {
   }

   private final Chain start;
   final String source;

   private Grammar(String source, List<Node> l) {
      this.source = source;
      this.start = chain(l, null);
   }

   private static Chain chain(List<Node> l, Chain tail) {
      for (int i = l.size() - 1; i >= 0; i--) {
         tail = new Chain(l.get(i), tail);
      }

      return tail;
   }

   // ---------------------------------------------------------------- Muster lesen

   static Grammar of(String s) {
      int[] at = new int[1];
      List<Node> l = seq(s, at, false).get(0);
      if (at[0] != s.length()) {
         throw new IllegalArgumentException("Klammer falsch: " + s);
      }

      return new Grammar(s, l);
   }

   private static List<List<Node>> seq(String s, int[] at, boolean group) {
      List<List<Node>> ways = new ArrayList<>();
      List<Node> now = new ArrayList<>();
      ways.add(now);
      while (at[0] < s.length()) {
         char c = s.charAt(at[0]);
         if (c == ' ') {
            at[0]++;
         } else if (c == ')' || c == ']') {
            break;
         } else if (c == '|') {
            if (!group) {
               throw new IllegalArgumentException("| geht nur in Klammern oder zwischen zwei Wörtern: " + s);
            }

            at[0]++;
            now = new ArrayList<>();
            ways.add(now);
         } else if (c == '(' || c == '[') {
            at[0]++;
            now.add(new Group(seq(s, at, true), c == '['));
            if (at[0] >= s.length() || s.charAt(at[0]) != (c == '(' ? ')' : ']')) {
               throw new IllegalArgumentException("Klammer fehlt: " + s);
            }

            at[0]++;
         } else if (c == '<') {
            int e = s.indexOf('>', at[0]);
            String[] p = s.substring(at[0] + 1, e).split(":");
            now.add(new Slot(p[0], p[1]));
            at[0] = e + 1;
         } else {
            int b = at[0];
            while (at[0] < s.length() && " ()[]<".indexOf(s.charAt(at[0])) < 0 && !(group && s.charAt(at[0]) == '|')) {
               at[0]++;
            }

            now.add(new Lit(Wish.fold(s.substring(b, at[0])).split("\\|")));
         }
      }

      return ways;
   }

   // ---------------------------------------------------------------- Satz zerlegen

   /** 100, 64, 200 und 100/64/200 sind drei Zahlen, 3,5 ist eine. */
   static String tidy(String s) {
      return s.replaceAll("(-?\\d+)\\s*[,;/]\\s*(-?\\d+)\\s*[,;/]\\s*(-?\\d+)", "$1 $2 $3").replaceAll("(\\d)[,;]\\s+(-?\\d)", "$1 $2");
   }

   static List<Tok> cut(String s) {
      List<Tok> l = new ArrayList<>();
      Matcher m = WORD.matcher(s);
      while (m.find()) {
         l.add(new Tok(Wish.fold(m.group()), m.start(), m.end()));
      }

      return l;
   }

   static boolean filler(String w) {
      return FILL.contains(w);
   }

   // ---------------------------------------------------------------- Vergleichen

   private static final class Run {
      final String raw;
      final List<Tok> w;
      final Finder find;
      final java.util.function.Predicate<Map<String, Object>> ok;
      final Map<String, Object> out = new HashMap<>();
      int steps;

      Run(String raw, List<Tok> w, Finder find, java.util.function.Predicate<Map<String, Object>> ok) {
         this.ok = ok;
         this.raw = raw;
         this.w = w;
         this.find = find;
      }

      boolean go(Chain c, int p) {
         if (++this.steps > 60000) {
            return false;
         }

         if (c == null) {
            while (p < this.w.size() && filler(this.w.get(p).w)) {
               p++;
            }

            return p == this.w.size() && this.ok.test(this.out);
         }

         if (c.head instanceof Group g) {
            for (List<Node> way : g.ways) {
               if (this.go(chain(way, c.tail), p)) {
                  return true;
               }
            }

            return g.optional && this.go(c.tail, p);
         }

         for (; p < this.w.size(); p++) {
            if (c.head instanceof Lit l) {
               if (same(l, this.w.get(p).w) && this.go(c.tail, p + 1)) {
                  return true;
               }
            } else if (c.head instanceof Slot s) {
               for (Hit h : this.slot(s.kind, p)) {
                  Object old = this.out.put(s.name, h.value);
                  if (this.go(c.tail, p + h.words)) {
                     return true;
                  }

                  if (old == null) {
                     this.out.remove(s.name);
                  } else {
                     this.out.put(s.name, old);
                  }
               }
            }

            if (!filler(this.w.get(p).w)) {
               return false;
            }
         }

         return false;
      }

      private static boolean same(Lit l, String w) {
         for (String x : l.words) {
            if (x.endsWith("*") ? w.startsWith(x.substring(0, x.length() - 1)) : w.equals(x)) {
               return true;
            }
         }

         return false;
      }

      private List<Hit> slot(String kind, int p) {
         switch (kind) {
            case "num":
               return Numbers.number(this.w, p);
            case "int":
               return Numbers.whole(this.w, p);
            case "time":
               return Numbers.time(this.w, p);
            case "text", "words": {
               // Der ganze Rest, und wenn danach noch etwas kommen muss, eben weniger
               List<Hit> l = new ArrayList<>();
               int most = kind.equals("words") ? Math.min(7, this.w.size() - p) : this.w.size() - p;
               for (int i = 1; i <= most; i++) {
                  int n = kind.equals("words") ? i : most + 1 - i;
                  l.add(new Hit(this.part(p, p + n), n));
               }

               return l;
            }
            case "word":
               return List.of(new Hit(this.part(p, p + 1), 1));
            default:
               return this.find.find(kind, this.w, p);
         }
      }

      private String part(int a, int b) {
         String s = this.raw.substring(this.w.get(a).from, b == this.w.size() ? this.raw.length() : this.w.get(b - 1).to).strip();
         return s.length() > 1 && "\"„“”'".indexOf(s.charAt(0)) >= 0 || s.length() > 1 && "\"“”'".indexOf(s.charAt(s.length() - 1)) >= 0 ? s.replaceAll("^[\"„“”']+|[\"“”']+$", "").strip() : s;
      }
   }

   /** Passt der ganze Satz? Dann steht hier, was in den spitzen Klammern war. Sonst null. ok darf einen Fund noch ablehnen, dann wird weitergesucht. */
   Map<String, Object> match(String raw, List<Tok> w, Finder find, java.util.function.Predicate<Map<String, Object>> ok) {
      Run r = new Run(raw, w, find, ok);
      return r.go(this.start, 0) ? r.out : null;
   }
}
