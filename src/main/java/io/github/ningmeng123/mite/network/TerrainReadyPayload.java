package io.github.ningmeng123.mite.network;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.client.LoginTerrainClient;
import io.github.ningmeng123.mite.survival.LoginTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Echo the server's landing position once the client can enter play. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record TerrainReadyPayload(BlockPos landing) implements CustomPacketPayload {
    public static final Type<TerrainReadyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "terrain_ready"));

    @Override public Type<TerrainReadyPayload> type() { return TYPE; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playBidirectional(TYPE,
                StreamCodec.composite(BlockPos.STREAM_CODEC, TerrainReadyPayload::landing, TerrainReadyPayload::new),
                (payload, context) -> {
                    if (context.flow().isClientbound()) LoginTerrainClient.expect(payload);
                    else if (context.player() instanceof ServerPlayer player) LoginTerrain.ready(player, payload.landing());
                });
    }
}
