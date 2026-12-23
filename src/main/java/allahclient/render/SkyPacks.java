package allahclient.render;

import allahclient.util.Compat;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.NativeImage.Format;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Holt nur den Himmel aus den Paketen im Texturenpaket-Ordner, das Paket muss dafür nicht an sein.
 * Pakete sind fremde Dateien: alles hat eine Größengrenze, und was kaputt ist, wird übersprungen.
 */
public final class SkyPacks {
   private static final int MAX_FILE = 64 * 1024 * 1024;
   private static final int MAX_TEXT = 256 * 1024;
   private static final int MAX_LAYERS = 16;
   private static final long MAX_PIXELS = 80_000_000L;
   private static final Pattern OPTI = Pattern.compile("assets/minecraft/(optifine|mcpatcher)/sky/(world0|world1)/sky(\\d{1,3})\\.properties");
   private static final Pattern FSB = Pattern.compile("assets/(fabricskyboxes|nuit)/sky/.+\\.json");
   private static final String ENV = "assets/minecraft/textures/environment/";
   static final String[] MOONS = {
      "full_moon", "waning_gibbous", "third_quarter", "waning_crescent", "new_moon", "waxing_crescent", "first_quarter", "waxing_gibbous"
   };
   private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Allah-Himmel");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      return t;
   });
   private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
   public static volatile List<Entry> found = List.of();
   public static volatile boolean busy;
   private static int counter;
   private static String wanted = "";
   private static volatile Sky ready;
   private static long retry;

   private SkyPacks() {
   }

   /** Ein Paket mit eigenem Himmel. */
   public static final class Entry {
      public final String file;
      public final String name;
      final long stamp;
      final boolean sky;
      volatile NativeImage raw;
      public Identifier image;

      Entry(String file, long stamp, boolean sky) {
         this.file = file;
         this.stamp = stamp;
         this.sky = sky;
         String n = file.toLowerCase(Locale.ROOT).endsWith(".zip") ? file.substring(0, file.length() - 4) : file;
         this.name = n.replaceAll("§.", "").replaceAll("[\\p{Cntrl}]", "").trim();
      }

      /** Nur vom Zeichnen aus aufrufen. */
      public Identifier image() {
         NativeImage r = this.raw;
         if (r != null) {
            this.raw = null;
            this.image = upload(r);
         }

         return this.image;
      }
   }

   /** Eine Himmelsschicht. tex hat ein Bild (3x2 Felder) oder sechs Bilder (N, O, S, W, oben, unten). */
   public static final class Layer {
      final List<NativeImage> raw = new ArrayList<>();
      public Identifier[] tex;
      public int[] fade;
      public boolean add = true;
      public boolean rotate = true;
      public float speed = 1.0F;
      public float[] axis = {1.0F, 0.0F, 0.0F};
      public float alpha = 1.0F;
      public int repeat = 1;

      /** Wie stark die Schicht zur Tageszeit t (0 bis 24000) zu sehen ist. */
      public float show(double t) {
         if (this.fade == null) {
            return this.alpha;
         }

         double in = span(this.fade[0], this.fade[1]);
         double out = span(this.fade[2], this.fade[3]);
         double at = span(this.fade[0], t);
         double top = span(this.fade[0], this.fade[2]);
         if (at < in) {
            return (float)(at / in) * this.alpha;
         } else if (at <= top) {
            return this.alpha;
         } else {
            return at < top + out && out > 0.0 ? (float)(1.0 - (at - top) / out) * this.alpha : 0.0F;
         }
      }

      private static double span(double a, double b) {
         return ((b - a) % 24000.0 + 24000.0) % 24000.0;
      }
   }

   public static final class Sky {
      public final String file;
      public final List<Layer> day = new ArrayList<>();
      public final List<Layer> end = new ArrayList<>();
      NativeImage rawSun;
      NativeImage rawMoon;
      public Identifier sun;
      public Identifier moon;
      boolean up;

      Sky(String file) {
         this.file = file;
      }

      void upload() {
         if (!this.up) {
            this.up = true;
            this.sun = SkyPacks.upload(this.rawSun);
            this.moon = SkyPacks.upload(this.rawMoon);
            for (List<Layer> l : List.of(this.day, this.end)) {
               for (Layer a : l) {
                  a.tex = a.raw.stream().map(SkyPacks::upload).toArray(Identifier[]::new);
                  a.raw.clear();
               }
            }
         }
      }

      void release() {
         if (this.up) {
            SkyPacks.drop(this.sun);
            SkyPacks.drop(this.moon);
         } else {
            shut(this.rawSun);
            shut(this.rawMoon);
         }

         for (List<Layer> l : List.of(this.day, this.end)) {
            for (Layer a : l) {
               a.raw.forEach(SkyPacks::shut);
               if (a.tex != null) {
                  for (Identifier i : a.tex) {
                     SkyPacks.drop(i);
                  }
               }
            }
         }
      }
   }

   private static void shut(NativeImage i) {
      if (i != null) {
         i.close();
      }
   }

   private static void drop(Identifier i) {
      if (i != null) {
         Compat.release(i);
      }
   }

   static Identifier upload(NativeImage i) {
      if (i == null) {
         return null;
      }

      Identifier id = Identifier.fromNamespaceAndPath("allahclient", "himmel/" + counter++);
      Compat.texture(id, "Himmel", i);
      return id;
   }

   private static Path dir() {
      return Minecraft.getInstance().getResourcePackDirectory();
   }

   /** Sucht im Hintergrund nach Paketen mit Himmel. Was sich nicht geändert hat, wird nicht nochmal gelesen. */
   public static void scan() {
      if (busy) {
         return;
      }

      busy = true;
      Path dir = dir();
      WORK.execute(() -> {
         try {
            List<Path> files;
            try (Stream<Path> s = Files.list(dir)) {
               files = new ArrayList<>(s.limit(2000).toList());
            }

            files.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.getFileName().toString(), b.getFileName().toString()));
            List<Entry> out = new ArrayList<>();

            for (Path p : files) {
               String n = p.getFileName().toString();
               boolean folder = Files.isDirectory(p);
               if (!folder && !n.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                  continue;
               }

               try {
                  long stamp = Files.getLastModifiedTime(p).toMillis() * 31L + (folder ? 0L : Files.size(p));
                  Entry e = CACHE.get(n);
                  if (e == null || e.stamp != stamp) {
                     e = read(p, n, stamp);
                     CACHE.put(n, e);
                  }

                  if (e.sky) {
                     out.add(e);
                     found = List.copyOf(out);
                  }
               } catch (Exception | OutOfMemoryError | StackOverflowError ex) {
                  // kaputtes Paket: überspringen
               }
            }

            found = List.copyOf(out);
         } catch (IOException ex) {
            found = List.of();
         } finally {
            busy = false;
         }
      });
   }

   private static Entry read(Path p, String n, long stamp) throws IOException {
      try (Box b = new Box(p)) {
         Sky s = parse(b, n, true);
         if (s == null) {
            return new Entry(n, stamp, false);
         }

         Entry e = new Entry(n, stamp, true);
         try {
            e.raw = preview(s);
         } finally {
            s.release();
         }

         return e;
      }
   }

   /** Der gewählte Himmel, sobald er geladen ist. Nur vom Zeichnen aus aufrufen. */
   public static Sky sky(String file) {
      if (!file.equals(wanted)) {
         wanted = file;
         retry = 0L;
         load(file);
      } else if (retry != 0L && System.currentTimeMillis() > retry) {
         retry = 0L;
         load(file);
      }

      Sky s = ready;
      if (s == null || !s.file.equals(file)) {
         return null;
      }

      s.upload();
      return s;
   }

   /** Gibt den Speicher frei, wenn kein Paket-Himmel mehr gewählt ist. */
   public static void free() {
      if (!wanted.isEmpty()) {
         wanted = "";
         Sky s = ready;
         ready = null;
         if (s != null) {
            s.release();
         }
      }
   }

   private static void load(String file) {
      Path dir = dir();
      Minecraft mc = Minecraft.getInstance();
      WORK.execute(() -> {
         Sky s = null;

         try {
            Path p = dir.resolve(file).normalize();
            if (dir.normalize().equals(p.getParent()) && Files.exists(p)) {
               try (Box b = new Box(p)) {
                  s = parse(b, file, false);
               }
            }
         } catch (Exception | OutOfMemoryError | StackOverflowError ex) {
            s = null;
         }

         Sky fresh = s;
         mc.execute(() -> {
            if (fresh == null) {
               // Datei weg oder kaputt: später nochmal schauen, bis dahin normaler Himmel
               retry = System.currentTimeMillis() + 30000L;
            } else if (!file.equals(wanted)) {
               fresh.release();
            } else {
               Sky old = ready;
               ready = fresh;
               if (old != null) {
                  old.release();
               }
            }
         });
      });
   }

   private static Sky parse(Box b, String file, boolean preview) throws IOException {
      Sky s = new Sky(file);
      boolean ok = false;

      try {
         Map<Integer, String> day = new TreeMap<>();
         Map<Integer, String> end = new TreeMap<>();
         List<String> json = new ArrayList<>();
         boolean optifine = false;
         List<String> names = b.names();

         for (String n : names) {
            optifine |= n.startsWith("assets/minecraft/optifine/sky/world");
         }

         for (String n : names) {
            Matcher m = OPTI.matcher(n);
            if (m.matches() && m.group(1).equals(optifine ? "optifine" : "mcpatcher")) {
               (m.group(2).equals("world0") ? day : end).put(Integer.parseInt(m.group(3)), n);
            } else if (FSB.matcher(n).matches()) {
               json.add(n);
            }
         }

         // Viele große Schichten: kleiner laden, sonst ist der Grafikspeicher voll
         int width = preview ? 3072 : (day.size() + end.size() > 6 ? 3072 : 6144);

         for (String n : day.values()) {
            opti(b, n, s.day, width);
         }

         if (!preview || s.day.isEmpty()) {
            for (String n : end.values()) {
               opti(b, n, s.end, width);
            }
         }

         if (s.day.isEmpty()) {
            Collections.sort(json);
            for (String n : json) {
               fsb(b, n, s, width);
            }
         }

         s.rawSun = image(b, ENV + "celestial/sun.png", 1024);
         if (s.rawSun == null) {
            s.rawSun = image(b, ENV + "sun.png", 1024);
         }

         s.rawMoon = image(b, ENV + "moon_phases.png", 2048);
         if (s.rawMoon == null) {
            s.rawMoon = moons(b);
         }

         if (s.end.isEmpty() && b.has(ENV + "end_sky.png")) {
            NativeImage i = image(b, ENV + "end_sky.png", 2048);
            if (i != null) {
               Layer l = new Layer();
               l.raw.add(i);
               l.add = false;
               l.rotate = false;
               l.repeat = i.getWidth() > 512 ? 1 : 8;
               s.end.add(l);
            }
         }

         ok = !s.day.isEmpty() || !s.end.isEmpty() || s.rawSun != null || s.rawMoon != null;
         return ok ? s : null;
      } finally {
         if (!ok) {
            s.release();
         }
      }
   }

   private static void opti(Box b, String n, List<Layer> to, int width) {
      if (to.size() >= MAX_LAYERS) {
         return;
      }

      try {
         byte[] data = b.read(n, MAX_TEXT);
         if (data == null) {
            return;
         }

         Properties p = new Properties();
         p.load(new StringReader(new String(data, StandardCharsets.UTF_8)));
         String dir = n.substring(0, n.lastIndexOf('/') + 1);
         String src = p.getProperty("source", "").trim();
         String path;
         if (src.isEmpty()) {
            path = n.substring(0, n.length() - ".properties".length()) + ".png";
         } else if (src.startsWith("./")) {
            path = dir + src.substring(2);
         } else if (src.startsWith("~/")) {
            path = "assets/minecraft/" + n.split("/")[2] + "/" + src.substring(2);
         } else if (src.startsWith("assets/")) {
            path = src;
         } else if (src.contains(":")) {
            path = "assets/" + src.replaceFirst(":", "/");
         } else {
            path = src.contains("/") ? "assets/minecraft/" + (src.startsWith("/") ? src.substring(1) : src) : dir + src;
         }

         NativeImage i = image(b, path.endsWith(".png") ? path : path + ".png", width);
         if (i == null) {
            return;
         }

         Layer l = new Layer();
         l.raw.add(i);
         to.add(l);
         String blend = p.getProperty("blend", "add").trim().toLowerCase(Locale.ROOT);
         l.add = !blend.equals("alpha") && !blend.equals("replace") && !blend.equals("overlay");
         l.rotate = !p.getProperty("rotate", "true").trim().equalsIgnoreCase("false");
         l.speed = num(p.getProperty("speed"), 1.0F);
         String[] a = p.getProperty("axis", "").trim().split("\\s+");
         if (a.length == 3) {
            axis(l, num(a[2], 1.0F), num(a[1], 0.0F), -num(a[0], 0.0F));
         }

         int in0 = clock(p.getProperty("startFadeIn"));
         int in1 = clock(p.getProperty("endFadeIn"));
         int out0 = clock(p.getProperty("startFadeOut"));
         int out1 = clock(p.getProperty("endFadeOut"));
         if (in0 >= 0 && in1 >= 0 && out1 >= 0) {
            if (out0 < 0) {
               out0 = (int)(((long)out1 - Layer.span(in0, in1) + 24000L) % 24000L);
            }

            l.fade = new int[]{in0, in1, out0, out1};
         }
      } catch (Exception ex) {
         // kaputte Schicht: überspringen
      }
   }

   private static void axis(Layer l, float x, float y, float z) {
      float n = (float)Math.sqrt(x * x + y * y + z * z);
      if (n > 1.0E-4F && Float.isFinite(n)) {
         l.axis = new float[]{x / n, y / n, z / n};
      }
   }

   private static float num(String s, float def) {
      try {
         float f = Float.parseFloat(s.trim());
         return Float.isFinite(f) ? f : def;
      } catch (Exception e) {
         return def;
      }
   }

   /** "6:30" in Ticks, 6 Uhr ist 0. */
   private static int clock(String s) {
      try {
         String[] a = s.trim().split(":");
         int t = Integer.parseInt(a[0].trim()) * 1000 + Integer.parseInt(a[1].trim()) * 1000 / 60 - 6000;
         return (t % 24000 + 24000) % 24000;
      } catch (Exception e) {
         return -1;
      }
   }

   private static void fsb(Box b, String n, Sky s, int width) {
      try {
         byte[] data = b.read(n, MAX_TEXT);
         if (data == null) {
            return;
         }

         JsonObject o = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
         JsonObject p = o.has("properties") && o.get("properties").isJsonObject() ? o.getAsJsonObject("properties") : o;
         boolean end = false;
         boolean over = true;
         JsonObject c = o.has("conditions") && o.get("conditions").isJsonObject() ? o.getAsJsonObject("conditions") : o;
         for (String k : new String[]{"worlds", "dimensions"}) {
            JsonElement w = c.get(k);
            if (w != null && w.isJsonObject()) {
               w = w.getAsJsonObject().get("entries");
            }

            if (w != null && w.isJsonArray() && !w.getAsJsonArray().isEmpty()) {
               String all = w.toString();
               end = all.contains("the_end");
               over = all.contains("overworld");
            }
         }

         List<Layer> to = over ? s.day : (end ? s.end : null);
         if (to == null || to.size() >= MAX_LAYERS) {
            return;
         }

         Layer l = new Layer();
         JsonElement six = o.get("textures");
         if (o.has("texture") && o.get("texture").isJsonPrimitive()) {
            NativeImage i = image(b, asset(o.get("texture").getAsString()), width);
            if (i == null) {
               return;
            }

            l.raw.add(i);
         } else if (six != null && six.isJsonObject()) {
            for (String k : new String[]{"north", "east", "south", "west", "top", "bottom"}) {
               JsonElement t = six.getAsJsonObject().get(k);
               if (t != null && t.isJsonObject()) {
                  t = t.getAsJsonObject().get("texture");
               }

               NativeImage i = t == null ? null : image(b, asset(t.getAsString()), width / 3);
               if (i == null) {
                  l.raw.forEach(SkyPacks::shut);
                  return;
               }

               l.raw.add(i);
            }
         } else {
            return;
         }

         to.add(l);
         JsonElement blend = o.get("blend");
         String type = blend != null && blend.isJsonObject() && blend.getAsJsonObject().has("type")
            ? blend.getAsJsonObject().get("type").getAsString().toLowerCase(Locale.ROOT) : "";
         l.add = type.equals("add") || type.equals("screen") || type.equals("dodge");
         l.rotate = p.has("shouldRotate") && p.get("shouldRotate").getAsBoolean();
         l.alpha = p.has("maxAlpha") ? Math.max(0.0F, Math.min(1.0F, p.get("maxAlpha").getAsFloat())) : 1.0F;
         JsonObject f = p.has("fade") && p.get("fade").isJsonObject() ? p.getAsJsonObject("fade") : p;
         if (f.has("startFadeIn") && f.has("endFadeIn") && f.has("startFadeOut") && f.has("endFadeOut") && !(f.has("alwaysOn") && f.get("alwaysOn").getAsBoolean())) {
            l.fade = new int[]{f.get("startFadeIn").getAsInt(), f.get("endFadeIn").getAsInt(), f.get("startFadeOut").getAsInt(), f.get("endFadeOut").getAsInt()};
         }
      } catch (Exception | StackOverflowError ex) {
         // kaputte Schicht: überspringen
      }
   }

   private static String asset(String id) {
      int i = id.indexOf(':');
      return "assets/" + (i < 0 ? "minecraft/" + id : id.substring(0, i) + "/" + id.substring(i + 1));
   }

   /** Neue Pakete haben für jede Mondphase ein Bild. Hier werden daraus wieder 4x2 Felder. */
   private static NativeImage moons(Box b) {
      NativeImage out = null;
      int size = 0;

      for (int k = 0; k < 8; k++) {
         NativeImage i = image(b, ENV + "celestial/moon/" + MOONS[k] + ".png", 512);
         if (i == null) {
            continue;
         }

         try {
            if (out == null) {
               size = Math.min(i.getWidth(), i.getHeight());
               out = new NativeImage(size * 4, size * 2, true);
            }

            for (int y = 0; y < size; y++) {
               for (int x = 0; x < size; x++) {
                  out.setPixel(k % 4 * size + x, k / 4 * size + y, i.getPixel(x * i.getWidth() / size, y * i.getHeight() / size));
               }
            }
         } finally {
            i.close();
         }
      }

      return out;
   }

   /** Liest ein PNG mit Größengrenze und verkleinert es auf höchstens max Pixel Breite. */
   private static NativeImage image(Box b, String path, int max) {
      try {
         byte[] d = b.read(path, MAX_FILE);
         if (d == null || d.length < 24 || (d[0] & 0xFF) != 0x89 || d[1] != 'P' || d[2] != 'N' || d[3] != 'G') {
            return null;
         }

         long w = int32(d, 16);
         long h = int32(d, 20);
         if (w <= 0L || h <= 0L || w > 16384L || h > 16384L || w * h > MAX_PIXELS) {
            return null;
         }

         NativeImage i = NativeImage.read(Format.RGBA, new ByteArrayInputStream(d));
         int k = 1;

         while (i.getWidth() / k > max) {
            k++;
         }

         if (k == 1) {
            return i;
         }

         try {
            return small(i, 0, 0, i.getWidth(), i.getHeight(), i.getWidth() / k, Math.max(1, i.getHeight() / k));
         } finally {
            i.close();
         }
      } catch (Exception ex) {
         return null;
      }
   }

   private static long int32(byte[] d, int o) {
      return (d[o] & 0xFFL) << 24 | (d[o + 1] & 0xFFL) << 16 | (d[o + 2] & 0xFFL) << 8 | d[o + 3] & 0xFFL;
   }

   private static NativeImage small(NativeImage i, int x0, int y0, int w, int h, int tw, int th) {
      NativeImage out = new NativeImage(tw, th, false);

      for (int y = 0; y < th; y++) {
         int ya = y0 + (int)((long)y * h / th);
         int yb = Math.max(ya + 1, y0 + (int)((long)(y + 1) * h / th));

         for (int x = 0; x < tw; x++) {
            int xa = x0 + (int)((long)x * w / tw);
            int xb = Math.max(xa + 1, x0 + (int)((long)(x + 1) * w / tw));
            // Höchstens 4x4 Proben je Punkt, das reicht und bleibt schnell
            int sx = Math.max(1, (xb - xa) / 4);
            int sy = Math.max(1, (yb - ya) / 4);
            long a = 0L;
            long r = 0L;
            long g = 0L;
            long bl = 0L;
            int n = 0;

            for (int v = ya; v < yb; v += sy) {
               for (int u = xa; u < xb; u += sx) {
                  int c = i.getPixel(u, v);
                  int al = c >>> 24;
                  a += al;
                  r += (long)(c >> 16 & 0xFF) * al;
                  g += (long)(c >> 8 & 0xFF) * al;
                  bl += (long)(c & 0xFF) * al;
                  n++;
               }
            }

            int c = 0;
            if (a > 0L) {
               c = (int)(a / n) << 24 | (int)(r / a) << 16 | (int)(g / a) << 8 | (int)(bl / a);
            }

            out.setPixel(x, y, c);
         }
      }

      return out;
   }

   /** Kachelbild: ein Blick nach vorne zu der Zeit, zu der am meisten zu sehen ist. */
   private static NativeImage preview(Sky s) {
      int w = 240;
      int h = 135;
      NativeImage out = new NativeImage(w, h, false);
      List<Layer> list = s.day.isEmpty() ? s.end : s.day;
      double t = 6000.0;
      float best = 0.0F;

      for (double at : new double[]{6000.0, 18000.0, 12500.0, 23500.0}) {
         float sum = 0.0F;
         for (Layer l : list) {
            sum += l.show(at);
         }

         if (sum > best + 0.01F) {
            best = sum;
            t = at;
         }
      }

      boolean night = t > 13000.0 && t < 23000.0;

      for (int y = 0; y < h; y++) {
         float k = (float)y / h;
         int c = s.day.isEmpty() && !s.end.isEmpty() ? 0xFF0A0710 : back(night ? 0.0F : 1.0F, 0.0F, 1.0F - k);
         for (int x = 0; x < w; x++) {
            out.setPixel(x, y, 0xFF000000 | c);
         }
      }

      for (Layer l : list) {
         float a = l.show(t);
         if (a <= 0.01F || l.raw.isEmpty()) {
            continue;
         }

         NativeImage i = l.raw.get(0);
         int x0 = 0;
         int y0 = 0;
         int cw = i.getWidth();
         int ch = i.getHeight();
         if (l.raw.size() == 1 && l.repeat == 1) {
            cw /= 3;
            ch /= 2;
            x0 = cw;
            y0 = ch;
         }

         int cut = Math.min(ch, cw * h / w);
         if (cw < 1 || cut < 1) {
            continue;
         }

         try (NativeImage p = small(i, x0, y0 + (ch - cut) / 2, cw, cut, w, h)) {
            for (int y = 0; y < h; y++) {
               for (int x = 0; x < w; x++) {
                  out.setPixel(x, y, blend(out.getPixel(x, y), p.getPixel(x, y), a, l.add));
               }
            }
         }
      }

      NativeImage ball = s.day.isEmpty() ? (s.rawSun != null ? s.rawSun : null) : null;
      if (ball != null) {
         int d = 90;
         try (NativeImage p = small(ball, 0, 0, ball.getWidth(), ball.getHeight(), d, d)) {
            for (int y = 0; y < d; y++) {
               for (int x = 0; x < d; x++) {
                  int px = (w - d) / 2 + x;
                  int py = (h - d) / 2 + y;
                  out.setPixel(px, py, blend(out.getPixel(px, py), p.getPixel(x, y), 1.0F, true));
               }
            }
         }
      } else if (s.day.isEmpty() && s.end.isEmpty() && s.rawMoon != null) {
         int d = 80;
         try (NativeImage p = small(s.rawMoon, 0, 0, s.rawMoon.getWidth() / 4, s.rawMoon.getHeight() / 2, d, d)) {
            for (int y = 0; y < d; y++) {
               for (int x = 0; x < d; x++) {
                  int px = (w - d) / 2 + x;
                  int py = (h - d) / 2 + y;
                  out.setPixel(px, py, blend(out.getPixel(px, py), p.getPixel(x, y), 1.0F, true));
               }
            }
         }
      }

      return out;
   }

   static int blend(int d, int s, float alpha, boolean add) {
      float a = (s >>> 24) / 255.0F * alpha;
      int out = 0xFF000000;

      for (int sh = 0; sh <= 16; sh += 8) {
         float v = (s >> sh & 0xFF) * a + (d >> sh & 0xFF) * (add ? 1.0F : 1.0F - a);
         out |= Math.min(255, (int)v) << sh;
      }

      return out;
   }

   /** Schlichter Hintergrund hinter den Schichten. up: 0 am Horizont, 1 ganz oben. */
   public static int back(float day, float dawn, float up) {
      float u = Math.max(0.0F, Math.min(1.0F, up));
      int d = Draw.mix(0xFFB7D2FF, 0xFF78A7FF, Math.min(1.0F, u * 2.0F));
      int n = Draw.mix(0xFF090C16, 0xFF03040A, Math.min(1.0F, u * 2.0F));
      int g = Draw.mix(0xFFE39A62, 0xFF3A4C80, Math.min(1.0F, u * 2.2F));
      return Draw.mix(Draw.mix(n, d, day), g, dawn);
   }

   /** Zip oder Ordner, immer mit Größengrenze gelesen. */
   private static final class Box implements AutoCloseable {
      private final Path root;
      private final ZipFile zip;

      Box(Path p) throws IOException {
         this.root = p;
         this.zip = Files.isDirectory(p) ? null : new ZipFile(p.toFile());
      }

      List<String> names() throws IOException {
         List<String> out = new ArrayList<>();
         if (this.zip != null) {
            var e = this.zip.entries();
            while (e.hasMoreElements() && out.size() < 5000) {
               String n = e.nextElement().getName();
               if (wantedName(n)) {
                  out.add(n);
               }
            }
         } else {
            for (String d : new String[]{"assets/minecraft/optifine/sky", "assets/minecraft/mcpatcher/sky", "assets/fabricskyboxes/sky", "assets/nuit/sky"}) {
               Path at = this.root.resolve(d);
               if (Files.isDirectory(at)) {
                  try (Stream<Path> s = Files.walk(at, 6)) {
                     s.limit(5000).forEach(f -> {
                        String n = this.root.relativize(f).toString().replace('\\', '/');
                        if (wantedName(n)) {
                           out.add(n);
                        }
                     });
                  }
               }
            }
         }

         return out;
      }

      private static boolean wantedName(String n) {
         return n.endsWith(".properties") && n.contains("/sky/world") || n.endsWith(".json") && n.contains("/sky/");
      }

      boolean has(String n) {
         return this.zip != null ? this.zip.getEntry(n) != null : this.inside(n) != null;
      }

      private Path inside(String n) {
         Path p = this.root.resolve(n).normalize();
         return p.startsWith(this.root.normalize()) && Files.isRegularFile(p) ? p : null;
      }

      byte[] read(String n, int max) throws IOException {
         if (n.length() > 400 || n.contains("..")) {
            return null;
         }

         InputStream in;
         if (this.zip != null) {
            ZipEntry e = this.zip.getEntry(n);
            if (e == null || e.isDirectory()) {
               return null;
            }

            in = this.zip.getInputStream(e);
         } else {
            Path p = this.inside(n);
            if (p == null) {
               return null;
            }

            in = Files.newInputStream(p);
         }

         try (in) {
            byte[] d = in.readNBytes(max + 1);
            return d.length > max ? null : d;
         }
      }

      @Override
      public void close() throws IOException {
         if (this.zip != null) {
            this.zip.close();
         }
      }
   }
}
