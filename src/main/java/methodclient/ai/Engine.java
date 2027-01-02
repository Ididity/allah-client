package methodclient.ai;

import com.google.gson.JsonParser;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Lädt einmal das Sprachmodell und das kleine Programm, das es ausführt (llama.cpp), und lässt es unsichtbar nebenher laufen.
 * Es ist nur von diesem Rechner aus erreichbar, und nach dem Laden braucht es kein Internet mehr.
 */
public final class Engine {
   public enum State {
      OFF, LOADING, CHECKING, STARTING, READY, ERROR
   }

   /** Eine Datei, die einmal geladen wird. Stimmt die Prüfsumme nicht, wird sie weggeworfen. */
   private record Part(String file, String url, long size, String sha) {
   }

   public enum Model {
      SMALL("Klein", new Part("klein.gguf", "docker:ai/gemma4", 2620370976L, "e531007218dfab990486a5de7676a6932d6ea8dea233d1f698d7c21cf8a16889"),
         new Part("klein-ohren.gguf", "docker:ai/gemma4", 985654080L, "13c8966d1635d02e6727f27402880614906fa291850c07feda18dbcddf2291b6")),
      BIG("Groß", new Part("gross.gguf", "docker:ai/gemma4", 4215695776L, "df0fd4ee07072c607c29a0a1cb4f98918426cca12f45a2776bdd6ee6d09a4de3"),
         new Part("gross-ohren.gguf", "docker:ai/gemma4", 990372672L, "6a255159ee4b01b304f633a57f017dd7d5a69d30fff52abb2614bf0813cef034"));

      public final String title;
      private final Part text;
      private final Part ears;

      Model(String title, Part text, Part ears) {
         this.title = title;
         this.text = text;
         this.ears = ears;
      }

      private Part[] parts() {
         return new Part[]{this.text, this.ears};
      }
   }

   private static final String BUILD = "b13705";
   private static final String FROM = "https://github.com/ggml-org/llama.cpp/releases/download/" + BUILD + "/llama-" + BUILD + "-bin-";
   private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
   private static final String CPU = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
   static final boolean WINDOWS = OS.contains("win");
   private static final Part PROGRAM = program();
   private static final Path DIR = dir();
   private static final Path BIN = DIR.resolve("programm-" + BUILD);
   private static final Path LOG = DIR.resolve("protokoll.txt");

   private static volatile State state = State.OFF;
   private static volatile String error = "";
   /** Übersetzt Sätze für den Spieler. Das setzt der Client, damit dieser Teil auch allein läuft. */
   public static volatile java.util.function.UnaryOperator<String> words = s -> s;
   private static volatile long done;
   private static volatile long total;
   private static volatile double speed;
   private static volatile boolean stop;
   private static volatile Process process;
   private static volatile int port;
   private static volatile String key = "";
   private static volatile String device = "";
   private static Thread worker;
   private static Thread hook;
   /** Auf der Grafikkarte ist es schon einmal abgestürzt: ab dann nur noch auf dem Prozessor. */
   private static boolean noGpu;

   private Engine() {
   }

   /** Die Modelle sind groß. Hat der Client sie unter seinem früheren Namen schon geladen, nimmt er sie von dort, statt sie doppelt auf die Platte zu legen. */
   private static Path dir() {
      String own = System.getProperty("methodclient.ki");
      if (own != null) {
         return Path.of(own);
      }

      Path home = Path.of(System.getProperty("user.home", ".")), now = home.resolve(".method-client").resolve("ki"), old = home.resolve(".allah-client").resolve("ki");
      return !Files.isDirectory(now) && Files.isDirectory(old) ? old : now;
   }

