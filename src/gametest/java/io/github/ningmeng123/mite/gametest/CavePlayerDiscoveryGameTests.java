package io.github.ningmeng123.mite.gametest;

import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.entity.CavePlayerDiscovery;
import io.github.ningmeng123.mite.entity.CaveSearchScheduler;
import io.github.ningmeng123.mite.entity.DistantPursuit;
import io.github.ningmeng123.mite.entity.HostileAiRange;
import io.github.ningmeng123.mite.entity.ClientPursuitHints;
import io.github.ningmeng123.mite.entity.PursuitDirections;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Reply;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Request;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Trail;
import io.github.ningmeng123.mite.entity.MeleePursuitPaths;
import io.github.ningmeng123.mite.entity.PathSearchBudget;
import io.github.ningmeng123.mite.entity.SourceMonsterTargeting;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual hidden cave routes, failure reuse, candidate rotation and server-wide probe limits. @author NingMeng123 */
@GameTestHolder("mite_cave_discovery")
@PrefixGameTestTemplate(false)
public final class CavePlayerDiscoveryGameTests {
    private static final AtomicInteger IDS = new AtomicInteger();
    private static final TicketType<Integer> TICKET = TicketType.create("mite_cave_discovery_test", Integer::compareTo);

    @GameTest(template = "empty", batch = "client_pursuit", timeoutTicks = 600)
    public static void independentPlayerOwnsItsHintsAndOnlyTheExistingChaseExtends(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 2);
        RealPlayer owner = f.players.getFirst(), other = f.addPlayer(11, 5);
        List<Request> requests = owner.captureHints();
        List<Request> others = other.captureHints();
        Zombie mob = f.mobs.getFirst(), fresh = f.mobs.getLast();
        ChunkPos farChunk = new ChunkPos(owner.player.blockPosition().west(54));
        h.getLevel().getChunkSource().addRegionTicket(TICKET, farChunk, 2, f.ticketKey);
        f.chunks.add(farChunk);
        // A walkable loaded corridor extends beyond the normal 30-block sphere.
        for (int x = -46; x <= 10; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos base = f.origin.offset(x, 0, z);
                h.getLevel().setBlock(base.below(), Blocks.BEDROCK.defaultBlockState(), 2);
                for (int y = 0; y < 3; y++) h.getLevel().setBlock(base.above(y), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        f.whenReady(() -> {
            mob.setTarget(owner.player);
            h.assertTrue(ClientPursuitHints.admit(mob, owner.player), "The pair starts inside the player's cube");
            BlockPos far = owner.player.blockPosition().west(54);
            mob.moveTo(far.getX() + .5D, far.getY(), far.getZ() + .5D, 0F, 0F);
            mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(24D);
            h.assertTrue(f.goal(mob).canContinueToUse(), "An admitted chase keeps its target beyond the original follow range");
            fresh.moveTo(owner.player.position().add(-26, 0, 0)); fresh.setTarget(owner.player);
            h.assertFalse(ClientPursuitHints.admit(fresh, owner.player), "A different zombie cannot inherit the extended radius");
            h.assertTrue(MeleePursuitPaths.find(fresh, owner.player, null) == null
                            && MeleePursuitPaths.searchStats(fresh).searches() == 0,
                    "A new outside pursuit performs no native search");
            h.assertTrue(MeleePursuitPaths.find(mob, owner.player, null) == null && MeleePursuitPaths.pending(mob),
                    "The existing pursuit requests a route from the targeted client beyond 30 blocks");
        }).thenWaitUntil(() -> h.assertTrue(!requests.isEmpty(), "Waiting for the outbound optional payload"))
                .thenExecuteFor(3, () -> owner.player.moveTo(owner.player.getX(), owner.player.getY(), owner.player.getZ() + 1D, 0F, 0F))
                .thenExecute(() -> f.guard(() -> PathfindingTestSettings.runSynchronous(() -> {
                    Request request = roundTrip(h, Request.CODEC, requests.getFirst());
                    h.assertTrue(others.isEmpty() && request.pursuers().size() == 1
                                    && request.pursuers().getFirst().id() == mob.getId() && request.pursuers().getFirst().extended(),
                            "Only the target player receives the single extended mob");
                    BlockPos start = mob.blockPosition();
                    var search = new PursuitDirections(request.goal(), Set.of(start), true,
                            pos -> pos.getY() == start.getY() && pos.getZ() == start.getZ());
                    while (!search.advance(128, Long.MAX_VALUE)) { }
                    var reply = new Reply(request.id(), true, List.of(new Trail(mob.getId(), start, search.steps(start))));
                    ClientPursuitHints.receive(other.player, reply);
                    h.assertTrue(MeleePursuitPaths.pending(mob), "Another player's answer cannot complete the request");
                    ClientPursuitHints.receive(owner.player, roundTrip(h, Reply.CODEC, reply));
                    Path path = MeleePursuitPaths.find(mob, owner.player, null);
                    h.assertTrue(MeleePursuitPaths.reaches(mob, path, owner.player)
                                    && MeleePursuitPaths.searchStats(mob).searches() == 0,
                            "The server verified the client's directed route without starting an A* search");
                    mob.getNavigation().moveTo(path, 1D);
                    mob.setTarget(other.player);
                    h.assertFalse(ClientPursuitHints.admit(mob, other.player), "Changing target clears the previous extension");
                    mob.setTarget(owner.player);
                    h.assertFalse(ClientPursuitHints.admit(mob, owner.player), "Reacquiring the previous player outside cannot revive an old chase");
                    fresh.moveTo(owner.player.position());
                    h.assertTrue(ClientPursuitHints.admit(fresh, owner.player), "An outside zombie is admitted when it enters the sphere");
                }))).thenSucceed();
    }

    private static <T> T roundTrip(GameTestHelper h, StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try { codec.encode(buffer, value); return codec.decode(buffer); }
        finally { buffer.release(); }
    }

    @GameTest(template = "empty", batch = "late_client_pursuit", timeoutTicks = 400)
    public static void lateClientRouteCanReplaceAnAlreadyPendingDetour(GameTestHelper h) {
        Fixture f = new Fixture(h, true, 1);
        RealPlayer owner = f.players.getFirst();
        f.addPlayer(11, 5);
        List<Request> requests = owner.captureHints();
        Zombie mob = f.mobs.getFirst();
        long[] searchesBeforeReply = new long[1];
        Path[] verified = new Path[1];
        f.whenReady(() -> {
            mob.setTarget(owner.player);
            MeleePursuitPaths.find(mob, owner.player, null);
        }).thenWaitUntil(() -> h.assertTrue(!requests.isEmpty(), "Waiting for the targeted client's request"))
          .thenIdle(13).thenExecute(() -> {
              // The normal 12-tick client wait expired but its 40-tick network request is still valid.
              mob.setDeltaMovement(.1D, 0D, 0D);
              Path first = MeleePursuitPaths.find(mob, owner.player, null);
              mob.setDeltaMovement(0D, 0D, 0D);
              long searches = MeleePursuitPaths.searchStats(mob).searches();
              searchesBeforeReply[0] = searches;
              h.assertTrue(first == null && searches >= 2 && MeleePursuitPaths.pending(mob),
                      "The direct native query failed and the larger detour has been submitted");
              BlockPos start = mob.blockPosition();
              for (int y = 0; y < 3; y++) h.getLevel().setBlock(f.origin.offset(2, y, 0), Blocks.AIR.defaultBlockState(), 2);
              Request request = requests.getFirst();
              var walk = new PursuitDirections(request.goal(), Set.of(start), false,
                      pos -> pos.getZ() == start.getZ() && pos.getY() == start.getY());
              while (!walk.advance(64, Long.MAX_VALUE)) { }
              ClientPursuitHints.receive(owner.player, new Reply(request.id(), true,
                      List.of(new Trail(mob.getId(), start, walk.steps(start)))));
          }).thenWaitUntil(() -> {
              // Validating the reply has its own server-wide permit, even in the tick that submitted the detour.
              long deferred = PathSearchBudget.stats(h.getLevel().getServer()).deferred();
              verified[0] = MeleePursuitPaths.find(mob, owner.player, null);
              h.assertTrue(verified[0] != null || PathSearchBudget.stats(h.getLevel().getServer()).deferred() == deferred,
                      "Waiting for the server budget to admit the late reply");
          }).thenExecute(() -> {
              h.assertTrue(MeleePursuitPaths.completeRouteClear(mob, verified[0], owner.player)
                              && !MeleePursuitPaths.pending(mob) && MeleePursuitPaths.searchStats(mob).searches() == searchesBeforeReply[0],
                      "The late reply passes the live checks and releases the pending detour without another native search");
          }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "client_pursuit_obstacle", timeoutTicks = 600)
    public static void blockedClientRouteFallsBackToTheRealServerDetour(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        RealPlayer owner = f.players.getFirst();
        f.addPlayer(11, 5);
        List<Request> requests = owner.captureHints();
        Zombie mob = f.mobs.getFirst();
        f.whenReady(() -> {
            mob.setTarget(owner.player);
            MeleePursuitPaths.find(mob, owner.player, null);
        }).thenWaitUntil(() -> h.assertTrue(!requests.isEmpty(), "Waiting for the regular client task"))
                .thenExecute(() -> f.guard(() -> PathfindingTestSettings.runSynchronous(() -> {
                    Request request = requests.getFirst();
                    h.assertFalse(request.pursuers().getFirst().extended(), "The nearby zombie uses the shared sphere");
                    BlockPos start = mob.blockPosition();
                    var obsolete = new PursuitDirections(request.goal(), Set.of(start), false,
                            pos -> pos.getZ() == start.getZ() && pos.getY() == start.getY());
                    while (!obsolete.advance(64, Long.MAX_VALUE)) { }
                    ClientPursuitHints.receive(owner.player, new Reply(request.id(), true,
                            List.of(new Trail(mob.getId(), start, obsolete.steps(start)))));
                    Path result = MeleePursuitPaths.find(mob, owner.player, null);
                    h.assertTrue(MeleePursuitPaths.completeRouteClear(mob, result, owner.player)
                                    && MeleePursuitPaths.searchStats(mob).searches() > 0,
                            "A client route through a wall falls back to server A* and finds the real detour");
                    ClientPursuitHints.availability(owner.player, false);
                    mob.moveTo(owner.player.getX() - 33D, owner.player.getY(), owner.player.getZ(), 0F, 0F);
                    h.assertTrue(ClientPursuitHints.admit(mob, owner.player), "Opting out restores ordinary server routing");
                }))).thenSucceed();
    }

    @GameTest(template = "empty", batch = "client_pursuit")
    public static void sharedReverseSearchUsesASphereAndDirectedDrops(GameTestHelper h) {
        BlockPos goal = BlockPos.ZERO, edge = goal.east(30), high = goal.east().above(2);
        BlockPos outside = goal.east(24).above(19);
        var search = new PursuitDirections(goal, Set.of(edge, high, outside), false,
                p -> p.getZ() == 0 && (p.getY() == 0 || p.equals(high) || p.equals(outside)));
        while (!search.advance(64, Long.MAX_VALUE)) { }
        h.assertTrue(search.steps(edge).length == 30 && search.steps(outside).length == 0,
                "The normal search includes radius 30 and excludes a point outside its three-dimensional sphere");
        h.assertTrue(search.steps(high).length == 1, "A zombie can drop two blocks toward the player");
        var uphill = new PursuitDirections(high, Set.of(goal), false, p -> p.equals(high) || p.equals(goal));
        while (!uphill.advance(64, Long.MAX_VALUE)) { }
        h.assertTrue(uphill.steps(goal).length == 0, "Reversing the destination cannot turn that drop into a two-block jump");
        h.assertTrue(PursuitDirections.decode(edge, new byte[]{127}, goal, false).isEmpty(),
                "An invalid step cannot become a server route");
        BlockPos miner = goal.above(), start = goal.west(6);
        var ledge = new PursuitDirections(miner, Set.of(start), false,
                p -> p.getY() == 0 && p.getZ() == 0 && p.getX() < 0);
        while (!ledge.advance(8, Long.MAX_VALUE)) { }
        byte[] steps = ledge.steps(start);
        var approach = PursuitDirections.decode(start, steps, miner, false);
        h.assertTrue(steps.length == 5 && !approach.isEmpty() && approach.getLast().equals(goal.west()),
                "A player on a ledge yields a real adjacent floor as a candidate attack position");
        h.assertTrue(PursuitDirections.decode(start, java.util.Arrays.copyOf(steps, 4), miner, false).isEmpty(),
                "A trail ending two columns away is outside the candidate attack positions");
        int[] reads = {0};
        var successive = new PursuitDirections(goal, Set.of(goal.east(4)), false, p -> {
            reads[0]++;
            return p.getY() == goal.getY() && p.getZ() == goal.getZ() && p.getX() >= 0 && p.getX() <= 12;
        });
        while (!successive.advance(4, Long.MAX_VALUE)) { }
        int before = reads[0];
        successive.seek(Set.of(goal.east(2)));
        h.assertTrue(successive.advance(1, Long.MAX_VALUE) && successive.steps(goal.east(2)).length == 2 && reads[0] == before,
                "The second batch can answer from settled cells without rereading the same cave");
        successive.seek(Set.of(goal.east(12)));
        while (!successive.advance(4, Long.MAX_VALUE)) { }
        h.assertTrue(successive.steps(goal.east(12)).length == 12, "A later pursuer beyond the old frontier still obtains its full path");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "cave_discovery_stable_miss", timeoutTicks = 400)
    public static void unchangedHiddenPlayerSkipsOneProbeButBecomesVisibleImmediately(GameTestHelper h) {
        Fixture f = new Fixture(h, true, 1);
        Zombie mob = f.mobs.getFirst();
        var goal = f.goal(mob);
        long[] next = {0}, searches = {0};
        f.whenReady(() -> PathfindingTestSettings.runSynchronous(() -> {
            h.assertFalse(legacyCanUse(goal), "A sealed cave prevents initial acquisition");
            searches[0] = MeleePursuitPaths.searchStats(mob).searches();
            next[0] = CavePlayerDiscovery.probeStats(mob).nextProbeAt();
            h.assertTrue(searches[0] > 0 && MeleePursuitPaths.searchStats(mob).retryAt() < next[0],
                    "The ordinary failed-route cache expires before the next cave probe");
        })).thenWaitUntil(() -> h.assertTrue(h.getLevel().getGameTime() >= next[0], "Waiting for the next cave probe"))
                .thenExecute(() -> f.guard(() -> {
                    h.assertFalse(legacyCanUse(goal), "The stationary hidden player remains unreachable");
                    h.assertTrue(CavePlayerDiscovery.probeStats(mob).cacheReuses() == 1
                                    && MeleePursuitPaths.searchStats(mob).searches() == searches[0],
                            "A proven miss consumes no additional native search");
                    for (int y = 0; y <= 2; y++)
                        h.getLevel().setBlock(f.origin.offset(2, y, 0), Blocks.AIR.defaultBlockState(), 2);
                    h.assertTrue(legacyCanUse(goal), "Opening line of sight acquires the player in the same tick");
                })).thenSucceed();
    }

    @GameTest(template = "empty", batch = "cave_discovery_route", timeoutTicks = 400)
    public static void hiddenCavePlayerIsDiscoveredThroughACompleteRouteAndTheRouteIsReused(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        f.whenReady(() -> {
            Zombie mob = f.mobs.getFirst();
            ServerPlayer player = f.players.getFirst().player;
            h.assertTrue(CavePlayerDiscovery.underground(h.getLevel(), mob) && CavePlayerDiscovery.underground(h.getLevel(), player),
                    "Both sides of the opaque corner are actual covered cave candidates");
            h.assertFalse(SourceMonsterTargeting.canSee(mob, player, false), "The fresh cave zombie has never seen the player through the wall");
            var goal = f.goal(mob);
            long before = MeleePursuitPaths.searchStats(mob).searches();
            h.assertTrue(legacyCanUse(goal), "The installed player goal discovers an unseen player through a verified walking route");
            h.assertTrue(mob.getTarget() == null && mob.getNavigation().getPath() == null,
                    "A candidate query itself neither assigns aggro nor starts navigation");
            long searched = MeleePursuitPaths.searchStats(mob).searches();
            h.assertTrue(searched > before, "Discovery really performed a native route query");
            goal.start();
            h.assertTrue(mob.getTarget() == player, "The installed selector assigns the proven player on start");
            Path path = MeleePursuitPaths.find(mob, player, null);
            h.assertTrue(MeleePursuitPaths.completeRouteClear(mob, path, player), "The actual route reaches a physically attackable endpoint");
            h.assertTrue(MeleePursuitPaths.searchStats(mob).searches() == searched,
                    "The first pursuit entry reuses the discovery success without a second native search");
            boolean around = false;
            for (int index = 0; index < path.getNodeCount(); index++) around |= Math.abs(path.getNode(index).z - f.origin.getZ()) >= 4;
            h.assertTrue(around, "The real native path bends around the opaque divider");
            h.assertTrue(mob.getNavigation().getPath() == null, "Route proof alone still does not issue movement");
            goal.stop(); f.close(); h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "cave_discovery_sealed", timeoutTicks = 400)
    public static void cachedRouteNewlyBlockedBeyondSixNodesCannotDiscoverThePlayer(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        f.whenReady(() -> {
            Zombie mob = f.mobs.getFirst();
            ServerPlayer player = f.players.getFirst().player;
            Path warm = MeleePursuitPaths.find(mob, player, null);
            h.assertTrue(MeleePursuitPaths.completeRouteClear(mob, warm, player), "The original hidden cave has a real complete walking route");
            boolean distant = false;
            for (int index = 7; index < warm.getNodeCount(); index++) distant |= warm.getNode(index).x == f.origin.getX() + 8;
            h.assertTrue(distant, "The newly sealed cross-section is beyond the next six cached nodes");
            f.crossWall(8, -8, 8);
            long warmQueries = MeleePursuitPaths.searchStats(mob).searches();
            var goal = f.goal(mob);
            h.assertFalse(legacyCanUse(goal), "Whole-route validation rejects a cached success after a distant wall is placed");
            h.assertTrue(mob.getTarget() == null && mob.getNavigation().getPath() == null,
                    "A newly sealed route never assigns or moves toward the unseen player");
            h.assertTrue(MeleePursuitPaths.searchStats(mob).searches() == warmQueries,
                    "This rejection exercises the successful cache rather than hiding the stale-path case behind a fresh search");
            Path failed = MeleePursuitPaths.find(mob, player, null);
            h.assertFalse(MeleePursuitPaths.reaches(mob, failed, player), "A fresh native query confirms the completely sealed cave has no route");
            long failedQueries = MeleePursuitPaths.searchStats(mob).searches();
            for (int call = 0; call < 30; call++) h.assertFalse(legacyCanUse(goal), "Repeated idle goal callbacks cannot acquire the sealed player");
            MeleePursuitPaths.find(mob, player, null);
            h.assertTrue(MeleePursuitPaths.searchStats(mob).searches() == failedQueries,
                    "The discovery cooldown and shared negative cache prevent repeated native searches");
            h.assertTrue(mob.getTarget() == null, "All rejected discovery callbacks leave the real target field empty");
            f.close(); h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "cave_discovery_rotation", timeoutTicks = 640)
    public static void anUnreachableNearestPlayerDoesNotPermanentlyHideTheNextReachablePlayer(GameTestHelper h) {
        Fixture f = new Fixture(h, true, 1);
        f.players.getFirst().player.moveTo(f.origin.getX() + 3.5D, f.origin.getY(), f.origin.getZ() + .5D);
        RealPlayer reachable = f.addPlayer(0, 6);
        f.sideWall(2, -4, 0);
        Zombie mob = f.mobs.getFirst();
        var goal = f.goal(mob);
        long[] due = {Long.MAX_VALUE};
        f.whenReady(() -> {
            h.assertFalse(SourceMonsterTargeting.canSee(mob, reachable.player, false), "The farther reachable player is also genuinely hidden by a corner");
            h.assertFalse(goal.canUse(), "The first discovery enqueues the nearest, sealed player");
            h.assertTrue(CavePlayerDiscovery.probeStats(mob).lastCandidateId() == f.players.getFirst().player.getId(),
                    "The first actual probe chose the geometrically nearest player");
            due[0] = CavePlayerDiscovery.probeStats(mob).nextProbeAt();
        }).thenWaitUntil(() -> {
            h.assertTrue(h.getLevel().getGameTime() >= due[0] && CavePlayerDiscovery.probeStats(h.getLevel()).probesThisTick() == 0,
                    "The second probe respects the per-mob cooldown and has an available server tick");
        }).thenWaitUntil(() -> h.assertTrue(goal.canUse(), "The next due request rotates to and verifies the reachable hidden player"))
        .thenExecute(() -> f.guard(() -> {
            h.assertTrue(CavePlayerDiscovery.probeStats(mob).lastCandidateId() == reachable.player.getId(),
                    "The blocked nearest candidate does not monopolize later probes");
            goal.start();
            h.assertTrue(mob.getTarget() == reachable.player, "Only the player with the complete route becomes the actual target");
            goal.stop(); f.close();
        })).thenSucceed();
    }

    @GameTest(template = "empty", batch = "cave_discovery_budget", timeoutTicks = 640)
    public static void serverProbeLimitDefersCrowdedMobsFairlyAndDoesNotLimitVisibleTargets(GameTestHelper h) {
        Fixture f = new Fixture(h, true, 24);
        Zombie tail = f.mobs.getLast();
        tail.moveTo(f.origin.getX() + 5.5D, f.origin.getY(), f.origin.getZ() + 6.5D);
        f.sideWall(2, 3, 8);
        RealPlayer visible = f.addPlayer(0, 3);
        visible.player.setGameMode(GameType.SPECTATOR);
        Zombie control = f.addMob(0, 0);
        f.whenReady(() -> {
            var initial = CavePlayerDiscovery.probeStats(h.getLevel());
            // Exercise the cave quota independently of the general millisecond-based AI budget.
            PathfindingTestSettings.runSynchronous(() -> {
                for (Zombie mob : f.mobs) h.assertFalse(legacyCanUse(f.goal(mob)), "The first crowded tick cannot skip sealed routes or the exhausted probe budget");
            });
            var first = CavePlayerDiscovery.probeStats(h.getLevel());
            h.assertTrue(first.probes() - initial.probes() == 2 && first.probesThisTick() == 2 && first.peakProbesPerTick() <= 2,
                    "The server performs at most two actual hidden-discovery searches in one tick");
            h.assertTrue(first.budgetDeferrals() - initial.budgetDeferrals() >= f.mobs.size() - 2,
                    "Other idle mobs receive explicit short budget deferrals");
            h.assertTrue(MeleePursuitPaths.searchStats(tail).searches() == 0 && MeleePursuitPaths.searchStats(tail).failures() == 0,
                    "Budget refusal neither searches nor records an unreachable result for the reachable queue tail");
            visible.player.setGameMode(GameType.SURVIVAL);
            try {
                h.assertTrue(h.getLevel().getEntitiesOfClass(Player.class, control.getBoundingBox().inflate(24D, 6D, 24D),
                        entity -> entity == visible.player).contains(visible.player), "The visible positive control was indexed before the same-tick budget assertion");
                var goal = f.goal(control);
                h.assertTrue(legacyCanUse(goal), "Actual sight acquires a visible player even after the hidden-search permits are exhausted");
                goal.start();
                h.assertTrue(control.getTarget() == visible.player, "The visible positive control uses the installed selector");
                h.assertTrue(CavePlayerDiscovery.probeStats(h.getLevel()).probes() == first.probes(), "Visible acquisition consumes no hidden-discovery search");
                goal.stop();
            } finally { control.discard(); visible.close(); }
        }).thenWaitUntil(() -> {
            f.guard(() -> {
                for (Zombie mob : f.mobs) {
                    if (mob.isRemoved() || mob.getTarget() != null) continue;
                    var goal = f.goal(mob);
                    if (!legacyCanUse(goal)) continue;
                    goal.start();
                    h.assertTrue(mob == tail && mob.getTarget() == f.players.getFirst().player,
                            "Only the hidden queue tail has a real complete route through its side of the cave");
                    h.assertTrue(CavePlayerDiscovery.probeStats(h.getLevel()).peakProbesPerTick() <= 2,
                            "The fair retry queue never exceeds the server's two-probe limit");
                    return;
                }
            });
            h.assertTrue(tail.getTarget() == f.players.getFirst().player, "The deferred reachable queue tail eventually receives a probe despite fixed iteration order");
        }).thenExecute(f::close).thenSucceed();
    }

    @GameTest(template = "empty", batch = "four_mining_caves", timeoutTicks = 1000)
    public static void fourCavesShareWorkAndOnlyTheMinedWallReopens(GameTestHelper h) {
        List<Fixture> caves = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Fixture f = new Fixture(h, true, 2);
            f.mobs.getLast().moveTo(f.origin.getX() + .5, f.origin.getY(), f.origin.getZ() - .5);
            caves.add(f);
        }
        Fixture mined = caves.getFirst();
        int[] found = {0};
        long[] remoteRevisions = new long[4];
        mined.whenReady(() -> {
            for (Fixture f : caves) for (Zombie zombie : f.mobs) {
                h.assertTrue(CavePlayerDiscovery.find(zombie) == null, "Discovery enqueues without a synchronous search");
                h.assertTrue(MeleePursuitPaths.searchStats(zombie).searches() == 0, "No full A* ran on the caller");
            }
        }).thenWaitUntil(() -> {
            for (Fixture f : caves) {
                for (Zombie zombie : f.mobs) h.assertTrue(CavePlayerDiscovery.find(zombie) == null, "The wall seals the cave");
                var stats = CaveSearchScheduler.stats(f.players.getFirst().player);
                h.assertTrue(stats.slices() > 1 && stats.queued() == 0, "Each player's shared search progresses over multiple slices");
            }
        }).thenExecute(() -> {
            for (int i = 0; i < caves.size(); i++) remoteRevisions[i] = CaveSearchScheduler.stats(caves.get(i).players.getFirst().player).revisions();
            for (int y = 0; y <= 2; y++) h.getLevel().setBlock(mined.origin.offset(2, y, 3), Blocks.AIR.defaultBlockState(), 2);
            h.assertTrue(CaveSearchScheduler.stats(mined.players.getFirst().player).revisions() == remoteRevisions[0] + 1,
                    "Opening three adjacent blocks coalesces into one local revision");
        }).thenWaitUntil(() -> {
            for (Zombie mob : mined.mobs) {
                if (mob.getTarget() != null) continue;
                var player = CavePlayerDiscovery.find(mob);
                if (player == null) continue;
                mob.setTarget(player);
                Path path = MeleePursuitPaths.find(mob, player, null);
                h.assertTrue(MeleePursuitPaths.completeRouteClear(mob, path, player)
                        && MeleePursuitPaths.searchStats(mob).searches() == 0, "Each zombie reuses its verified route through the new opening");
                found[0]++;
            }
            h.assertTrue(found[0] == 2, "Both members of the group find the off-axis opening without direct sight");
        }).thenExecute(() -> {
            for (int i = 1; i < caves.size(); i++) h.assertTrue(
                    CaveSearchScheduler.stats(caves.get(i).players.getFirst().player).revisions() == remoteRevisions[i],
                    "Mining in this cave never invalidates another player's map");
            h.assertTrue(CaveSearchScheduler.stats(mined.players.getFirst().player).rebuilds() == 0, "An opening repairs the tree in place");
            h.assertTrue(CaveSearchScheduler.stats(mined.players.getFirst().player).sharedRoutes() >= 2,
                    "Both mobs used the shared reverse tree without an individual A* through the same cave");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "hostile_ai_radius", timeoutTicks = 400)
    public static void distantAiSleepsAndResumesWhileOrdinaryEntityTicksContinue(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        Zombie mob = f.mobs.getFirst();
        ServerPlayer player = f.players.getFirst().player;
        AtomicInteger aiTicks = new AtomicInteger();
        int[] initial = new int[2];
        f.whenReady(() -> {
            mob.targetSelector.removeAllGoals(goal -> true);
            mob.goalSelector.removeAllGoals(goal -> true);
            mob.goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.Goal() {
                @Override public boolean canUse() { return true; }
                @Override public boolean requiresUpdateEveryTick() { return true; }
                @Override public void tick() { aiTicks.incrementAndGet(); }
            });
            mob.setNoAi(false);
            player.moveTo(mob.getX(), mob.getY() + 25, mob.getZ(), 0, 0);
            h.assertFalse(HostileAiRange.sleeping(mob), "The cube includes the face exactly 25 blocks away");
        }).thenWaitUntil(() -> h.assertTrue(aiTicks.get() > 0, "The actual goal selector runs on the boundary"))
                .thenExecute(() -> {
                    player.moveTo(mob.getX(), mob.getY() + 26, mob.getZ(), 0, 0);
                    h.assertTrue(HostileAiRange.sleeping(mob), "The zombie uses distant AI just outside the cube");
                    initial[0] = aiTicks.get(); initial[1] = mob.tickCount;
                    mob.igniteForSeconds(5);
                }).thenIdle(6).thenExecute(() -> {
                    h.assertTrue(aiTicks.get() == initial[0] && mob.tickCount > initial[1] && mob.getRemainingFireTicks() < 100,
                            "Goal ticks stop while ordinary entity time and fire continue");
                    var tag = new net.minecraft.nbt.CompoundTag(); mob.saveWithoutId(tag);
                    h.assertFalse(tag.getBoolean("NoAI"), "Sleeping is never persisted as NoAI");
                    var brute = EntityType.PIGLIN_BRUTE.create(h.getLevel());
                    brute.moveTo(mob.position());
                    h.assertTrue(HostileAiRange.sleeping(brute), "An idle brain-based hostile sleeps");
                    brute.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET, player);
                    h.assertTrue(HostileAiRange.sleeping(brute), "A distant brain target keeps pursuit but does not wake unrelated AI");
                    var cow = EntityType.COW.create(h.getLevel());
                    cow.moveTo(mob.position());
                    h.assertFalse(HostileAiRange.sleeping(cow), "A passive animal keeps its normal AI");
                    mob.setTarget(player);
                }).thenIdle(12).thenExecute(() -> h.assertTrue(aiTicks.get() == initial[0], "A distant player target does not run unrelated goals"))
                .thenExecute(() -> {
                    mob.setTarget(null);
                    var other = f.addPlayer(0, 1);
                    h.assertFalse(HostileAiRange.sleeping(mob), "A second nearby player wakes the same zombie");
                }).thenWaitUntil(() -> h.assertTrue(aiTicks.get() > initial[0], "Normal goals resume when a second player enters"))
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "hostile_cube_corner", timeoutTicks = 250)
    public static void shortRangeHostileAcquiresAPlayerAtTheCubeCorner(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        Zombie mob = f.mobs.getFirst();
        ServerPlayer player = f.players.getFirst().player;
        f.whenReady(() -> {
            double x = mob.getX(), y = 210, z = mob.getZ();
            mob.moveTo(x, y, z);
            for (int dx : new int[]{-25, 25}) for (int dy : new int[]{-25, 25}) for (int dz : new int[]{-25, 25}) {
                player.moveTo(x + dx, y + dy, z + dz);
                h.assertTrue(HostileAiRange.inside(mob, player) && !HostileAiRange.sleeping(mob), "All eight corners are active");
            }
            for (var outside : List.of(new net.minecraft.world.phys.Vec3(25.01,0,0),
                    new net.minecraft.world.phys.Vec3(0,-25.01,0), new net.minecraft.world.phys.Vec3(0,0,25.01))) {
                player.moveTo(mob.position().add(outside));
                h.assertTrue(HostileAiRange.sleeping(mob), "Crossing any single face activates distant pursuit");
            }
            player.connection.teleport(x + 25, y + 25, z + 25, 0, 0);
            mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(12);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mob.setNoAi(false);
        }).thenWaitUntil(() -> h.assertTrue(mob.getTarget() == player,
                "An actual zombie can acquire the corner player despite its short native follow range")).thenSucceed();
    }

    @GameTest(template = "empty", batch = "hostile_distant_route", timeoutTicks = 400)
    public static void farZombieUsesOnlyOneRoutePulseAndWalksBetweenPulses(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        Zombie mob = f.mobs.getFirst();
        ServerPlayer player = f.players.getFirst().player;
        double[] startX = new double[1];
        f.whenReady(() -> {
            for (int x = 0; x <= 32; x++) for (int z = -1; z <= 1; z++)
                for (int y = -1; y <= 3; y++) h.getLevel().setBlock(f.origin.offset(x, y, z),
                        (y == -1 ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState(), 2);
            mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(70);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            player.connection.teleport(f.origin.getX() + 29.5, f.origin.getY(), f.origin.getZ() + .5, 0, 0);
            mob.targetSelector.removeAllGoals(goal -> true);
            mob.goalSelector.removeAllGoals(goal -> true);
            mob.setNoAi(false);
            mob.setNoGravity(false);
            mob.setDeltaMovement(0D, -.08D, 0D);
            mob.setOnGround(true);
            mob.setPersistenceRequired();
        }).thenWaitUntil(() -> h.assertTrue(mob.getTarget() == player && !mob.getNavigation().isDone(),
                "A real survival player 29 blocks away must receive a route: position=" + mob.position()
                        + ", player=" + player.position() + ", age=" + mob.tickCount + ", ground=" + mob.onGround()
                        + ", target=" + (mob.getTarget() == player) + ", path=" + mob.getNavigation().getPath()))
        .thenExecute(() -> {
            mob.getNavigation().stop();
            mob.getNavigation().recomputePath();
            h.assertTrue(mob.getNavigation().isDone(), "A terrain notification cannot start another A* between pulses");
        }).thenIdle(55).thenExecute(() -> {
            h.assertTrue(mob.getNavigation().isDone(), "No route search in the intervening 55 ticks");
        }).thenWaitUntil(() -> h.assertTrue(!mob.getNavigation().isDone(), "The next distant pulse installed a fresh path"))
        .thenExecute(() -> {
            startX[0] = mob.getX();
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.23);
        }).thenWaitUntil(() -> h.assertTrue(mob.getX() > startX[0] + .4 && HostileAiRange.sleeping(mob),
                "The mob physically follows the path between pulses while still outside 25")).thenSucceed();
    }

    @GameTest(template = "empty", batch = "distant_hidden_retry", timeoutTicks = 1100)
    public static void sealedDistantPathsBackOffAndAHiddenDetourRestoresNormalPulses(GameTestHelper h) {
        Fixture f = new Fixture(h, true, 1);
        Zombie mob = f.mobs.getFirst();
        ServerPlayer player = f.players.getFirst().player;
        DistantPursuit pursuit = new DistantPursuit(mob);
        List<Integer> searched = new ArrayList<>();
        AtomicInteger pulse = new AtomicInteger();
        f.whenReady(() -> prepareDistantTunnel(f)).thenExecuteFor(14 * DistantPursuit.INTERVAL, () -> {
            if (Math.floorMod(h.getLevel().getGameTime() + mob.getId(), DistantPursuit.INTERVAL) != 0) return;
            int index = pulse.getAndIncrement();
            if (index == 11) {
                for (int y = 0; y < 3; y++) h.getLevel().setBlock(f.origin.offset(2, y, 3), Blocks.AIR.defaultBlockState(), 2);
                h.assertFalse(mob.hasLineOfSight(player), "A side opening makes the hidden route possible without sight");
            }
            if (index == 12) {
                mob.getNavigation().stop();
                f.crossWall(2, 3, 3);
            }
            if (distantSearch(f, pursuit)) searched.add(index);
            if (index == 11) h.assertTrue(mob.getTarget() == player && !mob.getNavigation().isDone(),
                    "A complete hidden detour restores pursuit");
        }).thenExecute(() -> h.assertTrue(searched.equals(List.of(0, 1, 3, 7, 11, 12, 13)),
                "Route attempts wait 3, 6, 12, 12 seconds and reset after success: " + searched)).thenSucceed();
    }

    @GameTest(template = "empty", batch = "distant_retry_sight", timeoutTicks = 600)
    public static void aNewPlayerAndRestoredSightEachBypassHiddenBackoff(GameTestHelper h) {
        Fixture f = new Fixture(h, true, 1);
        Zombie mob = f.mobs.getFirst();
        DistantPursuit pursuit = new DistantPursuit(mob);
        AtomicInteger pulse = new AtomicInteger();
        f.whenReady(() -> prepareDistantTunnel(f)).thenExecuteFor(5 * DistantPursuit.INTERVAL, () -> {
            if (Math.floorMod(h.getLevel().getGameTime() + mob.getId(), DistantPursuit.INTERVAL) != 0) return;
            int index = pulse.getAndIncrement();
            if (index == 2) f.addPlayer(27, 0);
            if (index == 4) {
                for (int y = 0; y < 3; y++) h.getLevel().setBlock(f.origin.offset(2, y, 0), Blocks.AIR.defaultBlockState(), 2);
            }
            h.assertTrue(distantSearch(f, pursuit), "New players and newly visible players need no extra wait: " + index);
        }).thenExecute(() -> h.assertTrue(mob.getTarget() == f.players.getLast().player && !mob.getNavigation().isDone(),
                "The nearer player is acquired on the first visible pulse")).thenSucceed();
    }

    private static void prepareDistantTunnel(Fixture f) {
        for (int x = 12; x <= 31; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 3; y++)
            f.h.getLevel().setBlock(f.origin.offset(x, y, z), (y == -1 ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState(), 2);
        f.mobs.getFirst().getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(70);
        f.players.getFirst().player.connection.teleport(f.origin.getX() + 29.5, f.origin.getY(), f.origin.getZ() + .5, 0, 0);
    }

    // Drive the real navigation on a stationary NoAI fixture. Count grants only during this call.
    private static boolean distantSearch(Fixture f, DistantPursuit pursuit) {
        Zombie mob = f.mobs.getFirst();
        mob.setOnGround(true);
        var server = f.h.getLevel().getServer();
        long before = PathSearchBudget.stats(server).granted();
        pursuit.tick(mob);
        return PathSearchBudget.stats(server).granted() > before;
    }

    @GameTest(template = "empty", batch = "hostile_idle_timer", timeoutTicks = 400)
    public static void playerAggroRestartsPersistedFiveMinuteGrace(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        Zombie mob = f.mobs.getFirst();
        ServerPlayer player = f.players.getFirst().player;
        String key = "mite_hostile_idle_deadline";
        long[] deadline = new long[1];
        f.whenReady(() -> {
            long remaining = mob.getPersistentData().getLong(key) - h.getLevel().getGameTime();
            h.assertTrue(remaining > 5900 && remaining <= 6000, "A new idle monster starts a five-minute deadline");
            mob.getPersistentData().putLong(key, h.getLevel().getGameTime() + 1);
            mob.setTarget(player);
        }).thenIdle(3).thenExecute(() -> {
            h.assertTrue(mob.isAlive() && !mob.getPersistentData().contains(key), "Player aggro cancelled the old deadline");
            mob.setTarget(null);
            deadline[0] = h.getLevel().getGameTime();
        }).thenIdle(3).thenExecute(() -> {
            long grace = mob.getPersistentData().getLong(key) - deadline[0];
            h.assertTrue(grace >= 6000 && grace <= 6002, "Lost aggro starts a new full grace");
            mob.getPersistentData().putLong(key, h.getLevel().getGameTime() + 6);
            var saved = mob.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            mob.discard();
            Zombie reloaded = EntityType.ZOMBIE.create(h.getLevel());
            reloaded.load(saved);
            h.getLevel().addFreshEntity(reloaded);
            f.mobs.add(reloaded);
            h.assertTrue(reloaded.getPersistentData().getLong(key) - h.getLevel().getGameTime() == 6,
                    "Reload preserved the original deadline");
        }).thenIdle(8).thenExecute(() -> h.assertTrue(f.mobs.getLast().isRemoved(), "Idle monster discarded after reload")).thenSucceed();
    }

    @GameTest(template = "empty", batch = "hostile_jockey_cleanup", timeoutTicks = 200)
    public static void expiredRidersRemoveWildMountsAndPreserveProtectedEntities(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 0);
        f.whenReady(() -> {
            String key = "mite_hostile_idle_deadline";
            var bat = f.placeMob(EntityType.BAT, 2, 2);
            var horse = f.placeMob(io.github.ningmeng123.mite.registry.DesertArms.SKELETON_HORSE_JOCKEY.get(), 3, 2);
            horse.setTamed(true);
            var owned = f.placeMob(EntityType.HORSE, 4, 2);
            owned.setTamed(true);
            var named = f.placeMob(EntityType.ZOMBIE, 2, 3);
            named.setCustomName(net.minecraft.network.chat.Component.literal("Keep"));
            var cow = f.placeMob(EntityType.COW, 3, 3);
            var boss = f.placeMob(EntityType.WITHER, 4, 3);
            long deadline = h.getLevel().getGameTime() + 3;
            var riders = new ArrayList<net.minecraft.world.entity.Mob>();
            for (var mount : List.of(bat, horse, owned)) {
                var rider = f.placeMob(EntityType.SKELETON, 2, 2);
                h.assertTrue(rider.startRiding(mount, true), "Rider attached to the expected mount");
                rider.getPersistentData().putLong(key, deadline);
                riders.add(rider);
            }
            named.getPersistentData().putLong(key, deadline);
            boss.getPersistentData().putLong(key, deadline);
            h.succeedWhen(() -> {
                h.assertTrue(h.getLevel().getGameTime() >= deadline, "Waiting for the idle deadline");
                for (var rider : riders) {
                    h.assertTrue(rider.isRemoved(), "Expired rider still present: vehicle=" + rider.getVehicle()
                            + ", tick=" + rider.tickCount + ", hp=" + rider.getHealth() + ", target=" + rider.getTarget()
                            + ", name=" + rider.getCustomName() + ", idleDeadline=" + rider.getPersistentData().getLong(key)
                            + ", now=" + h.getLevel().getGameTime());
                }
                h.assertTrue(bat.isRemoved() && horse.isRemoved(), "Bat and naturally rideable skeleton horse removed with rider");
                h.assertTrue(owned.isAlive() && named.isAlive() && boss.isAlive(), "Tamed horse, named monster and boss preserved");
                h.assertTrue(cow.isAlive() && !cow.getPersistentData().contains(key), "Ordinary livestock never acquired a timer");
            });
        });
    }

    @GameTest(template = "empty", batch = "hostile_idle_boss_tag", timeoutTicks = 160)
    public static void installedBossTypesAreProtectedFromIdleDespawn(GameTestHelper h) {
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath("mite", "idle_despawn_exempt"));
        h.assertTrue(EntityType.WITHER.is(tag) && EntityType.ENDER_DRAGON.is(tag), "The common boss tag is included");
        if (net.neoforged.fml.ModList.get().isLoaded("modern_ite")) {
            for (String id : List.of("zombie_boss", "zombie_elite_lord", "undying_zombie_emperor",
                    "skeleton_elite_lord", "witch_lord", "time_lord", "annihilation_skeleton")) {
                var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(
                        ResourceLocation.fromNamespaceAndPath("modern_ite", id)).orElseThrow();
                h.assertTrue(type.is(tag), "Installed boss must be exempt: " + id);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "cave_sliced_detour", timeoutTicks = 700)
    public static void optimisticAirRouteFallsBackToSlicedWalkingAroundAPit(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        Zombie mob = f.mobs.getFirst();
        ServerPlayer player = f.players.getFirst().player;
        f.whenReady(() -> {
            for (int x = 5; x <= 7; x++) for (int z = -7; z < 6; z++)
                for (int y = -4; y < 0; y++)
                    h.getLevel().setBlock(f.origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            h.assertTrue(CavePlayerDiscovery.find(mob) == null, "The hidden target starts a sliced request");
        }).thenWaitUntil(() -> {
            h.assertTrue(CavePlayerDiscovery.find(mob) == player, "A real, supported detour is eventually verified");
        }).thenExecute(() -> {
            mob.setTarget(player);
            Path route = MeleePursuitPaths.find(mob, player, null);
            h.assertTrue(MeleePursuitPaths.completeRouteClear(mob, route, player)
                    && MeleePursuitPaths.searchStats(mob).searches() == 0, "Acquisition installs the verified walk without running synchronous A*");
            boolean bridge = false;
            for (int i = 0; i < route.getNodeCount(); i++) {
                var pos = route.getNode(i).asBlockPos();
                if (pos.getX() == f.origin.getX() + 6 && pos.getZ() >= f.origin.getZ() + 6) bridge = true;
            }
            h.assertTrue(bridge && CaveSearchScheduler.stats(player).individualSearches() > 0,
                    "The mob-specific incremental search crosses the bridge instead of walking through air");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "cave_stale_delivery", timeoutTicks = 500)
    public static void aWallPlacedBetweenSearchAndDeliveryRejectsTheOldRoute(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        Zombie mob = f.mobs.getFirst();
        ServerPlayer player = f.players.getFirst().player;
        f.whenReady(() -> h.assertTrue(CavePlayerDiscovery.find(mob) == null, "Start the hidden-route probe"))
                .thenWaitUntil(() -> h.assertTrue(CaveSearchScheduler.stats(player).sharedRoutes() > 0,
                        "The shared route is complete but has not been delivered to the goal"))
                .thenExecute(() -> {
                    f.crossWall(8, -8, 8);
                    h.assertTrue(CavePlayerDiscovery.find(mob) == null && mob.getTarget() == null,
                            "A new wall invalidates even a completed route in the same tick");
                }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "melee_review_jitter", timeoutTicks = 400)
    public static void pursuitCallersShareOneRandomFourToTenTickDeadline(GameTestHelper h) {
        Fixture f = new Fixture(h, false, 1);
        Zombie mob = f.mobs.getFirst();
        Set<Integer> intervals = new java.util.HashSet<>();
        long[] due = {Long.MIN_VALUE};
        f.whenReady(() -> mob.setTarget(f.players.getFirst().player)).thenExecuteFor(80, () -> {
            long now = h.getLevel().getGameTime();
            int remaining = MeleePursuitPaths.normalReplanDelay(mob);
            if (now >= due[0]) {
                h.assertTrue(remaining >= 4 && remaining <= 10, "A new normal review is scheduled four to ten ticks away");
                intervals.add(remaining);
                due[0] = now + remaining;
            }
            h.assertTrue(now + remaining == due[0] && MeleePursuitPaths.normalReplanDelay(mob) == remaining,
                    "Polling from multiple goals preserves the same deadline");
        }).thenExecute(() -> h.assertTrue(intervals.size() > 1, "Successive reviews are staggered")).thenSucceed();
    }

    // These fixtures exercise the explicitly disabled search budget and its synchronous cache.
    private static boolean legacyCanUse(SourceMonsterTargeting.Nearest goal) {
        return PathfindingTestSettings.synchronousResult(goal::canUse);
    }

    private static final class RealPlayer implements AutoCloseable {
        final ServerPlayer player;
        final EmbeddedChannel channel;
        boolean closed;
        RealPlayer(GameTestHelper h) {
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mite-cave"), false);
            player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
            var connection = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(connection);
            h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        }
        List<Request> captureHints() {
            var requests = new ArrayList<Request>();
            var cookie = CommonListenerCookie.createInitial(player.getGameProfile(), false);
            new ServerGamePacketListenerImpl(player.server, channel.pipeline().get(Connection.class), player, cookie) {
                @Override public boolean hasChannel(ResourceLocation id) {
                    return Request.TYPE.id().equals(id) || Reply.TYPE.id().equals(id);
                }
                @Override public void send(Packet<?> packet) {
                    if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof Request hint)
                        requests.add(hint);
                }
            };
            ClientPursuitHints.availability(player, true);
            return requests;
        }
        @Override public void close() {
            if (closed) return;
            closed = true; player.server.getPlayerList().remove(player); channel.finishAndReleaseAll();
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;
        final BlockPos origin;
        final List<Zombie> mobs = new ArrayList<>();
        final List<net.minecraft.world.entity.Mob> spawned = new ArrayList<>();
        final List<RealPlayer> players = new ArrayList<>();
        final List<ChunkPos> chunks = new ArrayList<>();
        final int ticketKey;
        boolean closed;
        Fixture(GameTestHelper h, boolean sealed, int mobCount) {
            this.h = h; ticketKey = IDS.incrementAndGet();
            origin = new BlockPos(1_620_002 + ticketKey * 128, h.absolutePos(BlockPos.ZERO).getY() + 12, 1_620_008);
            for (int x = -4; x <= 12; x++) for (int z = -8; z <= 8; z++) for (int y = -1; y <= 7; y++) {
                boolean boundary = y == -1 || y == 7 || x == -4 || x == 12 || z == -8 || z == 8;
                h.getLevel().setBlock(origin.offset(x, y, z), (boundary ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState(), 2);
            }
            crossWall(2, sealed ? -8 : -3, sealed ? 8 : 3);
            for (int index = 0; index < mobCount; index++) addMob(0, 0);
            addPlayer(10, 0);
            ChunkPos low = new ChunkPos(origin.offset(-4, 0, -8)), high = new ChunkPos(origin.offset(12, 0, 8));
            for (int x = low.x; x <= high.x; x++) for (int z = low.z; z <= high.z; z++) {
                ChunkPos chunk = new ChunkPos(x, z); chunks.add(chunk);
                h.getLevel().getChunkSource().addRegionTicket(TICKET, chunk, 2, ticketKey);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                    h.getLevel().getChunk(x + dx, z + dz, ChunkStatus.FULL, true);
            }
            h.testInfo.addListener(new GameTestListener() {
                @Override public void testStructureLoaded(GameTestInfo info) {}
                @Override public void testAddedForRerun(GameTestInfo original, GameTestInfo rerun, GameTestRunner runner) {}
                @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
                @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
            });
        }
        <T extends net.minecraft.world.entity.Mob> T placeMob(EntityType<T> type, int x, int z) {
            T mob = type.create(h.getLevel());
            mob.moveTo(origin.getX() + x + .5D, origin.getY(), origin.getZ() + z + .5D);
            mob.setNoAi(true); mob.setNoGravity(true); mob.setOnGround(true);
            // Test actors are explicit spawns. Addons can reject unclassified automatic spawns.
            ((io.github.ningmeng123.mite.mixin.MobSpawnTypeAccessor)mob).mite$setSpawnType(net.minecraft.world.entity.MobSpawnType.SPAWN_EGG);
            h.assertTrue(h.getLevel().addFreshEntity(mob), "The test actor was admitted: " + type);
            spawned.add(mob);
            return mob;
        }
        Zombie addMob(int x, int z) {
            Zombie mob = placeMob(EntityType.ZOMBIE, x, z);
            mob.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            mobs.add(mob);
            return mob;
        }
        RealPlayer addPlayer(int x, int z) {
            RealPlayer fixture = new RealPlayer(h);
            fixture.player.moveTo(origin.getX() + x + .5D, origin.getY(), origin.getZ() + z + .5D);
            players.add(fixture); return fixture;
        }
        void crossWall(int x, int minZ, int maxZ) {
            for (int z = minZ; z <= maxZ; z++) for (int y = 0; y <= 6; y++)
                h.getLevel().setBlock(origin.offset(x, y, z), Blocks.BEDROCK.defaultBlockState(), 2);
        }
        void sideWall(int z, int minX, int maxX) {
            for (int x = minX; x <= maxX; x++) for (int y = 0; y <= 6; y++)
                h.getLevel().setBlock(origin.offset(x, y, z), Blocks.BEDROCK.defaultBlockState(), 2);
        }
        SourceMonsterTargeting.Nearest goal(Zombie mob) {
            return mob.targetSelector.getAvailableGoals().stream().map(wrapped -> wrapped.getGoal())
                    .filter(SourceMonsterTargeting.Nearest.class::isInstance).map(SourceMonsterTargeting.Nearest.class::cast)
                    .filter(goal -> goal.targetType() == Player.class).findFirst().orElseThrow();
        }
        GameTestSequence whenReady(Runnable action) {
            return h.startSequence().thenWaitUntil(() -> {
                for (int count = 0; count < 128 && h.getLevel().getChunkSource().pollTask(); count++) {}
                h.assertTrue(chunks.stream().allMatch(chunk -> h.getLevel().getChunkSource().getChunkNow(chunk.x, chunk.z) != null),
                        "All cave chunks are visible to PathNavigationRegion");
                h.assertTrue(chunks.stream().allMatch(chunk -> h.getLevel().isPositionEntityTicking(chunk.getWorldPosition())),
                        "All cave chunks reach native ticking status before terrain changes and path-cache invalidation are tested");
                h.assertTrue(mobs.stream().allMatch(mob -> h.getLevel().getEntity(mob.getUUID()) == mob), "All actual cave mobs are indexed");
                h.assertTrue(players.stream().filter(player -> !player.closed).allMatch(player -> h.getLevel().getEntitiesOfClass(Player.class,
                                player.player.getBoundingBox().inflate(1D), entity -> entity == player.player).contains(player.player)),
                        "Native player queries actually see every registered survival player");
                h.assertTrue(CavePlayerDiscovery.probeStats(h.getLevel()).probesThisTick() == 0, "Each scenario begins in a fresh hidden-probe budget tick");
            }).thenExecute(() -> guard(action));
        }
        void guard(Runnable action) {
            if (closed) return;
            try { action.run(); } catch (RuntimeException | Error failure) { close(); throw failure; }
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            mobs.forEach(mob -> { mob.getNavigation().stop(); mob.discard(); });
            spawned.forEach(entity -> { if (!entity.isRemoved()) entity.discard(); });
            players.forEach(RealPlayer::close);
            for (ChunkPos chunk : chunks) h.getLevel().getChunkSource().removeRegionTicket(TICKET, chunk, 2, ticketKey);
        }
    }
}
