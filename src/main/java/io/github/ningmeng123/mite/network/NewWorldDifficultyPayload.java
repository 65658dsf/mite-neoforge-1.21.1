package io.github.ningmeng123.mite.network;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.client.NewWorldDifficultyOverlay;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Ask the client to display the first-world notice once the HUD is visible. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record NewWorldDifficultyPayload() implements CustomPacketPayload {
    public static final Type<NewWorldDifficultyPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "new_world_difficulty"));

    @Override public Type<NewWorldDifficultyPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, StreamCodec.unit(new NewWorldDifficultyPayload()),
                (payload, context) -> context.enqueueWork(() -> NewWorldDifficultyOverlay.show()));
    }
}
