package io.github.ningmeng123.mite.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the book preview unchanged until the anvil has validated and delivered it. @author NingMeng123 */
@Pseudo
@Mixin(targets = "net.sweenus.simplyswords.item.RunicSwordItem", remap = false)
public abstract class SimplySwordsRunicAnvilMixin {
    @Inject(method = "overrideOtherStackedOnMe", at = @At("HEAD"), cancellable = true, require = 0)
    private void mite$deferRunicRollOnBookResult(ItemStack stack, ItemStack carried, Slot slot, ClickAction action,
            Player player, SlotAccess access, CallbackInfoReturnable<Boolean> cir) {
        // A fresh runic weapon can roll its gem on click, before Slot.mayPickup compares the preview.
        if (carried.isEmpty() && player.containerMenu instanceof AnvilMenu menu && slot == menu.getSlot(menu.getResultSlot())
                && menu.getSlot(1).getItem().has(DataComponents.STORED_ENCHANTMENTS)) cir.setReturnValue(false);
    }
}
