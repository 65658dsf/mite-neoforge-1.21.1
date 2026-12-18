package io.github.ningmeng123.mite.integration;

import static io.github.ningmeng123.mite.integration.VillagerRestockTiming.ticksUntilWork;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

/** @author NingMeng123 */
class VillagerRestockTimingTest {
    @Test void fortyMinutesOfGameTimeAreIndependentOfTheDayNumber() {
        assertEquals(48_000, VillagerRestockTiming.DELAY_TICKS);
        assertEquals(48_000, ticksUntilWork(VillagerRestockTiming.DELAY_TICKS, 3000, 1, 0));
        assertEquals(24_000, ticksUntilWork(24_000, 51_000, 1, 0));
        assertEquals(1, ticksUntilWork(1, 50_999, 1, 0));
        assertEquals(0, ticksUntilWork(0, 51_000, 1, 0));
    }

    @Test void aCooldownEndingAfterWorkWaitsForTheNextOpening() {
        assertEquals(65_000, ticksUntilWork(48_000, 9000, 1, 0));
        assertEquals(17_500, ticksUntilWork(500, 8500, 1, 0));
        assertEquals(3000, ticksUntilWork(0, 23000, 1, 0));
        assertEquals(0, ticksUntilWork(0, 26000, 1, 0));
    }

    @Test void frozenAndSlowerDaylightOnlyAffectTheWorkSchedule() {
        assertEquals(-1, ticksUntilWork(48_000, 13000, 0, 0));
        assertEquals(48_000, ticksUntilWork(48_000, 5000, 0, 0));
        assertEquals(48_003, ticksUntilWork(48_000, 1998, .5, .5));
    }
}
