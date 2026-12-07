package io.github.ningmeng123.mite.rules;

import io.github.ningmeng123.mite.crafting.TimedCraftingRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Literal vectors independently recorded in the R196 timing evidence. @author NingMeng123 */
class TimedCraftingRulesTest {
    @Test void displayMovesBetweenPacketsAndWaitsForConfirmationAtTheEnd() {
        assertEquals(5.5, TimedCraftingRules.displayedProgress(5, 25, false, 5, .5));
        assertEquals(8.25, TimedCraftingRules.displayedProgress(5, 25, false, 5, 3.25));
        assertEquals(10, TimedCraftingRules.displayedProgress(5, 25, false, 5, 90));
        assertEquals(7, TimedCraftingRules.displayedProgress(7, 25, true, 7, 9));
        assertEquals(99, (int)(100 * (TimedCraftingRules.displayedProgress(20, 25, false, 20, 6) / 25)));
        assertEquals(25, TimedCraftingRules.displayedProgress(25, 25, false, 21, 0));
    }

    @Test void sourceFloatBoundariesAndWholeBatchVectors() {
        assertEquals(25, TimedCraftingRules.basePeriod(10F));
        assertEquals(26, TimedCraftingRules.basePeriod(25.5F));
        assertEquals(100, TimedCraftingRules.basePeriod(Math.nextUp(100F)));
        assertEquals(101, TimedCraftingRules.basePeriod(101F));
        assertEquals(196, TimedCraftingRules.basePeriod(400F));
        assertEquals(132, TimedCraftingRules.basePeriod(175F));
        assertEquals(161, TimedCraftingRules.basePeriod(270F));
        assertEquals(111, TimedCraftingRules.basePeriod(120.00001F));
    }
    @Test void signedLevelsUseFloatTruncationAndMinimumPeriod() {
        assertEquals(499, TimedCraftingRules.period(100F, -40, 0F, false));
        assertEquals(249, TimedCraftingRules.period(100F, -40, .2F, false));
        assertEquals(52, TimedCraftingRules.period(100F, 35, .2F, false));
        assertEquals(25, TimedCraftingRules.period(100F, 200, .2F, false));
        assertEquals(166, TimedCraftingRules.period(100F, 0, .2F, true));
        assertEquals(163, TimedCraftingRules.period(400F, 0, .2F, false));
    }
    @Test void naturalLevelSpeedStopsAtTwoHundredForLongRecipes() {
        assertEquals(230, TimedCraftingRules.period(6400F, 199, .2F, false));
        for (int level : new int[]{200, 201, Integer.MAX_VALUE}) {
            assertEquals(229, TimedCraftingRules.period(6400F, level, .2F, false));
            assertEquals(459, TimedCraftingRules.period(6400F, level, .2F, true));
        }
    }
    @Test void veryNegativeLevelsNeverBecomeFasterThanZeroOrOverflowTheClock() {
        for (float bench : new float[]{0F, .2F, .7F}) {
            int zero = TimedCraftingRules.period(6400F, 0, bench, false);
            int previous = zero;
            for (int level : new int[]{-1, -40, -49, -50, -51, -60, -85, -100, Integer.MIN_VALUE}) {
                int period = TimedCraftingRules.period(6400F, level, bench, false);
                org.junit.jupiter.api.Assertions.assertTrue(period >= previous && period >= zero,
                        "Negative levels cannot speed up manufacture: " + level);
                previous = period;
            }
        }
    }
    @Test void ordinaryWorkbenchesUsePointTwoWithoutMaterialRequirement() {
        assertEquals(0F, TimedCraftingRules.benchModifier(0F, false));
        assertEquals(.2F, TimedCraftingRules.benchModifier(256F, false));
        assertEquals(.7F, TimedCraftingRules.benchModifier(256F, true));
        assertEquals(.3F, TimedCraftingRules.benchModifier(4F, true));
        assertEquals(50, TimedCraftingRules.damageSetback(1F));
        assertEquals(163835, TimedCraftingRules.damageSetback(100000F));
    }

    @Test void vibraniumWorkbenchCapsEveryRecipeAtTwentyFiveTicks() {
        for (boolean materialRequired : new boolean[]{false, true}) {
            float modifier = TimedCraftingRules.benchModifier(512F, materialRequired);
            for (float difficulty : new float[]{25F, 640F, 6400F, 204800F}) {
                for (int level : new int[]{Integer.MIN_VALUE, -40, 0, 200}) {
                    assertEquals(25, TimedCraftingRules.period(difficulty, level, modifier, false));
                    assertEquals(25, TimedCraftingRules.period(difficulty, level, modifier, true));
                }
            }
        }
    }
}
