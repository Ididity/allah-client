import static org.objectweb.asm.Opcodes.*;

import methodlive.Hook;
import methodlive.Weaver;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;

/** Macht aus der Mod-Jar eine Jar für das laufende Spiel: Mixins werden statische Haken plus hooks.txt, private Zugriffe laufen über Boot. */
public class Convert {
   static final String LIVE = "methodclient/live/";
   static final Map<String, ClassNode> mc = new HashMap<>(), mod = new TreeMap<>();
   static final Map<String, JarFile> where = new HashMap<>();
   static final Map<String, String> lib = Map.of(
      "org/spongepowered/asm/mixin/injection/callback/CallbackInfo", LIVE + "Call",
      "org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable", LIVE + "Call",
      "com/llamalad7/mixinextras/injector/wrapoperation/Operation", LIVE + "Op");
   static final Map<String, String> target = new HashMap<>();
   static final Map<String, MethodNode> accessor = new HashMap<>();
   static final List<Hook> hooks = new ArrayList<>();
   static final Map<String, ClassNode> out = new TreeMap<>();
   static int bad, indy;

   static void bad(String s) { bad++; System.err.println("FEHLER " + s); }

   static ClassNode mc(String n) {
      if (n == null || n.startsWith("[")) return null;
      ClassNode c = mc.get(n);
      if (c == null && where.containsKey(n)) {
         try {
            JarFile j = where.get(n);
            c = new ClassNode();
            new ClassReader(j.getInputStream(j.getEntry(n + ".class")).readAllBytes()).accept(c, ClassReader.SKIP_DEBUG);
            mc.put(n, c);
         } catch (Exception e) { throw new RuntimeException(n, e); }
      }
      return c;
   }

   static AnnotationNode ann(List<AnnotationNode> a, List<AnnotationNode> b, String end) {
      for (List<AnnotationNode> l : Arrays.asList(a, b)) if (l != null) for (AnnotationNode n : l) if (n.desc.endsWith("/" + end + ";")) return n;
      return null;
   }

   static AnnotationNode ann(MethodNode m, String end) { return ann(m.visibleAnnotations, m.invisibleAnnotations, end); }

   @SuppressWarnings("unchecked")
   static <T> T val(AnnotationNode a, String k, T def) {
      if (a.values != null) for (int i = 0; i < a.values.size(); i += 2) if (a.values.get(i).equals(k)) return (T)a.values.get(i + 1);
      return def;
   }

