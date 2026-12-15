package io.github.ningmeng123.mite.rules;

import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Extreme LH scheduling and source-height mapping. @author NingMeng123 */
final class ExtremeSpawnRulesTest {
    @Test void bloodUsesOneRoundPerConfiguredIntervalOnlyWithExtreme() {
        for (int interval : new int[]{1, 5}) {
            var settings = MonsterSpawningSettings.Settings.from(Map.of("hostile_interval_ticks", (double) interval));
            var extreme = new MonsterSpawningSettings.HostileSchedule();
            var standalone = new MonsterSpawningSettings.HostileSchedule();
            int ordinaryRounds = 0, extremeRounds = 0;
            for (int tick = 0; tick < 1200; tick++) {
                extremeRounds += extreme.roundsDue(tick, settings, true, false, true);
                ordinaryRounds += standalone.roundsDue(tick, settings, true, false);
            }
            assertEquals(1200 / interval, extremeRounds);
            assertEquals(2400 / interval, ordinaryRounds);
        }
    }

    @Test void stretchedUnderworldKeepsEachLegacyLayerReachableOnce() {
        int bound = R196SpawnRules.extremeHeightBound(-64, 320, false, true);
        assertEquals(256, bound);
        for (int source = 0; source < bound; source++) {
            int modern = R196SpawnRules.extremeHeight(source, -64, 320, false, true, n -> 0);
            assertEquals(source, R196SpawnRules.sourceY(modern, true));
        }
    }

    @Test void negativeOverworldLayersDoNotDiluteTheSurfaceDraw() {
        int bound = R196SpawnRules.extremeHeightBound(-64, 80, true, false);
        assertEquals(80, bound);
        for (int draw = 0; draw < bound; draw++) {
            int low = R196SpawnRules.extremeHeight(draw, -64, 80, true, false, n -> 0);
            int high = R196SpawnRules.extremeHeight(draw, -64, 80, true, false, n -> n - 1);
            assertEquals(draw < 60 ? -64 : draw, low);
            assertEquals(draw < 60 ? 59 : draw, high);
        }
    }
}
