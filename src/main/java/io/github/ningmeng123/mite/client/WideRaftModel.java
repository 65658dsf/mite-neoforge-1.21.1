package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.entity.FourPersonRaft;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** One continuous wooden deck with a low outer rim and native animated oars. @author NingMeng123 */
public final class WideRaftModel {
    private WideRaftModel() {}

    public static ModelPart assemble(ModelPart original, boolean chest) {
        var mesh = new MeshDefinition();
        var deck = mesh.getRoot();
        int halfWidth = FourPersonRaft.DECK_WIDTH_PIXELS / 2;
        // Extend the native 20-pixel-wide deck while keeping its UVs on the raft texture.
        int extension = halfWidth - 10;
        deck.addOrReplaceChild("floor", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-14, -10, -4, 28, 20, 4, new CubeDeformation(0, extension, 0)),
                PartPose.offsetAndRotation(0, -2, 0, (float)(Math.PI / 2), 0, 0));
        var endExtension = new CubeDeformation(0, 0, extension);
        deck.addOrReplaceChild("rim", CubeListBuilder.create().texOffs(0, 6)
                .addBox(-14, -5, -halfWidth, 28, 3, 2)
                .addBox(-14, -5, halfWidth - 2, 28, 3, 2)
                .texOffs(2, 0)
                .addBox(-16, -5, -9, 2, 5, 18, endExtension)
                .addBox(14, -5, -9, 2, 5, 18, endExtension), PartPose.ZERO);

        var parts = new HashMap<String, ModelPart>();
        parts.put("bottom", LayerDefinition.create(mesh, 128, chest ? 128 : 64).bakeRoot());
        parts.put("left_paddle", outerPaddle(original.getChild("left_paddle"), extension));
        parts.put("right_paddle", outerPaddle(original.getChild("right_paddle"), -extension));
        if (chest) {
            for (String name : List.of("chest_bottom", "chest_lid", "chest_lock")) parts.put(name, original.getChild(name));
        }
        return new ModelPart(List.of(), parts);
    }

    private static ModelPart outerPaddle(ModelPart paddle, int offset) {
        var pose = PartPose.offsetAndRotation(paddle.x, paddle.y, paddle.z + offset, paddle.xRot, paddle.yRot, paddle.zRot);
        paddle.setInitialPose(pose);
        paddle.loadPose(pose);
        return paddle;
    }
}
