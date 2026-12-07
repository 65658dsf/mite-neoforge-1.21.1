package io.github.ningmeng123.mite.client;

import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.player.Player;
import traben.entity_model_features.EMFAnimationApi;
import traben.entity_model_features.models.parts.EMFModelPartRoot;

/** FA still evaluates variables and faces; active weapon keyframes own the shared combat bones. @author NingMeng123 */
final class FreshAnimationsCombatHook extends EMFAnimationApi.EMFAnimationHook {
    private static final Set<String> BONES = Set.of("root", "head", "hat", "body", "right_arm", "left_arm",
            "right_leg", "left_leg", "jacket", "right_sleeve", "left_sleeve", "right_pants", "left_pants", "arms");
    private static final Set<String> ARMS = Set.of("right_arm", "left_arm", "right_sleeve", "left_sleeve");
    private final Map<EMFModelPartRoot, Map<ModelPart, Pose>> pending = new IdentityHashMap<>();

    static void install() throws Exception {
        if (EMFAnimationApi.getApiVersion() >= 11) EMFAnimationApi.registerAnimationHook(new FreshAnimationsCombatHook());
    }

    @Override public boolean onAnimationStart(AnimationContext context, boolean cancelled) {
        EMFModelPartRoot root = context.animatingModelRoot();
        pending.remove(root);
        if (!(EMFAnimationApi.getCurrentEntity() instanceof LivingEntity entity)
                || !BetterCombatFreshAnimations.active(entity)) return true;
        var parts = root.getAllVanillaPartsByNameEMF();
        // Exclude cape, elytra, skull and other feature models with their own local coordinate system.
        if (!parts.containsKey("body") || !parts.containsKey("right_arm") || !parts.containsKey("left_arm")) return true;
        // Standing weapon clips put the shoulders at standing height. Keep the crouched skeleton
        // and its shoulder pivots together, then turn the arms to follow the weapon keyframes.
        boolean crouched = entity instanceof Player player && player.isCrouching() && !player.isPassenger()
                && !FirstPersonMode.isFirstPersonPass() && !context.activeState().isFirstPersonHand();
        Set<String> protectedBones = crouched ? ARMS : BONES;
        Map<ModelPart, Pose> poses = new IdentityHashMap<>();
        parts.forEach((name, part) -> {
            if (protectedBones.contains(name)) {
                boolean keepVisibility = entity instanceof AbstractIllager
                        && (name.equals("arms") || name.equals("right_arm") || name.equals("left_arm"));
                poses.put(part, new Pose(part, crouched, keepVisibility));
            }
        });
        pending.put(root, poses);
        return true;
    }

    @Override public void onAnimationEnd(AnimationContext context, boolean cancelled) {
        Map<ModelPart, Pose> poses = pending.remove(context.animatingModelRoot());
        if (poses != null) poses.forEach((part, pose) -> pose.restore(part));
    }

    // Preserve skin/first-person visibility. Illager melee explicitly unfolds the arms during its attack.
    private record Pose(PartPose pose, boolean rotationOnly, float scaleX, float scaleY, float scaleZ, Boolean visible) {
        Pose(ModelPart part, boolean rotationOnly, boolean keepVisibility) {
            this(part.storePose(), rotationOnly, part.xScale, part.yScale, part.zScale, keepVisibility ? part.visible : null);
        }
        void restore(ModelPart part) {
            if (rotationOnly) {
                part.setRotation(pose.xRot, pose.yRot, pose.zRot);
                return;
            }
            part.loadPose(pose);
            part.xScale = scaleX;
            part.yScale = scaleY;
            part.zScale = scaleZ;
            if (visible != null) part.visible = visible;
        }
    }
}
