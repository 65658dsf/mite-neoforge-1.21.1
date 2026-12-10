package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.config.MiteConfig;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Main-thread pursuit checkpoints; only the engine's native A* bookkeeping runs on a worker. @author NingMeng123 */
@EventBusSubscriber(modid=Mite.MOD_ID)
public final class AsyncMeleePursuit {
    private static final Map<PathfinderMob,State> STATES=new WeakHashMap<>();
    private static final ClassValue<Boolean> DEFAULT_CALLBACKS=new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("onPathfindingStart").getDeclaringClass()==Mob.class
                        && type.getMethod("onPathfindingDone").getDeclaringClass()==Mob.class;
            } catch(ReflectiveOperationException ignored) { return false; }
        }
    };

    /** A control signal caught exclusively at the public high-level pursuit boundary. */
    static final class Pending extends RuntimeException {
        private Pending() { super(null,null,false,false); }
    }
    private static final Pending PENDING=new Pending();
    private AsyncMeleePursuit() {}

    static Pending pendingSignal() { return PENDING; }

    static final class State {
        final Fingerprint fingerprint;
        final Map<Query,Memo> completed=new LinkedHashMap<>();
        @Nullable AsyncPathSearchEngine.Task task;
        @Nullable Query query;
        @Nullable LoadedPathNavigationRegion region;
        boolean pending,disabled,detourOnly;
        final long createdAt;
        long requestedAt, settleUntil, rebaseUntil;
        @Nullable AsyncPathSearchEngine.Task fallback;
        @Nullable LoadedPathNavigationRegion fallbackRegion;
        @Nullable Fingerprint fallbackInputs;
        Set<BlockPos> fallbackTargets = Set.of();
        long fallbackStarted, fallbackMoveUntil;
        boolean triedFallback, fallbackMoved, retriedMovedFallback;
        State(PathfinderMob mob,LivingEntity target,boolean vanilla) {
            fingerprint=new Fingerprint(mob,target,vanilla);
            createdAt=requestedAt=mob.level().getGameTime();
        }
        void cancel() {
            if(task!=null) task.cancel();
            dropFallback();
            task=null; query=null; region=null; completed.clear(); pending=false; disabled=true;
        }
        void dropFallback() {
            if (fallback != null) fallback.cancel();
            fallback = null;
            fallbackRegion = null;
            fallbackInputs = null;
            fallbackTargets = Set.of();
        }

        boolean fallbackCurrent(PathfinderMob mob, Fingerprint inputs) {
            LivingEntity target = mob.getTarget();
            if (target == null || !compatible(mob, target)) return false;
            if (mob.position().equals(inputs.origin)) return inputs.matches(mob, target, inputs.vanilla);
            if (mob.level().getGameTime() >= fallbackMoveUntil || !inputs.smallGroundPush(mob, target, inputs.vanilla)) return false;
            fallbackMoved = true;
            return true;
        }
    }

    private record Query(Set<BlockPos> targets,int nodes,float range,int accuracy,float multiplier) {}
    private record Memo(@Nullable Path path,LoadedPathNavigationRegion region) {}

    @Nullable static State begin(PathfinderMob mob,LivingEntity target,boolean vanilla) {
        State previous=STATES.get(mob);
        if(previous!=null && previous.disabled) return previous;
        if(!(previous!=null && previous.detourOnly ? compatible(mob,target) : eligible(mob,target))) {
            if(previous!=null) previous.cancel(); return previous;
        }
        if(previous!=null && mob.level().getGameTime()-previous.createdAt>200L) { previous.cancel(); return previous; }
        if(previous!=null && !previous.fingerprint.matches(mob,target,vanilla)) {
            long now = mob.level().getGameTime();
            // A crowd often nudges a grounded zombie a few centimetres immediately after
            // admission. Start from its actual new position once it settles. Discard every
            // node and every failure from the obsolete origin, and bound repeated deferral.
            boolean smallPush = previous.detourOnly
                    && (previous.rebaseUntil == 0 || now < previous.rebaseUntil)
                    && previous.fingerprint.smallGroundPush(mob, target, vanilla);
            previous.cancel();
            if (smallPush) {
                State fresh = new State(mob, target, vanilla);
                fresh.detourOnly = true;
                fresh.pending = true;
                fresh.settleUntil = now + 2;
                fresh.rebaseUntil = previous.rebaseUntil == 0 ? now + 20 : previous.rebaseUntil;
                STATES.put(mob, fresh);
                return fresh;
            }
            return previous;
        }
        State state=previous==null?new State(mob,target,vanilla):previous;
        state.requestedAt=mob.level().getGameTime();
        STATES.put(mob,state);
        return state;
    }

    private static boolean eligible(PathfinderMob mob,LivingEntity target) {
        return compatible(mob,target) && mob.getNavigation().isDone()
                && mob.getDeltaMovement().horizontalDistanceSqr()<.0025D
                && (mob.onGround() || Math.abs(mob.getDeltaMovement().y)<.05D);
    }

    private static boolean compatible(PathfinderMob mob, LivingEntity target) {
        return MiteConfig.asyncPathfindingEnabled() && mob.level() instanceof ServerLevel
                && mob.isAlive() && !mob.isRemoved() && mob.getTarget()==target
                && target.isAlive() && target.level()==mob.level() && MeleePursuitPaths.applies(mob)
                && !mob.isPassenger() && DEFAULT_CALLBACKS.get(mob.getClass());
    }

    // A direct compatibility query may be cheap even while the old navigation is busy.
    // Give its expensive detour one sliced attempt with an exact origin/target fingerprint.
    static void beginDetour(PathfinderMob mob, LivingEntity target, boolean vanilla) {
        State previous = STATES.get(mob);
        if (previous != null && (!previous.disabled || previous.detourOnly)
                || !MiteConfig.pursuitSearchBudgetEnabled() || !compatible(mob, target)) return;
        State state = new State(mob, target, vanilla);
        state.detourOnly = true;
        STATES.put(mob, state);
    }

    static boolean awaitingDetour(PathfinderMob mob) {
        State state = STATES.get(mob);
        if (state != null && state.fallback != null) {
            long now = mob.level().getGameTime();
            if (now - state.fallbackStarted >= 160 || !MiteConfig.pursuitSearchBudgetEnabled()
                    || !state.fallbackCurrent(mob, state.fallbackInputs)) {
                state.dropFallback();
                state.pending = false;
                return false;
            }
            state.requestedAt = now;
            return !state.fallback.done();
        }
        if (state != null && state.detourOnly && state.disabled && state.pending && !state.triedFallback
                && MiteConfig.pursuitSearchBudgetEnabled() && mob.getTarget() != null && compatible(mob, mob.getTarget()))
            return AsyncPathSearchEngine.saturated(((ServerLevel)mob.level()).getServer());
        return state != null && state.detourOnly && !state.disabled && state.pending
                && (mob.level().getGameTime() < state.settleUntil
                || (state.task != null ? !state.task.done() : AsyncPathSearchEngine.saturated(((ServerLevel)mob.level()).getServer())));
    }

    // An invalidated detour gets a fresh origin and its own native heap in the same phase
    // budget. Changed inputs or stale terrain never supply an exhaustive failure.
    @Nullable static Path compatibilityDetour(PathfinderMob mob, LivingEntity target, boolean vanilla,
            Set<BlockPos> targets, int maxNodes, float range, Supplier<MeleePursuitPaths.WalkingGraph> newGraph,
            Runnable countSearch, Supplier<Path> synchronous) {
        State state = STATES.get(mob);
        if (state == null || !state.disabled || !state.detourOnly || !MiteConfig.pursuitSearchBudgetEnabled()
                || !compatible(mob, target)) return synchronous.get();
        if (state.fallback == null) {
            if (state.triedFallback) return synchronous.get();
            var level = (ServerLevel)mob.level();
            if (AsyncPathSearchEngine.saturated(level.getServer())) {
                state.pending = true;
                throw PENDING;
            }
            PathSearchBudget.synchronous(mob, () -> {
                var inputs = new Fingerprint(mob, target, vanilla);
                var graph = newGraph.get();
                long now = mob.level().getGameTime();
                if (!state.retriedMovedFallback) {
                    state.fallbackMoveUntil = Math.min(now + 6, state.rebaseUntil == 0 ? Long.MAX_VALUE : state.rebaseUntil + 3);
                }
                state.fallbackMoved = false;
                var replacement = AsyncPathSearchEngine.submit(level, graph.region(), mob, graph.nodes(), targets,
                        maxNodes, range, 0, 1F, () -> state.fallbackCurrent(mob, inputs),
                        new SlicedPursuitDetour(graph, maxNodes, range, targets.size()));
                state.triedFallback = true;
                if (replacement != null) {
                    state.fallbackStarted = mob.level().getGameTime();
                    state.fallbackInputs = inputs;
                    state.fallbackTargets = Set.copyOf(targets);
                    state.fallbackRegion = graph.region();
                    state.fallback = replacement;
                    state.pending = true;
                    countSearch.run();
                }
                return null;
            });
            if (state.fallback == null) return synchronous.get();
            throw PENDING;
        }
        if (!state.fallbackTargets.equals(targets) || state.fallbackInputs.vanilla != vanilla
                || mob.getTarget() != target || !state.fallbackCurrent(mob, state.fallbackInputs)) {
            state.dropFallback();
            state.pending = false;
            return synchronous.get();
        }
        if (!state.fallback.done()) throw PENDING;
        Path result = state.fallback.result();
        if (state.fallbackMoved) {
            // Nodes examined after a push cannot prove that digging is necessary. A complete
            // path can still serve as a suggestion, verified from the real current origin.
            Path verified = result == null || !result.canReach() || result.getNodeCount() > PursuitDirections.MAX_STEPS + 1
                    ? null : PathSearchBudget.synchronous(mob, () -> {
                        var route = new ArrayList<BlockPos>(result.getNodeCount());
                        for (int i = 0; i < result.getNodeCount(); i++) route.add(result.getNode(i).asBlockPos());
                        var graph = newGraph.get();
                        return ClientPursuitHints.validate(mob, target, route, graph.nodes(), graph.region(), vanilla);
                    });
            state.dropFallback();
            state.pending = false;
            if (verified != null) return verified;
            if (!state.retriedMovedFallback && mob.level().getGameTime() < state.fallbackMoveUntil) {
                state.retriedMovedFallback = true;
                state.triedFallback = false;
                state.pending = true;
                throw PENDING;
            }
            return synchronous.get();
        }
        boolean fresh = state.fallback.failure() == null && !state.fallback.cancelled() && state.fallbackRegion.terrainUnchanged();
        state.dropFallback();
        state.pending = false;
        return fresh ? result : synchronous.get();
    }

    static boolean pending(PathfinderMob mob) {
        State state=STATES.get(mob);
        return state!=null && state.pending;
    }

    @Nullable static State state(PathfinderMob mob) { return STATES.get(mob); }

    static boolean active(PathfinderMob mob) {
        State state = STATES.get(mob);
        return state != null && !state.disabled;
    }

    static void complete(PathfinderMob mob,@Nullable State state) {
        if(state!=null && STATES.get(mob)==state) { STATES.remove(mob); state.cancel(); }
    }

    static void cancel(PathfinderMob mob) {
        State state=STATES.remove(mob);
        if(state!=null) state.cancel();
    }

    @Nullable static Path query(PathfinderMob mob,Supplier<MeleePursuitPaths.WalkingGraph> newGraph,
            Set<BlockPos> targets,int maxNodes,float range,int accuracy,float multiplier,
            Runnable countSearch,Supplier<Path> synchronous) {
        State state=STATES.get(mob);
        if(state==null || state.disabled) { return synchronous.get(); }
        if(!AsyncPathSearchEngine.supports(targets,maxNodes)) { state.cancel(); return synchronous.get(); }
        Query query=new Query(Collections.unmodifiableSet(new LinkedHashSet<>(targets)),maxNodes,range,accuracy,multiplier);
        Memo memo=state.completed.get(query);
        if(memo!=null) {
            if(memo.region().terrainUnchanged()) return memo.path();
            state.cancel(); return synchronous.get();
        }
        if(state.task!=null) {
            if(!query.equals(state.query)) {
                state.cancel(); return synchronous.get();
            }
            if(!state.task.done()) throw PENDING;
            if(state.task.failure()!=null || state.region==null || !state.region.terrainUnchanged()
                    || !state.fingerprint.matchesCurrent(mob,state.detourOnly)) {
                state.cancel(); return synchronous.get();
            }
            Path path=state.task.result();
            state.completed.put(query,new Memo(path,state.region));
            state.task=null; state.query=null; state.region=null;
            return path;
        }
        if(state.completed.size()>=3) {
            state.cancel(); return synchronous.get();
        }
        ServerLevel level=(ServerLevel)mob.level();
        if(MiteConfig.pursuitSearchBudgetEnabled() && AsyncPathSearchEngine.saturated(level.getServer())) {
            state.pending=true; throw PENDING;
        }
        var graph=newGraph.get();
        var region=graph.region();
        var detour = state.detourOnly && accuracy == 0 && multiplier == 1F
                ? new SlicedPursuitDetour(graph, maxNodes, range, query.targets().size()) : null;
        AsyncPathSearchEngine.Task task=AsyncPathSearchEngine.submit(level,region,mob,graph.nodes(),
                query.targets(),maxNodes,range,accuracy,multiplier,() -> state.fingerprint.matchesCurrent(mob,state.detourOnly), detour);
        if(task==null) {
            if(MiteConfig.pursuitSearchBudgetEnabled()
                    && AsyncPathSearchEngine.saturated(((ServerLevel)mob.level()).getServer())) {
                state.pending=true; throw PENDING;
            }
            state.cancel(); return synchronous.get();
        }
        countSearch.run();
        state.task=task; state.query=query; state.region=region; state.pending=true;
        throw PENDING;
    }

    /** No strong entity, navigation or world references survive in a completed request fingerprint. */
    static final class Fingerprint {
        private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
        private static final PathType[] TYPES = PathType.values();
        final WeakReference<Level> level;
        final WeakReference<PathNavigation> navigation;
        final int targetId,maxFall;
        final UUID targetUuid;
        final BlockPos destination,restriction;
        final Vec3 origin;
        final float width,height,step,targetWidth,targetHeight,restrictionRadius;
        final boolean vanilla,floats,opens,passes,onGround,inWater,inLava,descending;
        final int[] malus;
        final ItemStack[] gear;
        Fingerprint(PathfinderMob mob,LivingEntity target,boolean vanilla) {
            level=new WeakReference<>(mob.level()); navigation=new WeakReference<>(mob.getNavigation());
            targetId=target.getId(); targetUuid=target.getUUID(); destination=target.blockPosition().immutable();
            origin=mob.position(); width=mob.getBbWidth(); height=mob.getBbHeight(); step=mob.maxUpStep();
            maxFall=mob.getMaxFallDistance(); targetWidth=target.getBbWidth(); targetHeight=target.getBbHeight();
            restriction=mob.getRestrictCenter().immutable(); restrictionRadius=mob.getRestrictRadius();
            this.vanilla=vanilla;
            var nodes=mob.getNavigation().getNodeEvaluator();
            floats=nodes.canFloat(); opens=nodes.canOpenDoors(); passes=nodes.canPassDoors();
            onGround=mob.onGround(); inWater=mob.isInWater(); inLava=mob.isInLava(); descending=mob.isDescending();
            malus = new int[TYPES.length];
            for (int i = 0; i < TYPES.length; i++) malus[i] = Float.floatToIntBits(mob.getPathfindingMalus(TYPES[i]));
            gear = new ItemStack[SLOTS.length];
            for (int i = 0; i < SLOTS.length; i++) gear[i] = mob.getItemBySlot(SLOTS[i]).copy();
        }
        boolean matchesCurrent(PathfinderMob mob, boolean detourOnly) {
            LivingEntity target=mob.getTarget();
            return target!=null && (detourOnly ? compatible(mob,target) : eligible(mob,target)) && matches(mob,target,vanilla);
        }
        boolean matches(PathfinderMob mob,LivingEntity target,boolean vanilla) {
            return matches(mob,target,vanilla,true);
        }
        boolean smallGroundPush(PathfinderMob mob, LivingEntity target, boolean vanilla) {
            return mob.onGround() && origin.distanceToSqr(mob.position()) < .25D
                    && BlockPos.containing(origin).equals(mob.blockPosition()) && matches(mob, target, vanilla, false);
        }
        private boolean matches(PathfinderMob mob,LivingEntity target,boolean vanilla,boolean checkOrigin) {
            var nodes=mob.getNavigation().getNodeEvaluator();
            if(level.get()!=mob.level() || navigation.get()!=mob.getNavigation() || this.vanilla!=vanilla
                    || target.getId()!=targetId || !target.getUUID().equals(targetUuid)
                    || !target.blockPosition().equals(destination) || checkOrigin && !mob.position().equals(origin)
                    || mob.getBbWidth()!=width || mob.getBbHeight()!=height || mob.maxUpStep()!=step
                    || mob.getMaxFallDistance()!=maxFall || target.getBbWidth()!=targetWidth || target.getBbHeight()!=targetHeight
                    || !mob.getRestrictCenter().equals(restriction) || mob.getRestrictRadius()!=restrictionRadius
                    || nodes.canFloat()!=floats || nodes.canOpenDoors()!=opens || nodes.canPassDoors()!=passes
                    || mob.onGround()!=onGround || mob.isInWater()!=inWater || mob.isInLava()!=inLava || mob.isDescending()!=descending) return false;
            for (int i = 0; i < TYPES.length; i++)
                if (malus[i] != Float.floatToIntBits(mob.getPathfindingMalus(TYPES[i]))) return false;
            for(int i=0;i<SLOTS.length;i++) {
                ItemStack current=mob.getItemBySlot(SLOTS[i]);
                if(current.getCount()!=gear[i].getCount() || !ItemStack.isSameItemSameComponents(current,gear[i])) return false;
            }
            return true;
        }
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if(!event.getLevel().isClientSide && event.getEntity() instanceof PathfinderMob mob) cancel(mob);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if(event.getLevel().isClientSide()) return;
        var entries=STATES.entrySet().iterator();
        while(entries.hasNext()) {
            var entry=entries.next();
            if(entry.getValue().fingerprint.level.get()==event.getLevel()) { entry.getValue().cancel(); entries.remove(); }
        }
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if(!(event.getLevel() instanceof ServerLevel level)) return;
        var entries=STATES.entrySet().iterator();
        while(entries.hasNext()) {
            var entry=entries.next(); PathfinderMob mob=entry.getKey(); State state=entry.getValue();
            if(state.fingerprint.level.get()!=level) continue;
            if(level.getGameTime()-state.createdAt>200L) state.cancel();
            if(mob==null || mob.isRemoved() || !mob.isAlive() || mob.getTarget()==null
                    || level.getGameTime()-state.requestedAt>200L) { state.cancel(); entries.remove(); }
        }
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        var entries=STATES.entrySet().iterator();
        while(entries.hasNext()) {
            var entry=entries.next(); Level level=entry.getValue().fingerprint.level.get();
            if(level instanceof ServerLevel serverLevel && serverLevel.getServer()==event.getServer()) {
                entry.getValue().cancel(); entries.remove();
            }
        }
    }
}
