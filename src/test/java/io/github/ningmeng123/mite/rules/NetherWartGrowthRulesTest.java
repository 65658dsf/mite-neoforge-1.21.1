package io.github.ningmeng123.mite.rules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NetherWartGrowthRulesTest {
    @Test void randomDrawIncludesBothRequestedBounds() {
        assertEquals(12_000, NetherWartGrowthRules.duration(bound -> 0));
        assertEquals(48_000, NetherWartGrowthRules.duration(bound -> bound - 1));
    }
    @Test void everyPossiblePlantMaturesAtItsDeadlineAndNeverOneTickEarly() {
        for (int duration = 12_000; duration <= 48_000; duration += 20) {
            long before = NetherWartGrowthRules.advance(0, duration - 1, duration);
            assertTrue(before < CropGrowthRules.TIMED_MATURITY_WORK, "premature: " + duration);
            assertEquals(1, NetherWartGrowthRules.remaining(before, duration));
            assertEquals(CropGrowthRules.TIMED_MATURITY_WORK, NetherWartGrowthRules.advance(before, 1, duration));
        }
    }
    @Test void pauseAndResumeDoNotRerollOrLoseProgress() {
        long work = NetherWartGrowthRules.advance(0, 5_000, 24_000);
        assertEquals(work, NetherWartGrowthRules.advance(work, 0, 24_000));
        assertEquals(19_000, NetherWartGrowthRules.remaining(work, 24_000));
        assertEquals(CropGrowthRules.TIMED_MATURITY_WORK, NetherWartGrowthRules.advance(work, Long.MAX_VALUE, 24_000));
    }
}
