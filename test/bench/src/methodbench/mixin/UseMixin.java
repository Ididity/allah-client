package methodbench.mixin;

import methodbench.Bench;
import methodbench.Box;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class UseMixin {
   /** So viele von den Klicks auf Blöcke bricht der Server ab, wie es Plugins und Schutzgebiete machen. */
   @Unique
   private static final double bench$no = Double.parseDouble(System.getProperty("bench.nein", "0"));

   @Unique
   private static boolean bench$first = Boolean.getBoolean("bench.erster");

   @Shadow
   public ServerPlayer player;

   @Shadow
   public abstract void ackBlockChangesUpTo(int sequence);

   @Inject(method = "handleUseItemOn", at = @At("HEAD"), cancellable = true)
   private void bench$use(ServerboundUseItemOnPacket p, CallbackInfo ci) {
      if (this.player.level().getServer().isSameThread()) {
         if (bench$first && this.player.getItemInHand(p.hand()).is(net.minecraft.world.item.Items.END_CRYSTAL)) {
            // Wie auf dem echten Server: Gleich die erste Antwort bleibt im Netz hängen
            bench$first = false;
            System.out.println("[BENCH] Der erste Crystal kommt zu spät");
            methodbench.Sync.hang();
         }

         if (bench$no > 0.0 && new java.util.Random(this.player.level().getGameTime() * 7919L + 13L).nextDouble() < bench$no) {
            System.out.println("[BENCH] Server lehnt ab bei " + p.hitResult().getBlockPos().toShortString());
            this.ackBlockChangesUpTo(p.sequence());
            this.player.containerMenu.sendAllDataToRemote();
            ci.cancel();
            return;
         }

         Box.click(this.player, p.hitResult());
      }
   }

   @Inject(method = "handleAttack", at = @At("HEAD"))
   private void bench$attack(ServerboundAttackPacket p, CallbackInfo ci) {
      if (this.player.level().getServer().isSameThread() && this.player.level().getEntity(p.entityId()) instanceof EndCrystal) {
         Bench.burst(this.player);
      }
   }
}
