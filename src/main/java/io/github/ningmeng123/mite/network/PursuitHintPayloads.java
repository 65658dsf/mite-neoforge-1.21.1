package io.github.ningmeng123.mite.network;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.client.PursuitHintClient;
import io.github.ningmeng123.mite.entity.ClientPursuitHints;
import io.github.ningmeng123.mite.entity.PursuitDirections;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional play channels. Only the player's own position is sent to that player. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class PursuitHintPayloads {
    private PursuitHintPayloads() {}

    public static final int MAX_MOBS = 12;
    public record Availability(boolean enabled) implements CustomPacketPayload {
        public static final Type<Availability> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "pursuit_hint_status"));
        static final StreamCodec<RegistryFriendlyByteBuf, Availability> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Availability::enabled, Availability::new);
        @Override public Type<Availability> type() { return TYPE; }
    }
    public record Pursuer(int id, boolean extended) {
        static final StreamCodec<RegistryFriendlyByteBuf, Pursuer> CODEC = StreamCodec.of(
                (buf, p) -> { buf.writeVarInt(p.id); buf.writeBoolean(p.extended); },
                buf -> new Pursuer(buf.readVarInt(), buf.readBoolean()));
    }
    public record Trail(int mobId, BlockPos start, byte[] steps) {
        static final StreamCodec<RegistryFriendlyByteBuf, Trail> CODEC = StreamCodec.of(
                (buf, p) -> { buf.writeVarInt(p.mobId); buf.writeBlockPos(p.start); buf.writeByteArray(p.steps); },
                buf -> new Trail(buf.readVarInt(), buf.readBlockPos(), buf.readByteArray(PursuitDirections.MAX_STEPS)));
    }
    public record Request(long id, ResourceLocation dimension, BlockPos goal, List<Pursuer> pursuers) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "pursuit_hint_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Request::id, ResourceLocation.STREAM_CODEC, Request::dimension,
                BlockPos.STREAM_CODEC, Request::goal, Pursuer.CODEC.apply(ByteBufCodecs.list(MAX_MOBS)), Request::pursuers, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Reply(long id, boolean enabled, List<Trail> trails) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "pursuit_hint_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Reply::id, ByteBufCodecs.BOOL, Reply::enabled,
                Trail.CODEC.apply(ByteBufCodecs.list(MAX_MOBS)), Reply::trails, Reply::new);
        @Override public Type<Reply> type() { return TYPE; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(Availability.TYPE, Availability.CODEC, (p, context) -> {
            if (context.player() instanceof ServerPlayer player) ClientPursuitHints.availability(player, p.enabled());
        });
        registrar.playToClient(Request.TYPE, Request.CODEC, (p, context) -> PursuitHintClient.request(p));
        registrar.playToServer(Reply.TYPE, Reply.CODEC, (p, context) -> {
            if (context.player() instanceof ServerPlayer player) ClientPursuitHints.receive(player, p);
        });
    }
}
