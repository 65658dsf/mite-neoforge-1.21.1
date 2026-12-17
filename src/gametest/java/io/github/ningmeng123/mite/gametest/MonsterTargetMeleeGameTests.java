package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.entity.DistantPursuit;
import io.github.ningmeng123.mite.entity.HostileAiRange;
import io.github.ningmeng123.mite.entity.MobCombat;
import io.github.ningmeng123.mite.entity.MobKind;
import io.github.ningmeng123.mite.entity.NativeArachnidEvents;
import io.github.ningmeng123.mite.entity.R196MonsterAi;
import io.github.ningmeng123.mite.entity.SourceMeleeGoal;
import io.github.ningmeng123.mite.entity.SourceMonsterTargetMemory;
import io.github.ningmeng123.mite.entity.SourceMonsterTargeting;
import io.github.ningmeng123.mite.entity.SourceRangedAttackGoal;
import io.github.ningmeng123.mite.phantom.PhantomBladeSystem;
import io.github.ningmeng123.mite.registry.MiteMobs;
import io.github.ningmeng123.mite.registry.MitePhantomBlades;
import io.github.ningmeng123.mite.survival.PlayerRest;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Literal qy/re/qx/qa boundaries exercised through actual source entities and native save/load. @author NingMeng123 */
@GameTestHolder("mite_targeting")
@PrefixGameTestTemplate(false)
public final class MonsterTargetMeleeGameTests {
    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, double x, double y, double z) {
        T entity = type.create(h.getLevel());
        var origin = h.absolutePos(new BlockPos(1, 10, 1));
        entity.moveTo(origin.getX() + .5 + x, origin.getY() + y, origin.getZ() + .5 + z, 0, 0);
        entity.setNoAi(true); entity.setNoGravity(true);
        h.getLevel().addFreshEntity(entity);
        return entity;
    }
    private static PathfinderMob source(GameTestHelper h, MobKind kind) {
        return (PathfinderMob)mob(h, MiteMobs.type(kind), 0, 0, 0);
    }
    private static void wall(GameTestHelper h, Mob owner, net.minecraft.world.level.block.Block block) {
        var origin = owner.blockPosition();
        for (int y = 0; y < 4; y++) for (int z = -1; z <= 1; z++)
            h.getLevel().setBlock(origin.offset(1, y, z), block.defaultBlockState(), 3);
    }
    private static SourceMonsterTargeting.Nearest nearest(PathfinderMob owner, Class<? extends LivingEntity> type) {
        return owner.targetSelector.getAvailableGoals().stream().map(wrapped -> wrapped.getGoal())
                .filter(SourceMonsterTargeting.Nearest.class::isInstance)
                .map(SourceMonsterTargeting.Nearest.class::cast).filter(goal -> goal.targetType() == type).findFirst().orElseThrow();
    }

    @GameTest(template = "empty")
    public static void sourceTargetFamiliesRetainDistinctPreyAndRevengePriorities(GameTestHelper h) {
        var ghoul = source(h, MobKind.GHOUL);
        var wight = source(h, MobKind.WIGHT);
        var elemental = source(h, MobKind.EARTH_ELEMENTAL);
        var skeleton = source(h, MobKind.LONGDEAD);
        SourceMonsterTargeting.install(ghoul); SourceMonsterTargeting.install(wight);
        SourceMonsterTargeting.install(elemental); SourceMonsterTargeting.install(skeleton);
        h.assertTrue(ghoul.targetSelector.getAvailableGoals().stream().filter(w -> w.getGoal() instanceof SourceMonsterTargeting.Nearest).count() == 3,
                "Ghoul source constructor targets players, villagers and animals");
        h.assertTrue(wight.targetSelector.getAvailableGoals().stream().filter(w -> w.getGoal() instanceof SourceMonsterTargeting.Nearest).count() == 1,
                "Wight has player seeking only; its villager melee task does not imply a villager target selector");
        h.assertTrue(elemental.targetSelector.getAvailableGoals().stream().filter(w -> w.getGoal() instanceof SourceMonsterTargeting.Nearest).count() == 2
                        && skeleton.targetSelector.getAvailableGoals().stream().filter(w -> w.getGoal() instanceof SourceMonsterTargeting.Nearest).count() == 1,
                "Elementals keep two target categories while source skeletons seek players only");
        ghoul.discard(); wight.discard(); elemental.discard(); skeleton.discard(); h.succeed();
    }

    @GameTest(template = "empty", batch = "digger_villager_sight")
    public static void enabledDiggerCanAcquireThroughWallButSwordHoldingZombieCannot(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        zombie.getPersistentData().putBoolean("mite_zombie_smart_035", true);
        zombie.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var target = mob(h, EntityType.VILLAGER, 3, 0, 0);
        wall(h, zombie, Blocks.STONE);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(h.getLevel().getEntitiesOfClass(Villager.class,
                zombie.getBoundingBox().inflate(4), entity -> entity == target).contains(target),
                "The target must be visible to the entity query")).thenExecute(() -> {
            try (var clock = new BloodMoonHuntingTestClock(h.getLevel())) {
                var goal = new SourceMonsterTargeting.Nearest(zombie, Villager.class, 0, true);
                h.assertTrue(goal.canUse(), "re skips sight while the watcher is allowed to dig");
                zombie.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                h.assertFalse(goal.canUse(), "Holding a source digging-blocking sword restores the actual sight requirement");
            } finally { zombie.discard(); target.discard(); }
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void ordinarySightTargetPersistsForSixtyUnseenUpdatesThenStops(GameTestHelper h) {
        try (var clock = new BloodMoonHuntingTestClock(h.getLevel())) {
        var wight = source(h, MobKind.WIGHT);
        var target = mob(h, EntityType.VILLAGER, 3, 0, 0);
        var goal = new SourceMonsterTargeting.Nearest(wight, Villager.class, 0, true);
        h.assertTrue(goal.canUse(), "Unobstructed source target is initially visible"); goal.start();
        wall(h, wight, Blocks.STONE);
        for (int i = 0; i < 60; i++) h.assertTrue(goal.canContinueToUse(), "The first sixty source unseen updates retain the target");
        h.assertFalse(goal.canContinueToUse(), "Only the sixty-first unseen update ends tracking");
        goal.stop(); wight.discard(); target.discard(); h.succeed();

        }
    }

    @GameTest(template = "empty")
    public static void renewedSightResetsTheUnseenCounter(GameTestHelper h) {
        try (var clock = new BloodMoonHuntingTestClock(h.getLevel())) {
        var wight = source(h, MobKind.WIGHT);
        var target = mob(h, EntityType.VILLAGER, 3, 0, 0);
        var goal = new SourceMonsterTargeting.Nearest(wight, Villager.class, 0, true);
        h.assertTrue(goal.canUse(), "Fixture starts visible"); goal.start(); wall(h, wight, Blocks.STONE);
        for (int i = 0; i < 60; i++) h.assertTrue(goal.canContinueToUse(), "First sight loss remains inside source grace");
        wall(h, wight, Blocks.AIR); h.assertTrue(goal.canContinueToUse(), "Sight returns for one update"); wall(h, wight, Blocks.STONE);
        for (int i = 0; i < 60; i++) h.assertTrue(goal.canContinueToUse(), "Restored sight grants a fresh sixty updates");
        h.assertFalse(goal.canContinueToUse(), "Fresh counter also expires at sixty-one");
        goal.stop(); wight.discard(); target.discard(); h.succeed();

        }
    }

    @GameTest(template = "empty", batch = "wight_follow_range", timeoutTicks = 200)
    public static void currentRangeIncludesBoundaryAndRejectsTheNextPosition(GameTestHelper h) {
        var wight = source(h, MobKind.WIGHT);
        var target = mob(h, EntityType.VILLAGER, 40, 0, 0);
        var goal = new SourceMonsterTargeting.Nearest(wight, Villager.class, 0, false);
        var level = h.getLevel();
        var chunks = java.util.stream.Stream.of(wight.chunkPosition(), target.chunkPosition()).distinct().toList();
        var ticket = net.minecraft.server.level.TicketType.<Integer>create(
                "mite_range_boundary_test", java.util.Comparator.naturalOrder());
        int ticketKey = wight.getId(); boolean[] cleaned = {false};
        Runnable cleanup = () -> {
            if (cleaned[0]) return;
            cleaned[0] = true;
            goal.stop(); wight.discard(); target.discard();
            for (var chunk : chunks) level.getChunkSource().removeRegionTicket(ticket, chunk, 2, ticketKey);
        };
        h.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
            @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) {}
            @Override public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo original,
                    net.minecraft.gametest.framework.GameTestInfo rerun, net.minecraft.gametest.framework.GameTestRunner runner) {}
            @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,
                    net.minecraft.gametest.framework.GameTestRunner runner) { cleanup.run(); }
            @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,
                    net.minecraft.gametest.framework.GameTestRunner runner) { cleanup.run(); }
        });
        try {
            for (var chunk : chunks) {
                level.getChunkSource().addRegionTicket(ticket, chunk, 2, ticketKey);
                // Native ChunkMap.prepareEntityTickingChunk requires FULL chunks throughout
                // this radius-two dependency region, including beyond the tiny test template.
                for (int x = chunk.x - 2; x <= chunk.x + 2; x++) for (int z = chunk.z - 2; z <= chunk.z + 2; z++)
                    level.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
            }
            // The forty-block target can lie outside the template's ticking chunks.
            // Wait for the native query used by Nearest, rather than changing its range.
            h.startSequence().thenWaitUntil(() -> {
                // Turbo GameTest ticks can outrun ready chunk-promotion callbacks. Drain a
                // bounded number of native cache tasks without forcing entity-manager state.
                if (!level.isPositionEntityTicking(wight.blockPosition()) || !level.isPositionEntityTicking(target.blockPosition()))
                    for (int tasks = 0; tasks < 64 && level.getChunkSource().pollTask(); tasks++) {}
                h.assertTrue(level.isPositionEntityTicking(wight.blockPosition())
                        && level.isPositionEntityTicking(target.blockPosition()), "Both range fixture chunks reach entity-ticking status");
                h.assertTrue(level.getEntity(wight.getUUID()) == wight && level.getEntity(target.getUUID()) == target,
                        "Both live range fixtures are indexed by their actual UUIDs");
                h.assertTrue(level.getEntitiesOfClass(Villager.class, wight.getBoundingBox().inflate(40, 6, 40),
                        entity -> entity == target).contains(target), "The original nearest-target query can observe the forty-block fixture");
            }).thenExecute(() -> {
                try (var clock = new BloodMoonHuntingTestClock(level)) {
                    h.assertTrue(goal.canUse(), "R196 wight follow range is forty"); goal.start();
                    h.assertTrue(wight.getTarget() == target, "Boundary assertions use the actual forty-block target");
                    h.assertTrue(goal.canContinueToUse(), "Exactly forty blocks is within re range");
                    target.setPos(wight.getX() + 40.01, target.getY(), target.getZ());
                    h.assertFalse(goal.canContinueToUse(), "Any true distance above forty ends target tracking");
                } finally { cleanup.run(); }
            }).thenSucceed();
        } catch (RuntimeException | Error failure) { cleanup.run(); throw failure; }
    }

    @GameTest(template = "empty")
    public static void playerHitDoublesRangeAfterHurtAnimationHasEnded(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(SourceMonsterTargeting.effectiveRange(zombie) == 40D, "Literal source zombie follow range before a player hit");
        zombie.hurt(zombie.damageSources().playerAttack(player), 1F);
        zombie.hurtTime = 0;
        h.assertTrue(SourceMonsterTargeting.effectiveRange(zombie) == 80D, "100-tick recently-hit memory remains independent of hurt animation");
        zombie.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void archerPlayerSearchUsesTheSameTrueRangeAboveAndBelow(GameTestHelper h) {
        var skeleton = mob(h, EntityType.SKELETON, 0, 0, 0);
        skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        skeleton.setPos(skeleton.getX(), skeleton.getY() + 75, skeleton.getZ());
        skeleton.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(32D);
        // GameTestHelper's deprecated server mock hard-overrides isCreative() to true even after setGameMode.
        // A real registered survival ServerPlayer is required to test hostile acquisition without weakening creative exclusion.
        try (var fixture = new SurvivalPlayer(h)) {
            var player = fixture.player;
            h.assertTrue(!player.isCreative() && !player.isSpectator(), "Actual survival player is an attackable fixture");
            var goal = nearest(skeleton, Player.class);
            for (double dy : new double[]{24D, -24D, 25D, -25D, 32D, -32D}) {
                player.moveTo(skeleton.getX(), skeleton.getY() + dy, skeleton.getZ());
                skeleton.restrictTo(player.blockPosition(), 1);
                h.assertTrue(goal.canUse(), "Installed bow target goal finds an attackable player within true range in either vertical direction: " + dy);
                goal.start();
                h.assertTrue(skeleton.getTarget() == player && goal.canContinueToUse(), "Vertical acquisition and continued tracking agree on the same range");
                goal.stop();
            }
            for (double dy : new double[]{32.01D, -32.01D}) {
                player.moveTo(skeleton.getX(), skeleton.getY() + dy, skeleton.getZ());
                skeleton.restrictTo(player.blockPosition(), 1);
                h.assertFalse(goal.canUse(), "Normal archer acquisition ends beyond both the cube and native follow range: " + dy);
            }
            player.moveTo(skeleton.getX() + 24D, skeleton.getY() + 24D, skeleton.getZ());
            skeleton.restrictTo(player.blockPosition(), 1);
            h.assertTrue(goal.canUse(), "The cube admits this diagonal target beyond the original radial follow range");
        } finally { skeleton.discard(); }
        h.succeed();
    }

    private static void archerCurtain(GameTestHelper h, Mob owner, net.minecraft.world.level.block.Block block) {
        var state = block.defaultBlockState();
        if (state.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT))
            state = state.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (int x = 1; x <= 2; x++) for (int y = 0; y <= 12; y++) for (int z = -1; z <= 1; z++)
            h.getLevel().setBlock(owner.blockPosition().offset(x, y, z), state, 3);
    }

    @GameTest(template = "empty")
    public static void bowSkeletonsAcquireAndKeepTreeTopPlayersThroughLeaves(GameTestHelper h) {
        var skeletons = java.util.List.of(mob(h, EntityType.SKELETON, 0, 0, 0), source(h, MobKind.LONGDEAD));
        try (var fixture = new SurvivalPlayer(h)) {
            for (var skeleton : skeletons) {
                skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                fixture.player.moveTo(skeleton.getX() + 4D, skeleton.getY() + 10D, skeleton.getZ());
                skeleton.restrictTo(fixture.player.blockPosition(), 1);
                archerCurtain(h, skeleton, Blocks.OAK_LEAVES);
                h.assertFalse(SourceMonsterTargeting.canSee(skeleton, fixture.player, false), "The canopy blocks the old two-leaf sight policy");
                var goal = nearest(skeleton, Player.class);
                h.assertTrue(goal.canUse(), "Installed bow target goal initially acquires the elevated player behind several leaves");
                goal.start();
                h.assertTrue(skeleton.getTarget() == fixture.player, "The real mob target is assigned through the installed selector goal");
                for (int update = 0; update < 100; update++)
                    h.assertTrue(goal.canContinueToUse(), "A shootable canopy never expires the sixty-update unseen memory");
                archerCurtain(h, skeleton, Blocks.OAK_LOG);
                for (int update = 0; update < 60; update++)
                    h.assertTrue(goal.canContinueToUse(), "A real trunk still uses the normal brief target memory");
                h.assertFalse(goal.canContinueToUse(), "Solid trunks eventually end tracking despite adjacent leaf transparency");
                goal.stop();
                h.assertFalse(goal.canUse(), "A new target is not acquired through a solid trunk");
                archerCurtain(h, skeleton, Blocks.AIR);
            }
        } finally {
            archerCurtain(h, skeletons.getFirst(), Blocks.AIR);
            skeletons.forEach(Mob::discard);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void leafTargetSightDoesNotExtendToMeleeSkeletonsOrOtherMonsters(GameTestHelper h) {
        var skeleton = mob(h, EntityType.SKELETON, 0, 0, 0);
        var wight = source(h, MobKind.WIGHT);
        try (var fixture = new SurvivalPlayer(h)) {
            fixture.player.moveTo(skeleton.getX() + 4D, skeleton.getY(), skeleton.getZ());
            skeleton.restrictTo(fixture.player.blockPosition(), 1);
            wight.restrictTo(fixture.player.blockPosition(), 1);
            archerCurtain(h, skeleton, Blocks.OAK_LEAVES);
            skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            h.assertFalse(nearest(skeleton, Player.class).canUse(), "A melee skeleton retains ordinary foliage sight");
            h.assertFalse(nearest(wight, Player.class).canUse(), "Other monsters do not inherit the skeleton shooting ray");
            skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            h.assertTrue(nearest(skeleton, Player.class).canUse(), "Equipping a bow permits the same real player to be acquired through leaves");
        } finally {
            archerCurtain(h, skeleton, Blocks.AIR);
            skeleton.discard(); wight.discard();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatedArcherSearchPreservesPlayerSuitability(GameTestHelper h) {
        var skeleton = mob(h, EntityType.SKELETON, 0, 0, 0);
        skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        try (var fixture = new SurvivalPlayer(h)) {
            var player = fixture.player;
            player.moveTo(skeleton.getX() + 2D, skeleton.getY() + 12D, skeleton.getZ());
            skeleton.restrictTo(player.blockPosition(), 1);
            var goal = nearest(skeleton, Player.class);
            h.assertTrue(goal.canUse(), "Elevated survival player initially qualifies");
            player.getAbilities().invulnerable = true;
            h.assertFalse(goal.canUse(), "Elevated fallback cannot bypass invulnerable abilities");
            player.getAbilities().invulnerable = false;
            player.setGameMode(GameType.CREATIVE);
            h.assertFalse(goal.canUse(), "Elevated fallback excludes creative players");
            player.setGameMode(GameType.SPECTATOR);
            h.assertFalse(goal.canUse(), "Elevated fallback excludes spectators");
            player.setGameMode(GameType.SURVIVAL);
            skeleton.restrictTo(skeleton.blockPosition(), 4);
            h.assertFalse(goal.canUse(), "Elevated fallback respects the owner's home restriction");
            skeleton.clearRestriction();
            h.assertTrue(goal.canUse(), "An eligible elevated player can be reacquired after the restriction is removed");
        } finally { skeleton.discard(); }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void bowSkeletonRetainsGlassVisionWithoutAllowingAnArrowThroughGlass(GameTestHelper h) {
        var skeleton = mob(h, EntityType.SKELETON, 0, 0, 0);
        skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        try (var fixture = new SurvivalPlayer(h)) {
            fixture.player.moveTo(skeleton.getX() + 3D, skeleton.getY(), skeleton.getZ());
            skeleton.restrictTo(fixture.player.blockPosition(), 1);
            wall(h, skeleton, Blocks.GLASS);
            h.assertFalse(SourceRangedAttackGoal.clearShot(skeleton, fixture.player), "Glass still blocks the actual shooting ray");
            var goal = nearest(skeleton, Player.class);
            h.assertTrue(goal.canUse(), "Installed bow goal preserves source visual acquisition through glass");
            goal.start();
            h.assertTrue(skeleton.getTarget() == fixture.player, "Glass acquisition assigns the actual survival player");
            for (int update = 0; update < 100; update++)
                h.assertTrue(goal.canContinueToUse(), "Source glass visibility continues to reset target memory");
            goal.stop();
        } finally {
            wall(h, skeleton, Blocks.AIR);
            skeleton.discard();
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "initial_player_sight", timeoutTicks = 160)
    public static void smartZombieMustSeeANewPlayerBeforeTrackingThroughStone(GameTestHelper h) {
        var zombie = initiallyHiddenMob(h, EntityType.ZOMBIE);
        zombie.getPersistentData().putBoolean(R196MonsterAi.SMART, true);
        zombie.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var fixture = new SurvivalPlayer(h);
        fixture.player.moveTo(zombie.getX() + 3D, zombie.getY(), zombie.getZ());
        afterInitialSightFixturesAreIndexed(h, fixture, java.util.List.of(zombie), () -> {
            h.assertTrue(R196MonsterAi.diggingEnabled(zombie), "The actual smart zombie has the former sight-bypassing digging ability");
            assertOwnSightBeforePlayerAcquisition(h, zombie, fixture.player);
        });
    }

    @GameTest(template = "empty", batch = "initial_player_sight", timeoutTicks = 160)
    public static void bowAndWitherSkeletonsFirstSeeThePlayerAndThenKeepHiddenMemory(GameTestHelper h) {
        var skeleton = initiallyHiddenMob(h, EntityType.SKELETON);
        var wither = initiallyHiddenMob(h, EntityType.WITHER_SKELETON);
        skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        wither.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        var fixture = new SurvivalPlayer(h);
        fixture.player.moveTo(skeleton.getX() + 3D, skeleton.getY(), skeleton.getZ());
        afterInitialSightFixturesAreIndexed(h, fixture, java.util.List.of(skeleton, wither), () -> {
            assertOwnSightBeforePlayerAcquisition(h, skeleton, fixture.player);
            assertOwnSightBeforePlayerAcquisition(h, wither, fixture.player);
        });
    }

    @GameTest(template = "empty", batch = "initial_player_sight", timeoutTicks = 160)
    public static void sourceZombieAndSkeletonVariantsInheritInitialPlayerSight(GameTestHelper h) {
        var revenant = (PathfinderMob)initiallyHiddenMob(h, MiteMobs.type(MobKind.REVENANT));
        var longdead = (PathfinderMob)initiallyHiddenMob(h, MiteMobs.type(MobKind.LONGDEAD));
        var boneLord = (PathfinderMob)initiallyHiddenMob(h, MiteMobs.type(MobKind.BONE_LORD));
        longdead.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        boneLord.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        var fixture = new SurvivalPlayer(h);
        fixture.player.moveTo(revenant.getX() + 3D, revenant.getY(), revenant.getZ());
        afterInitialSightFixturesAreIndexed(h, fixture, java.util.List.of(revenant, longdead, boneLord), () -> {
            for (var owner : java.util.List.of(revenant, longdead, boneLord))
                assertOwnSightBeforePlayerAcquisition(h, owner, fixture.player);
        });
    }

    @GameTest(template = "empty", batch = "initial_player_sight", timeoutTicks = 160)
    public static void elevatedDiggerAndArcherFallbackCannotDiscoverAPlayerThroughStone(GameTestHelper h) {
        var zombie = initiallyHiddenMob(h, EntityType.ZOMBIE);
        var skeleton = initiallyHiddenMob(h, EntityType.SKELETON);
        zombie.getPersistentData().putBoolean(R196MonsterAi.SMART, true);
        zombie.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        skeleton.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        var fixture = new SurvivalPlayer(h);
        fixture.player.moveTo(zombie.getX() + 2D, zombie.getY() + 10D, zombie.getZ());
        afterInitialSightFixturesAreIndexed(h, fixture, java.util.List.of(zombie, skeleton), () -> {
            h.assertTrue(R196MonsterAi.diggingEnabled(zombie)
                            && io.github.ningmeng123.mite.worldgen.R196OutdoorChecks.outdoors(h.getLevel(), zombie.blockPosition()),
                    "The hidden elevated fixture really enters the outdoor digging fallback");
            h.assertFalse(zombie.getBoundingBox().inflate(40D, 6D, 40D).intersects(fixture.player.getBoundingBox()),
                    "The player is outside the ordinary vertical nearby-target query");
            assertOwnSightBeforePlayerAcquisition(h, zombie, fixture.player);
            assertOwnSightBeforePlayerAcquisition(h, skeleton, fixture.player);
        });
    }

    @GameTest(template = "empty", batch = "initial_player_sight", timeoutTicks = 160)
    public static void nearbyBatCannotGiveAWitchFirstSightOfAHiddenPlayer(GameTestHelper h) {
        var witch = initiallyHiddenMob(h, EntityType.WITCH);
        var bat = mob(h, EntityType.BAT, 2D, 0D, 0D);
        var fixture = new SurvivalPlayer(h);
        fixture.player.moveTo(witch.getX() + 3D, witch.getY(), witch.getZ());
        afterInitialSightFixturesAreIndexed(h, fixture, java.util.List.of(witch, bat), () -> {
            h.assertTrue(SourceMonsterTargeting.sourceIs(witch, "tv"), "The real witch uses the bat-assisted source sight policy");
            h.assertTrue(SourceMonsterTargeting.canSee(bat, fixture.player, false), "The nearby bat is on the player's side of the stone divider");
            h.assertTrue(h.getLevel().getEntitiesOfClass(Mob.class, witch.getBoundingBox().inflate(32D), entity -> entity == bat).contains(bat),
                    "The source bat query can actually find the visible bat");
            h.assertFalse(SourceMonsterTargeting.canSee(witch, fixture.player, false), "The witch itself has never had a ray through the stone wall");
            h.assertFalse(nearest(witch, Player.class).canUse(), "Bat-assisted memory cannot passively acquire a player that the witch has not seen");
            witch.targetSelector.tick();
            h.assertTrue(witch.getTarget() == null, "The installed target selector does not assign the hidden player");
            initialSightCurtain(h, witch.blockPosition(), Blocks.AIR);
            var goal = nearest(witch, Player.class);
            h.assertTrue(goal.canUse(), "The same player can be acquired once exposed to the witch");
            goal.start();
            h.assertTrue(witch.getTarget() == fixture.player, "Own sight assigns the actual player target");
            initialSightCurtain(h, witch.blockPosition(), Blocks.STONE);
            h.assertTrue(goal.canContinueToUse(), "Bat-assisted continuation of an already acquired target remains available");
            goal.stop();
        });
    }

    @GameTest(template = "empty", batch = "initial_player_sight", timeoutTicks = 160)
    public static void hiddenPlayerDamageAndAcceptedAggroRemainValidWithoutFreshSight(GameTestHelper h) {
        var zombie = initiallyHiddenMob(h, EntityType.ZOMBIE);
        var fixture = new SurvivalPlayer(h);
        fixture.player.moveTo(zombie.getX() + 3D, zombie.getY(), zombie.getZ());
        afterInitialSightFixturesAreIndexed(h, fixture, java.util.List.of(zombie), () -> {
            h.assertFalse(SourceMonsterTargeting.canSee(zombie, fixture.player, false), "The damage source remains behind the original stone wall");
            h.assertFalse(nearest(zombie, Player.class).canUse(), "The unprovoked zombie cannot initially acquire the hidden player");
            zombie.tickCount = 17;
            zombie.hurt(zombie.damageSources().playerAttack(fixture.player), 3F);
            var revenge = new SourceMonsterTargeting.Revenge(zombie, true);
            h.assertTrue(revenge.canUse(), "An actual player hit still establishes revenge through the wall");
            revenge.start();
            h.assertTrue(zombie.getTarget() == fixture.player && revenge.canContinueToUse(), "Damage retaliation retains the actual hidden attacker");
            revenge.stop();
            zombie.setTarget(fixture.player);
            var goal = nearest(zombie, Player.class);
            h.assertTrue(goal.canUse(), "Accepted external aggro memory is consumed without a new passive visibility check");
            goal.start();
            h.assertTrue(zombie.getTarget() == fixture.player && ((SourceMonsterTargetMemory)zombie).mite$retarget() == null,
                    "Queued target restoration keeps the legitimate aggro and consumes the queue once");
            goal.stop();
        });
    }

    private static <T extends Mob> T initiallyHiddenMob(GameTestHelper h, EntityType<T> type) {
        // Build the opaque divider before adding the entity, so the player is never exposed at birth.
        initialSightCurtain(h, h.absolutePos(new BlockPos(1, 10, 1)), Blocks.STONE);
        return mob(h, type, 0D, 0D, 0D);
    }

    private static void initialSightCurtain(GameTestHelper h, BlockPos origin, net.minecraft.world.level.block.Block block) {
        for (int y = 0; y <= 16; y++) for (int z = -2; z <= 2; z++)
            h.getLevel().setBlock(origin.offset(1, y, z), block.defaultBlockState(), 2);
    }

    private static void assertOwnSightBeforePlayerAcquisition(GameTestHelper h, PathfinderMob owner, ServerPlayer player) {
        var goal = nearest(owner, Player.class);
        h.assertFalse(SourceMonsterTargeting.canSee(owner, player, false), "The player is initially completely hidden by stone");
        h.assertFalse(goal.canUse(), "A new passive player target needs the owner's own sight");
        owner.targetSelector.tick();
        h.assertTrue(owner.getTarget() == null, "The installed target selector never assigns the unseen player");
        initialSightCurtain(h, owner.blockPosition(), Blocks.AIR);
        h.assertTrue(SourceMonsterTargeting.canSee(owner, player, false) && goal.canUse(), "Removing the wall exposes the actual player and allows acquisition");
        goal.start();
        h.assertTrue(owner.getTarget() == player, "Own sight assigns the actual survival player");
        initialSightCurtain(h, owner.blockPosition(), Blocks.STONE);
        h.assertFalse(SourceMonsterTargeting.canSee(owner, player, false), "The same player is hidden again after being seen");
        for (int update = 0; update < 60; update++)
            h.assertTrue(goal.canContinueToUse(), "Hiding after acquisition preserves the existing unseen-target memory");
        h.assertTrue(owner.getTarget() == player, "Losing sight does not immediately clear the accepted target");
        goal.stop();
    }

    private static void afterInitialSightFixturesAreIndexed(GameTestHelper h, SurvivalPlayer fixture,
            java.util.List<? extends Mob> owners, Runnable assertions) {
        // These regressions exercise the ordinary outdoor sight policy, independently of the
        // complete-route cave discovery exception. Keep their own/player columns open to the sky.
        for (Mob owner : owners) for (int y = owner.blockPosition().getY() + 2; y < h.getLevel().getMaxBuildHeight(); y++)
            h.getLevel().setBlock(new BlockPos(owner.blockPosition().getX(), y, owner.blockPosition().getZ()), Blocks.AIR.defaultBlockState(), 2);
        for (int y = fixture.player.blockPosition().getY() + 2; y < h.getLevel().getMaxBuildHeight(); y++)
            h.getLevel().setBlock(new BlockPos(fixture.player.blockPosition().getX(), y, fixture.player.blockPosition().getZ()), Blocks.AIR.defaultBlockState(), 2);
        owners.forEach(owner -> owner.restrictTo(fixture.player.blockPosition(), 1));
        boolean[] closed = {false};
        Runnable cleanup = () -> {
            if (closed[0]) return;
            closed[0] = true;
            initialSightCurtain(h, owners.getFirst().blockPosition(), Blocks.AIR);
            fixture.close();
            owners.forEach(Mob::discard);
        };
        h.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
            @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) {}
            @Override public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo original,
                    net.minecraft.gametest.framework.GameTestInfo rerun, net.minecraft.gametest.framework.GameTestRunner runner) {}
            @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,
                    net.minecraft.gametest.framework.GameTestRunner runner) { cleanup.run(); }
            @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,
                    net.minecraft.gametest.framework.GameTestRunner runner) { cleanup.run(); }
        });
        h.startSequence().thenWaitUntil(() -> {
            for (int tasks = 0; tasks < 64 && h.getLevel().getChunkSource().pollTask(); tasks++) {}
            h.assertTrue(owners.stream().allMatch(owner -> h.getLevel().getEntity(owner.getUUID()) == owner), "All real mob fixtures are indexed before target selection");
            h.assertTrue(h.getLevel().getEntitiesOfClass(Player.class, fixture.player.getBoundingBox().inflate(1D),
                    player -> player == fixture.player).contains(fixture.player), "The native target query can actually observe the registered survival player");
        }).thenExecute(() -> {
            try { assertions.run(); } finally { cleanup.run(); }
        }).thenSucceed();
    }

    private static final class SurvivalPlayer implements AutoCloseable {
        final ServerPlayer player;
        final EmbeddedChannel channel;
        SurvivalPlayer(GameTestHelper h) {
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mite-archer-035"), false);
            player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
            var connection = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(connection);
            h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
        }
        @Override public void close() { player.server.getPlayerList().remove(player); channel.finishAndReleaseAll(); }
    }

    private static void scan(Mob mob) {
        mob.tickCount = 10 + Math.floorMod(-mob.getId(), 10);
        HostileAiRange.acquireInCube(mob);
    }

    @GameTest(template = "empty", batch = "neutral_species")
    public static void sharedScanLeavesOtherNeutralSpeciesAloneAndKeepsHostileVariants(GameTestHelper h) {
        var origin = h.absolutePos(BlockPos.ZERO).atY(h.getLevel().getMaxBuildHeight() - 8).getCenter();
        try (var fixture = new SurvivalPlayer(h)) {
            var player = fixture.player;
            player.moveTo(origin.add(4, 0, 0));
            for (EntityType<? extends Mob> type : java.util.List.of(EntityType.WOLF, EntityType.BEE, EntityType.POLAR_BEAR,
                    EntityType.IRON_GOLEM, EntityType.DOLPHIN, EntityType.LLAMA, EntityType.PANDA, MiteMobs.type(MobKind.DIRE_WOLF))) {
                var neutral = type.create(h.getLevel());
                neutral.moveTo(origin);
                scan(neutral);
                h.assertTrue(neutral.getTarget() == null, "Proximity alone cannot provoke " + type);
                neutral.discard();
            }
            for (EntityType<? extends Mob> type : java.util.List.of(EntityType.CAVE_SPIDER, MiteMobs.type(MobKind.WOOD_SPIDER),
                    MiteMobs.type(MobKind.BLACK_WIDOW_SPIDER), MiteMobs.type(MobKind.DEMON_SPIDER),
                    MiteMobs.type(MobKind.PHASE_SPIDER), MiteMobs.type(MobKind.HELLHOUND))) {
                var hostile = type.create(h.getLevel());
                hostile.moveTo(origin);
                scan(hostile);
                h.assertTrue(hostile.getTarget() == player, "The hostile variant still acquires players outdoors " + type);
                hostile.discard();
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "pigman_anger")
    public static void pigmenIgnorePlayersAndZombieAlertsButRetaliateTogether(GameTestHelper h) {
        var pig = mob(h, EntityType.ZOMBIFIED_PIGLIN, 0, 50, 0);
        var ally = mob(h, EntityType.ZOMBIFIED_PIGLIN, 1, 50, 0);
        var zombie = mob(h, EntityType.ZOMBIE, 2, 50, 0);
        try (var fixture = new SurvivalPlayer(h)) {
            var player = fixture.player;
            player.moveTo(pig.position().add(4, 0, 0));
            scan(pig);
            scan(zombie);
            h.assertTrue(zombie.getTarget() == player, "Ordinary zombie sees and acquires the survival player");
            h.assertTrue(pig.getTarget() == null, "A calm pigman does not acquire the same player");
            zombie.setTarget(null);
            zombie.setLastHurtByMob(player);
            var revenge = new SourceMonsterTargeting.Revenge(zombie, true);
            h.assertTrue(revenge.canUse(), "Zombie can retaliate");
            revenge.start();
            h.assertTrue(pig.getTarget() == null && ally.getTarget() == null, "A zombie cannot recruit neutral pigmen");
            var memory = (SourceMonsterTargetMemory)pig;
            memory.mite$pendingTarget(player.getUUID());
            pig.tickCount = 20;
            SourceMonsterTargeting.restorePendingTarget(pig);
            h.assertTrue(pig.getTarget() == null && memory.mite$pendingTarget() == null,
                    "A stale target UUID without anger cannot provoke a pigman");
            pig.setPersistentAngerTarget(UUID.randomUUID());
            pig.startPersistentAngerTimer();
            scan(pig);
            h.assertFalse(HostileAiRange.threatensPlayer(pig, player) || pig.getTarget() != null,
                    "Anger at someone else cannot be transferred to the nearest player");
            pig.setPersistentAngerTarget(player.getUUID());
            pig.startPersistentAngerTimer();
            memory.mite$pendingTarget(player.getUUID());
            pig.tickCount = 30;
            SourceMonsterTargeting.restorePendingTarget(pig);
            h.assertTrue(pig.getTarget() == player, "Saved anger against this player can still resume");
            pig.stopBeingAngry();
            player.moveTo(pig.position().add(30, 0, 0));
            h.assertFalse(HostileAiRange.sleeping(pig), "Distant pursuit must leave native anger timers running");
            player.moveTo(pig.position().add(4, 0, 0));
            h.assertTrue(pig.hurt(pig.damageSources().playerAttack(player), 1F), "Pigman really takes damage");
            pig.targetSelector.tick();
            h.assertTrue(pig.getTarget() == player && ally.getTarget() == player, "Hitting a pigman alerts its peers");
        } finally { pig.discard(); ally.discard(); zombie.discard(); }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "spider_daylight")
    public static void brightOutdoorSpiderKeepsItsNightTargetButWillNotStartANewHunt(GameTestHelper h) {
        var level = h.getLevel();
        long oldTime = level.getDayTime();
        var spider = EntityType.SPIDER.create(level);
        // This unregistered spider can exercise a distant route update in the same server tick.
        spider.setId(spider.getId() + Math.floorMod(-level.getGameTime() - spider.getId(), DistantPursuit.INTERVAL));
        spider.moveTo(h.absolutePos(BlockPos.ZERO).atY(level.getMaxBuildHeight() - 8).getCenter());
        try (var fixture = new SurvivalPlayer(h)) {
            var player = fixture.player;
            player.moveTo(spider.position().add(4, 0, 0));
            player.getInventory().setItem(0, new ItemStack(MitePhantomBlades.get("vibranium")));
            level.setDayTime(18000L);
            level.updateSkyBrightness();
            scan(spider);
            h.assertTrue(spider.getTarget() == player, "An unprovoked spider can hunt in the dark");
            h.assertTrue(PhantomBladeSystem.validTarget(player, spider), "The night hunter is within blade range");
            level.setDayTime(6000L);
            level.updateSkyBrightness();
            h.assertTrue(NativeArachnidEvents.peacefulHere(spider), "Bright outdoor fixture");
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(spider));
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(spider));
            h.assertTrue(spider.getTarget() == player, "Sunrise does not interrupt an existing hunt");
            h.assertTrue(PhantomBladeSystem.validTarget(player, spider), "The spider is still attacking after sunrise");
            player.moveTo(spider.position().add(30, 0, 0));
            h.assertTrue(HostileAiRange.sleeping(spider), "A distant night target keeps its existing pursuit route");
            var escaped = h.makeMockPlayer(GameType.SURVIVAL);
            escaped.moveTo(spider.position().add(0, -200, 0));
            spider.setTarget(escaped);
            new DistantPursuit(spider).tick(spider);
            h.assertTrue(spider.getTarget() == null, "A lost target cannot be replaced by another visible player after sunrise");
            h.assertFalse(HostileAiRange.sleeping(spider), "Distant pursuit cannot start a daylight hunt");
            player.moveTo(spider.position().add(4, 0, 0));
            scan(spider);
            spider.tickCount += Math.floorMod(-MobCombat.ticksWithOffset(spider), 10);
            NativeArachnidEvents.acquireTarget(spider);
            h.assertTrue(spider.getTarget() == null, "The nearby scan cannot restart a daylight hunt");
            h.assertFalse(PhantomBladeSystem.validTarget(player, spider), "Automated defense cannot provoke the peaceful spider");
            spider.setLastHurtByMob(player);
            spider.targetSelector.tick();
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(spider));
            h.assertTrue(spider.getTarget() == player, "The spider can still defend itself in the light");
            h.assertTrue(PhantomBladeSystem.validTarget(player, spider), "Automated defense can respond to a hostile spider");
        } finally {
            spider.discard();
            level.setDayTime(oldTime);
            level.updateSkyBrightness();
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "neutral_rest")
    public static void aPathToBedOnlyMattersWhenThePigmanIsAngryAtTheSleeper(GameTestHelper h) {
        var pig = mob(h, EntityType.ZOMBIFIED_PIGLIN, 0, 50, 0);
        var level = h.getLevel();
        var floor = pig.blockPosition().below();
        var bed = pig.blockPosition().east(4);
        try (var fixture = new SurvivalPlayer(h)) {
            for (int x = 0; x <= 4; ++x) level.setBlockAndUpdate(floor.east(x), Blocks.STONE.defaultBlockState());
            pig.setOnGround(true);
            var player = fixture.player;
            player.moveTo(Vec3.atBottomCenterOf(bed));
            h.assertTrue(PlayerRest.threat(player, bed) == null, "A reachable neutral pigman does not prevent rest");
            pig.setPersistentAngerTarget(player.getUUID());
            pig.startPersistentAngerTimer();
            h.assertTrue(PlayerRest.threat(player, bed) == pig, "The same route is a threat after provocation");
        } finally {
            pig.discard();
            for (int x = 0; x <= 4; ++x) level.setBlockAndUpdate(floor.east(x), Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "conditional_brain_targets")
    public static void genericPursuitCannotWriteAnUnprovokedBrainTarget(GameTestHelper h) {
        var piglin = mob(h, EntityType.PIGLIN, 0, 50, 0);
        var hoglin = mob(h, EntityType.HOGLIN, 0, 50, 1);
        var warden = mob(h, EntityType.WARDEN, 0, 50, 2);
        var brute = mob(h, EntityType.PIGLIN_BRUTE, 0, 50, 3);
        try (var fixture = new SurvivalPlayer(h)) {
            var player = fixture.player;
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            player.getInventory().setItem(0, new ItemStack(MitePhantomBlades.get("vibranium")));
            player.moveTo(piglin.position().add(4, 0, 0));
            h.assertTrue(PiglinAi.isWearingGold(player), "The helmet prevents ordinary piglin hostility");
            hoglin.getBrain().setMemory(MemoryModuleType.PACIFIED, true);
            for (Mob mob : java.util.List.of(piglin, hoglin, warden)) {
                scan(mob);
                h.assertTrue(mob.getTarget() == null && !mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET),
                        "Native brain conditions control initial hostility for " + mob.getType());
                h.assertFalse(PhantomBladeSystem.validTarget(player, mob), "The blade cannot provoke " + mob.getType());
            }
            scan(brute);
            h.assertTrue(brute.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, player), "Gold does not stop piglin brutes");
            h.assertTrue(PhantomBladeSystem.validTarget(player, brute), "The farthest mob is still within blade range");
            player.moveTo(piglin.position().add(30, 0, 0));
            for (Mob mob : java.util.List.of(piglin, hoglin, warden)) {
                h.assertFalse(HostileAiRange.sleeping(mob), "Native brain keeps running outside the cube for " + mob.getType());
            }
        } finally { piglin.discard(); hoglin.discard(); warden.discard(); brute.discard(); }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "drowned_shoreline", timeoutTicks = 600)
    public static void daytimeDrownedFollowsAnAcquiredPlayerOntoLand(GameTestHelper h) {
        daytimeShoreline(h, true);
    }

    @GameTest(template = "empty", batch = "drowned_dry_target", timeoutTicks = 600)
    public static void daytimeDrownedAcquiresAPlayerWhoNeverEntersTheWater(GameTestHelper h) {
        daytimeShoreline(h, false);
    }

    private static void daytimeShoreline(GameTestHelper h, boolean startsInWater) {
        var level = h.getLevel();
        long oldTime = level.getDayTime();
        level.setDayTime(1000L);
        // Keep the pool and shore inside the ticking test chunk, above the other fixtures.
        BlockPos testOrigin = h.absolutePos(BlockPos.ZERO);
        var chunk = new ChunkPos(testOrigin);
        var origin = chunk.getBlockAt(4, testOrigin.getY() + 48, 4);
        for (int x = -3; x <= 10; ++x) for (int z = -2; z <= 2; ++z) {
            boolean pool = x >= -2 && x <= 2 && Math.abs(z) <= 1;
            level.setBlockAndUpdate(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(origin.offset(x, 0, z), (pool ? Blocks.WATER : Blocks.STONE).defaultBlockState());
            level.setBlockAndUpdate(origin.offset(x, 4, z), Blocks.STONE.defaultBlockState());
        }
        var fixture = new SurvivalPlayer(h);
        var player = fixture.player;
        player.getAttribute(Attributes.MAX_HEALTH).addTransientModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath("mite", "drowned_shoreline_test_health"), 100D, AttributeModifier.Operation.ADD_VALUE));
        player.setHealth(player.getMaxHealth());
        Vec3 shore = Vec3.atBottomCenterOf(origin.offset(8, 1, 0));
        Vec3 pool = Vec3.atBottomCenterOf(origin.east(2));
        player.moveTo(startsInWater ? pool : shore);
        player.setNoGravity(true);
        // The embedded connection does not tick player movement and fluid state.
        player.doTick();
        var drowned = EntityType.DROWNED.create(level);
        drowned.moveTo(Vec3.atBottomCenterOf(origin));
        EventHooks.finalizeMobSpawn(drowned, level, level.getCurrentDifficultyAt(origin), MobSpawnType.SPAWN_EGG, null);
        drowned.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        drowned.setNoAi(true);
        drowned.setNoGravity(true);
        drowned.setPersistenceRequired();
        h.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testAddedForRerun(GameTestInfo original, GameTestInfo rerun, GameTestRunner runner) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { cleanup(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { cleanup(); }
            private void cleanup() {
                drowned.discard();
                fixture.close();
                level.setDayTime(oldTime);
            }
        });
        var selector = drowned.targetSelector.getAvailableGoals().stream()
                .filter(goal -> goal.getPriority() == 2 && goal.getGoal() instanceof NearestAttackableTargetGoal<?>)
                .findFirst().orElseThrow().getGoal();
        h.assertTrue(level.addFreshEntity(drowned), "The drowned is added to the real level");
        float[] healthAtShore = {0F};
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(level.isDay(), "The shoreline case runs during the day");
            h.assertTrue(drowned.isInWater(), "The drowned should tick in the prepared pool: " + drowned.position());
            h.assertTrue(level.players().contains(player) && drowned.hasLineOfSight(player), "The survival player is visible");
            h.assertTrue(player.isInWater() == startsInWater, "The player starts on the intended side of the shoreline");
            h.assertTrue(selector.canUse(), "The native player selector can start a daytime hunt on either side of the shore");
        }).thenExecute(() -> {
            if (!startsInWater) {
                scan(drowned);
                h.assertTrue(drowned.getTarget() == player, "The nearby scan also acquires a dry player in daylight");
            }
            drowned.setNoGravity(false);
            drowned.setNoAi(false);
        }).thenWaitUntil(() -> {
            h.assertTrue(drowned.getTarget() == player, "The drowned acquires the unprovoked player in daylight");
        }).thenExecute(() -> {
            if (startsInWater) {
                player.moveTo(shore);
                player.setDeltaMovement(Vec3.ZERO);
                player.doTick();
            }
            h.assertFalse(player.isInWater(), "The survival player is on dry land");
            healthAtShore[0] = player.getHealth();
        }).thenWaitUntil(() -> {
            h.assertTrue(drowned.getTarget() == player, "The drowned keeps its player target on dry land");
            h.assertTrue(!drowned.isInWater() && !player.isInWater() && player.getHealth() < healthAtShore[0],
                    "The drowned should reach the dry shore and land a melee hit: " + drowned.position());
        }).thenExecute(() -> player.moveTo(shore.add(0D, 100D, 0D)))
                .thenWaitUntil(() -> h.assertTrue(drowned.getTarget() == null, "A player outside follow range is released"))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void sourceClassCooperationDoesNotConfuseWightsWithGhouls(GameTestHelper h) {
        var ghoul = source(h, MobKind.GHOUL);
        var peer = source(h, MobKind.GHOUL);
        var other = source(h, MobKind.WIGHT);
        var attacker = mob(h, EntityType.VILLAGER, 3, 0, 0);
        ghoul.tickCount = 17; ghoul.setLastHurtByMob(attacker);
        var revenge = new SourceMonsterTargeting.Revenge(ghoul, true);
        h.assertTrue(revenge.canUse(), "New source revenge timestamp starts a target task"); revenge.start();
        h.assertTrue(peer.getTarget() == attacker && other.getTarget() == null,
                "qx cooperation follows original runtime class rather than shared modern R196Undead Java class");
        ghoul.discard(); peer.discard(); other.discard(); attacker.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void sourceRevengeDoesNotReplacePeersExistingTarget(GameTestHelper h) {
        var ghoul = source(h, MobKind.GHOUL);
        var peer = source(h, MobKind.GHOUL);
        var attacker = mob(h, EntityType.VILLAGER, 3, 0, 0);
        var original = mob(h, EntityType.COW, 2, 0, 0);
        peer.setTarget(original); ghoul.tickCount = 19; ghoul.setLastHurtByMob(attacker);
        var revenge = new SourceMonsterTargeting.Revenge(ghoul, true);
        h.assertTrue(revenge.canUse(), "New attacker is suitable"); revenge.start();
        h.assertTrue(peer.getTarget() == original, "Source qx only recruits idle peers");
        ghoul.discard(); peer.discard(); attacker.discard(); original.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void externallyAssignedTargetSurvivesNearestGoalClassAndRandomGate(GameTestHelper h) {
        var wight = source(h, MobKind.WIGHT);
        var target = mob(h, EntityType.VILLAGER, 3, 0, 0);
        wight.setTarget(target);
        var goal = new SourceMonsterTargeting.Nearest(wight, Player.class, 100000, true);
        h.assertTrue(goal.canUse(), "Source og.AI_retarget is consumed before class selection and random roll"); goal.start();
        h.assertTrue(wight.getTarget() == target && ((SourceMonsterTargetMemory)wight).mite$retarget() == null,
                "The explicit externally assigned target remains active and queued reference is consumed once");
        goal.stop(); wight.discard(); target.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void canceledNeoForgeTargetDoesNotLeaveAnAiRetargetReference(GameTestHelper h) {
        var wight = source(h, MobKind.WIGHT);
        var target = mob(h, EntityType.VILLAGER, 3, 0, 0);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent> cancel = event -> {
            if (event.getEntity() == wight) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(cancel);
        try {
            wight.setTarget(target);
            h.assertTrue(wight.getTarget() == null && ((SourceMonsterTargetMemory)wight).mite$retarget() == null,
                    "Target cancellation occurs before both actual assignment and the source AI_retarget bridge");
        } finally { NeoForge.EVENT_BUS.unregister(cancel); }
        wight.discard(); target.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void wholeNbtTargetRestoresOnlyAtRawTenTickBoundary(GameTestHelper h) {
        try (var clock = new BloodMoonHuntingTestClock(h.getLevel())) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var target = mob(h, EntityType.VILLAGER, 3, 0, 0); zombie.setTarget(target);
        var tag = new CompoundTag(); zombie.saveWithoutId(tag);
        h.assertTrue(tag.getCompound(SourceMonsterTargeting.SAVE).getUUID("target").equals(target.getUUID()), "Real Mob save serializes active target UUID");
        var restored = EntityType.ZOMBIE.create(h.getLevel()); restored.load(tag); restored.setUUID(UUID.randomUUID());
        h.getLevel().addFreshEntity(restored); restored.tickCount = 9;
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(restored));
        h.assertTrue(restored.getTarget() == null, "No lookup before raw tick ten");
        restored.tickCount = 10; NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(restored));
        h.assertTrue(restored.getTarget() == target && ((SourceMonsterTargetMemory)restored).mite$pendingTarget() == null,
                "Nearby living target resolves through the actual registered tick subscriber");
        zombie.discard(); restored.discard(); target.discard(); h.succeed();

        }
    }

    @GameTest(template = "empty")
    public static void targetUuidDoesNotResolveOutsideSourceNearbyBounds(GameTestHelper h) {
        try (var clock = new BloodMoonHuntingTestClock(h.getLevel())) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var target = mob(h, EntityType.VILLAGER, 33, 0, 0);
        try {
            var bounds = zombie.getBoundingBox().inflate(32, 8, 32);
            var memory = (SourceMonsterTargetMemory)zombie; memory.mite$pendingTarget(target.getUUID()); zombie.tickCount = 10;
            h.assertFalse(bounds.intersects(target.getBoundingBox()), "The horizontal fixture is geometrically outside the source nearby box");
            SourceMonsterTargeting.restorePendingTarget(zombie);
            h.assertTrue(zombie.getTarget() == null && memory.mite$pendingTarget() != null, "UUID lookup is restricted to bbox+32,+8,+32, not all loaded world entities");
            target.setPos(zombie.getX(), zombie.getY() + 11, zombie.getZ()); zombie.tickCount = 20;
            h.assertFalse(bounds.intersects(target.getBoundingBox()), "The vertical fixture is geometrically outside the source nearby box");
            SourceMonsterTargeting.restorePendingTarget(zombie);
            h.assertTrue(zombie.getTarget() == null, "A target beyond the vertical nearby box also stays unresolved");
            // The test grid may put the owner at local X15.5. A fixed +3 crosses into a freshly
            // loaded chunk whose entity section is still hidden from native nearby queries.
            double nearbyX = (zombie.blockPosition().getX() & ~15) + 8.5D;
            target.setPos(nearbyX, zombie.getY(), zombie.getZ()); zombie.tickCount = 30;
            h.assertTrue(target.chunkPosition().equals(zombie.chunkPosition()), "The positive fixture stays inside its already accessible owner chunk");
            h.assertTrue(h.getLevel().getEntity(target.getUUID()) == target && bounds.intersects(target.getBoundingBox()),
                    "The live pending UUID has returned to a visible entity section inside the source nearby bounds");
            h.assertTrue(h.getLevel().getEntitiesOfClass(LivingEntity.class, bounds, entity -> entity == target).contains(target),
                    "The native nearby entity query can actually observe the positive-control target before AI restoration");
            SourceMonsterTargeting.restorePendingTarget(zombie);
            h.assertTrue(zombie.getTarget() == target && memory.mite$pendingTarget() == null,
                    "A still-pending target can later reenter the nearby bounds");
        } finally { zombie.discard(); target.discard(); }
        h.succeed();

        }
    }

    @GameTest(template = "empty")
    public static void unresolvedTargetExpiresOnRawOneThousandBoundary(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var memory = (SourceMonsterTargetMemory)zombie; memory.mite$pendingTarget(UUID.randomUUID());
        zombie.tickCount = 990; SourceMonsterTargeting.restorePendingTarget(zombie);
        h.assertTrue(memory.mite$pendingTarget() != null, "Missing target remains pending before one thousand");
        zombie.tickCount = 1000; SourceMonsterTargeting.restorePendingTarget(zombie);
        h.assertTrue(memory.mite$pendingTarget() == null, "Source og drops unresolved target after the thousand-tick lookup");
        zombie.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void sourceMeleeUsesOnePointFiveWithOrWithoutASword(GameTestHelper h) {
        try (var compatibility = new BetterCombatMobSettings(false)) {
            var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
            var target = mob(h, EntityType.VILLAGER, 1.5, 0, 0);
            try {
                h.assertTrue(SourceMeleeGoal.canStrike(zombie, target), "Unarmed source reach includes exactly 1.5 blocks");
                target.setPos(zombie.getX() + 1.51, target.getY(), target.getZ());
                h.assertFalse(SourceMeleeGoal.canStrike(zombie, target), "Unarmed source reach rejects 1.51 blocks");
                zombie.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                target.setPos(zombie.getX() + 1.5, target.getY(), target.getZ());
                h.assertTrue(SourceMeleeGoal.canStrike(zombie, target), "The sword uses the same inclusive 1.5-block boundary");
                target.setPos(zombie.getX() + 1.51, target.getY(), target.getZ());
                h.assertFalse(SourceMeleeGoal.canStrike(zombie, target), "Source sword reach rejects 1.51 blocks");
            } finally {
                zombie.discard();
                target.discard();
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sourceMeleeChecksTrueDistanceToTargetFeet(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var target = mob(h, EntityType.VILLAGER, 0, 1.6, 0);
        h.assertFalse(SourceMeleeGoal.canStrike(zombie, target), "Overlapping body height does not bypass source 1.5 true foot distance");
        zombie.discard(); target.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void transparentVisionDoesNotPermitPhysicalMeleeThroughGlass(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var target = mob(h, EntityType.VILLAGER, 1.5, 0, 0);
        wall(h, zombie, Blocks.GLASS);
        h.assertTrue(SourceMonsterTargeting.canSee(zombie, target, false), "R196 vision ignores ordinary glass");
        h.assertFalse(SourceMeleeGoal.canStrike(zombie, target), "All three physical attack rays remain blocked by glass");
        zombie.discard(); target.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void tintedGlassRetainsItsModernSightBlockingBehavior(GameTestHelper h) {
        var wight = source(h, MobKind.WIGHT);
        var target = mob(h, EntityType.VILLAGER, 3, 0, 0); wall(h, wight, Blocks.TINTED_GLASS);
        h.assertFalse(SourceMonsterTargeting.canSee(wight, target, false), "Modern opaque tinted glass is not included in R196 plain-glass policy");
        wight.discard(); target.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void twoLeafLayersAccumulateFiftyImpedanceInsteadOfRandomChance(GameTestHelper h) {
        var wight = source(h, MobKind.WIGHT);
        var target = mob(h, EntityType.VILLAGER, 4, 0, 0); wall(h, wight, Blocks.OAK_LEAVES);
        h.assertTrue(SourceMonsterTargeting.canSee(wight, target, false), "One foliage block adds fifty of one hundred source impedance");
        var origin = wight.blockPosition();
        for (int y = 0; y < 4; y++) for (int z = -1; z <= 1; z++)
            h.getLevel().setBlock(origin.offset(2, y, z), Blocks.OAK_LEAVES.defaultBlockState(), 3);
        h.assertFalse(SourceMonsterTargeting.canSee(wight, target, false), "A second leaf block brings the ray to one hundred impedance");
        h.assertTrue(SourceMonsterTargeting.canSee(wight, target, true), "Source previous-target policy can explicitly ignore both leaf layers");
        wight.discard(); target.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void physicalMeleeAppliesOnlyOncePerTwentyGoalTicks(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var target = mob(h, EntityType.COW, 1.2, 0, 0); zombie.setTarget(target);
        var goal = new SourceMeleeGoal(zombie, 1, false);
        float health = target.getHealth(); goal.tick(); float first = target.getHealth();
        h.assertTrue(first < health && goal.attackCooldown() == 20, "Actual first source melee hit starts literal twenty cooldown");
        for (int i = 0; i < 19; i++) { target.invulnerableTime = 0; goal.tick(); }
        h.assertTrue(target.getHealth() == first && goal.attackCooldown() == 1, "Nineteen updates do not attack a second time");
        target.invulnerableTime = 0; goal.tick();
        h.assertTrue(target.getHealth() < first && goal.attackCooldown() == 20, "Twentieth update permits the next actual hit");
        zombie.discard(); target.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void meleeClassFilterAndDiggingTakeoverUseSourceEntryPoints(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var cow = mob(h, EntityType.COW, 1.2, 0, 0); zombie.setTarget(cow);
        var playerOnly = new SourceMeleeGoal(zombie, Player.class, 1, false);
        h.assertFalse(playerOnly.canUse(), "Source qa player task does not activate for an animal");
        var animals = new SourceMeleeGoal(zombie, Animal.class, 1, true);
        float before = cow.getHealth();
        h.assertTrue(animals.tickWhenDigging() && cow.getHealth() < before,
                "An immediately available strike interrupts higher-priority digging through the actual qa bridge");
        h.assertFalse(animals.tickWhenDigging(), "The same digging check respects the new attack cooldown");
        zombie.discard(); cow.discard(); h.succeed();
    }

    @GameTest(template = "empty")
    public static void nearbyFallingBlockSuppressesMeleeWithoutInventedDamage(GameTestHelper h) {
        var zombie = mob(h, EntityType.ZOMBIE, 0, 0, 0);
        var cow = mob(h, EntityType.COW, 1.2, 0, 0); zombie.setTarget(cow);
        BlockPos above = zombie.blockPosition().above(2); h.getLevel().setBlock(above, Blocks.SAND.defaultBlockState(), 3);
        var falling = FallingBlockEntity.fall(h.getLevel(), above, Blocks.SAND.defaultBlockState()); falling.setNoGravity(true);
        var goal = new SourceMeleeGoal(zombie, 1, false);
        h.assertFalse(goal.canUse(), "Source qa avoids attack activation under a nearby falling block");
        h.assertTrue(goal.suppressionTicks() == 10 && goal.attackCooldown() == 10, "Both source attack and suppression timers are at least ten");
        float health = cow.getHealth(); for (int i = 0; i < 10; i++) goal.tick();
        h.assertTrue(cow.getHealth() == health, "Suppression does not accidentally execute melee damage");
        falling.discard(); zombie.discard(); cow.discard(); h.succeed();
    }
}
