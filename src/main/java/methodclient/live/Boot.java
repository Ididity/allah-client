package methodclient.live;

import java.lang.invoke.CallSite;
import java.lang.invoke.ConstantCallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Verbindet Zugriffe auf private Minecraft-Teile, die sonst Accessor-Mixins oder Access Widener öffnen. */
public final class Boot {
   public static final Object GO = new Object();
   public static MethodHandles.Lookup all;

   private Boot() {
   }

   private static MethodHandle find(ClassLoader l, String kind, String owner, String name, String desc) throws ReflectiveOperationException {
      Class<?> c = Class.forName(owner, false, l);
      if (kind.equals("call") || kind.equals("callstatic")) {
         MethodType t = MethodType.fromMethodDescriptorString(desc, l);
         return kind.equals("call") ? all.findVirtual(c, name, t) : all.findStatic(c, name, t);
      }

      Class<?> f = MethodType.fromMethodDescriptorString("()" + desc, l).returnType();
      return switch (kind) {
         case "get" -> all.findGetter(c, name, f);
         case "set" -> all.findSetter(c, name, f);
         case "getstatic" -> all.findStaticGetter(c, name, f);
         case "setstatic" -> all.findStaticSetter(c, name, f);
         default -> throw new IllegalArgumentException(kind);
      };
   }

   public static CallSite member(MethodHandles.Lookup l, String n, MethodType t, String kind, String owner, String name, String desc) throws ReflectiveOperationException {
      return new ConstantCallSite(find(l.lookupClass().getClassLoader(), kind, owner, name, desc).asType(t));
   }

   public static Op op(MethodHandles.Lookup l, String n, Class<?> t, String kind, String owner, String name, String desc) throws ReflectiveOperationException {
      return new Op(find(l.lookupClass().getClassLoader(), kind, owner, name, desc));
   }
}
