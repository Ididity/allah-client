package allahclient.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** Das Gespräch: merkt sich, was gesagt wurde, fragt das Sprachmodell und reicht die Antwort Stück für Stück weiter. */
public final class Talk {
   public static final class Line {
      public final boolean mine;
      public final boolean voice;
      public final long start = System.currentTimeMillis();
      public volatile String text;
      public volatile boolean done;
      public volatile boolean failed;

      Line(boolean mine, boolean voice, String text, boolean done) {
         this.mine = mine;
         this.voice = voice;
         this.text = text;
         this.done = done;
      }
   }

   /** Was im Chat-Fenster steht. */
   public static final List<Line> LINES = new CopyOnWriteArrayList<>();
   /** Was das Modell als Verlauf bekommt. */
   private static final List<JsonObject> PAST = new ArrayList<>();
   /** So versteht das Modell Sprache am besten: erst die Aufnahme, dann genau dieser Satz. */
   private static final String HEAR = "Transcribe the following speech segment in %s. Only output the transcription, with no newlines.";
   /** Redet der Spieler wohl Deutsch? Ein kurzes "Ja" hält das Modell sonst gern für Russisch. */
   public static volatile java.util.function.BooleanSupplier expect = () -> false;
   private static volatile Thread worker;
   private static volatile HttpURLConnection open;
   /** Bekommt jeden fertigen Satz, zum Vorlesen. */
   public static volatile Consumer<String> speak = s -> {};
   /** Was der Client gleich selbst erledigt, zum Beispiel Module schalten. Gibt zurück, was er dazu sagt, sonst null. */
   public static volatile UnaryOperator<String> act = s -> null;
   /** Bei solchen Bitten behauptet das Modell gern etwas, das nicht stimmt. Dann kommt die Antwort erst, wenn check sie gesehen hat. */
   public static volatile java.util.function.Predicate<String> unsure = s -> false;
   /** Bekommt die Bitte und die Antwort und gibt zurück, was wirklich gesagt wird. */
   public static volatile java.util.function.BinaryOperator<String> check = (asked, answer) -> answer;
   /** Sieht jede andere Antwort am Schluss und hängt noch etwas an, wenn sie so nicht stehen bleiben darf. */
   public static volatile UnaryOperator<String> last = answer -> answer;
   /** Was zu einer Frage sicher stimmt, eine Zeile je Punkt. */
   public static volatile UnaryOperator<String> facts = s -> "";
   /** Was gerade im Spiel los ist. */
   public static volatile Supplier<String> scene = () -> "";
   /** Baut die Anweisung für das Modell. */
   public static volatile Supplier<String> role = () -> "";

   private Talk() {
   }

   public static boolean busy() {
      Thread t = worker;
      return t != null && t.isAlive();
   }

   public static void ask(String text) {
      if (!busy() && !text.isBlank()) {
         LINES.add(new Line(true, false, text.strip(), true));
         run(text.strip(), null, false, null);
      }
   }

   /** Eine Sprachaufnahme, 16 kHz, ein Kanal, 16 Bit. */
   public static void ask(short[] sound, int count) {
      if (!busy()) {
         Line me = new Line(true, true, "…", false);
         LINES.add(me);
         // Ein kurzes "Nein" versteht das Modell viel besser mit etwas Stille drumherum
         int front = count < 40000 ? 8000 : 0;
         short[] s = new short[front + Math.max(count, front * 5)];
         System.arraycopy(sound, 0, s, front, count);
         // Bei längeren Sätzen bleibt die Sprache offen, sonst übersetzt es Englisch gleich ins Deutsche
         run(null, wav(s, s.length), spoken(sound, count) < 20000, me);
      }
   }

