package methodlive;

import java.lang.instrument.ClassDefinition;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.ClassReader;

/** Läuft im Spiel. „inject“ holt den Client herein, „eject“ stellt den Originalcode wieder her. */
public final class Agent {
   static final String STATE = "method.live";
   private static Instrumentation inst;
   private static ClassLoader game;
   private static Class<?> live;
   private static MethodHandles.Lookup all;
   private static Map<String, List<Hook>> hooks;
   private static Path jar;
   /** Die Klassen, wie sie vor uns waren (samt Eingriffen anderer Mods). Damit wird beim Entfernen wirklich zurückgesetzt. */
   private static final Map<String, byte[]> ORIGINAL = new java.util.concurrent.ConcurrentHashMap<>();
   private static ClassFileTransformer weaver;
   private static volatile Throwable broken;
   private static String note = "";

   private Agent() {
   }

   private static final class Stop extends Exception {
      Stop(String m) {
         super(m, null, false, false);
      }
   }

   public static synchronized void agentmain(String args, Instrumentation now) {
      String[] a = args.split("\\|", 2);
      // Java gibt bei jedem Anhängen ein neues Objekt. Nur beim ersten kann der Einweber wieder abgemeldet werden.
      if (inst == null) {
         inst = now;
      }

      try {
         if (a[0].equals("inject")) {
            inject(Path.of(a[1]), inst);
            state("on", note);
            watch(Path.of(a[1]));
         } else {
            eject(inst);
            state("off", "");
         }
      } catch (Throwable e) {
         Throwable t = e;
         while ((t instanceof java.lang.reflect.InvocationTargetException || t instanceof java.util.concurrent.ExecutionException) && t.getCause() != null) {
            t = t.getCause();
         }

         if (!(t instanceof Stop)) {
            t.printStackTrace();
         }

         state(weaver == null ? "off" : "on", t instanceof Stop || t.getMessage() != null && t instanceof IllegalStateException ? t.getMessage() : t.toString());
      }
   }

   private static void state(String s, String msg) {
      System.setProperty(STATE + ".msg", msg);
      System.setProperty(STATE, s);
   }

   private static void inject(Path dir, Instrumentation inst) throws Throwable {
      if (weaver != null) {
         return;
      }

      // So hieß der Client bis 1.9.23. Beide zusammen im selben Spiel würden sich gegenseitig stören
      if ("on".equals(System.getProperty("allah.live"))) {
         throw new Stop("In diesem Spiel ist noch der Allah Client drin. Entferne ihn in seiner App, dann geht es hier");
      }

      if (live == null) {
         load(dir, inst);
      }

      call("prepare", new Class<?>[]{MethodHandles.Lookup.class, Path.class}, all, jar);
      try {
         weave(inst);
         call("start", new Class<?>[0]);
      } catch (Throwable e) {
         try {
            call("stop", new Class<?>[0]);
         } finally {
            unweave(inst);
         }

         throw e;
      }
   }

   private static void eject(Instrumentation inst) throws Throwable {
      if (weaver != null) {
         try {
            call("stop", new Class<?>[0]);
         } finally {
            unweave(inst);
         }

         call("clean", new Class<?>[0]);
      }
   }

