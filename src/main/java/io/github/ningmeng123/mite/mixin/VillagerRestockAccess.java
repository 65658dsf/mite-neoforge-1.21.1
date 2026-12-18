package io.github.ningmeng123.mite.mixin;

import javax.annotation.Nullable;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read existing stock without generating offers or running a restock check. @author NingMeng123 */
@Mixin(AbstractVillager.class)
public interface VillagerRestockAccess {
    @Nullable @Accessor("offers") MerchantOffers mite$existingOffers();
}
