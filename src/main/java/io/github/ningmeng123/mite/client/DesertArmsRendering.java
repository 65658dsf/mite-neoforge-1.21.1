package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.entity.Parched;
import io.github.ningmeng123.mite.item.SpearMaterial;
import io.github.ningmeng123.mite.registry.DesertArms;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.CamelRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.UndeadHorseRenderer;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Renderer and model layers for the desert riders and the held spear. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class DesertArmsRendering {
    private static final ModelLayerLocation PARCHED = new ModelLayerLocation(ResourceLocation.parse("mite:parched"), "main");
    private static final ResourceLocation CAMEL_SKIN = ResourceLocation.parse("mite:textures/entity/camel_husk.png");
    private static final ResourceLocation PARCHED_SKIN = ResourceLocation.parse("mite:textures/entity/parched.png");

    private DesertArmsRendering() {}

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DesertArms.SKELETON_HORSE_JOCKEY.get(), horse(ModelLayers.SKELETON_HORSE, "horse_skeleton"));
        event.registerEntityRenderer(DesertArms.ZOMBIE_HORSE_JOCKEY.get(), horse(ModelLayers.ZOMBIE_HORSE, "horse_zombie"));
        event.registerEntityRenderer(DesertArms.CAMEL_HUSK.get(), context -> new CamelRenderer(context, ModelLayers.CAMEL) {
            @Override public ResourceLocation getTextureLocation(Camel camel) { return CAMEL_SKIN; }
        });
        event.registerEntityRenderer(DesertArms.PARCHED.get(), context -> new SkeletonRenderer<Parched>(context,
                PARCHED, ModelLayers.SKELETON_INNER_ARMOR, ModelLayers.SKELETON_OUTER_ARMOR) {
            @Override public ResourceLocation getTextureLocation(Parched parched) { return PARCHED_SKIN; }
        });
    }

    private static EntityRendererProvider<AbstractHorse> horse(ModelLayerLocation layer, String name) {
        var texture = ResourceLocation.withDefaultNamespace("textures/entity/horse/" + name + ".png");
        return context -> new UndeadHorseRenderer(context, layer) {
            @Override public ResourceLocation getTextureLocation(AbstractHorse horse) { return texture; }
        };
    }

    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PARCHED, DesertArmsRendering::parchedLayer);
    }

    private static LayerDefinition parchedLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4)
                .texOffs(28, 0).addBox(-4, 10, -2, 8, 1, 4)
                .texOffs(16, 48).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(.025F)), PartPose.ZERO);
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                .texOffs(0, 32).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(.2F)), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-1, -2, -1, 2, 12, 2)
                .texOffs(42, 33).addBox(-1.55F, -2.025F, -1.5F, 3, 12, 3), PartPose.offset(-5.5F, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(56, 16).addBox(-1, -2, -1, 2, 12, 2)
                .texOffs(40, 48).addBox(-1.45F, -2.025F, -1.5F, 3, 12, 3), PartPose.offset(5.5F, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-1, 0, -1, 2, 12, 2)
                .texOffs(0, 49).addBox(-1.5F, 0, -1.5F, 3, 12, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-1, 0, -1, 2, 12, 2)
                .texOffs(4, 49).addBox(-1.5F, 0, -1.5F, 3, 12, 3), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @SubscribeEvent public static void poses(RegisterClientExtensionsEvent event) {
        var extension = new SpearAnimations();
        for (var material : SpearMaterial.values()) event.registerItem(extension, DesertArms.spear(material));
    }
}
