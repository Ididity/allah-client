package methodlive;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Webt Aufrufe in geladene Klassen, ohne Felder oder Methoden hinzuzufügen. Nur so nimmt Java die Änderung im laufenden Spiel an. */
public final class Weaver implements Opcodes {
   static final String BOOT = "methodclient/live/Boot";

   private Weaver() {
   }

   public static byte[] weave(byte[] in, List<Hook> hooks, Function<String, InputStream> files, Consumer<Hook> missed) {
      ClassNode c = new ClassNode();
      new ClassReader(in).accept(c, ClassReader.EXPAND_FRAMES);
      boolean full = trimmed(c, hooks);
      for (MethodNode m : c.methods) {
         List<Hook> mine = hooks.stream().filter(h -> h.name().equals(m.name) && h.desc().equals(m.desc)).toList();
         if (!mine.isEmpty()) {
            method(c, m, mine, missed);
         }
      }

      for (Hook h : hooks) {
         if (c.methods.stream().noneMatch(m -> h.name().equals(m.name) && h.desc().equals(m.desc))) {
            missed.accept(h);
         }
      }

      ClassWriter w = full ? new Frames(files) : new ClassWriter(ClassWriter.COMPUTE_MAXS);
      c.accept(w);
      return w.toByteArray();
   }

   private static void method(ClassNode c, MethodNode m, List<Hook> hooks, Consumer<Hook> missed) {
      List<AbstractInsnNode> code = new ArrayList<>();
      m.instructions.forEach(code::add);
      if (code.isEmpty()) {
         hooks.forEach(missed);
         return;
      }

      AbstractInsnNode first = code.get(0);
      List<AbstractInsnNode> rets = code.stream().filter(i -> i.getOpcode() >= IRETURN && i.getOpcode() <= RETURN).toList();
      boolean st = (m.access & ACC_STATIC) != 0;
      Type[] args = Type.getArgumentTypes(m.desc);
      for (Hook h : hooks) {
         switch (h.kind()) {
            case "HEAD" -> m.instructions.insertBefore(first, call(h, all(st, args)));
            case "CUT" -> {
               InsnList l = call(h, all(st, args));
               LabelNode go = new LabelNode();
               l.add(new InsnNode(DUP));
               l.add(new FieldInsnNode(GETSTATIC, BOOT, "GO", "Ljava/lang/Object;"));
               l.add(new JumpInsnNode(IF_ACMPEQ, go));
               leave(l, Type.getReturnType(m.desc));
               l.add(go);
               Object[] loc = locals(c, m, st, args);
               l.add(new FrameNode(F_NEW, loc.length, loc, 1, new Object[]{"java/lang/Object"}));
               l.add(new InsnNode(POP));
               m.instructions.insertBefore(first, l);
            }
            case "VAR" -> {
               int i = Integer.parseInt(h.extra());
               int slot = st ? 0 : 1;
               for (int k = 0; k < i; k++) {
                  slot += args[k].getSize();
               }

               InsnList l = new InsnList();
               l.add(new VarInsnNode(args[i].getOpcode(ILOAD), slot));
               l.add(call(h, all(st, args)));
               l.add(new VarInsnNode(args[i].getOpcode(ISTORE), slot));
               m.instructions.insertBefore(first, l);
            }
            case "RET", "VAL" -> rets.forEach(r -> m.instructions.insertBefore(r, call(h, all(st, args))));
            case "TAIL" -> {
               if (rets.isEmpty()) {
                  missed.accept(h);
               } else {
                  m.instructions.insertBefore(rets.get(rets.size() - 1), call(h, all(st, args)));
               }
            }
            default -> {
               int n = 0;
               for (AbstractInsnNode i : code) {
                  if (h.extra().equals(key(i))) {
                     n++;
                     switch (h.kind()) {
                        case "BEFORE" -> m.instructions.insertBefore(i, call(h, all(st, args)));
                        case "PAST" -> m.instructions.insert(i, call(h, all(st, args)));
                        case "AFTER" -> m.instructions.insert(i, call(h, self(st)));
                        case "WRAP" -> {
                           m.instructions.insert(i, call(h, self(st)));
                           m.instructions.remove(i);
                        }
                        default -> throw new IllegalStateException(h.kind());
                     }
                  }
               }

               if (n == 0) {
                  missed.accept(h);
               }
            }
         }
      }
   }

