package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.ningmeng123.mite.entity.animal.FishFleeGoal;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Apply escape thrust along the fish navigator's heading. @author NingMeng123 */
@Mixin(AbstractFish.class)
public abstract class FishSwimmingMixin implements FishFleeGoal.Swimmer {
    @Unique private float mite$fleeThrust;

    @Override public void mite$setFleeThrust(float thrust) {
        mite$fleeThrust = thrust;
    }

    @WrapWithCondition(method = "registerGoals", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;addGoal(ILnet/minecraft/world/entity/ai/goal/Goal;)V"))
    private boolean mite$replaceVanillaPlayerAvoidance(GoalSelector selector, int priority, Goal goal) {
        // AbstractFish's own avoidance goal also targets players standing on the bank.
        return !(goal instanceof AvoidEntityGoal<?>);
    }

    @WrapOperation(method = "travel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/AbstractFish;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"))
    private void mite$applyEscapeThrust(AbstractFish fish, float acceleration, Vec3 input, Operation<Void> move) {
        if (mite$fleeThrust > 0) {
            move.call(fish, mite$fleeThrust, input.normalize());
        } else {
            move.call(fish, acceleration, input);
        }
    }
}
