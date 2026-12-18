package io.github.ningmeng123.mite.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A real placed workbench, sharing the modern crafting screen. @author NingMeng123 */
public final class MaterialWorkbenchBlock extends CraftingTableBlock {
    public static final MapCodec<MaterialWorkbenchBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("material").forGetter(MaterialWorkbenchBlock::material), propertiesCodec())
            .apply(instance, MaterialWorkbenchBlock::new));
    private final String material;

    public MaterialWorkbenchBlock(String material, BlockBehaviour.Properties properties) {
        super(properties);
        this.material = material;
    }

    public String material() { return material; }
    @Override public MapCodec<MaterialWorkbenchBlock> codec() { return CODEC; }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider((id, inventory, player) ->
                new CraftingMenu(id, inventory, ContainerLevelAccess.create(level, pos)), getName());
    }
}
