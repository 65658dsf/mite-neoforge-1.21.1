package io.github.ningmeng123.mite.mixin;

import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the fletching menu share native recipe prediction and result synchronization. @author NingMeng123 */
@Mixin(CraftingMenu.class)
public interface CraftingGridInvoker {
    @Invoker("slotChangedCraftingGrid")
    static void mite$updateResult(AbstractContainerMenu menu, Level level, Player player, CraftingContainer inputs,
            ResultContainer result, @Nullable RecipeHolder<CraftingRecipe> previousRecipe) {
        throw new AssertionError();
    }
}