   public static void main(String[] a) throws Exception {
      for (String f : a[1].split(":")) {
         JarFile j = new JarFile(f);
         for (JarEntry e : Collections.list(j.entries())) if (e.getName().endsWith(".class")) where.putIfAbsent(e.getName().substring(0, e.getName().length() - 6), j);
      }
      Map<String, byte[]> res = new TreeMap<>();
      try (JarFile j = new JarFile(a[0])) {
         for (JarEntry e : Collections.list(j.entries())) {
            byte[] b = j.getInputStream(e).readAllBytes();
            String n = e.getName();
            if (n.endsWith(".class")) {
               ClassNode c = new ClassNode();
               new ClassReader(b).accept(c, 0);
               if (!c.name.endsWith("/FabricEntry") && !c.name.equals("methodclient/mixin/Plugin")) mod.put(c.name, c);
            } else if (n.startsWith("assets/") || n.equals("methodclient.version")) res.put(n, b);
         }
      }
      for (ClassNode c : mod.values()) {
         AnnotationNode m = ann(c.visibleAnnotations, c.invisibleAnnotations, "Mixin");
         if (m == null) continue;
         List<Type> v = val(m, "value", List.of());
         List<String> t = val(m, "targets", List.of());
         String n = !v.isEmpty() ? v.get(0).getInternalName() : t.get(0).replace('.', '/');
         if (mc(n) == null) bad("Ziel fehlt " + n);
         target.put(c.name, n);
         if ((c.access & ACC_INTERFACE) != 0) for (MethodNode x : c.methods) accessor.put(c.name + "." + x.name + x.desc, x);
      }
      for (ClassNode c : mod.values()) {
         String t = target.get(c.name);
         if (t != null && (c.access & ACC_INTERFACE) != 0) continue;
         if (t != null) hook(c, t);
         else if (!c.name.equals(LIVE + "LiveMixins")) out.put(c.name, c);
      }
      Map<String, String> names = new HashMap<>(lib);
      names.putAll(target);
      Map<String, byte[]> done = new TreeMap<>();
      List<ClassNode> ready = new ArrayList<>();
      for (ClassNode c : out.values()) {
         c.methods.forEach(m -> calls(c, m));
         ClassNode r = new ClassNode();
         c.accept(new ClassRemapper(r, new Remapper(ASM9) {
            @Override public String map(String n) { return names.getOrDefault(n, n); }
         }));
         r.visibleAnnotations = r.invisibleAnnotations = null;
         for (MethodNode m : r.methods) { m.visibleAnnotations = m.invisibleAnnotations = null; m.visibleParameterAnnotations = m.invisibleParameterAnnotations = null; }
         r.access |= ACC_PUBLIC;
         for (MethodNode m : r.methods) if ((m.access & ACC_PRIVATE) == 0 && !m.name.equals("<clinit>")) m.access = m.access & ~ACC_PROTECTED | ACC_PUBLIC;
         for (FieldNode m : r.fields) if ((m.access & ACC_PRIVATE) == 0) m.access = m.access & ~ACC_PROTECTED | ACC_PUBLIC;
         r.innerClasses.removeIf(i -> i.name.startsWith("org/spongepowered") || i.name.startsWith(LIVE + "LiveMixins"));
         r.nestHostClass = r.nestHostClass != null && r.nestHostClass.equals(LIVE + "LiveMixins") ? null : r.nestHostClass;
         if (r.outerClass != null && r.outerClass.equals(LIVE + "LiveMixins")) r.outerClass = null;
         ready.add(r);
      }
      for (ClassNode r : ready) out.put(r.name, r);
      for (ClassNode r : ready) {
         r.methods.forEach(m -> access(r, m));
         check(r);
         ClassWriter w = new ClassWriter(r.name.endsWith("$W") ? ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS : ClassWriter.COMPUTE_MAXS) {
            @Override protected String getCommonSuperClass(String x, String y) { return "java/lang/Object"; }
         };
         r.accept(w);
         done.put(r.name + ".class", w.toByteArray());
      }
      // Probe: alle Haken müssen in den Originalklassen greifen.
      StringBuilder sb = new StringBuilder();
      for (Hook h : hooks) sb.append(h.line()).append('\n');
      for (var e : Hook.read(sb.toString()).entrySet()) {
         JarFile j = where.get(e.getKey());
         Weaver.weave(j.getInputStream(j.getEntry(e.getKey() + ".class")).readAllBytes(), e.getValue(), n -> null, h -> { if (!h.optional()) bad("greift nicht: " + h); });
      }
      res.put("hooks.txt", sb.toString().getBytes(StandardCharsets.UTF_8));
      res.putAll(done);
      Files.createDirectories(Path.of(a[2]).getParent());
      try (JarOutputStream o = new JarOutputStream(Files.newOutputStream(Path.of(a[2])))) {
         for (var e : res.entrySet()) { JarEntry x = new JarEntry(e.getKey()); x.setTime(315532800000L); o.putNextEntry(x); o.write(e.getValue()); }
      }
      System.out.println(a[2].replaceAll(".*/", "") + ": Klassen " + done.size() + ", Haken " + hooks.size() + ", private Zugriffe " + indy + ", Fehler " + bad);
      if (bad > 0) System.exit(1);
   }

