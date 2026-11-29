package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.network.NutritionPayload;
import io.github.ningmeng123.mite.registry.MiteFoodCatalog;
import io.github.ningmeng123.mite.rules.AppleSkinNutritionRules;
import io.github.ningmeng123.mite.rules.NutritionRules;
import io.github.ningmeng123.mite.survival.FoodConsumption;
import io.github.ningmeng123.mite.survival.NutritionState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Adapt AppleSkin's display to server-owned satiation and native saturation. @author NingMeng123 */
public final class AppleSkinNutritionView {
    private AppleSkinNutritionView() {}
    private record Reserves(float saturation, int satiation, int capacity, int resistanceLevel) {}
    private record Preview(int satiation, float saturation) {}

    /** Implemented on AppleSkin's queried result without linking any AppleSkin type. */
    public interface QueriedFood {
        ItemStack mite$queriedStack();
        FoodProperties mite$queriedProperties();
    }

    private static Reserves reserves(Player player) {
        if (player == null) return new Reserves(0F, 0, 20, -1);
        var snapshot = NutritionPayload.latest();
        if (snapshot != null && snapshot.entityId() == player.getId())
            return new Reserves(snapshot.saturation(), snapshot.satiation(), snapshot.limit(), snapshot.resistanceLevel());
        var food = player.getFoodData();
        return new Reserves(food.getSaturationLevel(), food.getFoodLevel(),
                MiteExtensions.foodCapacity(player), NutritionState.get(player).resistanceLevel());
    }

    public static int capacity(Player player) { return reserves(player).capacity(); }
    public static float current(Player player) {
        var state = reserves(player);
        return AppleSkinNutritionRules.displayedCurrent(state.saturation(), state.satiation(), state.capacity());
    }

    public static float previewGain(Player player, ItemStack stack) {
        return preview(player, stack).saturation();
    }

    private static Preview preview(Player player, ItemStack stack) {
        if (player == null) return new Preview(0, 0F);
        var profile = MiteFoodCatalog.profile(stack);
        if (profile == null) return new Preview(0, 0F);
        var state = reserves(player);
        int satiationGain = NutritionRules.adjustedSatiation(profile.satiation(), profile.sugar(), state.resistanceLevel());
        float saturationGain = profile.saturationGain(satiationGain);
        if (stack.is(Items.WHEAT_SEEDS)) {
            var food = stack.getFoodProperties(player);
            if (food != null) saturationGain += food.saturation();
        }
        boolean canIngest = FoodConsumption.canIngest(player, stack);
        float displayedSaturation = AppleSkinNutritionRules.previewGain(state.saturation(), state.satiation(), state.capacity(),
                satiationGain, saturationGain, canIngest);
        return new Preview(canIngest ? Math.max(0, satiationGain) : 0, displayedSaturation);
    }

    /** A temporary properties record for this HUD calculation, never an item-component mutation. */
    public static FoodProperties previewProperties(Player player, QueriedFood queried) {
        var original = queried.mite$queriedProperties();
        var preview = preview(player, queried.mite$queriedStack());
        return new FoodProperties(preview.satiation(), preview.saturation(), original.canAlwaysEat(),
                original.eatSeconds(), original.usingConvertsTo(), original.effects());
    }
}
