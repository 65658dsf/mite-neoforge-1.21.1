package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.block.MaterialFletchingTableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.FletchingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The existing village workstation also serves as the entry-level fletching table. @author NingMeng123 */
@Mixin(FletchingTableBlock.class)
public abstract class FletchingTableMixin extends CraftingTableBlock {
    protected FletchingTableMixin(Properties properties) { super(properties); }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return MaterialFletchingTableBlock.menuProvider(state, level, pos);
    }

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void mite$openFletchingTable(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir) {
        cir.setReturnValue(super.useWithoutItem(state, level, pos, player, hit));
    }
}
