package io.github.ningmeng123.mite.integration;

import static io.github.ningmeng123.mite.integration.VillagerRestockTiming.ticksUntilWork;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

/** @author NingMeng123 */
class VillagerRestockTimingTest {
    @Test void bothCooldownsExpireOnTheTickAfterTheThreshold() {
        assertEquals(0, ticksUntilWork(0, 1000, 2000, 1000, 2000, 1, 0));
        assertEquals(1, ticksUntilWork(1, 1000, 2000, 3400, 5000, 1, 0));
        assertEquals(0, ticksUntilWork(1, 1000, 2000, 3401, 5001, 1, 0));
        assertEquals(1, ticksUntilWork(2, 1000, 2000, 13000, 5000, 1, 0));
    }

    @Test void aCooldownEndingAfterWorkWaitsForTheNextOpening() {
        assertEquals(17_500, ticksUntilWork(1, 5000, 8500, 5000, 8500, 1, 0));
        assertEquals(3000, ticksUntilWork(2, 5000, 8000, 5000, 23000, 1, 0));
        assertEquals(0, ticksUntilWork(2, 5000, 8000, 5001, 26000, 1, 0));
        assertEquals(17_000, ticksUntilWork(0, 0, 0, 0, 9000, 1, 0));
    }

    @Test void frozenAndSlowerDaylightOnlyAffectTheWorkSchedule() {
        assertEquals(-1, ticksUntilWork(0, 0, 0, 0, 13000, 0, 0));
        assertEquals(2401, ticksUntilWork(1, 5000, 5000, 5000, 5000, 0, 0));
        assertEquals(3, ticksUntilWork(0, 0, 0, 0, 1998, .5, .5));
    }
}
