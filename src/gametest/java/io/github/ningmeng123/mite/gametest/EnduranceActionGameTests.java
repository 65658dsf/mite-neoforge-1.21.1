package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.world.PlacementDelay;

import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.enchantment.EnduranceActions;
import io.github.ningmeng123.mite.enchantment.R196Enchantments;
import io.github.ningmeng123.mite.ranged.SphereThrowing;
import io.github.ningmeng123.mite.registry.MiteTools;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Server action entry points verify Endurance without changing metabolism or global exhaustion. @author NingMeng123 */
@GameTestHolder("mite")
@PrefixGameTestTemplate(false)
public final class EnduranceActionGameTests {
    private EnduranceActionGameTests() {}

    @GameTest(template = "empty")
    public static void ordinaryExhaustionIsNotDiscountedAndCreativePaysNothing(GameTestHelper helper) {
        Player player = player(helper); equip(player, 4);
        player.causeFoodExhaustion(1F);
        effort(helper, player, 1.15F, "Ordinary exhaustion receives the global 15 percent increase without an Endurance discount");
        player.getFoodData().setExhaustion(0F);
        EnduranceActions.melee(player);
        effort(helper, player, .069F, "The source .3 melee fee receives the IV .2 multiplier and global 15 percent increase once");
        Player creative = helper.makeMockPlayer(GameType.CREATIVE);
        EnduranceActions.melee(creative); EnduranceActions.throwing(creative); EnduranceActions.mining(creative);
        effort(helper, creative, 0F, "Creative actions stay free");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeAttackChargesAttemptWithoutDuplicateSuccessfulHitCost(GameTestHelper helper) {
        Player player = player(helper); equip(player, 4);
        var victim = helper.spawn(EntityType.COW, new BlockPos(2, 2, 2)); victim.setNoAi(true);
        player.setPos(victim.position().add(1D,0D,0D));
        helper.assertTrue(io.github.ningmeng123.mite.combat.SourcePlayerReach.canMelee(player,victim),"Native attack fixture is within actual empty-hand melee reach");
        float before=victim.getHealth();
        player.attack(victim);
        helper.assertTrue(victim.getHealth()<before,"First attempt really harms the non-invulnerable native target");
        effort(helper, player, .069F, "A successful native attack pays the increased .3*.2 fee exactly once");
        float afterSuccess=victim.getHealth();
        player.getFoodData().setExhaustion(0F); victim.setInvulnerable(true);
        player.attack(victim);
        helper.assertTrue(victim.getHealth()==afterSuccess,"Invulnerable second attack really leaves health unchanged while charging attempt effort");
        effort(helper, player, .069F, "An allowed failed hit still pays the increased source attempt fee");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void acceptedPlacementChargesHardnessAndCancelledPlacementIsFree(GameTestHelper helper) {
        Player player = player(helper); equip(player, 4);
        BlockPos base = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OBSIDIAN, 2));
        PlacementDelay.clear(player);
        var result = player.getMainHandItem().useOn(context(player, base));
        helper.assertTrue(result.consumesAction() && helper.getLevel().getBlockState(base.above()).is(Blocks.OBSIDIAN), "Native placement succeeds");
        effort(helper, player, .48F, "Obsidian source hardness 2.4 receives Endurance IV once");
        player.getFoodData().setExhaustion(0F);
        helper.getLevel().setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
        Consumer<BlockEvent.EntityPlaceEvent> cancel = event -> { if (event.getEntity() == player) event.setCanceled(true); };
        PlacementDelay.clear(player);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, cancel);
        try {
            var denied = player.getMainHandItem().useOn(context(player, base));
            helper.assertTrue(!denied.consumesAction() && helper.getLevel().getBlockState(base.above()).isAir(), "NeoForge cancellation restores the placement snapshot");
            effort(helper, player, 0F, "A rolled-back placement pays no action fee");
        } finally { NeoForge.EVENT_BUS.unregister(cancel); }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void placingWallsPaysTheSourceFractionOnceAndStillHonorsEndurance(GameTestHelper helper) {
        Player player = player(helper);
        BlockPos base = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
        var walls = new net.minecraft.world.level.block.Block[]{Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL,
                Blocks.ANDESITE_WALL, Blocks.COBBLED_DEEPSLATE_WALL};
        float[] costs = {1.5F, 1.5F, 1.125F, 2.625F};
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) equip(player, 4);
            for (int index = 0; index < walls.length; index++) {
                helper.getLevel().setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
                player.getFoodData().setExhaustion(0F);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(walls[index], 2));
                PlacementDelay.clear(player);
                var result = player.getMainHandItem().useOn(context(player, base));
                helper.assertTrue(result.consumesAction() && helper.getLevel().getBlockState(base.above()).is(walls[index]),
                        "The wall was placed: " + walls[index]);
                effort(helper, player, costs[index] * (pass == 0 ? 1F : .2F), "Placement exhaustion for " + walls[index]);
            }
        }
        PlacementDelay.clear(player);
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void bambooPaysForTheHeldItemEvenWhenItPlacesASapling(GameTestHelper helper) {
        Player player = player(helper);
        BlockPos base = helper.absolutePos(new BlockPos(4, 2, 4));
        helper.getLevel().setBlockAndUpdate(base.below(), Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(base, Blocks.DIRT.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
        player.setPos(Vec3.atCenterOf(base).add(0, 1, -2));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BAMBOO));
        var result = player.getMainHandItem().useOn(context(player, base));
        helper.assertTrue(result.consumesAction() && helper.getLevel().getBlockState(base.above()).is(Blocks.BAMBOO_SAPLING),
                "Bamboo placement result " + result + ", found " + helper.getLevel().getBlockState(base.above()));
        effort(helper, player, 1F, "Bamboo has one placement cost");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void doorsAndBedsCostOneItemAndEdibleBlockFallbackIsFree(GameTestHelper helper) {
        Player player = player(helper);
        var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setYRot(Direction.SOUTH.toYRot());
        player.setPos(Vec3.atCenterOf(base).add(0, 1, -2));
        for (BlockPos pos : new BlockPos[]{base, base.south(), base.west(), base.west().above(), base.west().above(2)})
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPRUCE_DOOR));
        var door = player.getMainHandItem().useOn(context(player, base));
        helper.assertTrue(door.consumesAction() && level.getBlockState(base.above(2)).is(Blocks.SPRUCE_DOOR)
                && player.getMainHandItem().isEmpty(), "The last door in a stack places both halves");
        effort(helper, player, .25F, "One wooden door");
        level.setBlockAndUpdate(base.above(2), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
        player.getFoodData().setExhaustion(0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHITE_BED));
        var bed = player.getMainHandItem().useOn(context(player, base));
        helper.assertTrue(bed.consumesAction() && level.getBlockState(base.south().above()).is(Blocks.WHITE_BED), "Bed head placed");
        effort(helper, player, .2F, "One bed, regardless of color or number of snapshots");

        player.getFoodData().setExhaustion(0F);
        player.getFoodData().setFoodLevel(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT));
        var eating = player.getMainHandItem().useOn(context(player, base.west()));
        helper.assertTrue(eating.consumesAction() && player.isUsingItem() && level.getBlockState(base.west().above()).is(Blocks.STONE),
                "A failed planting attempt can start eating without placing anything");
        effort(helper, player, 0F, "Eating a carrot does not charge for the stone behind it");
        player.stopUsingItem();
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void waterPlantPlacedOutsideUseOnCostsExactlyOnce(GameTestHelper helper) {
        Player player = player(helper);
        var level = helper.getLevel();
        BlockPos water = helper.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(water.above(), Blocks.AIR.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LILY_PAD));
        player.setPos(Vec3.atCenterOf(water).add(0, 1, 0));
        player.setXRot(90);
        var hit = level.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(),
                player.getEyePosition().add(0, -player.blockInteractionRange(), 0),
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY, player));
        helper.assertValueEqual(hit.getBlockPos(), water, "Line of sight reaches the water source");
        var placed = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(placed.getResult().consumesAction() && level.getBlockState(water.above()).is(Blocks.LILY_PAD),
                "Lily placement result " + placed.getResult() + ", found " + level.getBlockState(water.above()));
        effort(helper, player, .02F, "Water plants pay the source placement fee");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void addedSnowLayersAndMergedSlabsPayTheirLegacyMetadataZeroPlacementFee(GameTestHelper helper) {
        Player player = player(helper); equip(player, 4);
        BlockPos base = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos placed = base.above();
        helper.getLevel().setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(placed, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SNOW, 2));
        PlacementDelay.clear(player);
        var snow = player.getMainHandItem().useOn(context(player, placed));
        helper.assertTrue(snow.consumesAction() && helper.getLevel().getBlockState(placed).is(Blocks.SNOW)
                && helper.getLevel().getBlockState(placed).getValue(SnowLayerBlock.LAYERS) == 4,
                "Native snow placement successfully adds a fourth layer to the existing snow");
        effort(helper, player, .01F, "Adding snow pays .05 metadata-zero hardness rather than the four-layer hardness");

        var slabs = new net.minecraft.world.level.block.Block[]{Blocks.OAK_SLAB, Blocks.STONE_BRICK_SLAB, Blocks.QUARTZ_SLAB};
        var items = new net.minecraft.world.item.Item[]{Items.OAK_SLAB, Items.STONE_BRICK_SLAB, Items.QUARTZ_SLAB};
        float[] expected = {.08F, .24F, .24F};
        for (int i = 0; i < slabs.length; i++) {
            helper.getLevel().setBlockAndUpdate(placed, slabs[i].defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            helper.getLevel().setBlockAndUpdate(placed.above(), Blocks.AIR.defaultBlockState());
            player.getFoodData().setExhaustion(0F);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(items[i], 2));
            PlacementDelay.clear(player);
            var merged = player.getMainHandItem().useOn(context(player, placed));
            helper.assertTrue(merged.consumesAction() && helper.getLevel().getBlockState(placed).is(slabs[i])
                    && helper.getLevel().getBlockState(placed).getValue(SlabBlock.TYPE) == SlabType.DOUBLE,
                    "Native slab placement merges the existing bottom slab into a double slab: " + slabs[i]);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "Exactly one new slab was placed");
            effort(helper, player, expected[i],
                    "A merged slab pays old metadata-zero placement hardness, independent of subtype and final double state: " + slabs[i]);
        }
        PlacementDelay.clear(player);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sourceMattockAndNativeHoeShareAcceptedTillingFee(GameTestHelper helper) {
        Player player = player(helper); equip(player, 4);
        BlockPos soil = helper.absolutePos(new BlockPos(1, 1, 1));
        for (var item : new net.minecraft.world.item.Item[]{MiteTools.get("mite:copper_mattock"), Items.IRON_HOE}) {
            helper.getLevel().setBlockAndUpdate(soil, Blocks.GRASS_BLOCK.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(soil.above(), Blocks.AIR.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            player.getFoodData().setExhaustion(0F);
            var result = player.getMainHandItem().useOn(context(player, soil));
            helper.assertTrue(result.consumesAction() && helper.getLevel().getBlockState(soil).is(Blocks.FARMLAND), "Both registered tool paths till successfully");
            effort(helper, player, .0575F, "Grass hardness.5 /2 * Endurance IV.2 receives the global 15 percent increase");
            player.getFoodData().setExhaustion(0F);
            player.getMainHandItem().useOn(context(player, soil));
            effort(helper, player, 0F, "A repeated failed till operation is free");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spheresAndBowDrawingHaveExplicitDiscountsWhileSnowballsRemainFree(GameTestHelper helper) {
        Player player = player(helper); equip(player, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SNOWBALL, 2));
        Items.SNOWBALL.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        effort(helper, player, 0F, "Source zd.java snowballs have no action exhaustion fee");
        player.getFoodData().setExhaustion(0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SLIME_BALL, 2));
        SphereThrowing.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        effort(helper, player, .0575F, "Existing sphere .25 gets discounted and globally increased once");
        player.getFoodData().setExhaustion(0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        effort(helper, player, .0023F, "An actual bow-use server tick pays the increased .01*.2 fee");
        player.stopUsingItem(); player.getFoodData().setExhaustion(0F);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        effort(helper, player, 0F, "A bow held but not being used is free");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeMiningChargesOnlyCompletedBlocks(GameTestHelper helper) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "endurance-mining"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        var players = helper.getLevel().getServer().getPlayerList();
        players.placeNewPlayer(connection, player, cookie);
        try {
            player.setGameMode(GameType.SURVIVAL);
            BlockPos stone = helper.absolutePos(new BlockPos(1, 2, 1));
            helper.getLevel().setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
            player.setPos(Vec3.atCenterOf(stone).add(0D, 0D, 1D));
            player.setOnGround(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            equip(player, 4);
            player.getFoodData().setExhaustion(0F);

            dig(player, stone, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK);
            player.gameMode.tick();
            player.gameMode.tick();
            helper.assertTrue(helper.getLevel().getBlockState(stone).is(Blocks.STONE), "Stone is still being mined");
            effort(helper, player, 0F, "Starting and progressing a break leave exhaustion untouched");
            dig(player, stone, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK);
            player.gameMode.tick();
            effort(helper, player, 0F, "Abandoning a break costs nothing");

            dig(player, stone, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK);
            dig(player, stone, ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK);
            int ticks = 1;
            while (!helper.getLevel().isEmptyBlock(stone) && ticks < 200) {
                effort(helper, player, 0F, "Delayed mining charges nothing while the block is present");
                player.gameMode.tick();
                ticks++;
            }
            helper.assertTrue(helper.getLevel().isEmptyBlock(stone) && ticks > 1, "The delayed break removes the stone");
            effort(helper, player, .0023F, "The completed break pays one fixed fee with Endurance IV");

            BlockPos torch = stone.east();
            helper.getLevel().setBlockAndUpdate(torch.below(), Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(torch, Blocks.TORCH.defaultBlockState());
            Consumer<BlockEvent.BreakEvent> cancel = event -> {
                if (event.getPlayer() == player && event.getPos().equals(torch)) event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, cancel);
            try {
                dig(player, torch, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK);
                helper.assertTrue(helper.getLevel().getBlockState(torch).is(Blocks.TORCH), "Canceled instant break leaves the torch in place");
                effort(helper, player, .0023F, "Canceled break adds no exhaustion");
            } finally {
                NeoForge.EVENT_BUS.unregister(cancel);
            }
            dig(player, torch, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK);
            helper.assertTrue(helper.getLevel().isEmptyBlock(torch), "The instant break removes the torch");
            effort(helper, player, .0046F, "Instant and delayed breaks each pay the same fee exactly once");
        } finally {
            players.remove(player);
            channel.finishAndReleaseAll();
        }
        helper.succeed();
    }

    private static void dig(ServerPlayer player, BlockPos pos, ServerboundPlayerActionPacket.Action action) {
        player.gameMode.handleBlockBreakAction(pos, action, Direction.UP, player.level().getMaxBuildHeight(), 1);
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(6); player.getFoodData().setExhaustion(0F);
        return player;
    }

    private static void equip(Player player, int level) {
        ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
        armor.enchant(player.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(R196Enchantments.key("endurance")), level);
        player.setItemSlot(EquipmentSlot.CHEST, armor);
    }

    private static UseOnContext context(Player player, BlockPos base) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(base).add(0D, .5D, 0D), Direction.UP, base, false));
    }

    private static void effort(GameTestHelper helper, Player player, float expected, String reason) {
        helper.assertTrue(Math.abs(player.getFoodData().getExhaustionLevel() - expected) < 1e-5F,
                reason + ": expected" + expected + ", actual" + player.getFoodData().getExhaustionLevel());
    }
}
