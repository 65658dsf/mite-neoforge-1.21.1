package io.github.ningmeng123.mite.mixin;

import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.commands.SeedCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Check the live LAN state because a singleplayer world can be shared after registration. @author NingMeng123 */
@Mixin(SeedCommand.class)
public abstract class SeedCommandMixin {
    @ModifyArg(method = "register", index = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;requires(Ljava/util/function/Predicate;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"))
    private static Predicate<CommandSourceStack> mite$restrictPublishedSeed(Predicate<CommandSourceStack> vanilla) {
        return vanilla.and(source -> !source.getServer().isPublished() || source.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }
}
