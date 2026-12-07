package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.integration.jade.VillagerRestockJadeProvider;
import io.github.ningmeng123.mite.mixin.VillagerRestockAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import snownee.jade.api.EntityAccessor;
import snownee.jade.impl.EntityAccessorImpl;

/** @author NingMeng123 */
@GameTestHolder("mite_jade_restock")
@PrefixGameTestTemplate(false)
public final class VillagerRestockJadeGameTests {
    @GameTest(template = "empty")
    public static void jadeShowsStockStatusAndReadsTheVillagersActualRestock(GameTestHelper helper) {
        if (ModList.get().isLoaded("jade")) JadeCheck.run(helper);
        helper.succeed();
    }

    private static class JadeCheck {
        static void run(GameTestHelper helper) {
            var level = helper.getLevel();
            var villager = new Villager(EntityType.VILLAGER, level);
            villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
            var data = new CompoundTag();
            var accessor = new EntityAccessorImpl.Builder().level(level).player(helper.makeMockPlayer(GameType.SURVIVAL))
                    .serverData(data).entity(villager).hit(new EntityHitResult(villager)).build();
            long previousTime = level.getDayTime();
            try {
                level.setDayTime(3000);
                inspect(helper, accessor, "full");
                helper.assertTrue(((VillagerRestockAccess.Stock)villager).mite$existingOffers() == null,
                        "Looking at a fresh villager does not generate offers");
                var offer = new MerchantOffer(new ItemCost(Items.PAPER, 4), new ItemStack(Items.EMERALD), 8, 1, .05F);
                var stock = new MerchantOffers();
                stock.add(offer);
                villager.setOffers(stock);
                offer.increaseUses();
                inspect(helper, accessor, "no_site");
                var desk = helper.absolutePos(new BlockPos(2, 2, 2));
                level.setBlockAndUpdate(desk, Blocks.LECTERN.defaultBlockState());
                villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), desk));
                inspect(helper, accessor, "waiting");
                villager.restock();
                inspect(helper, accessor, "full");
                offer.increaseUses();
                var countdown = inspect(helper, accessor, "countdown");
                helper.assertValueEqual(countdown.getArgs()[0], "2:01", "The 2401-tick cooldown rounds up");
                helper.assertValueEqual(offer.getUses(), 1, "Polling Jade does not refill stock");
                level.setBlockAndUpdate(desk, Blocks.AIR.defaultBlockState());
                inspect(helper, accessor, "no_site");
                villager.setBaby(true);
                helper.assertTrue(VillagerRestockJadeProvider.line(accessor) == null, "A stale adult tooltip is hidden");
            } finally {
                level.setDayTime(previousTime);
            }
        }

        static TranslatableContents inspect(GameTestHelper helper, EntityAccessor accessor, String expected) {
            VillagerRestockJadeProvider.INSTANCE.appendServerData(accessor.getServerData(), accessor);
            var text = (TranslatableContents)VillagerRestockJadeProvider.line(accessor).getContents();
            helper.assertValueEqual(text.getKey(), "jade.mite.villager_restock." + expected, "Jade restock line");
            return text;
        }
    }
}