   private static Part program() {
      boolean arm = CPU.contains("aarch64") || CPU.contains("arm64");
      if (WINDOWS && !arm) {
         return new Part("programm.zip", FROM + "win-vulkan-x64.zip", 31191571L, "5e8fbb95829dffbd599ed543f34ea520a95ac24cb42081ec3526b785ce387b73");
      } else if (OS.contains("mac") && arm) {
         return new Part("programm.tar.gz", FROM + "macos-arm64.tar.gz", 17924521L, "c22fa36c7808c080f6a859d7e4d532b1fa032f364b22249d04e04ff60c015d71");
      } else if (OS.contains("linux") && !arm) {
         return new Part("programm.tar.gz", FROM + "ubuntu-vulkan-x64.tar.gz", 29523952L, "294bc3eb7f6929007527202a2bec8e35c850627ff8a96f0653aa94bd5b8fde29");
      } else {
         return null;
      }
   }

   public static State state() {
      return state;
   }

   /** Was schiefging, in der Sprache vom Spieler. Hinter dem Doppelpunkt steht, was der PC dazu meldet. */
   public static String error() {
      return translate(error);
   }

   static String translate(String s) {
      int i = s.indexOf(": ");
      return i < 0 ? words.apply(s) : words.apply(s.substring(0, i)) + ": " + translate(s.substring(i + 2));
   }

   /** Wie viel schon geladen ist, 0 bis 1. */
   public static float progress() {
      return total <= 0L ? 0.0F : (float)Math.min(1.0, (double)done / total);
   }

   public static long done() {
      return done;
   }

   public static long total() {
      return total;
   }

   /** Bytes pro Sekunde beim Laden. */
   public static double speed() {
      return speed;
   }

   public static String device() {
      return device;
   }

   static int port() {
      return port;
   }

   static String key() {
      return key;
   }

   public static boolean possible() {
      return PROGRAM != null;
   }

   /** Arbeitsspeicher des Rechners in Gigabyte, 0 wenn unbekannt. */
   public static double ram() {
      try {
         return java.lang.management.ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean b ? b.getTotalMemorySize() / 1.0E9 : 0.0;
      } catch (Throwable t) {
         return 0.0;
      }
   }

   /** Das passende Modell für diesen Rechner: das große braucht viel Arbeitsspeicher neben dem Spiel. */
   public static Model fitting() {
      return ram() >= 30.0 ? Model.BIG : Model.SMALL;
   }

   private static boolean here(Path p, long size) {
      try {
         return Files.size(p) == size;
      } catch (IOException e) {
         return false;
      }
   }

   private static boolean unpacked() {
      return Files.exists(BIN.resolve("fertig"));
   }

   public static boolean loaded(Model m) {
      if (!unpacked()) {
         return false;
      }

      for (Part p : m.parts()) {
         if (!here(DIR.resolve(p.file), p.size)) {
            return false;
         }
      }

      return true;
   }

   /** So viele Bytes müssen für dieses Modell noch aus dem Internet geladen werden. */
   public static long missing(Model m) {
      long n = unpacked() || PROGRAM == null ? 0L : PROGRAM.size;

      for (Part p : m.parts()) {
         if (!here(DIR.resolve(p.file), p.size)) {
            n += p.size - part(p);
         }
      }

      return n;
   }

   private static long part(Part p) {
      try {
         return Files.size(DIR.resolve(p.file + ".teil"));
      } catch (IOException e) {
         return 0L;
      }
   }

   /** Belegter Platz auf der Festplatte. */
   public static long used() {
      try (Stream<Path> s = Files.walk(DIR)) {
         return s.filter(Files::isRegularFile).mapToLong(p -> p.toFile().length()).sum();
      } catch (IOException | RuntimeException e) {
         return 0L;
      }
   }

   private static boolean busy() {
      return worker != null && worker.isAlive();
   }

   private static synchronized void work(Runnable r) {
      if (!busy()) {
         stop = false;
         worker = new Thread(r, "Methy");
         worker.setDaemon(true);
         worker.setPriority(Thread.MIN_PRIORITY);
         worker.start();
      }
   }

   /** Lädt, was noch fehlt, und startet danach. Ist alles da, startet es gleich. */
   public static void start(Model m, boolean gpu) {
      if (state != State.READY || process == null || !process.isAlive()) {
         work(() -> {
            try {
               if (PROGRAM == null) {
                  throw new IOException("Auf diesem System läuft die KI leider nicht");
               }

               load(m);
               if (!stop) {
                  boot(m, gpu);
               }

               if (stop) {
                  kill();
                  state = State.OFF;
               }
            } catch (Throwable t) {
               kill();
               if (stop) {
                  state = State.OFF;
               } else {
                  error = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                  state = State.ERROR;
               }
            }
         });
      }
   }

