package io.github.ningmeng123.mite.rules;

/** Read-only projections for AppleSkin's saturation overlay. @author NingMeng123 */
public final class AppleSkinNutritionRules {
    private AppleSkinNutritionRules() {}

    public static float displayedCurrent(float saturation, int satiation, int capacity) {
        return Math.min(positiveFinite(saturation), Math.clamp(satiation, 0, Math.max(0, capacity)));
    }

    public static float previewGain(float saturation, int satiation, int capacity, int satiationGain,
                                    float saturationGain, boolean canIngest) {
        float gain = positiveFinite(saturationGain);
        if (!canIngest || gain == 0F) return 0F;
        float before = displayedCurrent(saturation, satiation, capacity);
        int afterSatiation = Math.clamp((long) satiation + satiationGain, 0, Math.max(0, capacity));
        return Math.max(0F, displayedCurrent(before + gain, afterSatiation, capacity) - before);
    }

    public static int maximumIcons(int capacity) { return (int) ((Math.max(0, capacity) + 1L) / 2L); }
    private static float positiveFinite(float value) { return Float.isFinite(value) ? Math.max(0F, value) : 0F; }
}
