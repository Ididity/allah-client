package fi.dy.masa.litematica.world;

import net.minecraft.world.level.Level;

/** Nur für die Prüfung am Prüfstand: So findet der Placer seinen Plan, ohne dass Litematica installiert ist. */
public final class SchematicWorldHandler {
   public static Level plan;

   private SchematicWorldHandler() {
   }

   public static Level getSchematicWorld() {
      return plan;
   }
}