   /** Bricht das Laden ab oder beendet das Programm. Halb Geladenes bleibt und geht beim nächsten Mal weiter. */
   public static void stop() {
      stop = true;
      Thread w = worker;
      if (w != null) {
         w.interrupt();
      }

      kill();
      state = State.OFF;
      error = "";
   }

   /** Wie stop, wartet aber, bis wirklich nichts mehr läuft. Für das Entfernen des Clients. */
   public static void close() {
      Process p = process;
      Thread w = worker;
      stop();
      try {
         if (w != null) {
            w.join(3000L);
         }

         if (p != null) {
            p.waitFor(3L, TimeUnit.SECONDS);
         }

         if (hook != null) {
            Runtime.getRuntime().removeShutdownHook(hook);
            hook = null;
         }

         Files.deleteIfExists(LOG);
      } catch (Exception e) {
         // dann bleibt höchstens das Protokoll liegen
      }
   }

   /** Löscht alles wieder von der Festplatte. */
   public static void delete() {
      close();
      try (Stream<Path> s = Files.walk(DIR)) {
         for (Path p : s.sorted(java.util.Comparator.reverseOrder()).toList()) {
            Files.deleteIfExists(p);
         }
      } catch (IOException | RuntimeException e) {
         error = "Konnte nicht alles löschen";
      }
   }

   private static void kill() {
      Process p = process;
      process = null;
      if (p != null) {
         p.destroy();
         try {
            if (!p.waitFor(2L, TimeUnit.SECONDS)) {
               p.destroyForcibly();
            }
         } catch (InterruptedException e) {
            p.destroyForcibly();
         }
      }
   }

   // ---------------------------------------------------------------- Laden

   private static void load(Model m) throws Exception {
      if (loaded(m)) {
         return;
      }

      Files.createDirectories(DIR);
      long need = missing(m);
      total = 0L;
      done = 0L;
      speed = 0.0;
      if (!unpacked()) {
         total += PROGRAM.size;
      }

      for (Part p : m.parts()) {
         if (here(DIR.resolve(p.file), p.size)) {
            continue;
         }

         total += p.size;
         done += part(p);
      }

      state = State.LOADING;
      long free = Files.getFileStore(DIR).getUsableSpace();
      if (free < need + 600_000_000L) {
         throw new IOException("Zu wenig Platz auf der Festplatte, es fehlen: " + gb(need + 600_000_000L - free));
      }

      if (!unpacked()) {
         Path z = DIR.resolve(PROGRAM.file);
         fetch(PROGRAM, z);
         if (stop) {
            return;
         }

         unpack(z);
         Files.deleteIfExists(z);
      }

      for (Part p : m.parts()) {
         if (!stop && !here(DIR.resolve(p.file), p.size)) {
            fetch(p, DIR.resolve(p.file));
         }
      }
   }

   static String gb(long bytes) {
      return bytes >= 1_000_000_000L ? String.format(Locale.GERMANY, "%.1f GB", bytes / 1.0E9) : Math.max(1L, bytes / 1_000_000L) + " MB";
   }

   private static void fetch(Part p, Path to) throws Exception {
      Path tmp = DIR.resolve(p.file + ".teil");
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] buf = new byte[1 << 16];
      long have = 0L;
      if (Files.exists(tmp)) {
         if (Files.size(tmp) > p.size) {
            Files.delete(tmp);
         } else {
            // Vom letzten Mal: den Anfang noch einmal durchrechnen, dann weiter laden
            state = State.CHECKING;
            try (InputStream in = Files.newInputStream(tmp)) {
               for (int n; (n = in.read(buf)) > 0; have += n) {
                  if (stop) {
                     return;
                  }

                  md.update(buf, 0, n);
               }
            }
         }
      }

