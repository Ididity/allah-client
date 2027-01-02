import methodlive.Hook;
import methodlive.Weaver;
import java.io.File;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.jar.*;

/** Verify live.jar klassenpfad: lässt Java selbst alle eigenen und alle eingewebten Klassen prüfen, wie später im Spiel. */
public class Verify extends URLClassLoader {
   final Map<String, byte[]> own = new TreeMap<>();
   final Map<String, List<Hook>> hooks;

   Verify(URL[] u, JarFile j) throws Exception {
      super(u, ClassLoader.getPlatformClassLoader());
      for (JarEntry e : Collections.list(j.entries())) if (e.getName().endsWith(".class")) own.put(e.getName().replace(".class", "").replace('/', '.'), j.getInputStream(e).readAllBytes());
      hooks = Hook.read(new String(j.getInputStream(j.getEntry("hooks.txt")).readAllBytes(), StandardCharsets.UTF_8));
   }

   @Override protected Class<?> findClass(String n) throws ClassNotFoundException {
      byte[] b = own.get(n);
      try {
         List<Hook> h = hooks.get(n.replace('.', '/'));
         var in = b != null ? null : getResourceAsStream(n.replace('.', '/') + ".class");
         if (in != null) { b = in.readAllBytes(); if (h != null) b = Weaver.weave(b, h, this::getResourceAsStream, x -> {}); }
      } catch (java.io.IOException e) { throw new ClassNotFoundException(n, e); }
      return b == null ? super.findClass(n) : defineClass(n, b, 0, b.length);
   }

   public static void main(String[] a) throws Exception {
      List<URL> u = new ArrayList<>();
      for (String p : a[1].split(":")) u.add(new File(p).toURI().toURL());
      int bad = 0, n = 0;
      try (Verify v = new Verify(u.toArray(new URL[0]), new JarFile(a[0]))) {
         List<String> all = new ArrayList<>(v.own.keySet());
         v.hooks.keySet().forEach(k -> all.add(k.replace('/', '.')));
         for (String c : all) {
            n++;
            try { Class.forName(c, false, v).getDeclaredMethods(); } catch (Throwable e) { bad++; System.err.println("PRÜFUNG " + c + ": " + e.toString().lines().limit(14).reduce("", (x, y) -> x + "\n   " + y)); }
         }
      }
      System.out.println(new File(a[0]).getName() + ": " + n + " Klassen geprüft, Fehler " + bad);
      if (bad > 0) System.exit(1);
   }
}