   // ---- Mixin-Klasse -> statische Haken
   static void hook(ClassNode c, String t) {
      String self = c.name, H = LIVE + "hook/" + c.name.substring(c.name.lastIndexOf('/') + 1).replace("LiveMixins$", "Live");
      Set<String> own = new HashSet<>(), stat = new HashSet<>();
      List<MethodNode> keep = new ArrayList<>();
      for (MethodNode m : c.methods) {
         if (m.name.equals("<init>") || ann(m, "Shadow") != null) continue;
         keep.add(m);
         own.add(m.name + m.desc);
         if ((m.access & ACC_STATIC) != 0) stat.add(m.name + m.desc);
      }
      List<FieldNode> fields = new ArrayList<>();
      for (FieldNode f : c.fields) if (ann(f.visibleAnnotations, f.invisibleAnnotations, "Shadow") == null) {
         if ((f.access & ACC_STATIC) == 0) bad("Feld nicht static: " + self + "." + f.name);
         f.access = ACC_PUBLIC | ACC_STATIC;
         f.visibleAnnotations = f.invisibleAnnotations = null;
         own.add(f.name); fields.add(f);
      }
      ClassNode h = new ClassNode();
      h.version = c.version; h.access = ACC_PUBLIC | ACC_SUPER; h.name = H; h.superName = "java/lang/Object"; h.fields = fields; h.methods = keep; h.sourceFile = c.sourceFile;
      h.innerClasses = c.innerClasses;
      ClassNode w = new ClassNode();
      w.version = c.version; w.access = ACC_PUBLIC | ACC_SUPER; w.name = H + "$W"; w.superName = "java/lang/Object";
      for (MethodNode m : keep) {
         boolean st = (m.access & ACC_STATIC) != 0;
         for (AbstractInsnNode i : m.instructions) {
            if (i instanceof MethodInsnNode x && x.owner.equals(self) && own.contains(x.name + x.desc)) {
               if (!stat.contains(x.name + x.desc)) x.desc = "(L" + self + ";" + x.desc.substring(1);
               x.owner = H; x.setOpcode(INVOKESTATIC); x.itf = false;
            } else if (i instanceof FieldInsnNode x && x.owner.equals(self) && own.contains(x.name)) x.owner = H;
            else if (i instanceof InvokeDynamicInsnNode x) for (int k = 0; k < x.bsmArgs.length; k++) if (x.bsmArgs[k] instanceof Handle g && g.getOwner().equals(self) && own.contains(g.getName() + g.getDesc()))
               x.bsmArgs[k] = new Handle(H_INVOKESTATIC, H, g.getName(), stat.contains(g.getName() + g.getDesc()) ? g.getDesc() : "(L" + self + ";" + g.getDesc().substring(1), false);
         }
         inject(m, t, H, w, st, st ? m.desc : "(L" + self + ";" + m.desc.substring(1));
      }
      for (MethodNode m : keep) {
         if ((m.access & ACC_STATIC) == 0) { m.desc = "(L" + self + ";" + m.desc.substring(1); m.signature = null; }
         m.access = ACC_PUBLIC | ACC_STATIC | m.access & ACC_SYNTHETIC;
         if (m.name.equals("<clinit>")) m.access = ACC_STATIC;
      }
      out.put(H, h);
      if (!w.methods.isEmpty()) out.put(w.name, w);
   }

   static String fix(String desc) { for (var e : lib.entrySet()) desc = desc.replace("L" + e.getKey() + ";", "L" + e.getValue() + ";"); return desc; }

