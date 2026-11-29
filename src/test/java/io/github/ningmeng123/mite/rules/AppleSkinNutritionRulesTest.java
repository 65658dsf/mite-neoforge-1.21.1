package io.github.ningmeng123.mite.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Saturation value and food capacity boundaries. @author NingMeng123 */
class AppleSkinNutritionRulesTest {
    @ParameterizedTest
    @CsvSource({"0,6,6,0", "2,3,6,2", "4,3,6,3", "1,0,6,0", "0.5,4,6,0.5", "-1,4,6,0",
            "26,26,26,26", "40,40,26,26", "3,40,40,3"})
    void currentSaturationIsBoundedBySatiationAndCapacity(float saturation, int satiation, int capacity, float expected) {
        assertEquals(expected, AppleSkinNutritionRules.displayedCurrent(saturation, satiation, capacity));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,6,2,0,true,0",
            "2,4,6,3,0,true,0",
            "0,0,6,0,1,true,0",
            "4,4,8,0,1,true,0",
            "3,4,8,0,1,true,1",
            "0.25,4,8,0,0.5,true,0.5",
            "3.75,4,8,0,0.5,true,0.25",
            "0,4,8,0,1,false,0",
            "3,4,8,1,3,true,2",
            "25,25,26,3,3,true,1"
    })
    void previewUsesNativeSaturationGainAndPostMealSatiation(float saturation, int satiation,
            int capacity, int satiationGain, float saturationGain, boolean canIngest, float expected) {
        assertEquals(expected, AppleSkinNutritionRules.previewGain(saturation, satiation, capacity,
                satiationGain, saturationGain, canIngest));
    }

    @Test void invalidExternalFloatValuesCannotProduceInvalidRendering() {
        assertEquals(0F, AppleSkinNutritionRules.displayedCurrent(Float.NaN, 3, 6));
        assertEquals(0F, AppleSkinNutritionRules.displayedCurrent(Float.POSITIVE_INFINITY, 3, 6));
        assertEquals(0F, AppleSkinNutritionRules.previewGain(0F, 4, 6, 0, Float.NaN, true));
        assertEquals(0F, AppleSkinNutritionRules.displayedCurrent(Float.MAX_VALUE, Integer.MAX_VALUE, 0));
    }

    @ParameterizedTest
    @CsvSource({"6,3", "8,4", "10,5", "12,6", "14,7", "16,8", "18,9", "20,10", "21,11", "26,13", "40,20", "44,22"})
    void saturationOverlayFitsEveryR196FoodRow(int capacity, int icons) {
        assertEquals(icons, AppleSkinNutritionRules.maximumIcons(capacity));
    }
}
