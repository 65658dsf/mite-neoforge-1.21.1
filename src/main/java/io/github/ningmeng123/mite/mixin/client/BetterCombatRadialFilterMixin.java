package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.combat.SourcePlayerReach;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Apply player melee geometry to Better Combat's distance filter. @author NingMeng123 */
@Pseudo
@Mixin(targets = "net.bettercombat.client.collision.TargetFinder$RadialFilter", remap = false)
public abstract class BetterCombatRadialFilterMixin {
    @Redirect(method = "lambda$filter$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;length()D"), require = 1)
    private double mite$meleeDistance(Vec3 offset) {
        return Math.sqrt(SourcePlayerReach.meleeDistanceSquared(offset));
    }
}