   static void inject(MethodNode m, String t, String H, ClassNode w, boolean st, String hd0) {
      String kind = null;
      AnnotationNode a = null;
      for (String k : List.of("Inject", "ModifyVariable", "ModifyReturnValue", "ModifyExpressionValue", "WrapOperation", "WrapWithCondition", "Redirect", "ModifyArgs", "ModifyArg", "ModifyConstant", "Overwrite")) if ((a = ann(m, k)) != null) { kind = k; break; }
      if (kind == null) return;
      Object at0 = val(a, "at", null);
      AnnotationNode at = at0 instanceof List<?> l ? (AnnotationNode)l.get(0) : (AnnotationNode)at0;
      String where = val(at, "value", "");
      List<String> ms = val(a, "method", List.of());
      Object req = val(a, "require", null);
      boolean opt = req != null && (Integer)req == 0, cut = val(a, "cancellable", false);
      String hd = fix(st ? hd0 : "(L" + t + ";" + m.desc.substring(1));
      Type[] own = Type.getArgumentTypes(m.desc);
      Type hr = Type.getReturnType(m.desc);
      for (String s : ms) {
         if (s.startsWith("L") && s.contains(";") && s.indexOf(';') < (s.indexOf('(') < 0 ? 999 : s.indexOf('('))) s = s.substring(s.indexOf(';') + 1);
         int p = s.indexOf('(');
         String n = p < 0 ? s : s.substring(0, p), d = p < 0 ? null : s.substring(p);
         MethodNode tm = null;
         for (MethodNode x : mc(t).methods) if (x.name.equals(n) && (d == null || x.desc.equals(d)) && (x.access & (ACC_BRIDGE | ACC_ABSTRACT)) == 0 && (d != null || fits(kind, own, hr, x))) { tm = x; break; }
         if (tm == null) { bad("Methode fehlt: " + t + "." + s + " für " + m.name); continue; }
         boolean ts = (tm.access & ACC_STATIC) != 0;
         if (ts && !st) { bad("Haken nicht static: " + m.name); continue; }
         Type[] ta = Type.getArgumentTypes(tm.desc);
         Type tr = Type.getReturnType(tm.desc), T = Type.getObjectType(t);
         List<Type> ctx = new ArrayList<>();
         if (!ts) ctx.add(T);
         ctx.addAll(List.of(ta));
         List<Type> wa = new ArrayList<>();
         Type wr = Type.VOID_TYPE;
         String k, extra = "";
         switch (kind) {
            case "Inject" -> {
               wa.addAll(ctx);
               switch (where) {
                  case "HEAD" -> { k = cut ? "CUT" : "HEAD"; if (cut) wr = Type.getObjectType("java/lang/Object"); }
                  case "RETURN", "TAIL" -> {
                     k = where.equals("TAIL") ? "TAIL" : "RET";
                     // Fragt der Haken nach dem Ergebnis, muss er es auch bekommen
                     boolean asks = false;
                     for (AbstractInsnNode i : m.instructions) asks |= i instanceof MethodInsnNode x && x.name.startsWith("getReturnValue");
                     if (cut || asks) { if (tr.getSort() == Type.VOID || !k.equals("RET")) { bad("Abbruch oder Ergebnis am Ende: " + m.name); continue; } k = "VAL"; wa.add(0, tr); wr = tr; }
                  }
                  case "FIELD" -> { k = "BEFORE"; Integer op = val(at, "opcode", -1); String tg = val(at, "target", ""); extra = op + tg; }
                  // Mitten in der Methode, vor oder nach einem Aufruf. Abbrechen geht von dort nicht
                  case "INVOKE" -> {
                     if (cut) { bad("Abbruch mitten in der Methode: " + m.name); continue; }
                     k = val(at, "shift", null) instanceof String[] e && e[1].equals("AFTER") ? "PAST" : "BEFORE"; extra = val(at, "target", "");
                  }
                  default -> { bad("Stelle " + where + " für " + m.name); continue; }
               }
            }
            case "ModifyReturnValue" -> { k = "VAL"; wa.add(tr); wa.addAll(ctx); wr = tr; }
            case "ModifyVariable" -> {
               k = "VAR"; int ord = val(a, "ordinal", -1), i = 0, idx = -1, cnt = 0;
               for (; i < ta.length; i++) if (ta[i].equals(hr) && (cnt++ == ord || ord < 0 && idx < 0)) idx = i;
               if (idx < 0 || ord < 0 && cnt != 1) { bad("Argument unklar: " + m.name + " in " + tm.name + tm.desc); continue; }
               extra = "" + idx; wa.add(hr); wa.addAll(ctx); wr = hr;
            }
            case "ModifyExpressionValue" -> {
               k = "AFTER"; extra = val(at, "target", "");
               if (where.equals("FIELD")) {
                  String o = extra.substring(1, extra.indexOf(';'));
                  Object[] fd = find(o, extra.substring(o.length() + 2, extra.indexOf(':')), extra.substring(extra.indexOf(':') + 1));
                  extra = (fd != null && ((Integer)fd[1] & ACC_STATIC) != 0 ? GETSTATIC : GETFIELD) + extra;
               }
               wa.add(hr); if (!ts) wa.add(T); wr = hr;
            }
            case "WrapOperation", "WrapWithCondition" -> {
               k = "WRAP"; extra = val(at, "target", "");
               int cntArgs = own.length - (kind.equals("WrapOperation") ? 1 : 0);
               for (int i = 0; i < cntArgs; i++) wa.add(own[i]);
               if (!ts) wa.add(T);
               wr = Type.getReturnType(extra.substring(extra.indexOf('(')));
            }
            default -> { bad("Art " + kind); continue; }
         }
         String wn = m.name + "$" + w.methods.size(), wd = Type.getMethodDescriptor(wr, wa.toArray(new Type[0]));
         MethodNode g = new MethodNode(ACC_PUBLIC | ACC_STATIC, wn, wd, null, null);
         gen(g, kind, k, m, st, ts, own, hd, H, tm, wa, wr, extra, t);
         w.methods.add(g);
         hooks.add(new Hook(k, t, tm.name, tm.desc, w.name, wn, wd, extra, opt));
      }
   }

