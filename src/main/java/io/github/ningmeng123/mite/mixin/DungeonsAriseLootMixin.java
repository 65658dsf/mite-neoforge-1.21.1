package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ningmeng123.mite.loot.DungeonsAriseLoot;
import io.github.ningmeng123.mite.progression.PlayerPlacedBlocks;
import io.github.ningmeng123.mite.rules.StructureUnlockRules;
import io.github.ningmeng123.mite.worldgen.DungeonsAriseStructures;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Reduce the final chest roll once, after nested loot tables and global modifiers. @author NingMeng123 */
@Mixin(LootTable.class)
public abstract class DungeonsAriseLootMixin {
    @ModifyReturnValue(method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;",
            at = @At("RETURN"))
    private ObjectArrayList<ItemStack> mite$dungeonsAriseChest(ObjectArrayList<ItemStack> loot, LootContext context) {
        var id = ((LootTable)(Object)this).getLootTableId();
        if (loot.isEmpty() || id == null || !id.getPath().startsWith("chests/")) return loot;
        var origin = context.getParamOrNull(LootContextParams.ORIGIN);
        var level = context.getLevel();
        var pos = origin == null ? null : BlockPos.containing(origin);
        if (id.getNamespace().equals(StructureUnlockRules.DUNGEONS_ARISE)) {
            if (pos != null && PlayerPlacedBlocks.isPlaced(level, pos)) return loot;
        } else {
            // Some templates borrow vanilla or third-party chest tables. Never load a chunk for a loot roll.
            if (pos == null || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return loot;
            var entity = level.getBlockEntity(pos);
            if (!(entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity)
                    || !DungeonsAriseStructures.owns(entity)) return loot;
        }
        DungeonsAriseLoot.reduce(loot, context.getRandom());
        loot.removeIf(ItemStack::isEmpty);
        return loot;
    }
}
