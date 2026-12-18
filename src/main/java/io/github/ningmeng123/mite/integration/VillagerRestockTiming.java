package io.github.ningmeng123.mite.integration;

import io.github.ningmeng123.mite.mixin.VillagerRestockAccess;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Schedule;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;

/** One stock cycle per villager, measured in game ticks independently of daylight. @author NingMeng123 */
public final class VillagerRestockTiming {
    public static final String RESTOCK_AT = "mite_villager_restock_at";
    public static final long DELAY_TICKS = 2L * Level.TICKS_PER_DAY;

    private VillagerRestockTiming() {}

    public static boolean needsRestock(Villager villager) {
        var offers = ((VillagerRestockAccess)villager).mite$existingOffers();
        return offers != null && offers.stream().anyMatch(MerchantOffer::needsRestock);
    }

    public static void startCycle(Villager villager) {
        var data = villager.getPersistentData();
        if (!data.contains(RESTOCK_AT)) data.putLong(RESTOCK_AT, villager.level().getGameTime() + DELAY_TICKS);
    }

    public static long remainingTicks(Villager villager) {
        return Math.max(0L, villager.getPersistentData().getLong(RESTOCK_AT) - villager.level().getGameTime());
    }

    /** A negative result means daylight is stopped outside working hours. */
    public static long ticksUntilWork(long wait, long dayTime, double dayRate, double dayFraction) {
        double advance = dayFraction + wait * dayRate;
        long wholeTicks = (long)Math.floor(advance);
        int timeOfDay = Math.floorMod(dayTime + wholeTicks, Level.TICKS_PER_DAY);
        if (timeOfDay >= Schedule.WORK_START_TIME && timeOfDay < Schedule.WORK_START_TIME + Schedule.TOTAL_WORK_TIME) {
            return wait;
        }
        if (dayRate == 0) return -1;
        int untilOpening = Math.floorMod(Schedule.WORK_START_TIME - timeOfDay, Level.TICKS_PER_DAY);
        return wait + (long)Math.ceil((untilOpening - (advance - wholeTicks)) / dayRate);
    }
}
