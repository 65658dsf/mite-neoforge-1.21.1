package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.mixin.CraftingGridInvoker;
import io.github.ningmeng123.mite.registry.MiteFletchingTables;
import io.github.ningmeng123.mite.registry.MiteRangedItems;
import io.github.ningmeng123.mite.rules.R196RangedRules.Material;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;

/** A vertical recipe with one guarded slot for each part of an arrow. @author NingMeng123 */
public final class FletchingMenu extends AbstractContainerMenu implements WorkbenchAccess {
    public static final int RESULT_SLOT = 0;
    public static final int HEAD_SLOT = 1;
    public static final int SHAFT_SLOT = 2;
    public static final int FEATHER_SLOT = 3;
    public static final int INVENTORY_START = 4;
    private static final int HOTBAR_START = INVENTORY_START + 27;
    private final CraftingContainer inputs = new TransientCraftingContainer(this, 1, 3);
    private final ResultContainer result = new ResultContainer();
    private final ContainerLevelAccess access;
    private final Block table;
    private final Player player;

    public FletchingMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL, Blocks.FLETCHING_TABLE);
    }

    public FletchingMenu(int id, Inventory inventory, ContainerLevelAccess access, Block table) {
        super(MiteFletchingTables.MENU.get(), id);
        this.access = access;
        this.table = table;
        player = inventory.player;

        addSlot(new ResultSlot(player, inputs, result, 0, 132, 41) {
            @Override public boolean mayPickup(Player player) { return false; }
        });
        for (int input = 0; input < 3; input++) {
            int role = input + HEAD_SLOT;
            addSlot(new Slot(inputs, input, 22, 23 + input * 19) {
                @Override public boolean mayPlace(ItemStack stack) { return accepts(role, stack); }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 100 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 158));
        }
    }

    private static boolean accepts(int role, ItemStack stack) {
        if (role == SHAFT_SLOT) return stack.is(Tags.Items.RODS_WOODEN);
        if (role == FEATHER_SLOT) return stack.is(Items.FEATHER);
        for (Material material : Material.values()) {
            if (material.hasCraftableArrow() && stack.is(MiteRangedItems.arrowhead(material))) return true;
        }
        return false;
    }

    @Override
    public void slotsChanged(Container container) {
        TimedCraftingController.inputsChanged(this);
        access.execute((level, pos) -> CraftingGridInvoker.mite$updateResult(this, level, player, inputs, result, null));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, table);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, inputs));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index == RESULT_SLOT) {
            if (player instanceof ServerPlayer server) TimedCraftingController.start(server, this, true);
            return ItemStack.EMPTY;
        }
        if (index < HEAD_SLOT || index >= slots.size()) return ItemStack.EMPTY;
        Slot source = getSlot(index);
        if (!source.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        if (index < INVENTORY_START) {
            if (!moveItemStackTo(stack, INVENTORY_START, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveToIngredientSlot(stack)) {
            int start = index < HOTBAR_START ? HOTBAR_START : INVENTORY_START;
            int end = index < HOTBAR_START ? slots.size() : HOTBAR_START;
            if (!moveItemStackTo(stack, start, end, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
        else source.setChanged();
        source.onTake(player, stack);
        slotsChanged(inputs);
        return original;
    }

    private boolean moveToIngredientSlot(ItemStack stack) {
        for (int slot = HEAD_SLOT; slot < INVENTORY_START; slot++) {
            if (getSlot(slot).mayPlace(stack)) return moveItemStackTo(stack, slot, slot + 1, false);
        }
        return false;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public float mite$workbenchCapacity() {
        return access.evaluate((level, pos) -> WorkbenchRules.fletchingCapacity(level.getBlockState(pos)), 0F);
    }

    @Override
    public boolean mite$isWorkbench(Block block) {
        return access.evaluate((level, pos) -> level.getBlockState(pos).is(block), false);
    }
}
