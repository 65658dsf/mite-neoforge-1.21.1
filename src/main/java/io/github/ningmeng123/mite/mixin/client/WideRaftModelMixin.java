package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.client.WideRaftModel;
import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Assemble the wide deck when the renderer bakes its boat variants. @author NingMeng123 */
@Mixin(BoatRenderer.class)
public abstract class WideRaftModelMixin {
    @Inject(method = "createBoatModel", at = @At("HEAD"), cancellable = true)
    private void mite$bakeRaftDeck(EntityRendererProvider.Context context, Boat.Type type, boolean chest,
            CallbackInfoReturnable<ListModel<Boat>> cir) {
        if (type == FourPersonRaft.TYPE.getValue()) {
            var layer = chest ? ModelLayers.createChestBoatModelName(type) : ModelLayers.createBoatModelName(type);
            cir.setReturnValue(new WideRaftModel(context.bakeLayer(layer), chest));
        }
    }
}
