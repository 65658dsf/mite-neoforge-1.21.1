package io.github.ningmeng123.mite.mining;

import io.github.ningmeng123.mite.rules.MiningRules;
import io.github.ningmeng123.mite.rules.OreBlockRules;
import io.github.ningmeng123.mite.registry.MiteOreBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Adapts R196 mining progress without changing registered hardness or blast resistance. @author NingMeng123 */
public final class MiningProgress {
    private MiningProgress() {
    }

    /** A replanted crop has different hardness and drops, even at the same coordinates. */
    public static boolean sameTarget(BlockState started, BlockState current) {
        return started != null && started.is(current.getBlock())
                && (!(started.getBlock() instanceof CropBlock crop) || crop.getAge(started) == crop.getAge(current));
    }

    public static float effectiveHardness(BlockState state, float raw) {
        if (raw < 0.0F) {
            return raw;
        }
        if (io.github.ningmeng123.mite.survival.CropLifecycle.managed(state)) {
            var crop=(net.minecraft.world.level.block.CropBlock)state.getBlock();
            boolean initial=crop.getAge(state)==0 && (!io.github.ningmeng123.mite.entity.CubeCropBlight.blighted(state)
                    ||io.github.ningmeng123.mite.entity.CubeCropBlight.dead(state));
            return initial?0F:crop.isMaxAge(state)?.04F:.02F;
        }
        if (OreBlockRules.isManaged(state)) return OreBlockRules.hardness(state, raw);
        if (state.is(MiteOreBlocks.INFESTED_NETHERRACK.get())) return 0.75F;
        if (state.is(Blocks.FURNACE)) return 2F;
        if (state.is(Blocks.SUGAR_CANE)) return 0.08F;
        if (state.is(Blocks.COPPER_BLOCK)) return 4.8F;
        if (io.github.ningmeng123.mite.registry.MiteDecorativeContent.isCopperDoor(state.getBlock())) return 2F;
        raw = FunctionalBlockMining.hardness(state, raw);
        // R196's tallgrass (grass/fern) and deadbush registrations use .02, not modern zero.
        if (GrassMining.matches(state)) {
            return 0.02F;
        }
        if (state.is(Blocks.GRASS_BLOCK)) {
            return 0.5F;
        }
        if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) {
            return 0.4F;
        }
        // Original four log species use 1.2; modern vanilla logs/stems follow the same stage.
        if (state.is(BlockTags.LOGS) && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("minecraft")) {
            return 1.2F;
        }
        return SourceBlockHardness.effectiveHardness(state, raw);
    }

    public static float destroyProgress(Player player, BlockState state, BlockGetter level, BlockPos pos) {
        float rawHardness = state.getDestroySpeed(level, pos);
        if (rawHardness < 0.0F) {
            return 0.0F;
        }
        boolean portable = FunctionalBlockMining.portable(player, state, level, pos);
        if (!portable && (LogHarvestRules.isBlocked(player, state) || ToolHarvestRules.isBlocked(player, state))) {
            return 0.0F;
        }
        // This already includes modern tool/environment factors and our BreakSpeed level factor.
        float strength = player.getDigSpeed(state, pos);
        if (!(strength > 0.0F)) {
            // Modern event compatibility takes priority over R196's zero-hardness instant break:
            // a canceled BreakSpeed event (or zero speed) must still prevent progress.
            return 0.0F;
        }
        // Iron already has diamond's vanilla strength (8) and the required harvest tier.
        // Timing uses modern hardness 50; tool wear separately uses R196 hardness 2.4.
        if (state.is(Blocks.OBSIDIAN)) {
            return strength / rawHardness / 30.0F;
        }
        strength = FunctionalBlockMining.portableStrength(player, state, level, pos, strength);
        return MiningRules.destroyProgress(strength, effectiveHardness(state, rawHardness));
    }
}
