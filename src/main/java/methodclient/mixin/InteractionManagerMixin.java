package methodclient.mixin;

import methodclient.core.Modules;
import methodclient.modules.Combat;
import methodclient.modules.World;
import methodclient.util.Act;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Stats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public class InteractionManagerMixin {
   @org.spongepowered.asm.mixin.Unique
   private static ItemStack method$used = ItemStack.EMPTY;
   @org.spongepowered.asm.mixin.Unique
   private static int method$ticks;

   @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
   private void method$click(int var1, int var2, int var3, ContainerInput var4, Player var5, CallbackInfo var6) {
      if (!Inv.selfClick && Combat.AutoTotem.locked()) {
         var6.cancel();
      }
   }

   @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
   private void method$attack(Player var1, Entity var2, CallbackInfo var3) {
      if (World.Misclick.protects(var2)) {
         var3.cancel();
      } else {
         if (!Act.replaying) {
            Modules.attack(var2);
            if (Inv.changed()) {
               Act.defer(var2);
               var3.cancel();
               return;
            }

            if (methodclient.modules.CrystalTiming.later(var2)) {
               Act.hold();
               var3.cancel();
               return;
            }

//#if >=26.3
            if (methodclient.modules.Pvp.MaceDamage.later(var2)) {
               Act.hold();
               var3.cancel();
               return;
            }
//#endif
         }

         methodclient.util.Takt.did();
         if (var2 instanceof LivingEntity var4) {
            methodclient.util.Spots.hit(var4);
            Dmg.dealt(var4, Dmg.meleeRaw(var1, var4));
         } else if (var2 instanceof EndCrystal var5) {
            Dmg.mine(var5.position());
            Dmg.exploded(var5.position(), 6.0F);
         }
      }
   }

   /** Der Server bestätigt jeden Klick auf einen Block mit dessen Nummer. */
   @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "startPrediction", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/prediction/BlockStatePredictionHandler;currentSequence()I"))
   private int method$number(int n) {
      methodclient.util.Spots.clicked(n);
      return n;
   }

   @org.spongepowered.asm.mixin.Unique
   private static methodclient.util.Marks.Mark method$mark;

   @Inject(method = "useItemOn", at = @At("HEAD"))
   private void method$place(net.minecraft.client.player.LocalPlayer me, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      methodclient.util.Takt.did();
      method$mark = methodclient.util.Marks.click(me.getItemInHand(hand), hand, hit);
   }

   @Inject(method = "useItemOn", at = @At("RETURN"))
   private void method$placed(net.minecraft.client.player.LocalPlayer me, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      if (method$mark != null && cir.getReturnValue() != null && cir.getReturnValue().consumesAction()) {
         methodclient.util.Marks.placed(method$mark);
      }

      method$mark = null;
   }

   /** Auch ein Stich mit dem Speer startet den Treffer-Schutz. Sonst schlägt der Dtap danach zu früh nach. */
   @Inject(method = "piercingAttack", at = @At("HEAD"))
   private void method$stab(CallbackInfo ci) {
      methodclient.util.Takt.did();
      methodclient.util.Spear.stabbed();
   }

   @Inject(method = "attack", at = @At("TAIL"))
   private void method$attacked(Player var1, Entity var2, CallbackInfo var3) {
      Stats.attack(var2);
      Modules.afterAttack(var2);
   }

   @Inject(method = "useItem", at = @At("HEAD"))
   private void method$use(CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      methodclient.util.Takt.did();
   }

   @Inject(method = "interact", at = @At("HEAD"))
   private void method$interact(CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      methodclient.util.Takt.did();
   }

   @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
   private void method$block(BlockPos var1, Direction var2, CallbackInfoReturnable<Boolean> var3) {
      if (World.Misclick.protects(var1) || World.ToolSaver.stop()) {
         var3.setReturnValue(false);
      } else {
         methodclient.util.Takt.did();
      }
   }

   @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
   private void method$mine(BlockPos var1, Direction var2, CallbackInfoReturnable<Boolean> var3) {
      if (World.Misclick.protects(var1)) {
         var3.setReturnValue(false);
      } else if (methodclient.util.Takt.full()) {
         // Erst im nächsten Tick weiter
         var3.setReturnValue(true);
      } else {
         methodclient.util.Takt.did();
      }
   }

   @Inject(method = "destroyBlock", at = @At("HEAD"))
   private void method$broke(BlockPos var1, CallbackInfoReturnable<Boolean> var2) {
      Minecraft var3 = Minecraft.getInstance();
      if (var3.level != null) {
         World.VeinMiner.broke(var1, var3.level.getBlockState(var1));
      }
   }

   @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
   private void method$release(Player var1, CallbackInfo var2) {
      if (methodclient.util.Eat.keepsUse()) {
         var2.cancel();
         return;
      }

      method$used = var1.getUseItem().copy();
      method$ticks = var1.getTicksUsingItem();
   }

   @Inject(method = "releaseUsingItem", at = @At("TAIL"))
   private void method$released(Player var1, CallbackInfo var2) {
      if (!method$used.isEmpty()) {
         Modules.release(method$used, method$ticks);
      }

      method$used = ItemStack.EMPTY;
   }
}
