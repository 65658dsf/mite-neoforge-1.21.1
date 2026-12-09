package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.registry.MiteItems;
import java.util.function.Supplier;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;

/** Native boat variant shared by placement, dispensing, save data and rendering. @author NingMeng123 */
public final class FourPersonRaft {
    // Model units are sixteenths of a block. Each hull spans 20 units across.
    public static final int HULL_CENTER = 12;
    public static final float WIDTH = 2 * (HULL_CENTER + 10) / 16F;

    public static final EnumProxy<Boat.Type> TYPE = new EnumProxy<>(Boat.Type.class,
            (Supplier<Block>) () -> Blocks.OAK_PLANKS, "mite:four_person_raft",
            (Supplier<Item>) () -> MiteItems.FOUR_PERSON_RAFT.get(), (Supplier<Item>) () -> Items.OAK_CHEST_BOAT,
            (Supplier<Item>) () -> Items.STICK, true);

    private FourPersonRaft() {}
}
