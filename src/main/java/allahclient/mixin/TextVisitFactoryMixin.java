package allahclient.mixin;

import allahclient.modules.Client;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(StringDecomposer.class)
public class TextVisitFactoryMixin {
   @ModifyVariable(
      method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
      at = @At("HEAD"),
      argsOnly = true
   )
   private static String allah$name(String s) {
      return Client.NameProtect.change(s);
   }
}
