package io.github.ningmeng123.mite.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ningmeng123.mite.crafting.FletchingMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Material variants open the arrow-part menu. @author NingMeng123 */
public final class MaterialFletchingTableBlock extends CraftingTableBlock {
    public static final MapCodec<MaterialFletchingTableBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("material").forGetter(MaterialFletchingTableBlock::material), propertiesCodec())
            .apply(instance, MaterialFletchingTableBlock::new));
    private final String material;

    public MaterialFletchingTableBlock(String material, Properties properties) {
        super(properties);
        this.material = material;
    }

    public String material() { return material; }
    @Override public MapCodec<MaterialFletchingTableBlock> codec() { return CODEC; }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return menuProvider(state, level, pos);
    }

    public static MenuProvider menuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider((id, inventory, player) ->
                new FletchingMenu(id, inventory, ContainerLevelAccess.create(level, pos), state.getBlock()), state.getBlock().getName());
    }
}
