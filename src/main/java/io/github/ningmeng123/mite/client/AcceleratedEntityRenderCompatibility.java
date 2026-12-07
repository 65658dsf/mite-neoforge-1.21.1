package io.github.ningmeng123.mite.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.neoforged.fml.ModList;
import traben.entity_model_features.models.parts.EMFModelPart;

/** Select vanilla entity rendering for draws that require its texture or depth ordering. @author NingMeng123 */
public final class AcceleratedEntityRenderCompatibility {
    private static final ThreadLocal<Integer> FALLBACK_DEPTH = new ThreadLocal<>();

    private AcceleratedEntityRenderCompatibility() {}

    /** Returns the previous depth, or -1 when this render needs no compatibility scope. */
    public static int beginTexturedPart(ModelPart root) {
        Integer previous = FALLBACK_DEPTH.get();
        if (previous == null && (!OptionalMods.ACCELERATED_RENDERING || !OptionalMods.EMF
                || !Loaded.hasTextureOverride(root))) return -1;
        return enter(previous);
    }

    public static int beginBoatPassenger(Player player) {
        if (!(player.getVehicle() instanceof Boat boat) || boat.getVariant() == Boat.Type.BAMBOO
                || boat.isUnderWater() || !OptionalMods.ACCELERATED_RENDERING) return -1;
        // Submit the passenger before the boat's depth-only water mask can hide the legs.
        return enter(FALLBACK_DEPTH.get());
    }

    private static int enter(Integer previous) {
        int depth = previous == null ? 0 : previous;
        FALLBACK_DEPTH.set(depth + 1);
        return depth;
    }

    public static void end(int previousDepth) {
        if (previousDepth < 0) return;
        if (previousDepth == 0) FALLBACK_DEPTH.remove();
        else FALLBACK_DEPTH.set(previousDepth);
    }

    public static boolean useVanillaPipeline() {
        return FALLBACK_DEPTH.get() != null;
    }

    // Keep optional EMF symbols out of the class called by Accelerated Rendering
    // when EMF is absent. Inspect the active tree rather than caching variants:
    // EMF can replace children, and a resource reload replaces model roots.
    private static final class Loaded {
        private static boolean hasTextureOverride(ModelPart root) {
            return root.getAllParts().anyMatch(part ->
                    part instanceof EMFModelPart emf && emf.textureOverride != null);
        }
    }

    private static final class OptionalMods {
        private static final boolean ACCELERATED_RENDERING = ModList.get().isLoaded("acceleratedrendering");
        private static final boolean EMF = ModList.get().isLoaded("entity_model_features");
    }
}
