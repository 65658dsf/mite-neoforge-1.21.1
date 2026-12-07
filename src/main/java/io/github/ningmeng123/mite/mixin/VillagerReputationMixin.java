package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.ai.gossip.GossipType;
import org.spongepowered.asm.mixin.Mixin;

/** Apply reputation multipliers when reading gossip, including memories from existing worlds. @author NingMeng123 */
@Mixin(GossipContainer.class)
public abstract class VillagerReputationMixin {
    @WrapMethod(method = "getReputation")
    private int mite$scaleReputation(UUID player, Predicate<GossipType> types, Operation<Integer> original) {
        int positive = original.call(player, types.and(type -> type.weight > 0));
        int negative = original.call(player, types.and(type -> type.weight < 0));
        return positive / 2 + negative * 2;
    }
}
