package io.github.ningmeng123.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ningmeng123.mite.client.WideRaftModel;
import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Assemble the MITE hulls when the renderer bakes its boat variants. @author NingMeng123 */
@Mixin(BoatRenderer.class)
public abstract class WideRaftModelMixin {
    @ModifyExpressionValue(method = "createBoatModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;bakeLayer(Lnet/minecraft/client/model/geom/ModelLayerLocation;)Lnet/minecraft/client/model/geom/ModelPart;"))
    private ModelPart mite$joinRaftHulls(ModelPart root, @Local(argsOnly = true) Boat.Type type, @Local(argsOnly = true) boolean chest) {
        return type == FourPersonRaft.TYPE.getValue() ? WideRaftModel.assemble(root, chest) : root;
    }
}
