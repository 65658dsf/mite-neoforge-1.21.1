package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.registry.MiteFoods;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

/** Novice farmers buy lemons alongside potatoes and carrots. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class FarmerCropTrades {
    private FarmerCropTrades() {}

    @SubscribeEvent
    public static void addLemonTrade(VillagerTradesEvent event) {
        if (event.getType() != VillagerProfession.FARMER) return;
        event.getTrades().get(1).add(new VillagerTrades.EmeraldForItems(MiteFoods.LEMON.get(), 22, 16, 2));
    }
}