      static boolean fits(String kind, Type[] own, Type hr, MethodNode x) {
      Type[] ta = Type.getArgumentTypes(x.desc);
      if (kind.equals("ModifyReturnValue")) return Type.getReturnType(x.desc).equals(hr) && prefix(own, 1, ta, own.length - 1);
      if (kind.equals("Inject")) return prefix(own, 0, ta, own.length - 1) && (own.length == 1 || ta.length == own.length - 1);
      return true;
   }

   static boolean prefix(Type[] own, int from, Type[] ta, int n) {
      if (n > ta.length) return false;
      for (int i = 0; i < n; i++) if (!own[from + i].equals(ta[i])) return false;
      return true;
   }

   static void box(MethodNode g, Type t) { if (t.getSort() < Type.ARRAY) { String b = Weaver.box(t)[0]; g.visitMethodInsn(INVOKESTATIC, b, "valueOf", "(" + t + ")L" + b + ";", false); } }

   static void unbox(MethodNode g, Type t) {
      if (t.getSort() < Type.ARRAY) { String[] b = Weaver.box(t); g.visitTypeInsn(CHECKCAST, b[0]); g.visitMethodInsn(INVOKEVIRTUAL, b[0], b[1], "()" + t, false); }
      else g.visitTypeInsn(CHECKCAST, t.getInternalName());
   }

   static void load(MethodNode g, List<Type> wa, int i) { int s = 0; for (int k = 0; k < i; k++) s += wa.get(k).getSize(); g.visitVarInsn(wa.get(i).getOpcode(ILOAD), s); }

