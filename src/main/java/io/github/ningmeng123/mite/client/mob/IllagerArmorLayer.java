package io.github.ningmeng123.mite.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IllagerRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.AbstractIllager;

/** Poses the standard armor layers on the illager's head, robe and animated limbs. @author NingMeng123 */
final class IllagerArmorLayer<T extends AbstractIllager> extends RenderLayer<T, IllagerModel<T>>
        implements RenderLayerParent<T, HumanoidModel<T>> {
    private final HumanoidModel<T> outer;
    private final HumanoidArmorLayer<T, HumanoidModel<T>, HumanoidModel<T>> armor;

    static <T extends AbstractIllager> void attach(IllagerRenderer<T> renderer, EntityRendererProvider.Context context) {
        renderer.addLayer(new IllagerArmorLayer<>(renderer, context));
    }

    private IllagerArmorLayer(IllagerRenderer<T> renderer, EntityRendererProvider.Context context) {
        super(renderer);
        outer = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        var inner = new HumanoidModel<T>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
        armor = new HumanoidArmorLayer<>(this, inner, outer, context.getModelManager());
    }

    @Override public HumanoidModel<T> getModel() { return outer; }
    @Override public ResourceLocation getTextureLocation(T entity) { return super.getTextureLocation(entity); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float swing, float speed,
                       float partialTick, float age, float yaw, float pitch) {
        var illager = getParentModel();
        var root = illager.root();
        illager.copyPropertiesTo(outer);
        outer.head.copyFrom(illager.getHead());
        outer.head.yScale *= 1.25F;  // Illager heads are ten pixels tall.
        outer.hat.copyFrom(outer.head);
        outer.body.copyFrom(root.getChild("body"));
        outer.body.zScale *= 1.5F;  // Fit the six-pixel torso and its robe.
        outer.leftLeg.copyFrom(root.getChild("left_leg"));
        outer.rightLeg.copyFrom(root.getChild("right_leg"));
        ModelPart crossed = root.getChild("arms");
        if (crossed.visible) {
            foldedSleeve(outer.leftArm, crossed, 5F);
            foldedSleeve(outer.rightArm, crossed, -5F);
        } else {
            outer.leftArm.copyFrom(root.getChild("left_arm"));
            outer.rightArm.copyFrom(root.getChild("right_arm"));
        }
        armor.render(pose, buffers, light, entity, swing, speed, partialTick, age, yaw, pitch);
    }

    private static void foldedSleeve(ModelPart arm, ModelPart crossed, float shoulderX) {
        arm.copyFrom(crossed);
        arm.x += shoulderX;
        arm.yScale *= 2F / 3F;
    }
}
