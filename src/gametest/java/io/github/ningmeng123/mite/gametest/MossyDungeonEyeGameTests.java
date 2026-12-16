package io.github.ningmeng123.mite.gametest;

import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.progression.PlayerPlacedBlocks;
import io.github.ningmeng123.mite.registry.MiteItems;
import io.github.ningmeng123.mite.worldgen.MossyDungeonDiscoveries;
import io.github.ningmeng123.mite.worldgen.MossyDungeonLocator;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises native room generation and the server-side item use. @author NingMeng123 */
@GameTestHolder("mite_mossy_dungeon_eye")
@PrefixGameTestTemplate(false)
public final class MossyDungeonEyeGameTests {
    private static final class ChatPlayer extends Player {
        final List<Component> chat = new ArrayList<>();
        ChatPlayer(ServerLevel level, BlockPos pos) {
            super(level, pos, 0F, new GameProfile(UUID.randomUUID(), "NingMeng123"));
            setPos(pos.getCenter());
        }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
        @Override public void displayClientMessage(Component message, boolean overlay) {
            if (!overlay) chat.add(message);
        }
    }

    @GameTest(template = "empty")
    public static void reportsEachRoomOnceAcrossPlayersAndWorldReloads(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos target = helper.absolutePos(new BlockPos(8, 12, 8));
        for (BlockPos pos : BlockPos.betweenClosed(target.offset(-4, -2, -4), target.offset(4, 4, 4))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = 3; x <= 4; x++) {
            level.setBlock(target.offset(x, 0, 0), Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(target.offset(x, 1, 0), Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        helper.assertTrue(Feature.MONSTER_ROOM.place(NoneFeatureConfiguration.INSTANCE, level,
                level.getChunkSource().getGenerator(), RandomSource.create(196), target), "Native room generates at the cave entrance");
        var spawner = (SpawnerBlockEntity) level.getBlockEntity(target);
        var saved = spawner.saveWithFullMetadata(level.registryAccess());
        var reloaded = BlockEntity.loadStatic(target, level.getBlockState(target), saved, level.registryAccess());
        helper.assertTrue(reloaded instanceof SpawnerBlockEntity persisted && MossyDungeonLocator.isGeneratedRoom(persisted),
                "World generation records provenance and persists it to the spawner NBT");

        BlockPos origin = target.west(7);
        level.setBlock(origin.east(2), Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.east(), Blocks.TRIAL_SPAWNER.defaultBlockState(), Block.UPDATE_CLIENTS);
        var player = new ChatPlayer(level, origin);
        var other = new ChatPlayer(level, origin);
        var second = target.east(6);
        level.setBlock(second, Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_CLIENTS);
        MossyDungeonLocator.markGenerated((SpawnerBlockEntity) level.getBlockEntity(second));
        var stack = new ItemStack(MiteItems.MOSSY_DUNGEON_EYE.get());
        var otherStack = new ItemStack(MiteItems.MOSSY_DUNGEON_EYE.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        other.setItemInHand(InteractionHand.OFF_HAND, otherStack);
        var storage = level.getServer().overworld().getDataStorage();
        var previous = MossyDungeonDiscoveries.get(level);
        storage.set(MossyDungeonDiscoveries.NAME, new MossyDungeonDiscoveries());
        try (var capture = new SpawnedEntityCapture(level, entity -> entity instanceof EyeOfEnder)) {
            helper.assertValueEqual(MossyDungeonLocator.findNearest(level, origin), target, "Unrelated nearby spawners are ignored");
            stack.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(stack.isEmpty(), "The first successful search spends one eye");
            helper.assertValueEqual(player.chat, List.of(message(target)), "Chat contains the nearest spawner coordinates");
            otherStack.use(level, other, InteractionHand.OFF_HAND);
            helper.assertValueEqual(other.chat, List.of(message(second)), "A second player in the same tick skips the claimed room");
            helper.assertValueEqual(otherStack.getCount(), 1, "The second player pays for only their own search");

            var history = MossyDungeonDiscoveries.get(level);
            helper.assertTrue(history.isDirty(), "A discovery schedules the shared history for saving");
            var encoded = history.save(new CompoundTag(), level.registryAccess());
            storage.set(MossyDungeonDiscoveries.NAME, MossyDungeonDiscoveries.load(encoded, level.registryAccess()));
            var newcomer = new ChatPlayer(level, origin);
            var lastEye = new ItemStack(MiteItems.MOSSY_DUNGEON_EYE.get());
            newcomer.setItemInHand(InteractionHand.MAIN_HAND, lastEye);
            var result = lastEye.use(level, newcomer, InteractionHand.MAIN_HAND);
            helper.assertValueEqual(newcomer.chat, List.of(Component.translatable("item.mite.mossy_dungeon_eye.not_found")),
                    "A newcomer after a reload cannot rediscover either room");
            helper.assertTrue(!result.getResult().consumesAction() && lastEye.getCount() == 1,
                    "Exhausting the shared list keeps the unused eye");
            helper.assertTrue(capture.live(EyeOfEnder.class).isEmpty(), "No search throws a flying eye");
        } finally {
            storage.set(MossyDungeonDiscoveries.NAME, previous);
            // Nearby tests can search these same chunks after the discovery history is restored.
            level.removeBlock(target, false);
            level.removeBlock(second, false);
        }
        helper.succeed();
    }

    private static Component message(BlockPos pos) {
        return Component.translatable("item.mite.mossy_dungeon_eye.found", pos.getX(), pos.getY(), pos.getZ());
    }

    @GameTest(template = "empty")
    public static void legacyRoomIsFoundWithoutAChestAndMissingTargetKeepsTheEye(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos target = helper.absolutePos(new BlockPos(210, 100, 0));
        for (BlockPos pos : BlockPos.betweenClosed(target.offset(-2, -1, -2), target.offset(2, -1, 2))) {
            level.setBlock(pos, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(target, Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertValueEqual(MossyDungeonLocator.findNearest(level, target.above()), target,
                "The legacy floor still identifies a room with a looted or missing chest");
        PlayerPlacedBlocks.set(level, target, true);
        helper.assertTrue(MossyDungeonLocator.findNearest(level, target.above()) == null, "Player-placed spawners cannot be located");

        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(target.getX(), target.getY() + 1, target.getZ());
        var stack = new ItemStack(MiteItems.MOSSY_DUNGEON_EYE.get());
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        try (var capture = new SpawnedEntityCapture(level, entity -> entity instanceof EyeOfEnder)) {
            var result = stack.use(level, player, InteractionHand.OFF_HAND);
            helper.assertTrue(!result.getResult().consumesAction() && stack.getCount() == 1 && capture.live(EyeOfEnder.class).isEmpty(),
                    "A failed search does not throw or spend the held eye");
        }
        helper.succeed();
    }
}
