package methodclient.live;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;

/** Ersatz für MixinExtras' Operation: ruft den umhüllten Originalaufruf. */
public final class Op {
   private final MethodHandle h;

   public Op(MethodHandle h) {
      this.h = h.asType(MethodType.genericMethodType(h.type().parameterCount())).asSpreader(Object[].class, h.type().parameterCount());
   }

   public Object call(Object... args) {
      try {
         return (Object)this.h.invokeExact(args);
      } catch (RuntimeException | Error e) {
         throw e;
      } catch (Throwable e) {
         throw new java.lang.reflect.UndeclaredThrowableException(e);
      }
   }
}