   static void gen(MethodNode g, String kind, String k, MethodNode m, boolean st, boolean ts, Type[] own, String hd, String H, MethodNode tm, List<Type> wa, Type wr, String extra, String t) {
      String CALL = LIVE + "Call", OBJ = "java/lang/Object";
      int size = wa.stream().mapToInt(Type::getSize).sum();
      boolean value = k.equals("VAL") || k.equals("VAR") || k.equals("AFTER");
      if (!kind.equals("WrapOperation")) {
         org.objectweb.asm.Label go = new org.objectweb.asm.Label();
         g.visitFieldInsn(GETSTATIC, LIVE + "Live", "on", "Z");
         g.visitJumpInsn(IFNE, go);
         if (kind.equals("WrapWithCondition")) original(g, wa, ts, extra);
         else if (k.equals("CUT")) g.visitFieldInsn(GETSTATIC, LIVE + "Boot", "GO", "L" + OBJ + ";");
         else if (value) load(g, wa, 0);
         g.visitInsn(wr.getOpcode(IRETURN));
         g.visitLabel(go);
      }
      int me = ts ? -1 : value ? 1 : k.equals("WRAP") ? wa.size() - 1 : 0, args = (value ? 1 : 0) + (ts ? 0 : 1);
      if (!st) load(g, wa, me);
      if (kind.equals("Inject")) {
         g.visitTypeInsn(NEW, CALL); g.visitInsn(DUP);
         if (value) { load(g, wa, 0); box(g, wa.get(0)); g.visitMethodInsn(INVOKESPECIAL, CALL, "<init>", "(L" + OBJ + ";)V", false); }
         else g.visitMethodInsn(INVOKESPECIAL, CALL, "<init>", "()V", false);
         g.visitVarInsn(ASTORE, size);
         for (int i = 0; i < own.length - 1; i++) load(g, wa, args + i);
         g.visitVarInsn(ALOAD, size);
         g.visitMethodInsn(INVOKESTATIC, H, m.name, hd, false);
         if (k.equals("CUT")) { g.visitVarInsn(ALOAD, size); g.visitMethodInsn(INVOKEVIRTUAL, CALL, "result", "()L" + OBJ + ";", false); }
         else if (value) {
            org.objectweb.asm.Label same = new org.objectweb.asm.Label();
            g.visitVarInsn(ALOAD, size); g.visitMethodInsn(INVOKEVIRTUAL, CALL, "isCancelled", "()Z", false); g.visitJumpInsn(IFEQ, same);
            g.visitVarInsn(ALOAD, size); g.visitMethodInsn(INVOKEVIRTUAL, CALL, "getReturnValue", "()L" + OBJ + ";", false); unbox(g, wr); g.visitInsn(wr.getOpcode(IRETURN));
            g.visitLabel(same); load(g, wa, 0);
         }
      } else if (value) {
         load(g, wa, 0);
         for (int i = 1; i < own.length; i++) load(g, wa, args + i - 1);
         g.visitMethodInsn(INVOKESTATIC, H, m.name, hd, false);
      } else {
         int n = own.length - (kind.equals("WrapOperation") ? 1 : 0);
         for (int i = 0; i < n; i++) load(g, wa, i);
         if (kind.equals("WrapOperation")) {
            int p = extra.indexOf('('), s = extra.indexOf(';');
            boolean stat = n == Type.getArgumentTypes(extra.substring(p)).length;
            g.visitLdcInsn(new ConstantDynamic("op", "L" + LIVE + "Op;", new Handle(H_INVOKESTATIC, LIVE + "Boot", "op", "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/Class;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)L" + LIVE + "Op;", false),
               stat ? "callstatic" : "call", extra.substring(1, s).replace('/', '.'), extra.substring(s + 1, p), extra.substring(p)));
            g.visitMethodInsn(INVOKESTATIC, H, m.name, hd, false);
         } else {
            org.objectweb.asm.Label skip = new org.objectweb.asm.Label();
            g.visitMethodInsn(INVOKESTATIC, H, m.name, hd, false);
            g.visitJumpInsn(IFEQ, skip); original(g, wa, ts, extra); g.visitLabel(skip);
         }
      }
      g.visitInsn(wr.getOpcode(IRETURN));
      g.visitMaxs(0, 0);
   }

   static void original(MethodNode g, List<Type> wa, boolean ts, String key) {
      int p = key.indexOf('('), s = key.indexOf(';');
      String o = key.substring(1, s);
      for (int i = 0; i < wa.size() - (ts ? 0 : 1); i++) load(g, wa, i);
      boolean itf = (mc(o).access & ACC_INTERFACE) != 0;
      g.visitMethodInsn(itf ? INVOKEINTERFACE : INVOKEVIRTUAL, o, key.substring(s + 1, p), key.substring(p), itf);
   }

