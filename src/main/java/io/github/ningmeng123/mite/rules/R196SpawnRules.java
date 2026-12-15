package io.github.ningmeng123.mite.rules;

import java.util.Map;
import java.util.function.IntUnaryOperator;

/** R196 habitat arithmetic with explicit modern-height and user-selected hostile population adaptations. @author NingMeng123 */
public final class R196SpawnRules {
    public enum Category { MONSTER(50), ANIMAL(10), AMBIENT(5), AQUATIC(5);
        private final int cap; Category(int cap) { this.cap = cap; } public int cap() { return cap; }
    }
    public record Moon(int phase, boolean blood, boolean blue) {
        public boolean full() { return phase == 0; }
        public boolean fresh() { return phase == 4; }
    }
    public record RateState(int decreased, int increased, int paused) {}
    public record RateStep(RateState state, float modifier) {}
    public static final int VANILLA_MONSTER_CAP = 70;
    public static final int VANILLA_ELIGIBLE_CHUNKS = 17 * 17;

    public static int halfFishGroup(int count, boolean roundUp) {
        return count / 2 + (roundUp ? count % 2 : 0);
    }
    private static final Map<String, Integer> DEPTH = Map.ofEntries(
            Map.entry("EntityGhoul", 56), Map.entry("EntityWight", 48), Map.entry("EntityVampireBat", 48),
            Map.entry("EntityRevenant", 44), Map.entry("EntityInvisibleStalker", 40), Map.entry("EntityEarthElemental", 40),
            Map.entry("EntityBlob", 40), Map.entry("EntityOoze", 32), Map.entry("EntityNightwing", 32),
            Map.entry("EntityBoneLord", 32), Map.entry("EntityPudding", 24), Map.entry("EntityDemonSpider", 32),
            Map.entry("EntityPhaseSpider", 32), Map.entry("EntityHellhound", 32), Map.entry("EntityShadow", 32));
    private R196SpawnRules() {}

    /** Overworld thresholds remain absolute; negative Y extends the deepest old tier. Underworld uses layout v2. */
    public static int sourceY(int modernY, boolean underworld) {
        return underworld ? Math.max(0, Math.floorDiv((modernY + 64) * 256, 384)) : Math.max(0, modernY);
    }

    public static boolean daytime(int timeOfDay) {
        return LunarCalendar.daytime(timeOfDay);
    }

    public static Moon moon(long unadjustedTotalTime, boolean overworld) {
        var state=LunarCalendar.state(unadjustedTotalTime,overworld);
        return new Moon(state.phase(),state.bloodPeriod(),state.bluePeriod());
    }

    public static int density(int sourceFootY, boolean overworld, boolean day, Moon moon, float strongholdProximity) {
        return Math.max(referenceDensity(sourceFootY, overworld, day, moon, strongholdProximity),
                monsterCap(VANILLA_ELIGIBLE_CHUNKS, moon.blood()));
    }

    /** Source aci crowd gate: strictly more than this population excludes the player's area. */
    public static int referenceDensity(int sourceFootY, boolean overworld, boolean day, Moon moon, float strongholdProximity) {
        int density = 8;
        if (overworld) {
            density = (int)(8F * (1F + (64 - Math.max(0, sourceFootY)) / 32F));
            int minimum = !day && moon.blood() ? 12 : !day && moon.full() ? 10 : 8;
            density = Math.max(density, minimum);
        }
        return (int)(density + density * Math.clamp(strongholdProximity, 0F, 1F));
    }

    /** Truncate the area allowance first, then double the independently counted deep band. */
    public static int referenceMonsterCap(int eligibleChunks, boolean deep) {
        long cap = 50L * Math.max(0, eligibleChunks) / 256L;
        return (int)Math.min(Integer.MAX_VALUE, deep ? cap * 2L : cap);
    }

    public static float referenceHostilePassProbability(boolean deep, float modifier) {
        return Math.clamp((deep ? .1F : .17F) * modifier, 0F, 1F);
    }

    /** Underworld natural hostiles receive twenty percent more passes; policy vetoes remain zero. */
    public static float dimensionHostileProbability(float probability, boolean underworld) {
        return Math.clamp(probability * (underworld ? 1.2F : 1F), 0F, 1F);
    }

    /** Extreme draws in source layers, including the failed shallow draws below layer 60.
     * Preserve all 60 legacy deep slots and distribute them over the extended negative depths. */
    public static int extremeHeightBound(int minY, int upper, boolean overworld, boolean underworld) {
        if (underworld) return sourceY(upper - 1, true) + 1;
        return overworld && minY < 0 && upper > 60 ? upper : upper - minY;
    }

    public static int extremeHeight(int draw, int minY, int upper, boolean overworld, boolean underworld, IntUnaryOperator nextInt) {
        if (underworld) return -64 + (draw * 3 + 1) / 2;
        if (overworld && minY < 0 && upper > 60) return draw < 60 ? minY + nextInt.applyAsInt(60 - minY) : draw;
        return minY + draw;
    }

