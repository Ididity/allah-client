package methclient.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Erkennt, ob jemand Module an- oder ausschalten will, und welche. Das entscheidet der Client selbst, ein Sprachmodell rät dabei zu oft. */
public final class Wish {
   /** Steht für alle Module. */
   public static final String ALL = "*";
   private static final Set<String> ON = Set.of("an", "on", "anmachen", "einschalten", "anschalten", "anstellen", "anmach", "aktivier", "aktiviere", "aktivieren", "aktiviert", "enable", "activate", "starte", "starten", "start");
   private static final Set<String> OFF = Set.of("aus", "off", "ausmachen", "ausschalten", "abschalten", "ausstellen", "abstellen", "ausmach", "deaktivier", "deaktiviere", "deaktivieren", "deaktiviert", "disable", "deactivate", "stoppe", "stoppen", "stopp", "stop");
   /** So fangen Bitten an. */
   private static final String[] VERBS = {"mach", "schalt", "stell", "dreh", "aktivier", "deaktivier", "turn", "switch", "enable", "disable", "activate", "deactivate", "start", "stopp", "stop", "anmach", "ausmach", "anschalt", "ausschalt", "einschalt", "abschalt", "put", "set"};
   /** So fangen Fragen an, die nur eine Antwort wollen. */
   private static final Set<String> ASKS = Set.of("was", "wie", "warum", "wieso", "weshalb", "wann", "wo", "wer", "wozu", "welche", "welcher", "welches", "welchen", "wofur", "ist", "sind", "war", "hat", "wenn", "falls", "soll", "sollte", "sollen", "lohnt", "darf", "muss",
      "what", "how", "why", "when", "where", "who", "which", "is", "are", "does", "do", "should", "if", "whats");
   private static final Set<String> NOT = Set.of("nicht", "nie", "niemals", "not", "dont", "never", "kein", "keine", "keinen", "ohne");
   private static final Set<String> FILL = Set.of("bitte", "mal", "und", "auch", "please", "and", "too", "also", "jetzt", "now", "wieder", "again", "schnell", "sofort", "kurz", "doch", "einfach", "den", "die", "das", "der", "the", "mir", "me", "hey", "ok", "okay", "ja", "yes", "mein", "meine", "my", "dann", "noch", "modul", "module");

   private Wish() {
   }

   static String fold(String s) {
      return s.toLowerCase(Locale.ROOT).replace('ä', 'a').replace('ö', 'o').replace('ü', 'u').replace("ß", "ss").replace('é', 'e').replace("'", "").replace("’", "");
   }

   static String key(String s) {
      return fold(s).replaceAll("[^\\p{L}\\p{N}]+", "");
   }

   private static final Set<String> TELLS = Set.of("ich", "hab", "habe", "hat", "haben", "hatte", "wir", "er", "sie", "i", "ive", "have", "has", "had", "got", "we", "he", "she", "they");
   private static final Set<String> POLITE = Set.of("kannst", "konntest", "wurdest", "du", "can", "could", "would", "you", "will", "want", "mochte", "to");

   /** Ein Wort, das kein Name ist und auch sonst nichts Bekanntes. */
   private record Word(String text) {
   }

   /** Ein Stück der Bitte. on ist null, wenn dabei gar nicht steht, ob an oder aus. */
   private record Part(Boolean on, List<String> names, List<String> words) {
   }

   private static List<String> words(String text) {
      List<String> w = new ArrayList<>();
      for (String t : fold(text).split("[^\\p{L}\\p{N}]+")) {
         if (!t.isEmpty()) {
            w.add(t);
         }
      }

      return w;
   }

   /** Fragen und alles mit einem Nein darin sind keine Bitte. */
   private static boolean other(List<String> w) {
      // Höfliche Anfänge überspringen, dann zählt das erste richtige Wort
      int first = 0;
      while (first < w.size() - 1 && FILL.contains(w.get(first))) first++;

      return ASKS.contains(w.get(first)) || w.stream().anyMatch(NOT::contains);
   }

   /** Der Name aus den n Wörtern ab a. Kleine Wörter am Rand gehören nicht dazu, die zählen nur, wenn er genau so heißt. */
   static String span(List<String> w, int a, int n, Map<String, String> keys) {
      String k = String.join("", w.subList(a, a + n));
      return n == 1 && (ON.contains(k) || OFF.contains(k)) ? null : small(w.get(a)) || small(w.get(a + n - 1)) ? keys.get(k) : near(k, keys);
   }

   /** Der Reihe nach: Namen (String), an und aus (Boolean) und unbekannte Wörter (Word). */
   private static List<Object> events(List<String> w, Collection<String> names) {
      Map<String, String> keys = new HashMap<>();
      for (String n : names) {
         keys.put(key(n), n);
      }

      return events(w, keys);
   }