      state = State.LOADING;
      long before = done - have;
      int tries = 0;
      while (have < p.size) {
         HttpURLConnection c = null;
         try {
            c = open(p, have);
            boolean fresh = c.getResponseCode() == 200;
            if (fresh && have > 0L) {
               have = 0L;
               md.reset();
            }

            long mark = System.nanoTime(), since = 0L;
            try (InputStream in = c.getInputStream();
                 OutputStream out = fresh ? Files.newOutputStream(tmp) : Files.newOutputStream(tmp, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
               for (int n; have < p.size && (n = in.read(buf, 0, (int)Math.min(buf.length, p.size - have))) > 0; ) {
                  if (stop) {
                     return;
                  }

                  out.write(buf, 0, n);
                  md.update(buf, 0, n);
                  have += n;
                  since += n;
                  done = before + have;
                  tries = 0;
                  long now = System.nanoTime();
                  if (now - mark > 500_000_000L) {
                     double v = since * 1.0E9 / (now - mark);
                     speed = speed == 0.0 ? v : speed * 0.8 + v * 0.2;
                     mark = now;
                     since = 0L;
                  }
               }
            }

            if (have < p.size) {
               throw new IOException("Verbindung zu früh beendet");
            }
         } catch (IOException e) {
            if (stop) {
               return;
            }

            if (++tries > 8) {
               throw new IOException(e.getMessage() == null || e instanceof java.net.UnknownHostException ? "Keine Verbindung zum Internet" : "Laden klappt nicht: " + e.getMessage());
            }

            speed = 0.0;
            Thread.sleep(Math.min(15000L, 1000L * tries * tries));
         } finally {
            if (c != null) {
               c.disconnect();
            }
         }
      }

      if (!HexFormat.of().formatHex(md.digest()).equals(p.sha)) {
         Files.deleteIfExists(tmp);
         throw new IOException("Die geladene Datei war kaputt. Bitte noch einmal versuchen");
      }

      Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
   }

   private static HttpURLConnection open(Part p, long from) throws IOException {
      String url = p.url;
      String pass = null;
      if (url.startsWith("docker:")) {
         String repo = url.substring(7);
         HttpURLConnection t = connect("https://auth.docker.io/token?service=registry.docker.io&scope=repository:" + repo + ":pull");
         try (InputStream in = t.getInputStream()) {
            pass = "Bearer " + JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject().get("token").getAsString();
         }

         url = "https://registry-1.docker.io/v2/" + repo + "/blobs/sha256:" + p.sha;
      }

      for (int i = 0; i < 6; i++) {
         HttpURLConnection c = connect(url);
         if (pass != null) {
            c.setRequestProperty("Authorization", pass);
         }

         if (from > 0L) {
            c.setRequestProperty("Range", "bytes=" + from + "-");
         }

         int r = c.getResponseCode();
         if (r == 200 || r == 206) {
            return c;
         }

         String next = c.getHeaderField("Location");
         c.disconnect();
         if (r < 300 || r > 308 || next == null) {
            throw new IOException("HTTP " + r);
         }

         url = URI.create(url).resolve(next).toString();
         // Das Passwort gilt nur für die erste Adresse
         pass = null;
      }

      throw new IOException("Zu viele Umleitungen");
   }

   private static HttpURLConnection connect(String url) throws IOException {
      if (!url.startsWith("https://")) {
         throw new IOException("Unsichere Adresse");
      }

      HttpURLConnection c = (HttpURLConnection)URI.create(url).toURL().openConnection();
      c.setInstanceFollowRedirects(false);
      c.setConnectTimeout(15000);
      c.setReadTimeout(30000);
      c.setRequestProperty("User-Agent", "Mozilla/5.0");
      return c;
   }

   // ---------------------------------------------------------------- Auspacken

   private static boolean needed(String name) {
      boolean server = name.equals("llama-server") || name.equals("llama-server.exe");
      boolean lib = name.endsWith(".dll") || name.contains(".so") || name.endsWith(".dylib") || name.endsWith(".metal");
      // Der Teil nur für Server-Prozessoren stürzt ab, wenn Windows deren Befehle nicht erlaubt. Ohne ihn nimmt das Programm den nächstbesten
      return server || lib && !name.matches("(lib)?llama-(?!server|common).*") && !name.equals("ggml-cpu-sapphirerapids.dll");
   }

