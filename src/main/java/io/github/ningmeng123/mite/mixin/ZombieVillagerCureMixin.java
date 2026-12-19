package io.github.ningmeng123.mite.mixin;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Finish the enchanted apple cure during the interaction, keeping native cure credit and offers. @author NingMeng123 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerCureMixin {
    @Shadow private int villagerConversionTime;
    @Shadow private void startConverting(UUID player, int ticks) { throw new AssertionError(); }
    @Shadow private void finishConversion(ServerLevel level) { throw new AssertionError(); }

    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
    private void mite$instantCure(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        var apple = player.getItemInHand(hand);
        if (!apple.is(Items.ENCHANTED_GOLDEN_APPLE)) return;

        var zombie = (ZombieVillager)(Object)this;
        if (!zombie.hasEffect(MobEffects.WEAKNESS) || zombie.isConverting()) {
            cir.setReturnValue(InteractionResult.CONSUME);
            return;
        }

        apple.consume(1, player);
        if (zombie.level() instanceof ServerLevel level) {
            startConverting(player.getUUID(), 1);
            // A mod that defers conversion can still set a timer for the normal tick loop.
            if (EventHooks.canLivingConvert(zombie, EntityType.VILLAGER, ticks -> villagerConversionTime = ticks)) {
                finishConversion(level);
            }
        }
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
