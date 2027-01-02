package methodclient.mixin;

import methodclient.modules.Movement;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends ClientInput {
   @Inject(method = "tick", at = @At("TAIL"))
   private void method$change(CallbackInfo ci) {
      Input i = Movement.modify(this.keyPresses);
      if (i != this.keyPresses) {
         this.keyPresses = i;
         float f = i.forward() == i.backward() ? 0.0F : (i.forward() ? 1.0F : -1.0F);
         float s = i.left() == i.right() ? 0.0F : (i.left() ? 1.0F : -1.0F);
         this.moveVector = new Vec2(s, f).normalized();
      }
   }
}
