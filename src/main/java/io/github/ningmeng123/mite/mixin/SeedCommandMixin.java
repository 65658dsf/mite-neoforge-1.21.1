package io.github.ningmeng123.mite.mixin;

import net.minecraft.server.commands.SeedCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Apply the vanilla level-two seed permission check on integrated servers too. @author NingMeng123 */
@Mixin(SeedCommand.class)
public abstract class SeedCommandMixin {
    @ModifyVariable(method = "register", at = @At("HEAD"), argsOnly = true)
    private static boolean mite$requireSeedPermission(boolean dedicated) {
        return true;
    }
}