   // ---- Accessor-Aufrufe -> direkte Zugriffe
   static void calls(ClassNode c, MethodNode m) {
      for (AbstractInsnNode i : m.instructions.toArray()) {
         if (!(i instanceof MethodInsnNode x)) continue;
         if (lib.containsKey(x.owner) && x.getOpcode() == INVOKEINTERFACE) { x.setOpcode(INVOKEVIRTUAL); x.itf = false; }
         MethodNode g = accessor.get(x.owner + "." + x.name + x.desc);
         if (g == null) continue;
         String t = target.get(x.owner);
         AnnotationNode f = ann(g, "Accessor"), v = ann(g, "Invoker");
         String n = val(f != null ? f : v, "value", "");
         if (v != null) {
            if (n.contains("(")) n = n.substring(0, n.indexOf('('));
            m.instructions.set(i, new MethodInsnNode(INVOKEVIRTUAL, t, n, x.desc, false));
         } else {
            if (n.contains(":")) n = n.substring(0, n.indexOf(':'));
            Type[] p = Type.getArgumentTypes(x.desc);
            m.instructions.set(i, new FieldInsnNode(p.length == 0 ? GETFIELD : PUTFIELD, t, n, (p.length == 0 ? Type.getReturnType(x.desc) : p[0]).getDescriptor()));
         }
      }
   }

   // ---- Zugriffsrechte
   static ClassNode any(String n) { ClassNode c = out.get(n); return c != null ? c : mc(n); }

   static boolean sub(String c, String of) {
      for (ClassNode k = any(c); k != null; k = any(k.superName)) if (k.name.equals(of) || k.interfaces.contains(of)) return true;
      return c.equals(of);
   }

   /** {Klasse, Zugriff} oder null, wenn außerhalb von Minecraft. */
   static Object[] find(String o, String n, String d) {
      ClassNode c = any(o);
      if (c == null) return null;
      if (d.startsWith("(")) { for (MethodNode m : c.methods) if (m.name.equals(n) && m.desc.equals(d)) return new Object[]{c, m.access}; }
      else for (FieldNode f : c.fields) if (f.name.equals(n) && f.desc.equals(d)) return new Object[]{c, f.access};
      Object[] r = c.superName == null ? null : find(c.superName, n, d);
      for (String i : c.interfaces) if (r == null) r = find(i, n, d);
      return r;
   }

   static boolean open(ClassNode me, String owner, Object[] r, boolean stat) {
      int a = (Integer)r[1];
      ClassNode c = (ClassNode)r[0];
      if (secret(owner)) return false;
      if ((a & ACC_PUBLIC) != 0 || out.containsKey(c.name)) return true;
      return (a & ACC_PROTECTED) != 0 && sub(me.name, c.name) && (stat || sub(owner, me.name) || owner.equals(me.superName) && false);
   }

   static void access(ClassNode c, MethodNode m) {
      for (AbstractInsnNode i : m.instructions.toArray()) {
         if (i instanceof MethodInsnNode x) {
            if (x.owner.startsWith("[")) continue;
            Object[] r = find(x.owner, x.name, x.desc);
            if (r == null) { if (any(x.owner) != null && known(x.owner) && !OBJECT.contains(x.name + x.desc)) bad("Methode gibt es nicht: " + x.owner + "." + x.name + x.desc + " in " + c.name + "." + m.name); continue; }
            boolean st = x.getOpcode() == INVOKESTATIC;
            if (open(c, x.owner, r, st) || x.getOpcode() == INVOKESPECIAL && !x.name.equals("<init>") || x.name.equals("<init>") && ((Integer)r[1] & ACC_PROTECTED) != 0 && x.owner.equals(c.superName)) continue;
            if (x.name.equals("<init>")) { bad("privater Konstruktor " + x.owner + x.desc + " in " + c.name); continue; }
            indy(m, i, st ? "callstatic" : "call", x.owner, x.name, x.desc, st ? x.desc : "(L" + x.owner + ";" + x.desc.substring(1));
         } else if (i instanceof FieldInsnNode x) {
            Object[] r = find(x.owner, x.name, x.desc);
            if (r == null) { if (any(x.owner) != null && known(x.owner)) bad("Feld gibt es nicht: " + x.owner + "." + x.name + ":" + x.desc + " in " + c.name); continue; }
            boolean get = x.getOpcode() == GETFIELD || x.getOpcode() == GETSTATIC, st = x.getOpcode() == GETSTATIC || x.getOpcode() == PUTSTATIC;
            if (((Integer)r[1] & ACC_STATIC) != 0 != st) bad("static passt nicht: " + x.owner + "." + x.name);
            boolean fin = !get && ((Integer)r[1] & ACC_FINAL) != 0 && !out.containsKey(((ClassNode)r[0]).name);
            if (fin) bad("Schreibt final: " + x.owner + "." + x.name);
            if (open(c, x.owner, r, st)) continue;
            String o = st ? "" : "L" + x.owner + ";";
            indy(m, i, (get ? "get" : "set") + (st ? "static" : ""), x.owner, x.name, x.desc, get ? "(" + o + ")" + x.desc : "(" + o + x.desc + ")V");
         } else if (i instanceof InvokeDynamicInsnNode x) for (Object b : x.bsmArgs) if (b instanceof Handle h && !h.getOwner().startsWith("[")) {
            Object[] r = find(h.getOwner(), h.getName(), h.getDesc());
            if (r != null && !open(c, h.getOwner(), r, h.getTag() == H_INVOKESTATIC)) bad("privater Verweis " + h + " in " + c.name + "." + m.name);
         }
      }
   }