   /** ProGuard lässt vor Rücksprüngen die Argumente aus der Prüftabelle weg. Wir brauchen sie dort noch, also muss sie neu gerechnet werden. */
   private static boolean trimmed(ClassNode c, List<Hook> hooks) {
      for (Hook h : hooks) {
         if (h.kind().equals("RET") || h.kind().equals("VAL") || h.kind().equals("TAIL")) {
            for (MethodNode m : c.methods) {
               if (h.name().equals(m.name) && h.desc().equals(m.desc)) {
                  int need = Type.getArgumentTypes(m.desc).length + ((m.access & ACC_STATIC) != 0 ? 0 : 1);
                  for (AbstractInsnNode i : m.instructions) {
                     if (i instanceof FrameNode f && ((f.local == null ? 0 : f.local.size()) < need || f.local.subList(0, need).contains(TOP))) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   /** Gemeinsame Oberklasse, nur aus den Dateien gelesen: Klassen dürfen beim Einweben nicht geladen werden. */
   private static final class Frames extends ClassWriter {
      private final Function<String, InputStream> files;

      Frames(Function<String, InputStream> files) {
         super(COMPUTE_FRAMES | COMPUTE_MAXS);
         this.files = files;
      }

      private List<String> line(String n) {
         List<String> l = new ArrayList<>();
         while (n != null && l.size() < 64) {
            l.add(n);
            try (InputStream in = n.equals("java/lang/Object") ? null : this.files.apply(n + ".class")) {
               ClassReader r = in == null ? null : new ClassReader(in);
               n = r == null || (r.getAccess() & ACC_INTERFACE) != 0 ? null : r.getSuperName();
            } catch (IOException e) {
               n = null;
            }
         }

         return l;
      }

      @Override
      protected String getCommonSuperClass(String a, String b) {
         List<String> x = this.line(a);
         for (String n : this.line(b)) {
            if (x.contains(n)) {
               return n;
            }
         }

         return "java/lang/Object";
      }
   }

   /** Kennung eines Befehls: Befehl + Besitzer.Name:Typ. */
   public static String key(AbstractInsnNode i) {
      if (i instanceof MethodInsnNode m) {
         return "L" + m.owner + ";" + m.name + m.desc;
      }

      return i instanceof FieldInsnNode f ? f.getOpcode() + "L" + f.owner + ";" + f.name + ":" + f.desc : null;
   }

   private static InsnList self(boolean st) {
      InsnList l = new InsnList();
      if (!st) {
         l.add(new VarInsnNode(ALOAD, 0));
      }

      return l;
   }

   private static InsnList all(boolean st, Type[] args) {
      InsnList l = self(st);
      int slot = st ? 0 : 1;
      for (Type t : args) {
         l.add(new VarInsnNode(t.getOpcode(ILOAD), slot));
         slot += t.getSize();
      }

      return l;
   }

   private static InsnList call(Hook h, InsnList l) {
      l.add(new MethodInsnNode(INVOKESTATIC, h.owner(), h.hook(), h.hookDesc(), false));
      return l;
   }

   private static void leave(InsnList l, Type r) {
      if (r.getSort() == Type.VOID) {
         l.add(new InsnNode(POP));
      } else if (r.getSort() >= Type.ARRAY) {
         l.add(new TypeInsnNode(CHECKCAST, r.getInternalName()));
      } else {
         String[] b = box(r);
         l.add(new TypeInsnNode(CHECKCAST, b[0]));
         l.add(new MethodInsnNode(INVOKEVIRTUAL, b[0], b[1], "()" + r.getDescriptor(), false));
      }

      l.add(new InsnNode(r.getOpcode(IRETURN)));
   }

   public static String[] box(Type t) {
      return switch (t.getSort()) {
         case Type.BOOLEAN -> new String[]{"java/lang/Boolean", "booleanValue"};
         case Type.CHAR -> new String[]{"java/lang/Character", "charValue"};
         case Type.BYTE -> new String[]{"java/lang/Byte", "byteValue"};
         case Type.SHORT -> new String[]{"java/lang/Short", "shortValue"};
         case Type.INT -> new String[]{"java/lang/Integer", "intValue"};
         case Type.LONG -> new String[]{"java/lang/Long", "longValue"};
         case Type.FLOAT -> new String[]{"java/lang/Float", "floatValue"};
         case Type.DOUBLE -> new String[]{"java/lang/Double", "doubleValue"};
         default -> throw new IllegalArgumentException(t.toString());
      };
   }

   private static Object[] locals(ClassNode c, MethodNode m, boolean st, Type[] args) {
      List<Object> l = new ArrayList<>();
      if (!st) {
         l.add(c.name);
      }

      for (Type t : args) {
         l.add(switch (t.getSort()) {
            case Type.BOOLEAN, Type.CHAR, Type.BYTE, Type.SHORT, Type.INT -> INTEGER;
            case Type.FLOAT -> FLOAT;
            case Type.LONG -> LONG;
            case Type.DOUBLE -> DOUBLE;
            default -> t.getInternalName();
         });
      }

      return l.toArray();
   }
}
