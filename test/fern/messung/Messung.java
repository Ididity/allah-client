package messung;

import java.io.PrintWriter;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;

/** Nur für den eigenen Test-Server: schreibt mit, wo die Spieler für den Server sind und wie viel Schaden ankommt. */
public final class Messung extends org.bukkit.plugin.java.JavaPlugin implements Listener {
   private PrintWriter out;

   @Override
   public void onEnable() {
      try {
         this.out = new PrintWriter(new java.io.FileWriter("messung.log", false), true);
      } catch (java.io.IOException e) {
         throw new RuntimeException(e);
      }
      this.getServer().getPluginManager().registerEvents(this, this);
      this.getServer().getScheduler().runTaskTimer(this, () -> {
         for (Player p : Bukkit.getOnlinePlayers()) this.line("ORT", p, "");
      }, 1L, 1L);
   }

   private void line(String what, Player p, String more) {
      Location l = p.getLocation();
      this.out.println(String.format(Locale.ROOT, "%s %d %d %s %.3f %.3f %.3f leben %.1f schutz %d zuletzt %.1f%s", what, Bukkit.getCurrentTick(), System.currentTimeMillis(), p.getName(), l.getX(), l.getY(), l.getZ(), p.getHealth() + p.getAbsorptionAmount(), p.getNoDamageTicks(), p.getLastDamage(), more));
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void on(EntityDamageEvent e) {
      if (!(e.getEntity() instanceof Player p)) return;
      String more = "";
      if (e instanceof EntityDamageByEntityEvent d) {
         Location l = d.getDamager().getLocation();
         more = String.format(Locale.ROOT, " %s %.1f %.1f %.1f", d.getDamager().getType(), l.getX(), l.getY(), l.getZ());
      }
      this.line("SCHADEN", p, String.format(Locale.ROOT, " %s roh %.1f nach %.1f%s%s", e.getCause(), e.getDamage(), e.getFinalDamage(), e.isCancelled() ? " ABGELEHNT" : "", more));
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void on(EntityResurrectEvent e) {
      if (e.getEntity() instanceof Player p) this.line(e.isCancelled() ? "KEINTOTEM" : "TOTEM", p, "");
   }
}
