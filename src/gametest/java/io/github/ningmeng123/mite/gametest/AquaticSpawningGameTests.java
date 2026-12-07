package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.config.MonsterSpawnCatalog;
import io.github.ningmeng123.mite.entity.animal.FishFleeGoal;
import io.github.ningmeng123.mite.rules.R196SpawnRules.Category;
import io.github.ningmeng123.mite.worldgen.R196MobSpawning;
import io.github.ningmeng123.mite.worldgen.R196OutdoorChecks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.SpawnClusterSizeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native aquatic scheduling and modern underwater hostile habitats. @author NingMeng123 */
@GameTestHolder("mite_spawning")
@PrefixGameTestTemplate(false)
public final class AquaticSpawningGameTests {
    private static final AtomicInteger SITES = new AtomicInteger();

    private AquaticSpawningGameTests() {}

    @GameTest(template = "empty")
    public static void spawnCatalogIncludesMonumentGuardianWeightAndKeepsElderGuardianWithoutNaturalEntry(GameTestHelper helper) {
        var entries = MonsterSpawnCatalog.entries("mite", helper.getLevel().registryAccess());
        var guardian = entries.stream().filter(entry -> entry.type() == EntityType.GUARDIAN).findFirst().orElseThrow();
        var elder = entries.stream().filter(entry -> entry.type() == EntityType.ELDER_GUARDIAN).findFirst().orElseThrow();
        helper.assertTrue(guardian.baseWeights().contains(1),
                "The guardian's independent ocean-monument spawn override contributes its native weight of one");
        helper.assertTrue(elder.baseWeights().isEmpty(),
                "The monument's elder guardians have no independent natural-spawn candidate to edit");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeFishReplenishOnOrdinaryNightsAndKeepTheirOwnCap(GameTestHelper helper) {
        try (FishPool pool = new FishPool(helper); var preset = new SpawnPreset(true)) {
            for (int index = 0; index < 5; index++) pool.occupant(EntityType.SQUID);
            var state = pool.state();
            helper.assertValueEqual(state.getMobCategoryCounts().getInt(MobCategory.WATER_CREATURE), 5,
                    "The independent native squid population is already at its cap");
            pool.clock.setGameTime(401L);
            pool.level.setDayTime(18000L);
            pool.level.getRandom().setSeed(59473812L);
            for (int attempt = 0; attempt < 512; attempt++)
                NaturalSpawner.spawnForChunk(pool.level, pool.chunk, state, true, false, false);
            helper.assertTrue(pool.joined.isEmpty(), "This chunk skips fish replenishment on its off tick");
            pool.clock.setGameTime(402L);
            pool.level.getRandom().setSeed(59473812L);
            for (int attempt = 0; attempt < 512 && pool.fishJoins() == 0; attempt++)
                NaturalSpawner.spawnForChunk(pool.level, pool.chunk, state, true, false, false);
            helper.assertTrue(pool.fishJoins() > 0 && pool.fishJoins() <= 3,
                    "On the next tick a river can replenish at most half of its native five-salmon cluster, rounded up");
            helper.assertValueEqual(state.getMobCategoryCounts().getInt(MobCategory.WATER_AMBIENT), pool.fishJoins(),
                    "Native after-spawn callbacks debit the fish category for the actual new entities");
            helper.assertTrue(pool.joined.stream().allMatch(mob -> mob.getType().getCategory() == MobCategory.WATER_AMBIENT),
                    "The full squid category and source-owned terrestrial categories add no extra entities");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeTropicalSchoolsRollFourEvenWhenTheClusterHasRoomForEight(GameTestHelper helper) {
        try (FishPool pool = new FishPool(helper);
             var ocean = new BiomeChange(pool.level, pool.chunk, 56, Biomes.WARM_OCEAN)) {
            Consumer<SpawnClusterSizeEvent> allowSeveralSchools = event -> {
                if (event.getEntity().getType() == EntityType.TROPICAL_FISH) event.setSize(64);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SpawnClusterSizeEvent.class, allowSeveralSchools);
            try {
                pool.level.getRandom().setSeed(65319L);
                BlockPos center = pool.chunk.getPos().getBlockAt(8, 56, 8);
                int largestSchool = 0;
                for (int attempt = 0; attempt < 64; attempt++) {
                    NaturalSpawner.spawnCategoryForPosition(MobCategory.WATER_AMBIENT, pool.level, center);
                    int schoolSize = 0;
                    for (var mob : pool.joined) {
                        if (mob.getType() != EntityType.TROPICAL_FISH) continue;
                        if (!((AbstractSchoolingFish)mob).isFollower()) schoolSize = 0;
                        largestSchool = Math.max(largestSchool, ++schoolSize);
                    }
                    pool.joined.forEach(Mob::discard);
                    pool.joined.clear();
                }
                helper.assertValueEqual(largestSchool, 4, "The ocean's fixed eight-fish roll produces schools of four");
            } finally {
                NeoForge.EVENT_BUS.unregister(allowSeveralSchools);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeFishCapAndFriendlySpawnFlagStillStopTheWholeChunkPass(GameTestHelper helper) {
        try (FishPool pool = new FishPool(helper)) {
            pool.level.setDayTime(127L * 24000 + 18000);
            pool.clock.setGameTime(400L);
            pool.level.getRandom().setSeed(85764321L);
            var empty = pool.state();
            for (int attempt = 0; attempt < 64; attempt++)
                NaturalSpawner.spawnForChunk(pool.level, pool.chunk, empty, false, false, false);
            helper.assertTrue(pool.joined.isEmpty(), "Disabling friendly natural spawns also disables fish");
            for (int index = 0; index < 5; index++) pool.occupant(EntityType.SQUID);
            for (int index = 0; index < 9; index++) pool.occupant(EntityType.SALMON);
            var nearlyFull = pool.state();
            helper.assertValueEqual(MobCategory.WATER_AMBIENT.getMaxInstancesPerChunk(), 10,
                    "The full single-player fish allowance is ten");
            for (var category : List.of(MobCategory.WATER_CREATURE, MobCategory.UNDERGROUND_WATER_CREATURE, MobCategory.AXOLOTLS))
                helper.assertValueEqual(category.getMaxInstancesPerChunk(), 5, "Other aquatic allowances stay at five");
            for (int attempt = 0; attempt < 512 && pool.fishJoins() == 0; attempt++)
                NaturalSpawner.spawnForChunk(pool.level, pool.chunk, nearlyFull, true, false, false);
            helper.assertValueEqual(pool.fishJoins(), 1, "Only the last free slot can be filled, even mid-school");
            helper.assertValueEqual(nearlyFull.getMobCategoryCounts().getInt(MobCategory.WATER_AMBIENT), 10,
                    "The native spawn callback fills the fish allowance");
            for (int attempt = 0; attempt < 64; attempt++)
                NaturalSpawner.spawnForChunk(pool.level, pool.chunk, nearlyFull, true, false, false);
            helper.assertValueEqual(pool.joined.size(), 1, "Full fish and squid categories prevent further river spawns");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lunarGateOnlyAppliesToNaturalLandAnimalReplenishment(GameTestHelper helper) {
        var level = helper.getLevel();
        long previous = level.getDayTime();
        long blueDate = 127L * 24000;
        try {
            for (long time : new long[]{18000, 31L * 24000 + 18000, blueDate + 6000, blueDate + 18000}) {
                level.setDayTime(time);
                for (var type : List.of(EntityType.PIG, EntityType.RABBIT, EntityType.CAT, EntityType.AXOLOTL,
                        EntityType.DOLPHIN, EntityType.SALMON, EntityType.SQUID, EntityType.GLOW_SQUID)) {
                    for (var reason : List.of(MobSpawnType.NATURAL, MobSpawnType.CHUNK_GENERATION)) {
                        var mob = type.create(level);
                        mob.moveTo(helper.absolutePos(new BlockPos(1, 2, 1)), 0, 0);
                        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null);
                        boolean landAnimal = type == EntityType.PIG || type == EntityType.RABBIT || type == EntityType.CAT;
                        boolean restricted = landAnimal && reason == MobSpawnType.NATURAL && time != blueDate + 18000;
                        helper.assertValueEqual(mob.isSpawnCancelled(), restricted, type + " at " + time + " from " + reason);
                    }
                }
            }
        } finally {
            level.setDayTime(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void playerKilledFishDropNoExperience(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var attack = helper.getLevel().damageSources().playerAttack(player);
        var pos = new BlockPos(1, 2, 1);
        for (var type : List.of(EntityType.COD, EntityType.SALMON, EntityType.TROPICAL_FISH, EntityType.PUFFERFISH)) {
            var fish = helper.spawn(type, pos);
            fish.hurt(attack, 1000F);
            helper.assertTrue(fish.isDeadOrDying(), "The player deals a lethal hit to " + type);
            helper.assertEntityNotPresent(EntityType.EXPERIENCE_ORB, pos);
        }
        var dolphin = helper.spawn(EntityType.DOLPHIN, pos);
        dolphin.hurt(attack, 1000F);
        helper.assertEntityPresent(EntityType.EXPERIENCE_ORB, pos);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fishAvoidNearbySwimmersAndAccelerateWhenHit(GameTestHelper helper) {
        try (FishPool pool = new FishPool(helper)) {
            BlockPos origin = pool.chunk.getPos().getBlockAt(6, 56, 8);
            BlockPos bank = origin.above(4);
            // Give the fish another full straight path after its first eight-block escape route ends.
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-20, -2, -2), origin.offset(-7, 3, 2))) {
                pool.blocks.put(pos.immutable(), pool.level.getBlockState(pos));
                pool.level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
            }
            double playerSpeed = measurePlayerSwimSpeed(pool);
            helper.assertTrue(playerSpeed > 0.1, "Reference player swims forward in open water");
            for (int y = 0; y < 3; y++) pool.level.setBlock(bank.above(y), Blocks.AIR.defaultBlockState(), 2);
            positionPlayer(pool.player, bank.getX() + .5, bank.getY(), bank.getZ() + .5);

            var fish = EntityType.COD.create(pool.level);
            fish.moveTo(origin, -90, 0);
            pool.level.addFreshEntity(fish);
            for (int tick = 0; tick < 6; tick++) tickFish(fish);
            helper.assertFalse(pool.player.isInWater() || isFleeing(fish), "A player standing in air does not scare the fish");

            positionPlayer(pool.player, fish.getX(), fish.getY() + 8.5, fish.getZ());
            for (int tick = 0; tick < 4; tick++) tickFish(fish);
            helper.assertTrue(pool.player.isInWater() && !isFleeing(fish), "A swimmer outside eight blocks does not trigger avoidance");

            positionPlayer(pool.player, fish.getX() - 2, fish.getY(), fish.getZ());
            for (int tick = 0; tick < 4; tick++) tickFish(fish);
            helper.assertTrue(isFleeing(fish), "A stationary player in the water triggers avoidance without attacking");
            positionPlayer(pool.player, bank.getX() + .5, bank.getY(), bank.getZ() + .5);
            for (int tick = 0; tick < 4; tick++) tickFish(fish);
            helper.assertFalse(isFleeing(fish), "Avoidance ends when the unhurt fish's swimmer leaves the water");

            double startX = fish.getX();
            double speed = 0;
            for (int tick = 0; tick < 42; tick++) {
                positionPlayer(pool.player, fish.getX() - 1.8, fish.getY(), fish.getZ());
                speed = tickFish(fish);
            }
            helper.assertTrue(isFleeing(fish) && fish.getX() > startX + 4, "The unhurt fish swims away from a nearby player"
                    + " (fleeing=" + isFleeing(fish) + ", eastward displacement=" + (fish.getX() - startX) + ", speed=" + speed + ")");
            assertSwimRatio(helper, speed, playerSpeed, .80);

            positionPlayer(pool.player, fish.getX() + 1.8, fish.getY(), fish.getZ());
            helper.assertTrue(fish.hurt(pool.level.damageSources().playerAttack(pool.player), 1F), "The swimmer hits the fleeing fish");
            double hitX = fish.getX();
            for (int tick = 0; tick < 48; tick++) {
                positionPlayer(pool.player, fish.getX() + 1.8, fish.getY(), fish.getZ());
                speed = tickFish(fish);
            }
            helper.assertTrue(isFleeing(fish) && fish.getX() < hitX - 4, "The fish turns and flees from the attacker"
                    + " (fleeing=" + isFleeing(fish) + ", westward displacement=" + (hitX - fish.getX()) + ", speed=" + speed + ")");
            assertSwimRatio(helper, speed, playerSpeed, .95);

            positionPlayer(pool.player, bank.getX() + .5, bank.getY(), bank.getZ() + .5);
            for (int tick = 0; tick < 62; tick++) tickFish(fish);
            helper.assertFalse(isFleeing(fish), "After the hit memory expires, a dry player no longer scares the fish");
        }
        helper.succeed();
    }

    private static double measurePlayerSwimSpeed(FishPool pool) {
        BlockPos start = pool.chunk.getPos().getBlockAt(8, 56, 1);
        positionPlayer(pool.player, start.getX() + .5, start.getY(), start.getZ() + .5);
        pool.player.setNoGravity(true);
        pool.player.getAbilities().flying = false;
        pool.player.setSprinting(true);
        pool.player.setSwimming(true);
        pool.player.setDeltaMovement(Vec3.ZERO);
        double distance = 0;
        for (int tick = 0; tick < 65; tick++) {
            pool.player.zza = 1;
            Vec3 before = pool.player.position();
            pool.player.aiStep();
            distance = pool.player.position().subtract(before).horizontalDistance();
        }
        return distance;
    }

    private static void positionPlayer(ServerPlayer player, double x, double y, double z) {
        player.moveTo(x, y, z, 0, 0);
        player.baseTick();
    }

    private static double tickFish(AbstractFish fish) {
        Vec3 before = fish.position();
        fish.tickCount++;
        fish.tick();
        return fish.position().subtract(before).horizontalDistance();
    }

    private static boolean isFleeing(AbstractFish fish) {
        return fish.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.isRunning() && goal.getGoal() instanceof FishFleeGoal);
    }

    private static void assertSwimRatio(GameTestHelper helper, double fishSpeed, double playerSpeed, double expected) {
        double ratio = fishSpeed / playerSpeed;
        helper.assertTrue(Math.abs(ratio - expected) < .025, "Expected " + expected + " of player swim speed, measured " + ratio
                + " (" + fishSpeed + " / " + playerSpeed + " blocks per tick)");
    }

    @GameTest(template = "empty")
    public static void struckFishSwimAwayFromTheirAttacker(GameTestHelper helper) {
        try (FishPool pool = new FishPool(helper)) {
            var origin = pool.chunk.getPos().getBlockAt(4, 56, 8);
            pool.player.moveTo(origin.getX() - 1.5, origin.getY(), origin.getZ() + .5, 0, 0);
            for (var type : List.of(EntityType.COD, EntityType.SALMON, EntityType.TROPICAL_FISH, EntityType.PUFFERFISH)) {
                AbstractFish fish = type.create(pool.level);
                fish.moveTo(origin, 0, 0);
                pool.level.addFreshEntity(fish);
                fish.tick();
                helper.assertTrue(fish.hurt(pool.level.damageSources().playerAttack(pool.player), 1F), "Real attack hits " + type);
                double before = fish.distanceTo(pool.player);
                boolean escaped = false;
                for (int tick = 0; tick < 25; tick++) {
                    fish.tick();
                    escaped |= fish.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.isRunning()
                            && goal.getGoal() instanceof FishFleeGoal);
                }
                helper.assertTrue(escaped && fish.distanceTo(pool.player) > before + 2 && fish.isInWater(),
                        type + " follows an escape path and swims at least two blocks away");
                fish.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void referenceDrownedRetainNativeUnderwaterLightChecksAndLandKeepsItsDaylightGate(GameTestHelper helper) {
        var site = new DaylightUndeadSpawnGameTests.Site(helper.getLevel(), false, 54);
        site.fill(site.pos.offset(-3, -1, -3), site.pos.offset(3, 9, 3), Blocks.WATER.defaultBlockState());
        var biome = new BiomeChange(site.level, site.level.getChunkAt(site.pos), site.pos.getY(), Biomes.RIVER);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testAddedForRerun(GameTestInfo original, GameTestInfo rerun, GameTestRunner runner) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { biome.close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { biome.close(); }
        });
        site.keepLoaded(helper);
        helper.startSequence().thenWaitUntil(() -> site.requireLightingReady(helper)).thenExecute(() -> {
            long time = site.level.getDayTime();
            try (site; biome; var preset = new SpawnPreset(true)) {
                site.level.setDayTime(6000L);
                site.level.updateSkyBrightness();
                helper.assertTrue(R196OutdoorChecks.daytimeSurfaceHabitat(site.level, site.pos),
                        "The water column is classified as exposed by the existing daytime surface search");
                Mob drowned = site.mob(EntityType.DROWNED);
                helper.assertTrue(R196MobSpawning.naturalDaylightAllows(drowned, site.level),
                        "An underwater native hostile reaches its own placement and light checks");
                Mob zombie = site.mob(EntityType.ZOMBIE);
                zombie.setPos(zombie.getX(), 64D, zombie.getZ());
                helper.assertFalse(R196MobSpawning.naturalDaylightAllows(zombie, site.level),
                        "The existing daytime restriction continues to protect land above the river");
                var random = RandomSource.create(247649L);
                for (int draw = 0; draw < 32; draw++) {
                    var selected = R196MobSpawning.select(site.level, site.pos, Category.MONSTER, random, true);
                    helper.assertTrue(selected != null && selected.type() == EntityType.DROWNED,
                            "The reference river pool retains its underwater native candidate while filtering land variants");
                }
                helper.assertTrue(site.level.getMaxLocalRawBrightness(site.pos) > 0,
                        "The daytime water fixture has real positive skylight");
                helper.assertFalse(qualifiesInSeededAttempts(drowned, site.level),
                        "The modern underwater exemption still rejects native light that is too bright");
                site.level.setDayTime(18000L);
                site.level.updateSkyBrightness();
                helper.assertValueEqual(site.level.getMaxLocalRawBrightness(site.pos), 0,
                        "The same submerged position becomes dark enough during the night");
                helper.assertTrue(site.level.noCollision(drowned), "The drowned's water habitat has no physical collision");
                helper.assertTrue(SpawnPlacements.isSpawnPositionOk(drowned.getType(), site.level, drowned.blockPosition()),
                        "The drowned has a valid native water placement");
                helper.assertTrue(drowned.checkSpawnRules(site.level, MobSpawnType.NATURAL),
                        "The drowned's native path-weight check accepts the dark habitat");
                helper.assertTrue(drowned.checkSpawnObstruction(site.level), "The drowned's water habitat is unobstructed");
                helper.assertTrue(qualifiesInSeededAttempts(drowned, site.level),
                        "A real drowned passes native water, geometry, biome lottery and light checks at night");
            } finally {
                site.level.setDayTime(time);
                site.level.updateSkyBrightness();
            }
        }).thenSucceed();
    }

    private static boolean qualifiesInSeededAttempts(Mob mob, ServerLevel level) {
        mob.getRandom().setSeed(7000L);
        for (int attempt = 0; attempt < 256; attempt++) {
            if (R196MobSpawning.qualifiesWithEvent(mob, level, MobSpawnType.NATURAL, true, true)) return true;
        }
        return false;
    }

    private static final class BiomeChange implements AutoCloseable {
        final ServerLevel level;
        final LevelChunkSection section;
        final PalettedContainerRO<Holder<Biome>> previous;
        final int quartX, quartY, quartZ;

        BiomeChange(ServerLevel level, LevelChunk chunk, int y, ResourceKey<Biome> key) {
            this.level = level;
            section = chunk.getSection(chunk.getSectionIndex(y));
            previous = section.getBiomes();
            quartX = QuartPos.fromBlock(chunk.getPos().getMinBlockX());
            quartY = QuartPos.fromBlock(y) & ~3;
            quartZ = QuartPos.fromBlock(chunk.getPos().getMinBlockZ());
            Holder<Biome> selected = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(key);
            section.fillBiomesFromNoise((x, qy, z, climate) -> selected,
                    level.getChunkSource().randomState().sampler(), quartX, quartY, quartZ);
        }

        @Override public void close() {
            section.fillBiomesFromNoise((x, y, z, climate) -> previous.get(x & 3, y & 3, z & 3),
                    level.getChunkSource().randomState().sampler(), quartX, quartY, quartZ);
        }
    }

    private static final class FishPool implements AutoCloseable {
        final ServerLevel level;
        final LevelChunk chunk;
        final ServerPlayer player;
        final ServerLevelData clock;
        final long gameTime, dayTime;
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final List<Mob> occupants = new ArrayList<>();
        final List<Mob> joined = new ArrayList<>();
        final List<BiomeChange> biomes = new ArrayList<>();
        final Consumer<EntityJoinLevelEvent> capture;

        @SuppressWarnings("removal")
        FishPool(GameTestHelper helper) {
            level = helper.getLevel();
            clock = (ServerLevelData)level.getLevelData();
            gameTime = level.getGameTime();
            dayTime = level.getDayTime();
            ChunkPos position = new ChunkPos(38000 + SITES.getAndIncrement() * 8, 38000);
            chunk = level.getChunk(position.x, position.z);
            for (int sectionY : List.of(48, 64)) biomes.add(new BiomeChange(level, chunk, sectionY, Biomes.RIVER));
            for (BlockPos point : BlockPos.betweenClosed(position.getMinBlockX(), 49, position.getMinBlockZ(),
                    position.getMaxBlockX(), 64, position.getMaxBlockZ())) {
                blocks.put(point.immutable(), level.getBlockState(point));
                level.setBlock(point, Blocks.WATER.defaultBlockState(), 2);
            }
            player = helper.makeMockServerPlayerInLevel();
            player.moveTo(position.getMinBlockX() - 30D, 56D, position.getMiddleBlockZ(), 0F, 0F);
            capture = event -> {
                if (event.getLevel() == level && !event.isCanceled() && event.getEntity() instanceof Mob mob
                        && Math.abs(mob.getX() - position.getMiddleBlockX()) < 32
                        && Math.abs(mob.getZ() - position.getMiddleBlockZ()) < 32 && !occupants.contains(mob)) joined.add(mob);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EntityJoinLevelEvent.class, capture);
        }

        void occupant(EntityType<? extends Mob> type) {
            Mob mob = type.create(level);
            if (mob == null) throw new AssertionError("The native aquatic occupant creates");
            mob.moveTo(chunk.getPos().getMiddleBlockX(), 55D, chunk.getPos().getMiddleBlockZ(), 0F, 0F);
            occupants.add(mob);
        }

        NaturalSpawner.SpawnState state() {
            // Isolate the native dimension cap and callbacks from asynchronous player chunk tracking.
            var local = new LocalMobCapCalculator(level.getChunkSource().chunkMap) {
                @Override public boolean canSpawn(MobCategory category, ChunkPos position) { return true; }
                @Override public void addMob(ChunkPos position, MobCategory category) {}
            };
            return NaturalSpawner.createState(289, new ArrayList<>(occupants),
                    (key, consumer) -> consumer.accept(chunk), local);
        }

        int fishJoins() {
            return (int)joined.stream().filter(mob -> mob.getType().getCategory() == MobCategory.WATER_AMBIENT).count();
        }

        @Override public void close() {
            NeoForge.EVENT_BUS.unregister(capture);
            joined.forEach(Mob::discard);
            occupants.forEach(Mob::discard);
            level.getServer().getPlayerList().remove(player);
            blocks.forEach((point, block) -> level.setBlock(point, block, 2));
            biomes.forEach(BiomeChange::close);
            clock.setGameTime(gameTime);
            level.setDayTime(dayTime);
        }
    }
}
