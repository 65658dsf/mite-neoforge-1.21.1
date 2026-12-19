package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.HostileIdleDespawn;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla reports accepted pickups here, including items carried in a mob's inventory. @author NingMeng123 */
@Mixin(LivingEntity.class)
public abstract class HostileItemPickupMixin {
    @Inject(method = "onItemPickup", at = @At("TAIL"))
    private void mite$keepAfterPickup(ItemEntity item, CallbackInfo ci) {
        if ((Object)this instanceof Mob mob) HostileIdleDespawn.pickedUpItem(mob);
    }
}