   /** So lang ist das Gesagte, ohne die Stille davor und danach. */
   private static int spoken(short[] s, int n) {
      int max = 0, a = 0, b = n;
      for (int i = 0; i < n; i++) {
         max = Math.max(max, Math.abs(s[i]));
      }

      while (a < b && Math.abs(s[a]) < max / 8) {
         a++;
      }

      while (b > a && Math.abs(s[b - 1]) < max / 8) {
         b--;
      }

      return b - a;
   }

   private static void run(String text, byte[] sound, boolean quick, Line me) {
      Line answer = new Line(false, me != null, "", false);
      LINES.add(answer);
      Thread t = new Thread(() -> {
         try {
            String q = text;
            String done = q == null ? null : act.apply(q);
            if (done == null) {
               ready(answer);
               if (sound != null) {
                  q = me.text = hear(sound, quick);
                  me.done = true;
                  done = q.isEmpty() ? Engine.translate("Ich habe nichts verstanden") : act.apply(q);
               }
            }

            if (done != null) {
               answer.text = done;
               speak.accept(done);
            } else {
               String more = facts.apply(q), now = scene.get();
               if (!more.isEmpty()) {
                  more = "\n\n[Das stimmt sicher, nimm es für deine Antwort:\n" + more.strip() + "]";
               }

               stream(entry("user", q + more + (now.isEmpty() ? "" : "\n\n" + now) + language(q)), answer, q);
            }

            // Im Verlauf reicht, was gesagt wurde
            if (!q.isEmpty()) {
               synchronized (PAST) {
                  PAST.add(entry("user", q));
                  PAST.add(entry("assistant", answer.text));
                  while (PAST.size() > 16) {
                     PAST.remove(0);
                     PAST.remove(0);
                  }
               }
            }
         } catch (InterruptedException e) {
            // Abgebrochen
         } catch (Throwable e) {
            if (!Thread.currentThread().isInterrupted() && !answer.done) {
               answer.failed = true;
               answer.text = e.getMessage() == null ? e.getClass().getSimpleName() : Engine.translate(e.getMessage());
            }
         } finally {
            if (me != null) {
               me.done = true;
            }

            answer.done = true;
            open = null;
         }
      }, "Allah-KI-Gespräch");
      t.setDaemon(true);
      worker = t;
      t.start();
   }

   /** Wartet, bis das Modell läuft. */
   private static void ready(Line answer) throws Exception {
      long until = System.currentTimeMillis() + 300_000L;
      while (!Engine.alive()) {
         if (Engine.state() == Engine.State.ERROR) {
            throw new IOException(Engine.error());
         } else if (Engine.state() == Engine.State.OFF && System.currentTimeMillis() - answer.start > 5000L || System.currentTimeMillis() > until) {
            throw new IOException("Die KI läuft gerade nicht");
         }

         Thread.sleep(100L);
      }
   }

   private static final java.util.Set<String> GERMAN = java.util.Set.of(("ich du er sie es wir ihr mich mir dich dir wie was wo wer wann warum wieso welche welcher welches welchen ist sind war bin bist hast hat habe haben "
      + "der die das den dem ein eine einen einem und oder aber nicht kein keine mach mache macht kann kannst soll will auf mit für von zu zum zur an aus im bitte hallo danke ja nein gibt gerade mal noch schon sag erzähl").split(" "));
   private static final java.util.Set<String> ENGLISH = java.util.Set.of(("i you he she it we they me my your how what where who when why which is are was am do does did have has the a an and or but not no yes can could should will "
      + "on off with for from to at in please hello hi thanks there turn make tell say get craft build best").split(" "));

   /** Ist das Deutsch oder Englisch? null: lässt sich nicht sagen. */
   public static Boolean german(String q) {
      int[] n = count(q);
      return n[0] == n[1] ? null : (Boolean)(n[0] > n[1]);
   }

   /** Wie viele deutsche, englische und überhaupt wie viele Wörter das sind. */
   private static int[] count(String q) {
      int de = 0, en = 0, n = 0;
      for (String w : q.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}']+")) {
         if (!w.isEmpty()) {
            n++;
            de += GERMAN.contains(w) || w.matches(".*[äöüß].*") ? 1 : 0;
            en += ENGLISH.contains(w) ? 1 : 0;
         }
      }

