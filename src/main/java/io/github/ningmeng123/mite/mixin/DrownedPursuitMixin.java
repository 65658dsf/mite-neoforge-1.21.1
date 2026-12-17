package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets drowned acquire and pursue players on both sides of the shoreline, including by day. @author NingMeng123 */
@Mixin(Drowned.class)
public abstract class DrownedPursuitMixin {
    @ModifyReturnValue(method = "okTarget", at = @At("RETURN"))
    private boolean mite$allowPlayersOnLand(boolean allowed, @Nullable LivingEntity target) {
        Drowned drowned = (Drowned)(Object)this;
        return allowed || target instanceof Player && drowned.canAttack(target);
    }

    @Mixin(targets = "net.minecraft.world.entity.monster.Drowned$DrownedGoToWaterGoal")
    public abstract static class ReturnToWater {
        @Shadow @Final private PathfinderMob mob;

        // Returning to water has higher priority than either attack goal.
        @Inject(method = {"canUse", "canContinueToUse"}, at = @At("HEAD"), cancellable = true)
        private void mite$yieldToCurrentPlayerTarget(CallbackInfoReturnable<Boolean> callback) {
            if (mob.getTarget() instanceof Player player && mob.canAttack(player)) {
                callback.setReturnValue(false);
            }
        }
    }
}