   private static List<Object> events(List<String> w, Map<String, String> keys) {
      boolean two = w.stream().anyMatch(t -> t.startsWith("schalt") || t.startsWith("stell") || t.startsWith("dreh"));
      List<Object> events = new ArrayList<>();
      for (int a = 0; a < w.size(); ) {
         int n = Math.min(5, w.size() - a);
         String hit = null;
         for (; n > 0 && hit == null; n--) {
            hit = span(w, a, n, keys);
         }

         String t = w.get(a);
         if (hit != null) {
            events.add(hit);
            a += n + 1;
            continue;
         }

         boolean ends = a == w.size() - 1 || FILL.contains(w.get(a + 1));
         if (ON.contains(t) || two && t.equals("ein") && ends) {
            events.add(Boolean.TRUE);
         } else if (OFF.contains(t) || two && t.equals("ab") && ends) {
            events.add(Boolean.FALSE);
         } else if (t.equals("alles") || t.equals("alle") || t.equals("everything") || t.equals("all")) {
            events.add(ALL);
         } else if (!FILL.contains(t) && !verb(t)) {
            events.add(new Word(t));
         }

         a++;
      }

      return events;
   }

   /** Teilt auf, was zusammengehört: "Kill Aura aus und Fullbox an" oder "turn off Kill Aura and turn on Fullbox". */
   private static List<Part> parts(List<Object> events) {
      int name = -1, lastName = -1, turn = -1, lastTurn = -1;
      for (int i = 0; i < events.size(); i++) {
         if (events.get(i) instanceof Boolean) {
            turn = turn < 0 ? i : turn;
            lastTurn = i;
         } else if (events.get(i) instanceof String) {
            name = name < 0 ? i : name;
            lastName = i;
         }
      }

      // Steht das An oder Aus davor oder dahinter?
      boolean before = lastName < 0 ? turn == 0 : turn >= 0 && turn < name && lastTurn < lastName;
      List<Part> out = new ArrayList<>();
      List<String> names = new ArrayList<>(), words = new ArrayList<>();
      Boolean on = null;
      for (Object e : events) {
         if (e instanceof Boolean b) {
            if (!before || on != null) {
               out.add(new Part(before ? on : b, names, words));
            }

            on = b;
            names = new ArrayList<>();
            words = new ArrayList<>();
         } else if (e instanceof Word x) {
            words.add(x.text);
         } else {
            names.add((String)e);
         }
      }

      if (before ? on != null : !names.isEmpty() || !words.isEmpty()) {
         out.add(new Part(before ? on : null, names, words));
      }

      return out;
   }

   /** Welche Module an oder aus sollen, in der gesagten Reihenfolge. Leer: Es war keine Bitte zum Schalten. */
   public static Map<String, Boolean> read(String text, Collection<String> names) {
      Map<String, String> keys = new HashMap<>();
      for (String n : names) {
         keys.put(key(n), n);
      }

      return read(text, keys);
   }

   /** Mit mehreren Schreibweisen je Modul. */
   static Map<String, Boolean> read(String text, Map<String, String> names) {
      Map<String, Boolean> out = new LinkedHashMap<>();
      List<String> w = words(text);
      if (w.isEmpty() || w.size() > 40 || other(w)) {
         return out;
      }

      List<Part> parts = parts(events(w, names));
      int rest = 0;
      for (Part p : parts) {
         rest += p.words.size();
      }

      // Ohne Tätigkeitswort nur, wenn sonst kaum etwas gesagt wurde: "Kill Aura an"
      if (w.stream().noneMatch(Wish::verb) && rest > 1 && !clear(w, parts)) {
         return out;
      }

      Boolean last = null;
      for (Part p : parts) {
         if (p.on != null) {
            last = p.on;
            p.names.forEach(n -> out.put(n, p.on));
         } else if (last != null && w.stream().anyMatch(t -> t.equals("auch") || t.equals("too") || t.equals("also"))) {
            for (String n : p.names) {
               out.put(n, last);
            }
         }
      }

      // Alles auf einmal anschalten will niemand
      if (Boolean.TRUE.equals(out.get(ALL))) {
         out.remove(ALL);
      }

      return out;
   }

   /** Mehrere kurze Bitten hintereinander, nur einen Namen davon hat das Modell falsch verstanden: "Magiel Aura aus und Fullbox an". */
   private static boolean clear(List<String> w, List<Part> parts) {
      return parts.size() > 1 && w.size() < 13 && w.stream().noneMatch(TELLS::contains)
         && parts.stream().allMatch(p -> p.on != null && (p.names.isEmpty() ? !p.words.isEmpty() && p.words.size() < 4 : p.words.size() < 2));
   }

