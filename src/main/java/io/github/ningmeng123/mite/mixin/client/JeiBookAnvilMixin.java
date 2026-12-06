package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.enchantment.R196BookAnvil;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** JEI's virtual anvil has no physical block entity to run the source book planner. @author NingMeng123 */
@Pseudo
@Mixin(targets = "mezz.jei.library.plugins.vanilla.anvil.AnvilRecipeMaker", remap = false)
public abstract class JeiBookAnvilMixin {
    @Inject(method = "getAnvilOutput", at = @At("HEAD"), cancellable = true)
    private void mite$sourceBookPreview(ItemStack input, ItemStack book, CallbackInfoReturnable<ItemStack> cir) {
        var plan = R196BookAnvil.plan(input, book);
        if (plan != null) cir.setReturnValue(plan.output().copy());
    }
}
