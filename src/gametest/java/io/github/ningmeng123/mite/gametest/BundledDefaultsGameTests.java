package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.rules.OreHeightRange;
import io.github.ningmeng123.mite.rules.R196OreRules;
import io.github.ningmeng123.mite.worldgen.MiteWorldDimensions;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The complete user preset becomes schema defaults without touching live values. @author NingMeng123 */
@GameTestHolder("mite_defaults")
@PrefixGameTestTemplate(false)
public final class BundledDefaultsGameTests {
    private BundledDefaultsGameTests() {}
    @GameTest(template="empty")
    public static void newWorldDifficultyNoticeUsesActualGameplayDefaults(GameTestHelper helper) {
        helper.assertTrue(MiteConfig.usesDefaultGameplaySettings(), "Factory settings, including automatic migrations, qualify");
        var option = MiteConfig.UNDERWORLD_TRIALS;
        boolean original = option.get();
        try {
            option.set(!original);
            helper.assertFalse(MiteConfig.usesDefaultGameplaySettings(), "An edited gameplay setting disables the notice");
        } finally {
            option.set(original);
        }
        helper.assertTrue(MiteConfig.usesDefaultGameplaySettings(), "Restoring factory values qualifies again");
        helper.succeed();
    }

    @GameTest(template="empty")
    public static void everyExportedSettingIsTheActualFactoryDefault(GameTestHelper helper) throws Exception {
        try (var stream = BundledDefaultsGameTests.class.getResourceAsStream("/mite/gameplay-defaults.toml");
                var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            compare(helper, new TomlParser().parse(reader), List.of());
        }
        helper.assertValueEqual(MiteConfig.localSnapshot(), MiteConfig.factorySnapshot(),
                "A fresh installation publishes the same complete server snapshot as its factory preset");
        helper.succeed();
    }
    @GameTest(template="empty")
    public static void newCoalAndEmeraldDefaultsWinWhileOldExportValuesRemainExact(GameTestHelper helper) throws Exception {
        try (var stream = BundledDefaultsGameTests.class.getResourceAsStream("/mite/legacy-export-20261024.toml")) {
            String text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            var legacy = new TomlParser().parse(text);
            var original = new TomlParser().parse(text);
            MiteConfig.SPEC.correct(legacy);
            helper.assertTrue(original.contains("combat.height_reach_penalty"), "The legacy file includes the retired melee setting");
            helper.assertFalse(legacy.contains("combat.height_reach_penalty"), "Loading the old file removes the retired melee setting");
            original.remove("combat.height_reach_penalty");
            preserve(helper, original, legacy, List.of());
            helper.assertValueEqual(((Number)legacy.get("overworld_ores.coal")).doubleValue(), 2.8D, "Missing regular coal uses the latest requested default");
            helper.assertValueEqual(((Number)legacy.get("overworld_ores.deepslate_coal")).doubleValue(), 2.8D, "Missing deep coal uses the latest requested default");
            helper.assertValueEqual(((Number)legacy.get("overworld_ores.emerald")).doubleValue(), 1.5D, "Missing regular emerald uses one point five");
            helper.assertValueEqual(((Number)legacy.get("overworld_ores.deepslate_emerald")).doubleValue(), 1.5D, "Missing deep emerald uses one point five");
            helper.assertValueEqual(((Number)legacy.get("underworld_generation.coal.candidates")).doubleValue(), 50D, "Old exports gain actual underworld coal candidates");
            helper.assertValueEqual(((Number)legacy.get("underworld_generation.coal.chance_percent")).doubleValue(), 0D, "Missing underworld coal chance defaults to disabled");
            helper.assertValueEqual(((Number)legacy.get("underworld_generation.emerald.chance_percent")).doubleValue(), 100D, "Underworld emerald preserves every singleton attempt");
        }
        helper.succeed();
    }

