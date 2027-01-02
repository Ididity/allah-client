import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;

/** Shade out.jar klassenordner asm.jar… : Agent mit eigenem, umbenanntem ASM. */
public class Shade {
   public static void main(String[] a) throws Exception {
      Map<String, byte[]> m = new TreeMap<>();
      Path d = Path.of(a[1]);
      try (var s = Files.walk(d)) { for (Path p : (Iterable<Path>)s.filter(x -> x.toString().endsWith(".class"))::iterator) m.put(d.relativize(p).toString(), Files.readAllBytes(p)); }
      for (int i = 2; i < a.length; i++) try (JarFile j = new JarFile(a[i])) { for (JarEntry e : Collections.list(j.entries())) if (e.getName().endsWith(".class") && !e.getName().contains("module-info")) m.put(e.getName(), j.getInputStream(e).readAllBytes()); }
      Manifest f = new Manifest();
      f.getMainAttributes().putValue("Manifest-Version", "1.0");
      f.getMainAttributes().putValue("Agent-Class", "methodlive.Agent");
      f.getMainAttributes().putValue("Can-Retransform-Classes", "true");
      f.getMainAttributes().putValue("Can-Redefine-Classes", "true");
      Remapper r = new Remapper(Opcodes.ASM9) { @Override public String map(String n) { return n.startsWith("org/objectweb/asm/") ? "methodlive/asm/" + n.substring(18) : n; } };
      try (JarOutputStream o = new JarOutputStream(Files.newOutputStream(Path.of(a[0])))) {
         JarEntry x = new JarEntry("META-INF/MANIFEST.MF"); x.setTime(315532800000L); o.putNextEntry(x); f.write(o);
         for (byte[] b : m.values()) { ClassReader c = new ClassReader(b); ClassWriter w = new ClassWriter(0); c.accept(new ClassRemapper(w, r), 0); x = new JarEntry(r.map(c.getClassName()) + ".class"); x.setTime(315532800000L); o.putNextEntry(x); o.write(w.toByteArray()); }
      }
   }
}