    public static int cap(Category category, int eligibleChunks, boolean deep, boolean tournamentAnimals) {
        return cap(category, eligibleChunks, deep, tournamentAnimals, false);
    }

    /** Monster height bands share one budget; other categories retain their R196 calculation. */
    public static int cap(Category category, int eligibleChunks, boolean deep, boolean tournamentAnimals, boolean bloodPeriod) {
        if (category == Category.MONSTER) return monsterCap(eligibleChunks, bloodPeriod);
        int cap = category.cap() * eligibleChunks / 256;
        if (category == Category.ANIMAL && tournamentAnimals) cap *= 2;
        return cap;
    }

    public static int monsterCap(int eligibleChunks, boolean bloodPeriod) {
        long base = bloodPeriod ? VANILLA_MONSTER_CAP * 2L : VANILLA_MONSTER_CAP * 3L / 2L;
        return (int)Math.min(Integer.MAX_VALUE, base * Math.max(0, eligibleChunks) / VANILLA_ELIGIBLE_CHUNKS);
    }

    /** Blood dates double both hostile passes; animal/ambient/aquatic scheduling does not call this rule. */
    public static float hostilePassProbability(boolean deep, float modifier, boolean bloodPeriod) {
        return Math.clamp((deep ? .1F : .17F) * modifier * (bloodPeriod ? 2F : 1F), 0F, 1F);
    }

    /** Blood storms permit outdoor undead throughout the date; ordinary daylight still rejects them. */
    public static boolean outdoorAllows(boolean undead, boolean day, Moon moon, IntUnaryOperator random) {
        return day ? !undead || moon.blood() : random.applyAsInt(outdoorNightDenominator(moon)) == 0;
    }

    public static int outdoorNightDenominator(Moon moon) {
        return moon.blue() ? 54 : moon.blood() ? 2 : moon.full() ? 3 : moon.fresh() ? 6 : 4;
    }

    public static boolean depthAllows(String sourceClass, int sourceY, boolean overworld, boolean bloodPeriod, boolean freezing, boolean desert) {
        if (!overworld || sourceY <= DEPTH.getOrDefault(sourceClass, Integer.MAX_VALUE)) return true;
        if (!bloodPeriod) return false;
        return switch (sourceClass) {
            case "EntityGhoul", "EntityVampireBat", "EntityRevenant", "EntityNightwing", "EntityBoneLord" -> true;
            case "EntityWight" -> freezing;
            case "EntityShadow" -> desert;
            default -> false;
        };
    }

    public static boolean lightAllows(int savedSky, int brightness, int skyDraw, int brightnessDraw) {
        return savedSky <= skyDraw && brightness <= brightnessDraw;
    }
    /** aei light table, with the aej Nether floor and source extra drop-off kept separate. */
    public static float brightness(int light, boolean nether) {
        int clamped = Math.clamp(light, 0, 15);
        float dark = 1F - (float)clamped / 15F;
        float value = (1F - dark) / (dark * 3F + 1F);
        return nether ? value * .9F + .1F : value - (clamped > 0 && clamped < 15 ? .001F * (15 - clamped) : 0F);
    }
    public static boolean mobPathAllows(int light, boolean spawner, boolean nether) {
        return (spawner ? .7F : .5F) - brightness(light, nether) >= 0F;
    }

    public static boolean infernalCreeper(int sourceY, int depthDraw, float chanceDraw) {
        return depthDraw >= Math.max(0, sourceY) && chanceDraw < .5F;
    }

    public static boolean distanceAllows(double nearestPlayerSquared, double spawnSquared, boolean darkCloseException) {
        return spawnSquared >= 576 && nearestPlayerSquared >= (darkCloseException ? 64 : 576);
    }

    public static float initialProbability(boolean freezing) { return freezing ? .05F : .1F; }

    public static float initialProbability(boolean freezing, Category category) {
        float probability = initialProbability(freezing);
        return category == Category.ANIMAL ? 1.3F * probability / (1F + .3F * probability) : probability;
    }

    public static boolean animalSpawnTick(long gameTime) {
        long phase = Math.floorMod(gameTime, 4000L);
        return phase * 13 / 4000 != Math.floorDiv((phase - 1) * 13, 4000);
    }

    public static RateStep advanceRate(RateState state, boolean overworld, boolean bloodOrThunder, IntUnaryOperator random) {
        if (!overworld) return new RateStep(state, .25F);
        int decreased = state.decreased(), increased = state.increased(), paused = state.paused();
        float modifier = 1F;
        if (decreased > 0) { decreased--; modifier *= .5F; }
        else if (random.applyAsInt(24000) == 0) decreased = random.applyAsInt(4000) + 1;
        if (increased > 0) { increased--; modifier *= 2F; }
        else if (random.applyAsInt(24000) == 0) increased = random.applyAsInt(2000);
        if (paused > 0) { paused--; modifier = 0F; }
        else if (random.applyAsInt(24000) == 0) paused = random.applyAsInt(2000) + random.applyAsInt(2000);
        if (modifier < 1F && bloodOrThunder) modifier = 1F;
        return new RateStep(new RateState(decreased, increased, paused), modifier);
    }
}
