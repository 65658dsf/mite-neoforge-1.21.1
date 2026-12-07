package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.rules.ProgressionRules;

/** R196 float arithmetic, independently traceable to bex:450-503. @author NingMeng123 */
public final class TimedCraftingRules {
    public static final int PROGRESS_UPDATE_TICKS = 5;
    private TimedCraftingRules() {}

    public static double displayedProgress(int confirmed, int period, boolean paused, double start, double elapsedTicks) {
        if (paused || confirmed >= period) return Math.min(confirmed, period);
        double elapsed = Math.clamp(elapsedTicks, 0, PROGRESS_UPDATE_TICKS);
        double target = (double) confirmed + PROGRESS_UPDATE_TICKS;
        double progress = start + (target - start) * elapsed / PROGRESS_UPDATE_TICKS;
        return Math.clamp(progress, 0, Math.nextDown((double) period));
    }

    public static int basePeriod(float difficulty) {
        if (!Float.isFinite(difficulty) || difficulty < 0) throw new IllegalArgumentException("Invalid crafting difficulty");
        if (difficulty < 25F) return 25;
        if (difficulty > 100F) return (int)Math.round(Math.pow((double)(difficulty - 100F), (double)0.8F)) + 100;
        return Math.round(difficulty);
    }

    public static int period(float difficulty, int level, float benchModifier, boolean clumsy) {
        int period = basePeriod(difficulty);
        if (clumsy) period *= 2;
        // Signed levels can fall below -50. Never divide by zero or a negative speed,
        // which previously snapped the result back to the fastest 25-tick period.
        float speed = Math.max(.02F, (1F + (float)ProgressionRules.attributeLevel(level) * .02F) + benchModifier);
        return (int)Math.max((float)period / speed, 25F);
    }

    public static float benchModifier(float capacity, boolean hasMaterialRequirement) {
        if (capacity <= 0F) return 0F;
        // Extreme's vibranium workbench caps every recipe at 25 ticks, including recipes without a material gate.
        if (capacity >= 512F) return Float.MAX_VALUE;
        if (!hasMaterialRequirement || capacity <= 2F) return .2F;
        if (capacity <= 4F) return .3F;
        if (capacity <= 8F) return .4F;
        if (capacity <= 16F) return .5F;
        if (capacity <= 64F) return .6F;
        return .7F;
    }

    public static int damageSetback(float damage) {
        return Math.min(Math.max(Math.round(damage * 10F), 0), Short.MAX_VALUE) * 5;
    }
}
