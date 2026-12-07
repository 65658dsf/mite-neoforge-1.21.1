package io.github.ningmeng123.mite.mixin.client;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.world.level.LevelSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recreate other world settings without exposing the seed of a no-cheats save. @author NingMeng123 */
@Mixin(CreateWorldScreen.class)
public abstract class RecreateWorldSeedMixin {
    @Inject(method = "createFromExisting", at = @At("RETURN"))
    private static void mite$clearProtectedSeed(Minecraft minecraft, Screen parent, LevelSettings settings,
            WorldCreationContext context, Path dataPacks, CallbackInfoReturnable<CreateWorldScreen> cir) {
        if (!settings.allowCommands()) {
            cir.getReturnValue().getUiState().setSeed("");
        }
    }
}
