package livetest;

import java.lang.instrument.*;
import java.lang.invoke.MethodHandles;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.ProtectionDomain;
import java.util.*;

/** args: phase|LiveTest.class. Phase „rein“ prüft, dass keine Minecraft-Klasse mehr auf uns verweist. */
public class TestAgent {
   static Class<?> test;

   public static void agentmain(String args, Instrumentation inst) throws Throwable {
      String[] a = args.split("\\|");
      Class<?> boot = null;
      List<Class<?>> mc = new ArrayList<>();
      for (Class<?> c : inst.getAllLoadedClasses()) if (c.getName().equals("methodclient.live.Boot")) boot = c;
      if (a[0].equals("rein")) {
         ClassLoader l = boot.getClassLoader();
         var f = methodlive.Agent.class.getDeclaredField("hooks");
         f.setAccessible(true);
         Set<?> want = ((Map<?, ?>)f.get(null)).keySet();
         for (Class<?> c : inst.getAllLoadedClasses()) if (c.getClassLoader() == l && want.contains(c.getName().replace('.', '/'))) mc.add(c);
         var of = methodlive.Agent.class.getDeclaredField("ORIGINAL");
         of.setAccessible(true);
         int od = 0;
         for (Object b : ((Map<?, ?>)of.get(null)).values()) if (calls((byte[])b)) od++;
         System.out.println("[PROBE] gemerkte Originale mit unserem Code: " + od);
         List<String> dirty = new ArrayList<>();
         ClassFileTransformer t = new ClassFileTransformer() {
            @Override public byte[] transform(ClassLoader x, String n, Class<?> c, ProtectionDomain d, byte[] b) {
               if (calls(b)) dirty.add(n);
               return null;
            }
         };
         inst.addTransformer(t, true);
         inst.retransformClasses(mc.toArray(new Class<?>[0]));
         inst.removeTransformer(t);
         System.out.println("[PROBE] Aufrufe zum Client in " + dirty.size() + " von " + mc.size() + " Klassen " + (dirty.size() > 6 ? "" : dirty));
         return;
      }
      if (test == null) {
         MethodHandles.Lookup all = (MethodHandles.Lookup)boot.getField("all").get(null);
         byte[] b = Files.readAllBytes(Path.of(a[1]));
         test = (Class<?>)all.findVirtual(ClassLoader.class, "defineClass", java.lang.invoke.MethodType.methodType(Class.class, String.class, byte[].class, int.class, int.class)).invokeWithArguments(boot.getClassLoader(), "methodtest.LiveTest", b, 0, b.length);
      }
      try { test.getMethod("run", String.class).invoke(null, a[0]); } catch (Throwable e) { System.out.println("[PROBE] FAIL " + a[0]); e.printStackTrace(); }
   }

   /** Alte Namen dürfen in der Tabelle stehen bleiben, es zählt nur, ob noch Code zu uns springt. */
   static boolean calls(byte[] b) {
      var k = new methodlive.asm.tree.ClassNode();
      new methodlive.asm.ClassReader(b).accept(k, 0);
      for (var m : k.methods) for (var i : m.instructions) if (i instanceof methodlive.asm.tree.MethodInsnNode y && y.owner.startsWith("methodclient/")) return true;
      return false;
   }
}
