package io.github.ningmeng123.mite.mixin.client;

import jeresources.entry.PlantEntry;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** JER shares one plant renderer across pages, including its cached age property. @author NingMeng123 */
@Pseudo
@Mixin(targets = "jeresources.jei.plant.PlantWrapper", remap = false)
public abstract class JerPlantWrapperMixin {
    @Shadow private BlockState state;
    @Shadow private Property<?> ageProperty;
    @Unique private PlantEntry mite$lastPlant;

    @Inject(method = "getBlockState", at = @At("HEAD"))
    private void mite$resetPlant(PlantEntry recipe, CallbackInfoReturnable<BlockState> cir) {
        if (recipe == mite$lastPlant) return;
        mite$lastPlant = recipe;
        state = null;
        ageProperty = null;
    }
}
