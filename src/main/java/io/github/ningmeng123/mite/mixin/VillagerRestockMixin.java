package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.integration.VillagerRestockTiming;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the first completed trade starts the wait for the next work-site refill. @author NingMeng123 */
@Mixin(Villager.class)
public abstract class VillagerRestockMixin {
    @Inject(method = {"readAdditionalSaveData", "setOffers"}, at = @At("TAIL"))
    private void mite$adoptUsedStock(CallbackInfo ci) {
        // Old saves and restored offers can have sales without a recorded deadline.
        Villager self = (Villager)(Object)this;
        if (self.level().isClientSide) return;
        if (VillagerRestockTiming.needsRestock(self)) VillagerRestockTiming.startCycle(self);
        else self.getPersistentData().remove(VillagerRestockTiming.RESTOCK_AT);
    }

    @Inject(method = "shouldRestock", at = @At("HEAD"), cancellable = true)
    private void mite$waitBeforeDailyReset(CallbackInfoReturnable<Boolean> cir) {
        if (VillagerRestockTiming.remainingTicks((Villager)(Object)this) > 0) cir.setReturnValue(false);
    }

    @Inject(method = "catchUpDemand", at = @At("HEAD"), cancellable = true)
    private void mite$keepUsesUntilRestock(CallbackInfo ci) {
        // The native daily reset clears uses before restock() can update demand and refill the stock.
        if (((Villager)(Object)this).getPersistentData().contains(VillagerRestockTiming.RESTOCK_AT)) ci.cancel();
    }

    @Inject(method = "restock", at = @At("HEAD"), cancellable = true)
    private void mite$guardDirectRestocks(CallbackInfo ci) {
        Villager self = (Villager)(Object)this;
        if (VillagerRestockTiming.remainingTicks(self) > 0) ci.cancel();
        else self.getPersistentData().remove(VillagerRestockTiming.RESTOCK_AT);
    }
}