   private static void unpack(Path file) throws IOException {
      state = State.CHECKING;
      if (Files.exists(BIN)) {
         try (Stream<Path> s = Files.walk(BIN)) {
            for (Path p : s.sorted(java.util.Comparator.reverseOrder()).toList()) {
               Files.delete(p);
            }
         }
      }

      Files.createDirectories(BIN);
      try (InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16)) {
         if (file.toString().endsWith(".zip")) {
            ZipInputStream z = new ZipInputStream(in);
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
               String n = name(e.getName());
               if (!e.isDirectory() && needed(n)) {
                  Files.copy(z, BIN.resolve(n), StandardCopyOption.REPLACE_EXISTING);
               }
            }
         } else {
            tar(new BufferedInputStream(new GZIPInputStream(in, 1 << 16), 1 << 16));
         }
      }

      Files.writeString(BIN.resolve("fertig"), BUILD);
   }

   /** Nur der reine Dateiname: so kann nichts außerhalb unseres Ordners landen. */
   private static String name(String s) {
      return s.substring(Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\')) + 1);
   }

   private static void tar(InputStream in) throws IOException {
      byte[] h = new byte[512];
      List<String[]> links = new ArrayList<>();
      String longer = null;
      while (in.readNBytes(h, 0, 512) == 512 && h[0] != 0) {
         String n = longer == null ? text(h, 0, 100) : longer;
         longer = null;
         String s = text(h, 124, 12).trim();
         long size = s.isEmpty() ? 0L : Long.parseLong(s, 8);
         char kind = (char)h[156];
         long pad = (512L - size % 512L) % 512L;
         if (kind == 'L') {
            byte[] b = in.readNBytes((int)size);
            longer = new String(b, StandardCharsets.UTF_8).replace("\0", "");
            in.skipNBytes(pad);
            continue;
         }

         String f = name(n);
         if ((kind == '0' || kind == 0) && needed(f)) {
            Path to = BIN.resolve(f);
            try (OutputStream out = Files.newOutputStream(to)) {
               byte[] b = new byte[1 << 16];
               for (long left = size; left > 0L; ) {
                  int k = in.read(b, 0, (int)Math.min(b.length, left));
                  if (k < 0) {
                     throw new IOException("Archiv unvollständig");
                  }

                  out.write(b, 0, k);
                  left -= k;
               }
            }

            if (f.startsWith("llama-server")) {
               to.toFile().setExecutable(true);
            }

            in.skipNBytes(pad);
         } else {
            if (kind == '2' && needed(f)) {
               links.add(new String[]{f, name(text(h, 157, 100))});
            }

            in.skipNBytes(size + pad);
         }
      }

      for (String[] l : links) {
         Files.deleteIfExists(BIN.resolve(l[0]));
         Files.createSymbolicLink(BIN.resolve(l[0]), Path.of(l[1]));
      }
   }

   private static String text(byte[] b, int from, int len) {
      int n = from;
      while (n < from + len && b[n] != 0) {
         n++;
      }

      return new String(b, from, n - from, StandardCharsets.UTF_8);
   }

   // ---------------------------------------------------------------- Starten

   private static ProcessBuilder command(List<String> c) {
      ProcessBuilder b = new ProcessBuilder(c).directory(DIR.toFile()).redirectErrorStream(true);
      if (WINDOWS) {
         // Die Laufzeit-Bibliotheken von Microsoft liegen auch bei dem Java, mit dem Minecraft läuft
         String path = b.environment().keySet().stream().filter(k -> k.equalsIgnoreCase("PATH")).findFirst().orElse("PATH");
         b.environment().merge(path, Path.of(System.getProperty("java.home"), "bin").toString(), (a, x) -> a + ";" + x);
      }

      return b;
   }

   private static final String[] RUNTIME = {"msvcp140.dll", "vcruntime140.dll", "vcruntime140_1.dll"};

   /** Das Programm stürzt mit älteren Bibliotheken von Microsoft ab, und die hat noch mancher PC. Minecraft bringt mit seinem Java neue mit: dann liegen die daneben. */
   private static void runtime() {
      if (!WINDOWS) {
         return;
      }

      Path java = Path.of(System.getProperty("java.home"), "bin"), system = Path.of(System.getenv().getOrDefault("SystemRoot", "C:\\Windows"), "System32");
      try {
         boolean better = version(java.resolve(RUNTIME[0])) > version(system.resolve(RUNTIME[0]));
         for (String f : RUNTIME) {
            Path from = java.resolve(f), to = BIN.resolve(f);
            if (!better || !Files.isRegularFile(from)) {
               Files.deleteIfExists(to);
            } else if (version(from) != version(to)) {
               Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
            }
         }
      } catch (IOException | RuntimeException e) {
         // Dann eben mit denen von Windows
      }
   }

   /** Fassung einer Windows-Bibliothek, 0 wenn es sie nicht gibt. */
   private static long version(Path p) throws IOException {
      if (Files.isRegularFile(p)) {
         java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(Files.readAllBytes(p)).order(java.nio.ByteOrder.LITTLE_ENDIAN);
         for (int i = 0; i + 16 <= b.capacity(); i += 4) {
            if (b.getInt(i) == 0xFEEF04BD) {
               return (b.getInt(i + 8) & 0xFFFFFFFFL) << 32 | b.getInt(i + 12) & 0xFFFFFFFFL;
            }
         }
      }

      return 0L;
   }

   /** Bricht das Programm so ab, fehlt meistens eine Bibliothek, oder sie ist zu alt: nicht gefunden, Funktion fehlt, falscher Zugriff. */
   private static boolean outdated(int code) {
      return WINDOWS && (code == 0xC0000135 || code == 0xC0000139 || code == 0xC0000005);
   }

   private static String exe() {
      return BIN.resolve(WINDOWS ? "llama-server.exe" : "llama-server").toString();
   }

   private static final Pattern CARD = Pattern.compile("^\\s*(\\w+\\d+): (.+?) \\((\\d+) MiB, (\\d+) MiB free\\)", Pattern.MULTILINE);

   /** Sucht eine richtige Grafikkarte mit genug freiem Speicher. Die eingebaute im Prozessor lohnt sich nicht. */
   private static String card(Model m) {
      try {
         Process p = command(List.of(exe(), "--list-devices")).start();
         p.getOutputStream().close();
         String out = "";
         Thread end = new Thread(() -> {
            try {
               if (!p.waitFor(20L, TimeUnit.SECONDS)) {
                  p.destroyForcibly();
               }
            } catch (InterruptedException e) {
               p.destroyForcibly();
            }
         }, "Methy-Uhr");
         end.setDaemon(true);
         end.start();
         try (InputStream in = p.getInputStream()) {
            out = new String(in.readAllBytes(), StandardCharsets.UTF_8);
         }

         Matcher t = CARD.matcher(out);
         String best = null;
         long most = (m.text.size + m.ears.size) / 1_048_576L * 13L / 10L + 1200L;
         while (t.find()) {
            String n = t.group(2).toLowerCase(Locale.ROOT);
            boolean real = t.group(1).startsWith("MTL") || n.contains("nvidia") || n.contains("geforce") || n.contains("rtx") || n.contains("radeon rx") || n.contains("arc");
            long free = Long.parseLong(t.group(4));
            if (real && free > most) {
               most = free;
               best = t.group(1);
               device = t.group(2);
            }
         }

         return best;
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static void boot(Model m, boolean gpu) throws Exception {
      state = State.STARTING;
      leftovers();
      runtime();
      device = "";
      String card = gpu && !noGpu ? card(m) : null;
      if (stop) {
         return;
      }

      if (card != null) {
         try {
            launch(m, card);
            return;
         } catch (IOException e) {
            // Alter Treiber oder zu wenig Speicher: dann rechnet eben der Prozessor
            kill();
            noGpu = true;
            device = "";
         }
      }

      if (!stop) {
         launch(m, null);
      }
   }

   private static void launch(Model m, String card) throws Exception {
      try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
         port = s.getLocalPort();
      }

      byte[] r = new byte[24];
      new SecureRandom().nextBytes(r);
      key = HexFormat.of().formatHex(r);
      int cores = Runtime.getRuntime().availableProcessors();
      List<String> c = new ArrayList<>(List.of(exe(), "-m", m.text.file, "--mmproj", m.ears.file, "--host", "127.0.0.1", "--port", String.valueOf(port),
         "--no-ui", "--offline", "-np", "2", "-c", "16384", "--reasoning", "off", "--cache-ram", "0", "--prio", "-1", "--sleep-idle-seconds", "600",
         "--threads", String.valueOf(Math.max(2, Math.min(8, cores / 2)))));
      if (card == null) {
         c.addAll(List.of("--device", "none", "--no-mmproj-offload"));
      } else {
         c.addAll(List.of("--device", card, "--fit-target", "1536"));
      }

      ProcessBuilder b = command(c);
      b.environment().put("LLAMA_API_KEY", key);
      b.redirectOutput(LOG.toFile());
      Process p = b.start();
      process = p;
      Jobs.tie(p);
      if (hook == null) {
         hook = new Thread(() -> {
            Process x = process;
            if (x != null) {
               x.destroyForcibly();
            }
         }, "Methy-Ende");
         Runtime.getRuntime().addShutdownHook(hook);
      }

      p.getOutputStream().close();
      long until = System.nanoTime() + 240_000_000_000L;
      while (!stop) {
         if (!p.isAlive()) {
            throw new IOException(card == null && outdated(p.exitValue()) ? "Die KI ist beim Starten abgestürzt. Lade die neue Laufzeit von Microsoft und starte das Spiel neu: https://aka.ms/vs/17/release/vc_redist.x64.exe" : "Die KI ist beim Starten abgestürzt" + last());
         }

         if (healthy()) {
            state = State.READY;
            // Die Anweisung schon einmal vorrechnen und die Rezepte einlesen, dann kommt die erste Antwort gleich
            Thread w = new Thread(() -> {
               Talk.warm();
               Facts.warm();
            }, "Methy-Vorbereitung");
            w.setDaemon(true);
            w.start();
            return;
         }

         if (System.nanoTime() > until) {
            throw new IOException("Die KI startet nicht");
         }

         Thread.sleep(150L);
      }
   }

   private static String last() {
      try {
         List<String> l = Files.readAllLines(LOG, StandardCharsets.ISO_8859_1);
         for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).toLowerCase(Locale.ROOT).contains("error")) {
               return ": " + l.get(i).substring(0, Math.min(160, l.get(i).length()));
            }
         }
      } catch (IOException e) {
         // kein Protokoll, dann ohne Grund
      }

      return "";
   }

   private static boolean healthy() {
      try {
         HttpURLConnection c = (HttpURLConnection)URI.create("http://127.0.0.1:" + port + "/health").toURL().openConnection(java.net.Proxy.NO_PROXY);
         c.setConnectTimeout(500);
         c.setReadTimeout(2000);
         int r = c.getResponseCode();
         c.disconnect();
         return r == 200;
      } catch (IOException e) {
         return false;
      }
   }

   /** Läuft das Programm noch? Stürzt es ab, steht es danach auf Aus und startet bei der nächsten Frage neu. */
   public static boolean alive() {
      Process p = process;
      if (state == State.READY && (p == null || !p.isAlive())) {
         state = State.OFF;
      }

      return state == State.READY;
   }

   /** Ist das Spiel einmal abgestürzt, läuft das Programm von damals vielleicht noch. */
   private static void leftovers() {
      String mine = exe();
      ProcessHandle.allProcesses().filter(h -> h.info().command().filter(mine::equalsIgnoreCase).isPresent()).forEach(h -> {
         // Gehört es zu einem anderen laufenden Spiel, bleibt es
         if (h.parent().filter(ProcessHandle::isAlive).isEmpty() || h.parent().get().pid() == 1L) {
            h.destroyForcibly();
         }
      });
   }
}
