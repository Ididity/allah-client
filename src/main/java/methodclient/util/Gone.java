package methodclient.util;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Geschlagene Crystals nehme ich sofort aus dem Bild, damit es ohne Pause weitergeht. Ob der Schlag zählt, entscheidet aber der Server: Nimmt er ihn
 * nicht an, steht der Crystal dort noch, unsichtbar und im Weg. Dann kommt er wieder ins Bild, und man kann ihn noch einmal schlagen.
 */
public final class Gone {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final List<Hit> HITS = new ArrayList<>();
   /** Für den Test: so viele Schläge hat der Server nicht gezählt. */
   public static int refused;

   private record Hit(Object level, int id, UUID uuid, Vec3 at, boolean base, long tick, int click, Runnable back) {
   }

   private Gone() {
   }

   /** Diesen Crystal habe ich gerade geschlagen. back läuft, falls er für den Server doch noch steht. */
   public static void take(EndCrystal c, Runnable back) {
      HITS.add(new Hit(mc.level, c.getId(), c.getUUID(), c.position(), c.showsBottom(), Inv.now(), Spots.click(), back));
      mc.level.removeEntity(c.getId(), Entity.RemovalReason.KILLED);
   }

   /** Der Server meldet, dass es diese Wesen nicht mehr gibt. */
   public static void removed(List<Integer> ids) {
      if (!HITS.isEmpty()) {
         HITS.removeIf(h -> {
            boolean gone = ids.contains(h.id);
            if (gone && WATCH) {
               System.out.println("[WEG] nach " + (Inv.now() - h.tick) + " Ticks, erwartet " + Spots.lag() + ", Grenze " + most());
            }

            return gone;
         });
      }
   }

   private static final boolean WATCH = Boolean.getBoolean("methodclient.ttapdebug");

   /** Länger braucht die Antwort auf keinen Fall: so lange wie sonst, dazu was sie zuletzt geschwankt hat, und etwas Luft. */
   private static long most() {
      return (long)Math.ceil((Spots.lag() + 2 + Spots.shaky()) * Pace.slow());
   }

   public static void tick() {
      if (HITS.isEmpty()) {
         return;
      }

      HITS.removeIf(h -> h.level != mc.level || mc.player == null || mc.player.distanceToSqr(h.at) > 1024.0);
      long now = Inv.now();

      for (Hit h : List.copyOf(HITS)) {
         // Einen späteren Klick hat er schon bestätigt, oder es ist viel mehr Zeit vergangen, als eine Antwort braucht
         if (now - h.tick > Spots.lag() && Spots.done(h.click + 1) || now - h.tick > most()) {
            HITS.remove(h);
            if (mc.level.getEntity(h.id) == null && mc.level.getEntitiesOfClass(EndCrystal.class, new AABB(h.at, h.at).inflate(0.5, 0.5, 0.5)).isEmpty()) {
               refused++;
               EndCrystal c = new EndCrystal(mc.level, h.at.x, h.at.y, h.at.z);
               c.setId(h.id);
               c.setUUID(h.uuid);
               c.setShowBottom(h.base);
               mc.level.addEntity(c);
               // Er ist nicht neu: nicht als Antwort auf einen Klick von eben messen
               c.tickCount = 2;
               if (h.back != null) {
                  h.back.run();
               }
            }
         }
      }
   }
}
