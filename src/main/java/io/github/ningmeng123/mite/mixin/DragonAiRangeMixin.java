package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ningmeng123.mite.entity.HostileAiRange;
import io.github.ningmeng123.mite.entity.DistantPursuit;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderDragon.class)
public abstract class DragonAiRangeMixin {
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;isNoAi()Z"))
    private boolean mite$pauseDistantFlight(boolean disabled) {
        EnderDragon dragon = (EnderDragon)(Object)this;
        if (disabled || !HostileAiRange.sleeping(dragon)) return disabled;
        var phases = dragon.getPhaseManager();
        if (Math.floorMod(dragon.level().getGameTime() + dragon.getId(), DistantPursuit.INTERVAL) == 0) {
            var target = dragon.level().getNearestPlayer(dragon.getX(), dragon.getY(), dragon.getZ(),
                    dragon.getType().getCategory().getDespawnDistance(),
                    entity -> entity instanceof Player player && player.isAlive() && !player.isSpectator()
                            && !player.isCreative() && dragon.canAttack(player));
            if (target == null) {
                if (phases.getCurrentPhase().getPhase() == EnderDragonPhase.CHARGING_PLAYER)
                    phases.setPhase(EnderDragonPhase.HOLDING_PATTERN);
                return true;
            }
            phases.setPhase(EnderDragonPhase.CHARGING_PLAYER);
            phases.getPhase(EnderDragonPhase.CHARGING_PLAYER).setTarget(target.position());
        }
        return phases.getCurrentPhase().getPhase() != EnderDragonPhase.CHARGING_PLAYER;
    }
}
