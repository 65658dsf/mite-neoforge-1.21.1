package io.github.ningmeng123.mite.mixin.client;

import com.mojang.datafixers.util.Either;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read named and inline loot references without rolling them. @author NingMeng123 */
@Mixin(NestedLootTable.class)
public interface NestedLootTableAccess {
    @Accessor("contents")
    Either<ResourceKey<LootTable>, LootTable> mite$contents();
}