   /** Aus dem Menü im Spiel entfernt. Die Datei sagt der App Bescheid. */
   private static synchronized void self(Path dir) {
      try {
         eject(inst);
         state("off", "");
         Files.writeString(dir.resolve("off-" + ProcessHandle.current().pid()), "");
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   private static Thread guard;

   /** Die App, die uns hereingeholt hat. Steht nicht da, wenn ohne Fenster injiziert wurde. */
   private static ProcessHandle owner(Path dir) {
      try {
         String s = Files.readString(dir.toAbsolutePath().resolveSibling("app-" + ProcessHandle.current().pid())).trim();
         return ProcessHandle.of(Long.parseLong(s)).filter(ProcessHandle::isAlive).orElse(null);
      } catch (Exception e) {
         return null;
      }
   }

   /** Ist die App zu, abgestürzt oder im Task-Manager beendet, geht auch der Client aus dem Spiel. */
   private static void watch(Path dir) {
      ProcessHandle first = owner(dir);
      if (first == null || guard != null && guard.isAlive()) {
         return;
      }

      guard = new Thread(() -> {
         ProcessHandle app = first;

         try {
            while (weaver != null) {
               if (!app.isAlive()) {
                  // Eine neue App kann das Spiel schon übernommen haben
                  app = owner(dir);
                  if (app == null) {
                     self(dir);
                     // Klappt es gerade nicht, zum Beispiel beim Laden, gleich noch einmal
                     if (weaver == null) {
                        return;
                     }

                     app = first;
                  }
               }

               Thread.sleep(700L);
            }
         } catch (InterruptedException e) {
            return;
         }
      }, "Method Client App");
      guard.setDaemon(true);
      guard.start();
   }

   private static void call(String name, Class<?>[] t, Object... a) throws Throwable {
      live.getMethod(name, t).invoke(null, a);
   }

   /** Nur ein Teil der Klassen kam ins Spiel. Java lädt jeden Namen nur einmal, darum hilft dann nur ein Neustart. */
   private static boolean half;
   private static final String RESTART = "Hier war schon ein anderer Client drin. Starte Minecraft einmal neu, dann geht es";

   private static void load(Path dir, Instrumentation inst) throws Throwable {
      if (half) {
         throw new Stop(RESTART);
      }

      ClassLoader found = null;
      Set<String> names = new HashSet<>();
      for (Class<?> c : inst.getAllLoadedClasses()) {
         String n = c.getName();
         if (n.equals("net.minecraft.client.main.Main") && c.getClassLoader() != null) {
            // Unter Fabric gibt es die Startklasse im Spiel-Lader; der App-Lader hätte sonst nur eine leere Hülle.
            found = c.getClassLoader();
         } else if (n.startsWith("net.neoforged.") || n.startsWith("net.minecraftforge.") || n.startsWith("cpw.mods.") || n.startsWith("org.quiltmc.loader.")) {
            throw new Stop("Dieses Spiel läuft mit Forge, NeoForge oder Quilt. Das geht nicht, nur normales Minecraft und Fabric");
         } else if (n.equals("methodclient.MethodClient") || n.equals("allahclient.AllahClient") && System.getProperty("allah.live") == null) {
            throw new Stop("Der Client ist hier schon fest als Mod installiert. Entferne ihn und starte das Spiel einmal neu");
         } else if (n.equals("net.minecraft.class_310")) {
            names.add(n);
         }
      }

      if (found == null) {
         throw new Stop("Kein Minecraft in diesem Prozess gefunden");
      }

      String v = null;
      for (java.net.URL u : java.util.Collections.list(found.getResources("version.json"))) {
         try (var in = u.openStream()) {
            String s = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(s);
            if (v == null && s.contains("world_version") && m.find()) {
               v = m.group(1);
            }
         }
      }

      if (v == null || !v.matches("[0-9A-Za-z.+-]+")) {
         throw new Stop("Minecraft-Version nicht erkannt");
      }

      Path p = dir.resolve(v + ".jar");
      if (!Files.exists(p)) {
         p = dir.resolve(v + (names.isEmpty() ? "-vanilla.jar" : "-fabric.jar"));
      }

      if (!Files.exists(p)) {
         throw new Stop("Minecraft " + v + " wird nicht unterstützt");
      }

      inst.redefineModule(Object.class.getModule(), Set.of(), Map.of(), Map.of("java.lang.invoke", Set.of(Agent.class.getModule())), Set.of(), Map.of());
      var f = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
      f.setAccessible(true);
      all = (MethodHandles.Lookup)f.get(null);

      Map<String, byte[]> cls = new LinkedHashMap<>();
      try (JarFile j = new JarFile(p.toFile())) {
         for (var e : java.util.Collections.list(j.entries())) {
            if (e.getName().endsWith(".class")) {
               cls.put(e.getName().substring(0, e.getName().length() - 6), j.getInputStream(e).readAllBytes());
            }
         }

         hooks = Hook.read(new String(j.getInputStream(j.getEntry("hooks.txt")).readAllBytes(), StandardCharsets.UTF_8));
      }

      MethodHandle define = all.findVirtual(ClassLoader.class, "defineClass", MethodType.methodType(Class.class, String.class, byte[].class, int.class, int.class, ProtectionDomain.class));
      Set<String> done = new HashSet<>();
      half = true;
      for (String n : cls.keySet()) {
         define(n, cls, done, define, found);
      }

      half = false;

      game = found;
      jar = p;
      live = Class.forName("methodclient.live.Live", false, game);
      live.getField("leave").set(null, (Runnable)() -> new Thread(() -> self(dir), "Method Client entfernen").start());
   }

   /** Oberklassen zuerst, sonst findet der Klassenlader sie nicht. */
   private static void define(String n, Map<String, byte[]> cls, Set<String> done, MethodHandle h, ClassLoader l) throws Throwable {
      byte[] b = cls.get(n);
      if (b != null && done.add(n)) {
         ClassReader r = new ClassReader(b);
         define(r.getSuperName(), cls, done, h, l);
         for (String i : r.getInterfaces()) {
            define(i, cls, done, h, l);
         }

         try {
            Class<?> c = (Class<?>)h.invoke(l, n.replace('/', '.'), b, 0, b.length, (ProtectionDomain)null);
         } catch (LinkageError e) {
            if (String.valueOf(e.getMessage()).contains("duplicate")) {
               throw new Stop(RESTART);
            }

            throw e;
         }
      }
   }

   private static Class<?>[] targets(Instrumentation inst) {
      List<Class<?>> l = new ArrayList<>();
      for (Class<?> c : inst.getAllLoadedClasses()) {
         if (c.getClassLoader() == game && hooks.containsKey(c.getName().replace('.', '/'))) {
            l.add(c);
         }
      }

      return l.toArray(new Class<?>[0]);
   }

   private static void weave(Instrumentation inst) throws Throwable {
      broken = null;
      ClassFileTransformer t = new ClassFileTransformer() {
         @Override
         public byte[] transform(ClassLoader l, String name, Class<?> c, ProtectionDomain d, byte[] b) {
            List<Hook> h = l == game && name != null ? hooks.get(name) : null;
            if (h == null) {
               return null;
            }

            try {
               byte[] o = ORIGINAL.putIfAbsent(name, b);
               return Weaver.weave(o == null ? b : o, h, game::getResourceAsStream, m -> {
                  if (!m.optional()) {
                     System.err.println("[Method Client] Eingriff fehlt: " + m.target() + "." + m.name() + " " + m.hook());
                  }
               });
            } catch (Throwable e) {
               broken = e;
               return null;
            }
         }
      };
      inst.addTransformer(t, true);
      weaver = t;
      List<Class<?>> bad = apply(inst, false);
      if (broken != null) {
         throw broken;
      }

      for (Class<?> c : bad) {
         if (hooks.get(c.getName().replace('.', '/')).stream().anyMatch(h -> h.hook().startsWith("live$tick"))) {
            throw new Stop("Eine andere Mod blockiert den Client in diesem Spiel");
         }
      }

      note = bad.isEmpty() ? "" : "Wegen anderer Mods gehen hier einige Module nicht (" + bad.size() + ")";
   }

   /** Einweben über den Transformer; zurück als Neudefinition, denn nur die gilt für Java als neuer Ausgangsstand. */
   private static void change(Instrumentation inst, boolean back, Class<?>... l) throws Exception {
      if (!back) {
         inst.retransformClasses(l);
         return;
      }

      List<ClassDefinition> d = new ArrayList<>();
      for (Class<?> c : l) {
         byte[] b = ORIGINAL.get(c.getName().replace('.', '/'));
         if (b != null) {
            d.add(new ClassDefinition(c, b));
         }
      }

      inst.redefineClasses(d.toArray(new ClassDefinition[0]));
   }

   /** Alle Ziele auf einmal. Weigert sich Java bei einer Klasse, dann einzeln, damit nur diese ausfällt. */
   private static List<Class<?>> apply(Instrumentation inst, boolean back) {
      List<Class<?>> bad = new ArrayList<>();
      try {
         change(inst, back, targets(inst));
      } catch (Throwable e) {
         for (Class<?> c : targets(inst)) {
            try {
               change(inst, back, c);
            } catch (Throwable x) {
               System.err.println("[Method Client] " + c.getName() + ": " + x);
               bad.add(c);
            }
         }
      }

      return bad;
   }

   private static void unweave(Instrumentation inst) throws Throwable {
      if (weaver != null) {
         inst.removeTransformer(weaver);
         weaver = null;
         apply(inst, true);
      }
   }
}
