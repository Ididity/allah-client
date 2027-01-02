package methodclient.ai;

public class LoadTest {
   public static void main(String[] a) throws Exception {
      Engine.Model m = Engine.Model.valueOf(a[0]);
      System.out.println("fehlt " + Engine.gb(Engine.missing(m)) + ", Speicher " + Engine.ram() + " GB, passend " + Engine.fitting());
      Engine.start(m, false);
      long t = System.currentTimeMillis();
      String last = "";
      while (true) {
         Thread.sleep(2000);
         String s = Engine.state() + " " + Math.round(Engine.progress() * 1000) / 10.0 + " % " + Engine.gb(Engine.done()) + " von " + Engine.gb(Engine.total()) + " " + Math.round(Engine.speed() / 1e6) + " MB/s " + Engine.error();
         if (!s.equals(last)) System.out.println((System.currentTimeMillis() - t) / 1000 + " s " + s);
         last = s;
         if (Engine.state() == Engine.State.STARTING || Engine.state() == Engine.State.ERROR || Engine.state() == Engine.State.OFF || Engine.state() == Engine.State.READY) break;
         if (a.length > 1 && System.currentTimeMillis() - t > Long.parseLong(a[1])) { System.out.println("breche ab"); break; }
      }
      Engine.stop();
      System.out.println("geladen: " + Engine.loaded(m) + ", fehlt " + Engine.gb(Math.max(0, Engine.missing(m))));
      System.exit(0);
   }
}