    @GameTest(template="empty", timeoutTicks=400)
    public static void freshUnderworldChunksExcludeBothCoalVariantsByDefault(GameTestHelper helper) {
        helper.assertValueEqual(MiteConfig.underworldOrePassChance(R196OreRules.Kind.COAL), 0D, "Underworld coal is disabled by default");
        var level = helper.getLevel().getServer().getLevel(MiteWorldDimensions.UNDERWORLD);
        helper.assertTrue(level != null, "The underworld is available");
        level.getChunk(6250, -6250).findBlocks(state -> state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE),
                (pos, state) -> helper.fail("Unexpected underworld coal at " + pos));
        helper.succeed();
    }

    @GameTest(template="empty")
    public static void underworldAdamantiumCapsOnlyStoneVeinsAtY168(GameTestHelper helper) {
        var kind = R196OreRules.Kind.ADAMANTIUM;
        var dimension = R196OreRules.Dimension.UNDERWORLD;
        var range = new OreHeightRange(-64, 168);
        helper.assertValueEqual(MiteConfig.factoryOreHeight(kind, dimension, false), range, "Reset restores the stone adamantium range");
        helper.assertValueEqual(MiteConfig.oreHeightOverride(kind, dimension, false), range, "Stone veins are capped at Y=168 inclusive");
        helper.assertTrue(MiteConfig.oreHeightOverride(kind, dimension, true) == null, "Deepslate adamantium keeps its original distribution");
        helper.succeed();
    }

    @GameTest(template="empty")
    public static void latestSurfaceOreRatesReachFactoryResetAndSnapshotWithoutChangingUnderworld(GameTestHelper helper) {
        var kinds = new R196OreRules.Kind[]{R196OreRules.Kind.COAL, R196OreRules.Kind.COPPER, R196OreRules.Kind.SILVER};
        double[] surface = {2.8D, 3.69D, 14.76D}, underworld = {1D, 3D, 3D};
        for (int index = 0; index < kinds.length; index++) for (boolean deep : new boolean[]{false, true}) {
            var kind = kinds[index];
            String key = deep ? R196OreRules.deepslateMultiplierKey(kind) : kind.name();
            var setting = (deep ? MiteConfig.OVERWORLD_DEEPSLATE_ORES : MiteConfig.OVERWORLD_ORES).get(kind);
            helper.assertValueEqual(setting.getDefault(), surface[index], "New surface schema default covers " + key);
            helper.assertValueEqual(MiteConfig.factoryOreMultiplier(kind, R196OreRules.Dimension.OVERWORLD, deep), surface[index],
                    "The settings reset uses the latest surface rate for " + key);
            helper.assertValueEqual(MiteConfig.factorySnapshot().overworldOres().get(key), surface[index],
                    "The factory snapshot publishes the latest surface rate for " + key);
            helper.assertValueEqual(MiteConfig.factoryOreMultiplier(kind, R196OreRules.Dimension.UNDERWORLD, deep), underworld[index],
                    "An independently configured underworld rate is retained for " + key);
            helper.assertValueEqual(MiteConfig.factorySnapshot().ores().get(key), underworld[index],
                    "The underworld factory snapshot remains independent for " + key);
        }
        helper.succeed();
    }
    private static void preserve(GameTestHelper helper, UnmodifiableConfig expected, UnmodifiableConfig actual, List<String> parent) {
        for (var entry : expected.entrySet()) {
            var path = new ArrayList<>(parent); path.add(entry.getKey());
            if (entry.getValue() instanceof UnmodifiableConfig child) preserve(helper, child, actual, path);
            else helper.assertValueEqual(actual.get(path), entry.getValue(), "An explicitly saved original export leaf remains unchanged: " + path);
        }
    }

    private static void compare(GameTestHelper helper, UnmodifiableConfig expected, List<String> parent) {
        for (var entry : expected.entrySet()) {
            var path = new ArrayList<>(parent); path.add(entry.getKey());
            if (entry.getValue() instanceof UnmodifiableConfig child) compare(helper, child, path);
            else {
                Object raw = MiteConfig.SPEC.getValues().get(path);
                helper.assertTrue(raw instanceof ModConfigSpec.ConfigValue<?>, "Exported setting exists: " + path);
                Object actual = ((ModConfigSpec.ConfigValue<?>)raw).getDefault(), wanted = entry.getValue();
                boolean equal = actual instanceof Number a && wanted instanceof Number b
                        ? Double.compare(a.doubleValue(), b.doubleValue()) == 0 : java.util.Objects.equals(actual, wanted);
                helper.assertTrue(equal, "Factory default " + path + ": " + actual + " vs " + wanted);
                Object live = ((ModConfigSpec.ConfigValue<?>)raw).get();
                boolean loadedEqual = live instanceof Number a && wanted instanceof Number b
                        ? Double.compare(a.doubleValue(), b.doubleValue()) == 0 : java.util.Objects.equals(live, wanted);
                helper.assertTrue(loadedEqual, "Fresh config loads bundled value " + path + ": " + live + " vs " + wanted);
            }
        }
    }
}
