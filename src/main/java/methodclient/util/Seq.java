package methodclient.util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;

public final class Seq {
   private final Deque<Seq.Step> steps = new ArrayDeque<>();
   private Runnable end;
   private int wait;
   private int life;
   private int limit;
   private boolean armed;

   public boolean running() {
      return !this.steps.isEmpty();
   }

   public Seq start(int limit, Runnable end) {
      this.steps.clear();
      this.limit = limit;
      this.end = end;
      this.life = 0;
      this.armed = false;
      return this;
   }

   public Seq then(int delay, BooleanSupplier act) {
      this.steps.add(new Seq.Step(delay, act));
      return this;
   }

   public Seq run(int delay, Runnable act) {
      return this.then(delay, () -> {
         act.run();
         return true;
      });
   }

   public void cancel() {
      if (!this.steps.isEmpty()) {
         this.steps.clear();
         if (this.end != null) {
            this.end.run();
         }
      }
   }

   public void tick() {
      if (!this.steps.isEmpty()) {
         if (++this.life > this.limit) {
            this.cancel();
         } else {
            while (!this.steps.isEmpty()) {
               Seq.Step s = this.steps.peek();
               if (!this.armed) {
                  this.wait = s.delay;
                  this.armed = true;
               }

               if (this.wait > 0) {
                  this.wait--;
                  return;
               }

               if (!s.act.getAsBoolean()) {
                  return;
               }

               if (this.steps.isEmpty()) {
                  return;
               }

               this.steps.poll();
               this.armed = false;
            }

            if (this.end != null) {
               this.end.run();
            }
         }
      }
   }

   private record Step(int delay, BooleanSupplier act) {
   }
}