      return new int[]{de, en, n};
   }

   /** Die sicheren Angaben sind auf Deutsch. Wer in einer anderen Sprache fragt, soll trotzdem in seiner eigenen eine Antwort bekommen. */
   static String language(String q) {
      int[] c = count(q);
      int de = c[0], en = c[1], n = c[2];
      return en > de ? "\n\n[Answer in English.]" : de == 0 && n > 3 ? "\n\n[Answer in the language of this question: " + q + "]" : "";
   }

   private static JsonObject entry(String who, String what) {
      JsonObject o = new JsonObject();
      o.addProperty("role", who);
      o.addProperty("content", what);
      return o;
   }

   /** Ohne klare Worte schreibt das Modell gern etwas über sich und seine Aufgabe. Das hat keiner gesagt. */
   private static final java.util.regex.Pattern ABOUT = java.util.regex.Pattern.compile("(?i)transkri|transcri|(audio|text).{0,60}(provide|bereitstell)|provide.{0,30}(audio|text)");

   /** Schreibt auf, was gesagt wurde. Läuft neben dem Gespräch her, damit dessen Vorarbeit erhalten bleibt. */
   private static String hear(byte[] wav, boolean quick) throws IOException {
      JsonObject data = new JsonObject();
      data.addProperty("data", Base64.getEncoder().encodeToString(wav));
      data.addProperty("format", "wav");
      JsonObject a = new JsonObject();
      a.addProperty("type", "input_audio");
      a.add("input_audio", data);
      JsonObject t = new JsonObject();
      t.addProperty("type", "text");
      t.addProperty("text", String.format(HEAR, quick && expect.getAsBoolean() ? "German into German text" : "its original language"));
      JsonArray c = new JsonArray();
      c.add(a);
      c.add(t);
      JsonObject m = new JsonObject();
      m.addProperty("role", "user");
      m.add("content", c);
      JsonArray l = new JsonArray();
      l.add(m);
      JsonObject b = new JsonObject();
      b.add("messages", l);
      b.addProperty("stream", false);
      // Versteht es nichts, schreibt es sonst endlos weiter
      b.addProperty("max_tokens", Math.min(300, 24 + wav.length / 32000 * 12));
      b.addProperty("temperature", 0.0);
      b.addProperty("id_slot", 1);
      try (InputStream in = post(b).getInputStream()) {
         JsonObject o = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
         JsonElement s = o.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content");
         return s == null || s.isJsonNull() || ABOUT.matcher(s.getAsString()).find() ? "" : s.getAsString().replaceAll("\\s+", " ").replaceAll("^[\\s\"„*]+|[\\s\"“*]+$", "");
      }
   }

   /** Mitten in der Antwort aufhören. */
   public static void stop() {
      Thread t = worker;
      if (t != null) {
         t.interrupt();
      }

      HttpURLConnection c = open;
      if (c != null) {
         // Schließt die Leitung, dann hört auch das Modell sofort auf zu rechnen
         c.disconnect();
      }
   }

   public static void clear() {
      stop();
      LINES.clear();
      synchronized (PAST) {
         PAST.clear();
      }
   }

   private static JsonObject body(JsonObject question, int most) {
      JsonArray l = new JsonArray();
      JsonObject s = new JsonObject();
      s.addProperty("role", "system");
      s.addProperty("content", role.get());
      l.add(s);
      synchronized (PAST) {
         PAST.forEach(l::add);
      }

      if (question != null) {
         l.add(question);
      }

      JsonObject b = new JsonObject();
      b.add("messages", l);
      b.addProperty("stream", true);
      b.addProperty("max_tokens", most);
      b.addProperty("temperature", 0.6);
      b.addProperty("cache_prompt", true);
      b.addProperty("id_slot", 0);
      return b;
   }

   private static HttpURLConnection post(JsonObject b) throws IOException {
      HttpURLConnection c = (HttpURLConnection)URI.create("http://127.0.0.1:" + Engine.port() + "/v1/chat/completions").toURL().openConnection(Proxy.NO_PROXY);
      open = c;
      c.setRequestMethod("POST");
      c.setDoOutput(true);
      c.setConnectTimeout(5000);
      c.setReadTimeout(180000);
      c.setRequestProperty("Content-Type", "application/json");
      c.setRequestProperty("Authorization", "Bearer " + Engine.key());
      byte[] d = b.toString().getBytes(StandardCharsets.UTF_8);
      c.setFixedLengthStreamingMode(d.length);
      c.getOutputStream().write(d);
      int r = c.getResponseCode();
      if (r != 200) {
         String why = "";
         try (InputStream in = c.getErrorStream()) {
            why = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
         }

         throw new IOException("Fehler: " + r + " " + why.substring(0, Math.min(200, why.length())));
      }

      return c;
   }

   /** Direkt nach dem Start: die lange Anweisung einmal vorrechnen, dann kommt die erste Antwort viel schneller. */
   public static void warm() {
      try {
         JsonObject q = new JsonObject();
         q.addProperty("role", "user");
         q.addProperty("content", "Hi");
         try (InputStream in = post(body(q, 1)).getInputStream()) {
            in.readAllBytes();
         }
      } catch (IOException e) {
         // dann dauert eben die erste Antwort länger
      } finally {
         open = null;
      }
   }

   private static void stream(JsonObject question, Line answer, String asked) throws Exception {
      StringBuilder all = new StringBuilder();
      boolean wait = unsure.test(asked);
      int spoken = 0;
      try (BufferedReader r = new BufferedReader(new InputStreamReader(post(body(question, 500)).getInputStream(), StandardCharsets.UTF_8))) {
         for (String l; (l = r.readLine()) != null; ) {
            if (Thread.currentThread().isInterrupted()) {
               throw new InterruptedException();
            }

            if (!l.startsWith("data: ") || l.equals("data: [DONE]")) {
               continue;
            }

            JsonObject o = JsonParser.parseString(l.substring(6)).getAsJsonObject();
            if (o.has("error")) {
               throw new IOException(o.get("error").toString());
            }

            JsonArray ch = o.getAsJsonArray("choices");
            if (ch == null || ch.isEmpty()) {
               continue;
            }

            JsonElement d = ch.get(0).getAsJsonObject().getAsJsonObject("delta").get("content");
            if (d != null && !d.isJsonNull()) {
               all.append(d.getAsString());
               if (!wait) {
                  answer.text = all.toString().strip();
                  spoken = say(answer.text, spoken, false);
               }
            }
         }
      }

      answer.text = wait ? check.apply(asked, all.toString().strip()) : last.apply(all.toString().strip());

      say(answer.text, spoken, true);
   }

   private static int say(String s, int from, boolean end) {
      if (from > s.length()) {
         return from;
      }

      int to = from;
      for (int i = from; i < s.length(); i++) {
         char c = s.charAt(i);
         boolean stop = c == '\n' || (c == '.' || c == '!' || c == '?' || c == '…' || c == ':') && i + 1 < s.length() && Character.isWhitespace(s.charAt(i + 1)) && i - from > 8;
         if (stop) {
            to = i + 1;
            break;
         }
      }

      if (end) {
         to = s.length();
      }

      if (to > from) {
         String t = s.substring(from, to).strip();
         if (!t.isEmpty()) {
            speak.accept(t);
         }

         return end ? to : say(s, to, false);
      }

      return from;
   }

   private static byte[] wav(short[] s, int n) {
      java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + n * 2).put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII));
      b.putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16);
      b.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(n * 2);
      for (int i = 0; i < n; i++) {
         b.putShort(s[i]);
      }

      return b.array();
   }
}
