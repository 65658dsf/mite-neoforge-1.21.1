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
    public static final int DECK_WIDTH_PIXELS = 44;
    public static final float WIDTH = DECK_WIDTH_PIXELS / 16F;

    public static final EnumProxy<Boat.Type> TYPE = new EnumProxy<>(Boat.Type.class,
            (Supplier<Block>) () -> Blocks.OAK_PLANKS, "mite:four_person_raft",
            (Supplier<Item>) () -> MiteItems.FOUR_PERSON_RAFT.get(), (Supplier<Item>) () -> Items.OAK_CHEST_BOAT,
            (Supplier<Item>) () -> Items.STICK, true);

    private FourPersonRaft() {}
}