   /** Kennen wir die Klasse samt allen Oberklassen? Sonst kann ein Member auch aus Java selbst kommen. */
   static boolean known(String o) {
      if (o == null || o.equals("java/lang/Object")) return true;
      ClassNode c = any(o);
      return c != null && known(c.superName) && c.interfaces.stream().allMatch(Convert::known);
   }

   static final Set<String> OBJECT = Set.of("equals(Ljava/lang/Object;)Z", "hashCode()I", "toString()Ljava/lang/String;", "getClass()Ljava/lang/Class;", "clone()Ljava/lang/Object;");

   /** Nicht öffentliche Minecraft-Klassen dürfen in unserem Code nicht vorkommen, da steht dann Object. */
   static String hide(String d) {
      for (Type t : d.startsWith("(") ? Type.getArgumentTypes(d) : new Type[]{Type.getType(d)}) d = hide(d, t);
      return d.startsWith("(") ? hide(d, Type.getReturnType(d)) : d;
   }

   static String hide(String d, Type t) { return t.getSort() == Type.OBJECT && secret(t.getInternalName()) ? d.replace(t.getDescriptor(), "Ljava/lang/Object;") : d; }

   static boolean secret(String n) {
      ClassNode k = out.containsKey(n) ? null : mc(n);
      if (k == null) return false;
      for (InnerClassNode i : k.innerClasses) if (i.name.equals(n) && (i.access & ACC_PUBLIC) == 0) return (k.access & ACC_PUBLIC) == 0;
      return (k.access & ACC_PUBLIC) == 0;
   }

   static void indy(MethodNode m, AbstractInsnNode i, String kind, String o, String n, String d, String t) {
      indy++;
      m.instructions.set(i, new InvokeDynamicInsnNode("x", hide(t), new Handle(H_INVOKESTATIC, LIVE + "Boot", "member", "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/invoke/CallSite;", false),
         kind, o.replace('/', '.'), n, d));
   }

   static void check(ClassNode c) {
      Set<String> seen = new TreeSet<>();
      c.innerClasses.clear();
      ClassNode copy = new ClassNode();
      c.accept(new ClassRemapper(copy, new Remapper(ASM9) { @Override public String map(String n) { seen.add(n); return n; } }));
      for (String n : seen) {
         if (n.startsWith("net/fabricmc") || n.startsWith("org/spongepowered") || n.startsWith("com/llamalad7")) bad("Verweis auf " + n + " in " + c.name);
         ClassNode k = out.containsKey(n) ? null : mc(n);
         if (k != null && (k.access & ACC_PUBLIC) == 0) bad("Klasse nicht public: " + n + " in " + c.name);
      }
   }
}
