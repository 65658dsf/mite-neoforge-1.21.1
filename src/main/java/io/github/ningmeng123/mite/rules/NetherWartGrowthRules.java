package io.github.ningmeng123.mite.rules;

import java.util.function.IntUnaryOperator;

/** One persistent maturation draw per plant, in loaded game ticks. @author NingMeng123 */
public final class NetherWartGrowthRules {
    public static final int MIN_TICKS = 10 * 60 * 20;
    public static final int MAX_TICKS = 40 * 60 * 20;
    private NetherWartGrowthRules() {}

    public static int duration(IntUnaryOperator nextInt) {
        // Whole seconds align with the chunk clock's update interval.
        return MIN_TICKS + 20 * nextInt.applyAsInt((MAX_TICKS - MIN_TICKS) / 20 + 1);
    }
    public static long workPerTick(int duration) {
        return Math.ceilDiv(CropGrowthRules.TIMED_MATURITY_WORK, Math.clamp(duration, MIN_TICKS, MAX_TICKS));
    }
    public static long advance(long work, long ticks, int duration) {
        long speed = workPerTick(duration);
        long remaining = Math.max(0L, CropGrowthRules.TIMED_MATURITY_WORK - work);
        return Math.min(CropGrowthRules.TIMED_MATURITY_WORK,
                work + Math.min(Math.max(0L, ticks), Math.ceilDiv(remaining, speed)) * speed);
    }
    public static long remaining(long work, int duration) {
        return Math.ceilDiv(Math.max(0L, CropGrowthRules.TIMED_MATURITY_WORK - work), workPerTick(duration));
    }
}
