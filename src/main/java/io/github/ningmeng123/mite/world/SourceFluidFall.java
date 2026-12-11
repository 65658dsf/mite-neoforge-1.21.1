package io.github.ningmeng123.mite.world;

import io.github.ningmeng123.mite.worldgen.MantleHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForgeMod;

/** apd.handleFreefall moves an unsupported whole liquid cell before ordinary spreading. @author NingMeng123 */
public final class SourceFluidFall {
    private SourceFluidFall() {}
    public static int decayDelay(boolean water,boolean ultraWarm) {
        return io.github.ningmeng123.mite.rules.UnderworldSpringRules.freefallDecayDelay(water,ultraWarm);
    }
    public static boolean tryFall(Level level,BlockPos pos,FluidState state) {
        if (!state.isSource() && !state.is(Fluids.FLOWING_LAVA)) return false;
        BlockPos target = pos.below();
        if (!(level instanceof ServerLevel server) || !(level.getBlockState(pos).getBlock() instanceof LiquidBlock)
                || !state.is(FluidTags.WATER) && !state.is(FluidTags.LAVA)
                || pos.getY()<=level.getMinBuildHeight() || !level.hasChunkAt(target) || !level.getBlockState(target).isAir()) return false;
        // R196 apd.handleFreefall places metadata 0 before scheduling decay, so water can harden
        // the landing immediately. Keep ordinary downhill flow from generating liquid sources.
        if (!state.isSource() && !hasWaterBeside(level, target)) return false;
        boolean near=level.players().stream().anyMatch(player->player.isAlive()&&!player.isSpectator()
                && square(pos.getX()-player.blockPosition().getX())+square(pos.getZ()-player.blockPosition().getZ())<256D);
        if (!near) return false;
        var type=state.getType();
        if (level.getFluidState(pos.above()).getType().isSame(type)) return false;
        for (Direction direction:Direction.Plane.HORIZONTAL) {
            var neighbor=level.getFluidState(pos.relative(direction));
            if (level.getBlockState(pos.relative(direction)).getBlock() instanceof LiquidBlock
                    && neighbor.isSource() && neighbor.getType().isSame(type)) return false;
        }
        boolean water=state.is(FluidTags.WATER);
        // Wake the upstream flow when it can refill a generator's lip.
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), state.isSource() ? Block.UPDATE_CLIENTS : Block.UPDATE_ALL);
        var changes = TemporaryFluidChanges.get(server);
        changes.cancel(pos);
        changes.cancel(target);
        if (water && MantleHeat.evaporatesWater(level,target)) {
            level.levelEvent(1501,target,0);return true;
        }
        var fluid=water?Fluids.WATER:Fluids.LAVA;
        level.setBlock(target, fluid.defaultFluidState().createLegacyBlock(), Block.UPDATE_ALL);
        if (level.getFluidState(target).is(fluid)) {
            changes.schedule(target, water, level.getGameTime() + decayDelay(water, level.dimensionType().ultraWarm()));
            level.scheduleTick(target, fluid, fluid.getTickDelay(level));
        }
        return true;
    }
    private static boolean hasWaterBeside(Level level, BlockPos landing) {
        // The block above the landing is the departing lava. Only the four sides can supply water.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = landing.relative(direction);
            if (level.hasChunkAt(neighbor) && level.getFluidState(neighbor).getFluidType() == NeoForgeMod.WATER_TYPE.value()) {
                return true;
            }
        }
        return false;
    }
    private static double square(double value) { return value*value; }
}