   private static boolean small(String t) {
      return ON.contains(t) || OFF.contains(t) || FILL.contains(t) || t.equals("ein") || t.equals("ab") || verb(t);
   }

   private static boolean verb(String t) {
      for (String v : VERBS) {
         if (t.startsWith(v)) {
            return true;
         }
      }

      return false;
   }

   /** Der Name selbst, oder bei langen Namen einer mit einem kleinen Hörfehler. */
   static String near(String k, Map<String, String> keys) {
      String hit = keys.get(k);
      if (hit != null || k.length() < 6) {
         return hit;
      }

      // Das Ende verschluckt: "Auto Tot" ist Auto Totem und nicht Auto Pot
      for (Map.Entry<String, String> e : keys.entrySet()) {
         if (e.getKey().startsWith(k) && e.getKey().length() - k.length() < 4) {
            if (hit != null) {
               return null;
            }

            hit = e.getValue();
         }
      }

      // Anders geschrieben, aber fast gleich gesprochen: voll Box, Fullbox
      return hit != null ? hit : (hit = nearest(k, keys, x -> x)) != null ? hit : nearest(sound(k), keys, Wish::sound);
   }

   /** Der ähnlichste Name. Passt ein zweiter fast genauso gut, lieber keiner: dann fragt der Client nach. */
   private static String nearest(String k, Map<String, String> keys, java.util.function.UnaryOperator<String> form) {
      int best = 9, second = 9;
      String hit = null;
      for (Map.Entry<String, String> e : keys.entrySet()) {
         if (e.getKey().length() >= 6) {
            int d = distance(form.apply(e.getKey()), k);
            if (d < best) {
               second = best;
               best = d;
               hit = e.getValue();
            } else if (d < second) {
               second = d;
            }
         }
      }

      return best < (k.length() < 10 ? 2 : 3) && second > (best == 0 ? 0 : best + 1) ? hit : null;
   }

   /** Schreibt gleich, was sich fast gleich anhört. */
   static String sound(String k) {
      String t = k.replace("ight", "ait").replace("ei", "ai").replace("ph", "f").replace("sch", "s").replace("sh", "s").replace("th", "t").replace("ck", "k").replace("qu", "kf").replace("x", "ks").replace("oo", "u").replace("ee", "i");
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < t.length(); i++) {
         char c = t.charAt(i);
         c = switch (c) {
            case 'v', 'w' -> 'f';
            case 'c', 'q', 'g' -> 'k';
            case 'z' -> 's';
            case 'd' -> 't';
            case 'b' -> 'p';
            case 'y', 'j' -> 'i';
            case 'o' -> 'u';
            default -> c;
         };
         if (b.isEmpty() || b.charAt(b.length() - 1) != c) {
            b.append(c);
         }
      }

