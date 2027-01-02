package methodclient.live;

/** Ersatz für Mixins CallbackInfo/CallbackInfoReturnable. */
public final class Call {
   private Object value;
   private boolean set;

   public Call() {
   }

   public Call(Object value) {
      this.value = value;
   }

   public void cancel() {
      this.set = true;
   }

   public boolean isCancelled() {
      return this.set;
   }

   public void setReturnValue(Object v) {
      this.value = v;
      this.set = true;
   }

   public Object getReturnValue() {
      return this.value;
   }

   public long getReturnValueJ() {
      return (Long)this.value;
   }

   /** Für den eingewebten Code: {@link Boot#GO} heißt weiterlaufen. */
   public Object result() {
      return this.set ? this.value : Boot.GO;
   }
}
