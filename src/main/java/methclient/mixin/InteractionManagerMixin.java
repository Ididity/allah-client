package methclient.mixin;

import methclient.core.Modules;
import methclient.modules.Combat;
import methclient.modules.World;
import methclient.util.Act;
import methclient.util.Dmg;
import methclient.util.Inv;
import methclient.util.Stats;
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
   private static ItemStack meth$used = ItemStack.EMPTY;
   @org.spongepowered.asm.mixin.Unique
   private static int meth$ticks;

   @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
   private void meth$click(int var1, int var2, int var3, ContainerInput var4, Player var5, CallbackInfo var6) {
      if (!Inv.selfClick && Combat.AutoTotem.locked()) {
         var6.cancel();
      }
   }

   @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
   private void meth$attack(Player var1, Entity var2, CallbackInfo var3) {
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

            if (methclient.modules.CrystalTiming.later(var2)) {
               Act.hold();
               var3.cancel();
               return;
            }

//#if >=26.3
            if (methclient.modules.Pvp.MaceDamage.later(var2)) {
               Act.hold();
               var3.cancel();
               return;
            }
//#endif
         }

         methclient.util.Takt.did();
         if (var2 instanceof LivingEntity var4) {
            methclient.util.Spots.hit(var4);
            Dmg.dealt(var4, Dmg.meleeRaw(var1, var4));
         } else if (var2 instanceof EndCrystal var5) {
            Dmg.mine(var5.position());
            Dmg.exploded(var5.position(), 6.0F);
         }
      }
   }

   /** Der Server bestätigt jeden Klick auf einen Block mit dessen Nummer. */
   @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "startPrediction", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/prediction/BlockStatePredictionHandler;currentSequence()I"))
   private int meth$number(int n) {
      methclient.util.Spots.clicked(n);
      return n;
   }

   @org.spongepowered.asm.mixin.Unique
   private static methclient.util.Marks.Mark meth$mark;

   @Inject(method = "useItemOn", at = @At("HEAD"))
   private void meth$place(net.minecraft.client.player.LocalPlayer me, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      methclient.util.Takt.did();
      meth$mark = methclient.util.Marks.click(me.getItemInHand(hand), hand, hit);
   }

   @Inject(method = "useItemOn", at = @At("RETURN"))
   private void meth$placed(net.minecraft.client.player.LocalPlayer me, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      if (meth$mark != null && cir.getReturnValue() != null && cir.getReturnValue().consumesAction()) {
         methclient.util.Marks.placed(meth$mark);
      }

      meth$mark = null;
   }

   /** Auch ein Stich mit dem Speer startet den Treffer-Schutz. Sonst schlägt der Dtap danach zu früh nach. */
   @Inject(method = "piercingAttack", at = @At("HEAD"))
   private void meth$stab(CallbackInfo ci) {
      methclient.util.Takt.did();
      methclient.util.Spear.stabbed();
   }

   @Inject(method = "attack", at = @At("TAIL"))
   private void meth$attacked(Player var1, Entity var2, CallbackInfo var3) {
      Stats.attack(var2);
      Modules.afterAttack(var2);
   }

   @Inject(method = "useItem", at = @At("HEAD"))
   private void meth$use(CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      methclient.util.Takt.did();
   }

   @Inject(method = "interact", at = @At("HEAD"))
   private void meth$interact(CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
      methclient.util.Takt.did();
   }

   @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
   private void meth$block(BlockPos var1, Direction var2, CallbackInfoReturnable<Boolean> var3) {
      if (World.Misclick.protects(var1) || World.ToolSaver.stop()) {
         var3.setReturnValue(false);
      } else {
         methclient.util.Takt.did();
      }
   }

   @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
   private void meth$mine(BlockPos var1, Direction var2, CallbackInfoReturnable<Boolean> var3) {
      if (World.Misclick.protects(var1)) {
         var3.setReturnValue(false);
      } else if (methclient.util.Takt.full()) {
         // Erst im nächsten Tick weiter
         var3.setReturnValue(true);
      } else {
         methclient.util.Takt.did();
      }
   }

   @Inject(method = "destroyBlock", at = @At("HEAD"))
   private void meth$broke(BlockPos var1, CallbackInfoReturnable<Boolean> var2) {
      Minecraft var3 = Minecraft.getInstance();
      if (var3.level != null) {
         World.VeinMiner.broke(var1, var3.level.getBlockState(var1));
      }
   }

   @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
   private void meth$release(Player var1, CallbackInfo var2) {
      if (methclient.util.Eat.keepsUse()) {
         var2.cancel();
         return;
      }

      meth$used = var1.getUseItem().copy();
      meth$ticks = var1.getTicksUsingItem();
   }

   @Inject(method = "releaseUsingItem", at = @At("TAIL"))
   private void meth$released(Player var1, CallbackInfo var2) {
      if (!meth$used.isEmpty()) {
         Modules.release(meth$used, meth$ticks);
      }

      meth$used = ItemStack.EMPTY;
   }
}
