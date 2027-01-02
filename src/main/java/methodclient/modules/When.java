package methodclient.modules;

import methodclient.core.Module;
import methodclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

final class When {
   private final Setting.Mode mode;
   private final Setting.Num higher;
   private final Setting.Num early;
   private final Setting.Bool tick;
   private final Setting.Bool ground;

   When(Module m) {
      m.settings.add(new Setting.Header("Wann"));
      m.settings.add(this.mode = new Setting.Mode("Aktiv", 0, "Nur wenn der Gegner über mir ist", "Dauerhaft"));
      m.settings.add(this.higher = new Setting.Num("Mindestens höher", 0.5, 0.0, 5.0, 0.1, "Blöcke").when(() -> this.mode.is(0)));
      m.settings.add(this.ground = new Setting.Bool("Nur wenn er in der Luft ist", false).when(() -> this.mode.is(0)));
      m.settings
         .add(
            this.tick = new Setting.Bool("Auf den Schadens-Tick warten", true)
               .tip("Sprengt erst, wenn der Gegner wieder Schaden nehmen kann. So geht nichts verloren")
         );
      m.settings
         .add(
            this.early = new Setting.Num("Etwas früher sprengen", 0.0, 0.0, 6.0, 1.0, "Ticks")
               .<Setting>when(() -> this.tick.value)
               .tip("Gleicht deinen Ping aus")
         );
   }

   boolean now(LivingEntity t) {
      return this.mode.is(1) || t.getY() >= Minecraft.getInstance().player.getY() + this.higher.get() && (!this.ground.value || !t.onGround());
   }

   boolean hurts(LivingEntity t) {
      return !this.tick.value || t.hurtTime <= this.early.i();
   }
}
