package methodbench;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Der Gegner so, wie sein eigenes Spiel ihn bewegt. Steht nie in der Welt, der Server sieht nur seine Meldungen. */
final class Ghost extends Player {
   private int rest;

   Ghost(ServerLevel l, GameProfile p) {
      super(l, p);
      this.setSilent(true);
   }

   @Override
   public GameType gameMode() {
      return GameType.SURVIVAL;
   }

   /** Ein Tick seines Spiels, dieselben Schritte wie beim echten Spieler. */
   void step(float forward, float side, boolean jump, boolean run, float yaw) {
      this.setYRot(yaw);
      this.setSprinting(run && forward > 0.0F);
      this.setSpeed((float)this.getAttributeValue(Attributes.MOVEMENT_SPEED));
      this.xo = this.getX();
      this.yo = this.getY();
      this.zo = this.getZ();
      if (this.rest > 0) {
         this.rest--;
      }

      Vec3 m = this.getDeltaMovement();
      double x = m.x, y = m.y, z = m.z;
      if (m.horizontalDistanceSqr() < 9.0E-6) {
         x = 0.0;
         z = 0.0;
      }

      if (Math.abs(y) < 0.003) {
         y = 0.0;
      }

      this.setDeltaMovement(x, y, z);
      if (!jump) {
         this.rest = 0;
      } else if (this.onGround() && this.rest == 0) {
         this.jumpFromGround();
         this.rest = 10;
      }

      this.travel(new Vec3(side * 0.98F, 0.0, forward * 0.98F));
   }
}
