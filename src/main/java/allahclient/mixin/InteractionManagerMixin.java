package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.modules.Combat;
import allahclient.modules.World;
import allahclient.util.Act;
import allahclient.util.Dmg;
import allahclient.util.Inv;
import allahclient.util.Stats;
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
   private static ItemStack allah$used = ItemStack.EMPTY;
   @org.spongepowered.asm.mixin.Unique
   private static int allah$ticks;

   @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
   private void allah$click(int var1, int var2, int var3, ContainerInput var4, Player var5, CallbackInfo var6) {
      if (!Inv.selfClick && Combat.AutoTotem.locked()) {
         var6.cancel();
      }
   }

   @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
   private void allah$attack(Player var1, Entity var2, CallbackInfo var3) {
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

            if (allahclient.modules.CrystalTiming.later(var2)) {
               Act.hold();
               var3.cancel();
               return;
            }

//#if >=26.3
            if (allahclient.modules.Pvp.MaceDamage.later(var2)) {
               Act.hold();
               var3.cancel();
               return;
            }
//#endif
         }

         allahclient.util.Takt.did();
         if (var2 instanceof LivingEntity var4) {
            allahclient.util.Spots.hit(var4);
            Dmg.dealt(var4, Dmg.meleeRaw(var1, var4));
         } else if (var2 instanceof EndCrystal var5) {
            Dmg.mine(var5.position());
            Dmg.exploded(var5.position(), 6.0F);
         }
      }
   }

   /** Der Server bestätigt jeden Klick auf einen Block mit dessen Nummer. */
   @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "startPrediction", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/prediction/BlockStatePredictionHandler;currentSequence()I"))
   private int allah$number(int n) {
      allahclient.util.Spots.clicked(n);
      return n;
   }

   @org.spongepowered.asm.mixin.Unique
   private static allahclient.util.Marks.Mark allah$mark;

   @Inject(method = "useItemOn", at = @At("HEAD"))
   private void allah$place(net.minecraft.client.player.LocalPlayer me, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      allahclient.util.Takt.did();
      allah$mark = allahclient.util.Marks.click(me.getItemInHand(hand), hand, hit);
   }

   @Inject(method = "useItemOn", at = @At("RETURN"))
   private void allah$placed(net.minecraft.client.player.LocalPlayer me, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      if (allah$mark != null && cir.getReturnValue() != null && cir.getReturnValue().consumesAction()) {
         allahclient.util.Marks.placed(allah$mark);
      }

      allah$mark = null;
   }

   /** Auch ein Stich mit dem Speer startet den Treffer-Schutz. Sonst schlägt der Dtap danach zu früh nach. */
   @Inject(method = "piercingAttack", at = @At("HEAD"))
   private void allah$stab(CallbackInfo ci) {
      allahclient.util.Takt.did();
      allahclient.util.Spear.stabbed();
   }

   @Inject(method = "attack", at = @At("TAIL"))
   private void allah$attacked(Player var1, Entity var2, CallbackInfo var3) {
      Stats.attack(var2);
      Modules.afterAttack(var2);
   }

   @Inject(method = "useItem", at = @At("HEAD"))
   private void allah$use(CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      allahclient.util.Takt.did();
   }

   @Inject(method = "interact", at = @At("HEAD"))
   private void allah$interact(CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      allahclient.util.Takt.did();
   }

   @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
   private void allah$block(BlockPos var1, Direction var2, CallbackInfoReturnable<Boolean> var3) {
      if (World.Misclick.protects(var1) || World.ToolSaver.stop()) {
         var3.setReturnValue(false);
      } else {
         allahclient.util.Takt.did();
      }
   }

   @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
   private void allah$mine(BlockPos var1, Direction var2, CallbackInfoReturnable<Boolean> var3) {
      if (World.Misclick.protects(var1)) {
         var3.setReturnValue(false);
      } else if (allahclient.util.Takt.full()) {
         // Erst im nächsten Tick weiter
         var3.setReturnValue(true);
      } else {
         allahclient.util.Takt.did();
      }
   }

   @Inject(method = "destroyBlock", at = @At("HEAD"))
   private void allah$broke(BlockPos var1, CallbackInfoReturnable<Boolean> var2) {
      Minecraft var3 = Minecraft.getInstance();
      if (var3.level != null) {
         World.VeinMiner.broke(var1, var3.level.getBlockState(var1));
      }
   }

   @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
   private void allah$release(Player var1, CallbackInfo var2) {
      if (allahclient.util.Eat.keepsUse()) {
         var2.cancel();
         return;
      }

      allah$used = var1.getUseItem().copy();
      allah$ticks = var1.getTicksUsingItem();
   }

   @Inject(method = "releaseUsingItem", at = @At("TAIL"))
   private void allah$released(Player var1, CallbackInfo var2) {
      if (!allah$used.isEmpty()) {
         Modules.release(allah$used, allah$ticks);
      }

      allah$used = ItemStack.EMPTY;
   }
}
