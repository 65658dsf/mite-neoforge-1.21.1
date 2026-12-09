package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.entity.FourPersonRaft;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.world.entity.vehicle.Boat;

/** One continuous deck with a separate paddle for each seat. @author NingMeng123 */
public final class WideRaftModel extends ListModel<Boat> {
    private final ModelPart[] paddles = new ModelPart[FourPersonRaft.SEATS];
    private final List<ModelPart> parts = new ArrayList<>();

    public WideRaftModel(ModelPart original, boolean chest) {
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

        for (int seat = 0; seat < paddles.length; seat++) {
            int u = FourPersonRaft.seatSide(seat) > 0 ? 0 : 40;
            deck.addOrReplaceChild("paddle_" + seat, CubeListBuilder.create().texOffs(u, 24)
                    .addBox(-1, -1, 2, 2, 2, 18, new CubeDeformation(-0.2F, -0.2F, 3))
                    .addBox(-0.5F, -3, 21, 1, 6, 7), PartPose.ZERO);
        }
        var root = LayerDefinition.create(mesh, 128, chest ? 128 : 64).bakeRoot();
        parts.add(root);
        for (int seat = 0; seat < paddles.length; seat++) paddles[seat] = root.getChild("paddle_" + seat);
        if (chest) {
            for (String name : List.of("chest_bottom", "chest_lid", "chest_lock")) parts.add(original.getChild(name));
        }
    }

    @Override public Iterable<ModelPart> parts() {
        return parts;
    }

    @Override public void setupAnim(Boat raft, float partial, float speed, float age, float yaw, float pitch) {
        for (int seat = 0; seat < paddles.length; seat++) {
            RaftRowingAnimation.posePaddle(paddles[seat], raft, seat, partial);
        }
    }
}
