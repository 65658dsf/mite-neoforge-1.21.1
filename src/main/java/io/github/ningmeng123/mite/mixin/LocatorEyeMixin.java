package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ningmeng123.mite.Mite;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the native launch roll until this eye finishes its flight. @author NingMeng123 */
@Mixin(EyeOfEnder.class)
public abstract class LocatorEyeMixin {
    @Unique private static final TagKey<Item> mite$locatorEyes = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "locator_eyes"));
    @Unique private static final String mite$survives = "mite:locator_eye_survives";

    @ModifyExpressionValue(method = "signalTo", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
    private int mite$rememberLaunchRoll(int roll) {
        var eye = (EyeOfEnder)(Object)this;
        if (!eye.level().isClientSide && eye.getItem().is(mite$locatorEyes)) {
            // Vanilla samples nextInt(5) once. Zero shatters, the other four return the thrown item.
            eye.getPersistentData().putBoolean(mite$survives, roll != 0);
        }
        return roll;
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/projectile/EyeOfEnder;surviveAfterDeath:Z"))
    private boolean mite$finishFlight(boolean survives) {
        // The transient vanilla field can be overwritten and isn't saved with the entity.
        // Leave both the item drop and the shatter event to the native tick.
        var data = ((EyeOfEnder)(Object)this).getPersistentData();
        return data.contains(mite$survives) ? data.getBoolean(mite$survives) : survives;
    }
}
