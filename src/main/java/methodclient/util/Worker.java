package methodclient.util;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Die Hintergrund-Fäden vom Client. Jeder verschwindet von selbst, wenn eine Weile nichts zu tun ist, und beim Entfernen sind alle weg. */
public final class Worker {
   private static final List<Worker> ALL = new ArrayList<>();
   private static boolean closed;
   private final String name;
   private final int priority, threads;
   private ThreadPoolExecutor pool;

   public Worker(String name, int priority) {
      this(name, priority, 1);
   }

   public Worker(String name, int priority, int threads) {
      this.name = name;
      this.priority = priority;
      this.threads = threads;

      synchronized (ALL) {
         ALL.add(this);
      }
   }

   /** Null: Der Client wird gerade entfernt, dann fängt nichts Neues mehr an. */
   public Future<?> submit(Runnable r) {
      synchronized (ALL) {
         if (closed) {
            return null;
         }

         if (this.pool == null) {
            this.pool = new ThreadPoolExecutor(this.threads, this.threads, 5L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), x -> {
               Thread t = new Thread(x, this.name);
               t.setDaemon(true);
               t.setPriority(this.priority);
               return t;
            });
            this.pool.allowCoreThreadTimeOut(true);
         }

         return this.pool.submit(r);
      }
   }

   public static void open() {
      synchronized (ALL) {
         closed = false;
      }
   }

   /** Was schon läuft, wird noch fertig. Gewartet wird höchstens eine halbe Sekunde. */
   public static void stop() {
      List<ThreadPoolExecutor> l = new ArrayList<>();

      synchronized (ALL) {
         closed = true;

         for (Worker w : ALL) {
            if (w.pool != null) {
               w.pool.shutdown();
               l.add(w.pool);
               w.pool = null;
            }
         }
      }

      long end = System.nanoTime() + 500000000L;

      try {
         for (ThreadPoolExecutor p : l) {
            p.awaitTermination(Math.max(0L, end - System.nanoTime()), TimeUnit.NANOSECONDS);
         }
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }
}
