package io.github.ningmeng123.mite.integration;

import net.minecraft.world.entity.schedule.Schedule;
import net.minecraft.world.level.Level;

/** Earliest scheduled work tick satisfying Villager.shouldRestock, without mutating a villager. @author NingMeng123 */
public final class VillagerRestockTiming {
    private VillagerRestockTiming() {}

    /** A negative result means daylight is stopped outside working hours. */
    public static long ticksUntilWork(int count, long lastRestock, long lastCheckDayTime, long gameTime,
            long dayTime, double dayRate, double dayFraction) {
        // Vanilla uses strict > comparisons for both the second restock and the half-day reset.
        long wait = count == 0 ? 0 : Math.max(0, lastRestock + (count == 1 ? 2401L : 12001L) - gameTime);
        if (lastCheckDayTime > 0) {
            long nextDay = (lastCheckDayTime / Level.TICKS_PER_DAY + 1) * Level.TICKS_PER_DAY;
            if (dayTime >= nextDay) wait = 0;
            else if (dayRate > 0) wait = Math.min(wait, (long)Math.ceil((nextDay - dayTime - dayFraction) / dayRate));
        }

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
