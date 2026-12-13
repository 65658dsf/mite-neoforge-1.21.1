package io.github.ningmeng123.mite.enchantment;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;

/** Permanent enchantment changes shared by saved items and gameplay settings. @author NingMeng123 */
public final class EnchantmentLevelRules {
    public static final String RETIRED_ATTACK_SPEED = "mite:attack_speed";
    public static final String EXTEND = "modern_ite:extend";
    public static final int EXTEND_MAX = 2;

    private EnchantmentLevelRules() {}

    public static int ceiling(String id) {
        return EXTEND.equals(id) ? EXTEND_MAX : 255;
    }

    /** Remove the retired key before registry lookup, preserving every other entry on equipment and books. */
    public static <A> Codec<A> migrateLevels(Codec<A> original) {
        return Codec.of(original, new Decoder<>() {
            @Override public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                var levels = ops.getMap(input).result().orElse(null);
                if (levels != null) {
                    if (levels.get(RETIRED_ATTACK_SPEED) != null) input = ops.remove(input, RETIRED_ATTACK_SPEED);
                    T extend = levels.get(EXTEND);
                    if (extend != null && ops.getNumberValue(extend, 0).intValue() > EXTEND_MAX)
                        input = ops.set(input, EXTEND, ops.createInt(EXTEND_MAX));
                }
                return original.decode(ops, input);
            }
        });
    }
}
