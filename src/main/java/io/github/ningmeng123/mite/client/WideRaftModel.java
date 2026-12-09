package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.entity.FourPersonRaft;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Two wooden hulls joined by crossbeams, using the raft atlas and native animated oars. @author NingMeng123 */
public final class WideRaftModel {
    private WideRaftModel() {}

    public static ModelPart assemble(ModelPart original, boolean chest) {
        var mesh = new MeshDefinition();
        var deck = mesh.getRoot();
        addHull(deck, "port", -FourPersonRaft.HULL_CENTER);
        addHull(deck, "starboard", FourPersonRaft.HULL_CENTER);
        deck.addOrReplaceChild("crossbeams", CubeListBuilder.create().texOffs(4, 5)
                .addBox(-9, -6, -6, 5, 2, 12)
                .addBox(4, -6, -6, 5, 2, 12), PartPose.ZERO);

        var parts = new HashMap<String, ModelPart>();
        parts.put("bottom", LayerDefinition.create(mesh, 128, chest ? 128 : 64).bakeRoot());
        parts.put("left_paddle", outerPaddle(original.getChild("left_paddle"), FourPersonRaft.HULL_CENTER));
        parts.put("right_paddle", outerPaddle(original.getChild("right_paddle"), -FourPersonRaft.HULL_CENTER));
        if (chest) {
            for (String name : List.of("chest_bottom", "chest_lid", "chest_lock")) parts.put(name, original.getChild(name));
        }
        return new ModelPart(List.of(), parts);
    }

    private static void addHull(PartDefinition deck, String name, int center) {
        var hull = deck.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, 6)
                .addBox(-14, -5, -10, 28, 3, 2)
                .addBox(-14, -5, 8, 28, 3, 2)
                .texOffs(2, 0)
                .addBox(-16, -5, -9, 2, 5, 18)
                .addBox(14, -5, -9, 2, 5, 18), PartPose.offset(0, 0, center));
        hull.addOrReplaceChild("floor", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-14, -11, -4, 28, 20, 4), PartPose.offsetAndRotation(0, -2, 1, (float)(Math.PI / 2), 0, 0));
    }

    private static ModelPart outerPaddle(ModelPart paddle, int offset) {
        var pose = PartPose.offsetAndRotation(paddle.x, paddle.y, paddle.z + offset, paddle.xRot, paddle.yRot, paddle.zRot);
        paddle.setInitialPose(pose);
        paddle.loadPose(pose);
        return paddle;
    }
}
