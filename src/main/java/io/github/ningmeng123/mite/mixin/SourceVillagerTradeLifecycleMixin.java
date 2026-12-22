package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.ningmeng123.mite.crafting.SourceVillagerTrades;
import io.github.ningmeng123.mite.integration.VillagerRestockTiming;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep stock tied to the job and limit the combined discount for each trading player. @author NingMeng123 */
@Mixin(Villager.class)
public abstract class SourceVillagerTradeLifecycleMixin {
    @Unique private boolean mite$loadingSourceStock;

    @WrapMethod(method = "readAdditionalSaveData")
    private void mite$preserveSavedSourceStockDuringLoad(CompoundTag tag, Operation<Void> original) {
        boolean previous = mite$loadingSourceStock;
        mite$loadingSourceStock = true;
        try { original.call(tag); }
        finally { mite$loadingSourceStock = previous; }
    }

    @Inject(method = "setVillagerData", at = @At("HEAD"))
    private void mite$forgetStockWhenTheNativeProfessionChanges(VillagerData next, CallbackInfo ci) {
        Villager self = (Villager)(Object)this;
        if (!self.level().isClientSide && !mite$loadingSourceStock
                && self.getVillagerData().getProfession() != next.getProfession()) {
            self.getPersistentData().remove(SourceVillagerTrades.STATE);
            self.getPersistentData().remove(VillagerRestockTiming.RESTOCK_AT);
        }
    }

    // The promotion has already added both native trades and the regular source stock.
    @Inject(method = "increaseMerchantCareer", at = @At("TAIL"))
    private void mite$appendClericBooksOnLevelUp(CallbackInfo ci) {
        var offers = ((VillagerRestockAccess)this).mite$existingOffers();
        if (offers != null) SourceVillagerTrades.addClericLevelUpBooks((Villager)(Object)this, offers);
    }

    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void mite$limitCombinedDiscount(Player player, CallbackInfo ci) {
        // Reputation and Hero of the Village stack. Round the discount down so odd prices round up.
        var offers = ((VillagerRestockAccess)this).mite$existingOffers();
        if (offers == null) return;
        for (var offer : offers) {
            int maxDiscount = offer.getItemCostA().count() / 2;
            if (offer.getSpecialPriceDiff() < -maxDiscount) offer.setSpecialPriceDiff(-maxDiscount);
        }
    }
}