      return b.toString();
   }

   /** Es klang nach einer Bitte, aber ein Name passt nicht richtig: Welches Modul war wohl gemeint? Leer, wenn auch das nicht klar ist. */
   public static Map<String, Boolean> guess(String text, Collection<String> names) {
      Map<String, Boolean> out = new LinkedHashMap<>();
      List<String> w = words(text);
      if (w.isEmpty() || w.size() > 12 || other(w)) {
         return out;
      }

      List<Part> parts = parts(events(w, names));
      if (parts.stream().anyMatch(p -> p.on == null)) {
         return out;
      }

      for (Part p : parts) {
         String hit = p.names.isEmpty() ? closest(p.words, names) : null;
         if (hit != null) {
            out.put(hit, p.on);
         }
      }

      return out;
   }

   /** War noch etwas zum Schalten dabei, das keinem Modul ähnlich ist? */
   public static boolean lost(String text, Collection<String> names) {
      List<String> w = words(text);
      return !w.isEmpty() && w.size() < 13 && !other(w)
         && parts(events(w, names)).stream().anyMatch(p -> p.on != null && p.names.isEmpty() && !p.words.isEmpty() && !POLITE.containsAll(p.words) && closest(p.words, names) == null);
   }

   private static String closest(List<String> words, Collection<String> names) {
      StringBuilder b = new StringBuilder();
      int n = 0;
      for (String t : words) {
         if (!POLITE.contains(t)) {
            b.append(t);
            n++;
         }
      }

      String a = sound(b.toString()), hit = null;
      if (n > 4 || a.length() < 5) {
         return null;
      }

      double best = 0.4, second = 1.0;
      for (String name : names) {
         String e = sound(key(name));
         if (e.length() < 4) {
            continue;
         }

         double d = steps(a, e) / (double)Math.max(a.length(), e.length());
         if (d < best) {
            second = best;
            best = d;
            hit = name;
         } else if (d < second) {
            second = d;
         }
      }

      return second > best + 0.02 ? hit : null;
   }

   /** Eine Bitte zum Schalten, zu der es nur kein Modul gibt: "Mach Magiel Aura aus". */
   public static boolean order(String text) {
      List<String> w = words(text);
      if (w.isEmpty() || w.size() > 9 || other(w) || text.strip().matches("(?s).*[,.;:!?].*\\S.*")) {
         return false;
      }

      int first = 0;
      while (first < w.size() - 1 && (FILL.contains(w.get(first)) || POLITE.contains(w.get(first)))) first++;

      List<Object> e = events(w, List.of());
      e.removeIf(x -> x instanceof Word o && POLITE.contains(o.text));
      String t = w.get(first), end = w.get(w.size() - 1);
      return (verb(t) && !t.startsWith("sto") && !t.startsWith("start") || verb(end) && (ON.contains(end) || OFF.contains(end)))
         && e.size() > 1 && (e.get(0) instanceof Boolean || e.get(e.size() - 1) instanceof Boolean);
   }

   /** Könnte eine Bitte zum Schalten gewesen sein. Dann wird die Antwort vom Modell vorher geprüft. */
   public static boolean maybe(String text) {
      List<String> w = words(text);
      if (w.isEmpty() || w.size() > 15 || other(w)) {
         return false;
      }

      // Im Deutschen steht das An oder Aus am Ende: "Erzähl mir was aus deinem Leben" ist keine Bitte
      String end = w.get(w.size() - 1);
      return w.size() < 10 && (ON.contains(end) || OFF.contains(end)) || w.stream().anyMatch(Wish::verb) && w.stream().anyMatch(t -> ON.contains(t) || OFF.contains(t));
   }

   private static final java.util.regex.Pattern CLAIM = java.util.regex.Pattern.compile(
      "\\b(ist|sind|wurde|wurden|habe|hab)\\b[^.!?]{0,60}\\b(an|aus|aktiviert|deaktiviert|(ein|aus|an|ab)geschaltet|(an|aus)gemacht)(?=\\s*([.,!?;:]|$|und\\b|fur dich\\b))"
         + "|\\b(is|are|has been|have been)\\b[^.!?]{0,40}\\b(on|off|enabled|disabled|activated|deactivated)(?=\\s*([.,!?;:]|$|and\\b|now\\b|for you\\b))"
         + "|\\bi(ve| have|ll| will)? ((just|now|already) )?(turn|turned|switch|switched|enable|enabled|disable|disabled|activate|activated|deactivate|deactivated)\\b");

   /** Behauptet das Modell, etwas geschaltet zu haben? Das kann es gar nicht. */
   public static boolean claims(String answer) {
      return CLAIM.matcher(fold(answer)).find();
   }

   private static final java.util.regex.Pattern MINE = java.util.regex.Pattern.compile(
      "\\b(ich (habe|hab)|(habe|hab) ich)\\b[^.!?]{0,60}\\b(aktiviert|deaktiviert|(ein|aus|an|ab)geschaltet|(an|aus)gemacht)\\b"
         + "|\\bi(ve| have)? ((just|now|already) )?(turned|switched|enabled|disabled|activated|deactivated)\\b");

   /** Sagt das Modell sogar, es selbst hätte etwas geschaltet? */
   public static boolean boasts(String answer) {
      return MINE.matcher(fold(answer)).find();
   }

   private static final Set<String> YES = Set.of("ja", "jo", "jap", "jup", "jawohl", "joa", "jah", "ya", "yah", "si", "claro", "oui", "genau", "klar", "richtig", "stimmt", "gerne", "yes", "yep", "yeah", "yup", "sure", "right", "correct", "exactly");

   /** Ist das einfach nur ein Ja? */
   public static boolean yes(String text) {
      String[] w = fold(text).strip().split("[^\\p{L}]+");
      return w.length > 0 && w.length < 5 && YES.contains(w[0]) && java.util.Arrays.stream(w).noneMatch(NOT::contains);
   }

   /** So viele Buchstaben unterscheiden sich. Über 2 zählt nicht mehr. */
   static int distance(String a, String b) {
      return Math.abs(a.length() - b.length()) > 2 ? 9 : steps(a, b);
   }

   private static int steps(String a, String b) {
      int[] row = new int[b.length() + 1];
      for (int j = 0; j < row.length; j++) {
         row[j] = j;
      }

      for (int i = 1; i <= a.length(); i++) {
         int old = row[0];
         row[0] = i;
         for (int j = 1; j < row.length; j++) {
            int c = Math.min(Math.min(row[j], row[j - 1]) + 1, old + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            old = row[j];
            row[j] = c;
         }
      }

      return row[b.length()];
   }
}
